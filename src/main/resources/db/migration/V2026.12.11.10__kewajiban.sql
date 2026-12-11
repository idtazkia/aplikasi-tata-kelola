-- Module 7: Obligations (docs/modules/07-obligations/design.md). An obligation is a recurring
-- duty with a source, an owner, a scope, and one of four schedule kinds (A1); its occurrences are
-- stored, generated ahead by the daily job (A3), and their state is computed from the fulfilling
-- activity (A4). The academic calendar is the signed document of an obligation's activity (A2).

insert into fungsi (kode, nama) values ('kalender_akademik', 'Penyusunan kalender akademik');

-- 1. When an evidence turned final (A4): the date in the institution's time zone, written by the
-- application from its clock. Existing final evidence gets the date of its last write.
alter table bukti add column final_tanggal date;
alter table bukti disable trigger bukti_jaga;
alter table bukti disable trigger bukti_catat_pelaku;
update bukti set final_tanggal = (coalesce(diubah_pada, dibuat_pada) at time zone 'Asia/Jakarta')::date
where status <> 'draf';
alter table bukti enable trigger bukti_jaga;
alter table bukti enable trigger bukti_catat_pelaku;
alter table bukti add constraint bukti_final_bertanggal check ((status = 'draf') = (final_tanggal is null));

-- The date an activity became complete, on a date (A4): for each required artefact, the earliest
-- final evidence still in force; the activity is complete on the latest of those. A reference is
-- final from the later of its attachment and its source's date. An archived activity counts as
-- complete on its end date; one with no required artefact, on its start.
create function tanggal_lengkap_kegiatan(p_kegiatan uuid, p_tanggal date)
    returns date
    language sql stable as $$
    select case
        when k.asal = 'arsip' then k.selesai
        else coalesce((
            select max(x.pertama) from (
                select (select min(case b.sumber
                                       when 'nomor' then greatest(b.final_tanggal, n.tanggal)
                                       when 'keputusan' then greatest(b.final_tanggal, kp.tanggal_ditetapkan)
                                       else b.final_tanggal end)
                        from bukti b
                        left join nomor n on n.id = b.nomor_id
                        left join keputusan kp on kp.id = b.keputusan_id
                        where b.kegiatan_id = k.id and b.jenis_artefak = a.jenis_artefak
                          and status_bukti(b.id, p_tanggal) = 'final') as pertama
                from artefak_kegiatan a where a.kegiatan_id = k.id and a.wajib) x), k.mulai)
    end
    from kegiatan k
    where k.id = p_kegiatan and kelengkapan_kegiatan(p_kegiatan, p_tanggal) = 'lengkap';
$$;

-- 2. Holidays (OBL-12). A year is entered whole: a working-day deadline that falls in a year not
-- entered is not computed (TK-16).
create table tahun_libur (
    tahun int primary key constraint tahun_libur_sah check (tahun between 2000 and 2100),
    dasar text not null constraint tahun_libur_dasar_isi check (btrim(dasar) <> '')
);

create table hari_libur (
    tanggal date primary key,
    tahun int not null generated always as (extract(year from tanggal)::int) stored references tahun_libur,
    keterangan text not null constraint hari_libur_keterangan_isi check (btrim(keterangan) <> '')
);

-- 3. The academic calendar (OBL-11; R1, A2): each version from its signature, or from the archive
-- with the activity that holds its scan. The latest version of a year is in force.
create table kalender_akademik (
    id uuid primary key,
    tahun_akademik varchar(9) not null constraint kalender_tahun_sah
        check (tahun_akademik ~ '^[0-9]{4}/[0-9]{4}$'
               and split_part(tahun_akademik, '/', 2)::int = split_part(tahun_akademik, '/', 1)::int + 1),
    kegiatan_id uuid not null references kegiatan,
    naskah_id uuid constraint kalender_naskah_unik unique references naskah_kegiatan,
    berlaku_sejak date not null
);

create table tanggal_kalender (
    kalender_id uuid not null references kalender_akademik,
    semester varchar(6) not null constraint tanggal_kalender_semester_sah check (semester in ('ganjil', 'genap')),
    acuan varchar(20) not null constraint tanggal_kalender_acuan_sah
        check (acuan in ('mulai_semester', 'mulai_kuliah', 'uts', 'uas', 'akhir_semester')),
    tanggal date not null,
    primary key (kalender_id, semester, acuan)
);

create function tanggal_akademik(p_tahun varchar, p_semester varchar, p_acuan varchar)
    returns date
    language sql stable as $$
    select t.tanggal
    from tanggal_kalender t
    where t.kalender_id = (select k.id from kalender_akademik k where k.tahun_akademik = p_tahun
                           order by k.berlaku_sejak desc, k.id desc limit 1)
      and t.semester = p_semester and t.acuan = p_acuan;
$$;

-- 4. Obligations (OBL-01 to OBL-04, OBL-10). One row per version; a change closes the version on a
-- date and opens the next with the same code (OBL-03). `dijadwalkan_sejak` is the first due date
-- the daily job generates; `berlaku` is when the source requires it, for the archive.
create table kewajiban (
    id uuid primary key,
    kode varchar(40) not null constraint kewajiban_kode_sah check (kode ~ '^[a-z0-9_]+$'),
    judul text not null constraint kewajiban_judul_isi check (btrim(judul) <> ''),
    sumber text not null constraint kewajiban_sumber_isi check (btrim(sumber) <> ''),
    jenis_kegiatan varchar(30) not null references jenis_kegiatan,
    pemilik varchar(12) not null constraint kewajiban_pemilik_sah check (pemilik in ('jabatan', 'fungsi', 'kepala_unit')),
    jabatan_id uuid references jabatan,
    fungsi varchar(40) references fungsi,
    unit_id uuid references unit,
    jenis_unit_id uuid references jenis_unit,
    hari_sebelum int not null constraint kewajiban_hari_sebelum_sah check (hari_sebelum >= 0),
    hari_ingat int not null constraint kewajiban_hari_ingat_sah check (hari_ingat >= 0),
    tempat text not null constraint kewajiban_tempat_isi check (btrim(tempat) <> ''),
    moda varchar(10) not null constraint kewajiban_moda_sah check (moda in ('luring', 'daring', 'hibrida')),
    jadwal varchar(10) not null constraint kewajiban_jadwal_sah check (jadwal in ('kalender', 'akademik', 'interval', 'sesudah')),
    periode varchar(10) constraint kewajiban_periode_sah check (periode in ('tahun', 'semester', 'kuartal', 'bulan')),
    bulan_ke int,
    hari_ke int,
    acuan varchar(20) constraint kewajiban_acuan_sah
        check (acuan in ('mulai_semester', 'mulai_kuliah', 'uts', 'uas', 'akhir_semester')),
    geser_hari int,
    bulan_interval int constraint kewajiban_bulan_interval_sah check (bulan_interval > 0),
    tanggal_pertama date,
    kewajiban_sebelum varchar(40),
    hari_kerja boolean,
    dijadwalkan_sejak date not null,
    berlaku daterange not null constraint kewajiban_berlaku_sah check (periode_sah(berlaku)),
    alasan_tutup text,
    constraint kewajiban_pemilik_satu check (
        (pemilik = 'jabatan') = (jabatan_id is not null) and (pemilik = 'fungsi') = (fungsi is not null)),
    constraint kewajiban_cakupan_satu check ((unit_id is null) <> (jenis_unit_id is null)),
    constraint kewajiban_jadwal_kalender check (
        (jadwal = 'kalender') = (periode is not null)
        and (jadwal = 'kalender') = (hari_ke is not null)
        and (jadwal = 'kalender' and periode <> 'bulan') = (bulan_ke is not null)),
    constraint kewajiban_jadwal_akademik check ((jadwal = 'akademik') = (acuan is not null)),
    constraint kewajiban_jadwal_interval check (
        (jadwal = 'interval') = (bulan_interval is not null) and (jadwal = 'interval') = (tanggal_pertama is not null)),
    constraint kewajiban_jadwal_sesudah check (
        (jadwal = 'sesudah') = (kewajiban_sebelum is not null) and (jadwal = 'sesudah') = (hari_kerja is not null)),
    constraint kewajiban_geser check ((jadwal in ('akademik', 'sesudah')) = (geser_hari is not null)),
    constraint kewajiban_sesudah_maju check (jadwal <> 'sesudah' or geser_hari > 0),
    constraint kewajiban_hari_bulan check (
        jadwal <> 'kalender'
        or (periode = 'tahun' and bulan_ke between 1 and 12
            and hari_ke between 1 and extract(day from make_date(2027, bulan_ke, 1) + interval '1 month - 1 day'))
        or (periode = 'semester' and bulan_ke between 1 and 6 and hari_ke between 1 and 28)
        or (periode = 'kuartal' and bulan_ke between 1 and 3 and hari_ke between 1 and 28)
        or (periode = 'bulan' and hari_ke between 1 and 28)),
    constraint kewajiban_tutup_beralasan check (alasan_tutup is null or btrim(alasan_tutup) <> ''),
    constraint kewajiban_versi_tunggal exclude using gist (kode with =, berlaku with &&)
);

-- 5. Occurrences (OBL-20 to OBL-23; A3): one per obligation code, unit, and period, with the
-- version that set its terms; an occurrence after another obligation's points to it.
create table jatuh_tempo (
    id uuid primary key,
    kewajiban_id uuid not null references kewajiban,
    kode varchar(40) not null,
    unit_id uuid not null references unit,
    periode varchar(30) not null,
    tanggal date not null,
    sebelum_id uuid references jatuh_tempo,
    kegiatan_id uuid constraint jatuh_tempo_kegiatan_unik unique references kegiatan,
    asal varchar(10) not null constraint jatuh_tempo_asal_sah check (asal in ('jadwal', 'arsip')),
    ditutup_tanggal date,
    alasan_tutup text,
    constraint jatuh_tempo_unik unique (kode, unit_id, periode),
    constraint jatuh_tempo_tutup_beralasan check (
        (ditutup_tanggal is null) = (alasan_tutup is null) and (alasan_tutup is null or btrim(alasan_tutup) <> ''))
);

create index jatuh_tempo_tanggal on jatuh_tempo (tanggal);

-- Notices sent, once each (OBL-30, OBL-31).
create table pemberitahuan_jatuh_tempo (
    jatuh_tempo_id uuid not null references jatuh_tempo,
    jenis varchar(10) not null constraint pemberitahuan_jatuh_tempo_jenis_sah check (jenis in ('ingat', 'hari_ini', 'terlewat')),
    dikirim_tanggal date not null,
    primary key (jatuh_tempo_id, jenis)
);

-- Problems told to the administrators once each (TK-15, TK-16, TK-36): a missing calendar, missing
-- holidays, an occurrence without an owner. `kunci` names the problem.
create table masalah_kewajiban (
    kunci text primary key,
    dikirim_tanggal date not null
);

-- The state of an occurrence on a date (A4), from its activity.
create function status_jatuh_tempo(p_id uuid, p_tanggal date)
    returns varchar
    language sql stable as $$
    select case
        when j.ditutup_tanggal is not null then 'ditutup'
        when l.tanggal is not null and l.tanggal <= j.tanggal then 'terpenuhi'
        when l.tanggal is not null then 'terlambat'
        when j.tanggal < p_tanggal then 'terlewat'
        when j.kegiatan_id is not null and k.dibatalkan_pada is null then 'berjalan'
        else 'menunggu'
    end
    from jatuh_tempo j
    left join kegiatan k on k.id = j.kegiatan_id
    left join lateral (select case when k.dibatalkan_pada is null then tanggal_lengkap_kegiatan(k.id, p_tanggal) end
                       as tanggal) l on true
    where j.id = p_id;
$$;

-- Who owns an obligation for a unit on a date (R3): the holder of its position, whoever carries
-- its function for the unit, or the head of the unit. Heads of units come first, so that the
-- person in charge of a planned activity is the carrying unit's head where there is one.
create function pemilik_kewajiban(p_kewajiban uuid, p_unit uuid, p_tanggal date)
    returns table (orang_id uuid, kepala boolean)
    language sql stable as $$
    select x.orang_id,
           exists (select 1 from kepala_unit ku cross join lateral pelaksana_jabatan(ku.jabatan_id, p_tanggal) p
                   where ku.berlaku @> p_tanggal and p.orang_id = x.orang_id) as kepala
    from (
        select p.orang_id from kewajiban w cross join lateral pelaksana_jabatan(w.jabatan_id, p_tanggal) p
        where w.id = p_kewajiban and w.pemilik = 'jabatan'
        union
        select f.orang_id from kewajiban w cross join lateral pembawa_fungsi(w.fungsi, p_unit, p_tanggal) f
        where w.id = p_kewajiban and w.pemilik = 'fungsi'
        union
        select p.orang_id from kewajiban w cross join lateral pelaksana_jabatan(kepala_unit_pada(p_unit, p_tanggal), p_tanggal) p
        where w.id = p_kewajiban and w.pemilik = 'kepala_unit'
    ) x;
$$;

do $$
declare
    t text;
begin
    foreach t in array array['tahun_libur', 'hari_libur', 'kalender_akademik', 'tanggal_kalender', 'kewajiban',
                             'jatuh_tempo', 'pemberitahuan_jatuh_tempo', 'masalah_kewajiban']
    loop
        execute format('alter table %I
                            add column dibuat_oleh uuid not null references akun,
                            add column dibuat_pada timestamptz not null,
                            add column diubah_oleh uuid references akun,
                            add column diubah_pada timestamptz', t);
        execute format('create trigger %I before insert or update on %I
                            for each row execute function catat_pelaku()', t || '_catat_pelaku', t);
    end loop;
end;
$$;
