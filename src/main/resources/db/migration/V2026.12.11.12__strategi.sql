-- Module 8: Strategy and indicators (docs/modules/08-strategy/design.md). A plan is versioned as a
-- whole (A1); a statement belongs to one version and keeps its code across versions; a link names
-- the higher statement by plan and code and the version it was confirmed against. Targets belong to
-- plan versions, realization to the indicator, unit, and period (A2). Computed indicators use
-- measures written in code (A3) and stay live until their period is closed (A4).

create extension if not exists pg_trgm;

insert into fungsi (kode, nama) values ('perencanaan', 'Perencanaan institusi');

-- 1. Plans and versions (STR-01 to STR-05, STR-14).
create table rencana (
    id uuid primary key,
    jenis varchar(10) not null constraint rencana_jenis_sah check (jenis in ('vmts', 'rip', 'renstra', 'renop')),
    unit_id uuid not null references unit,
    kode varchar(40) not null constraint rencana_kode_unik unique
        constraint rencana_kode_sah check (kode ~ '^[A-Z0-9][A-Z0-9-]*$'),
    judul text not null constraint rencana_judul_isi check (btrim(judul) <> ''),
    -- The years a RIP, Renstra, or Renop covers; none for the VMTS. A Renop covers one calendar year.
    periode daterange constraint rencana_periode_sah check (periode is null or periode_sah(periode)),
    constraint rencana_periode_wajib check ((jenis = 'vmts') = (periode is null)),
    constraint rencana_renop_setahun check (
        jenis <> 'renop' or (extract(month from lower(periode)) = 1 and extract(day from lower(periode)) = 1
                             and upper(periode) = (lower(periode) + interval '1 year')::date)),
    constraint rencana_periode_tahun check (
        periode is null or (extract(month from lower(periode)) = 1 and extract(day from lower(periode)) = 1
                            and extract(month from upper(periode)) = 1 and extract(day from upper(periode)) = 1))
);

create table versi_rencana (
    id uuid primary key,
    rencana_id uuid not null references rencana,
    nomor int not null constraint versi_nomor_sah check (nomor > 0),
    status varchar(12) not null constraint versi_status_sah
        check (status in ('draf', 'diajukan', 'berlaku', 'digantikan', 'batal')),
    berlaku daterange constraint versi_berlaku_sah check (berlaku is null or periode_sah(berlaku)),
    keputusan_id uuid references keputusan,
    diajukan_pada date,
    disetujui_oleh uuid references orang,
    disetujui_pada date,
    catatan_kembali text,
    arsip boolean not null,
    constraint versi_nomor_unik unique (rencana_id, nomor),
    constraint versi_berlaku_status check ((status in ('berlaku', 'digantikan')) = (berlaku is not null)),
    constraint versi_berlaku_dasar check (berlaku is null or keputusan_id is not null or disetujui_oleh is not null),
    constraint versi_berlaku_tunggal exclude using gist (rencana_id with =, berlaku with &&) where (berlaku is not null)
);

-- One open draft per plan.
create unique index versi_draf_tunggal on versi_rencana (rencana_id) where status in ('draf', 'diajukan');

create table jenis_pernyataan (
    jenis varchar(10) primary key,
    jenis_rencana varchar(10) not null,
    nama text not null
);

insert into jenis_pernyataan (jenis, jenis_rencana, nama) values
    ('visi', 'vmts', 'Visi'), ('misi', 'vmts', 'Misi'), ('tujuan', 'vmts', 'Tujuan'), ('nilai', 'vmts', 'Nilai'),
    ('fokus', 'rip', 'Fokus strategis'), ('fase', 'rip', 'Fase'),
    ('sasaran', 'renstra', 'Sasaran strategis'), ('program', 'renstra', 'Program'),
    ('butir', 'renop', 'Butir rencana operasional');

create table pernyataan (
    id uuid primary key,
    versi_rencana_id uuid not null references versi_rencana,
    jenis varchar(10) not null references jenis_pernyataan,
    kode varchar(30) not null constraint pernyataan_kode_sah check (kode ~ '^[A-Za-z0-9][A-Za-z0-9.-]*$'),
    teks text not null constraint pernyataan_teks_isi check (btrim(teks) <> ''),
    urutan int not null,
    -- A plan line (STR-40): its person in charge and its dates within the plan's year. A RIP phase: its years.
    jabatan_id uuid references jabatan,
    mulai date,
    selesai date,
    constraint pernyataan_kode_unik unique (versi_rencana_id, kode),
    constraint pernyataan_butir_lengkap check (jenis <> 'butir' or (jabatan_id is not null and mulai is not null and selesai is not null)),
    constraint pernyataan_fase_lengkap check (jenis <> 'fase' or (mulai is not null and selesai is not null)),
    constraint pernyataan_tanggal_urut check (mulai is null or selesai is null or mulai <= selesai)
);

-- Levels a link may join (STR-10). tingkat: 'rencana' the same plan; 'naik' a plan of the same
-- unit or an ancestor; 'induk' a plan of the parent unit.
create table aturan_turunan (
    jenis_bawah varchar(10) not null references jenis_pernyataan,
    jenis_atas varchar(10) not null references jenis_pernyataan,
    tingkat varchar(10) not null constraint aturan_turunan_tingkat_sah check (tingkat in ('rencana', 'naik', 'induk')),
    primary key (jenis_bawah, jenis_atas, tingkat)
);

insert into aturan_turunan (jenis_bawah, jenis_atas, tingkat) values
    ('misi', 'visi', 'rencana'), ('tujuan', 'misi', 'rencana'),
    ('visi', 'visi', 'induk'), ('misi', 'misi', 'induk'), ('misi', 'tujuan', 'induk'),
    ('fokus', 'tujuan', 'naik'),
    ('sasaran', 'tujuan', 'naik'), ('sasaran', 'fokus', 'naik'),
    ('program', 'sasaran', 'rencana'),
    ('butir', 'program', 'naik'), ('butir', 'butir', 'induk');

create table turunan (
    id uuid primary key,
    pernyataan_id uuid not null references pernyataan,
    atas_rencana_id uuid not null references rencana,
    atas_kode varchar(30) not null,
    versi_dikonfirmasi_id uuid not null references versi_rencana,
    kontribusi text not null constraint turunan_kontribusi_isi check (btrim(kontribusi) <> ''),
    dikonfirmasi_oleh uuid references orang,
    dikonfirmasi_pada date,
    menggantikan_id uuid constraint turunan_menggantikan_unik unique references turunan,
    constraint turunan_konfirmasi_lengkap check ((dikonfirmasi_oleh is null) = (dikonfirmasi_pada is null)),
    constraint turunan_konfirmasi_menggantikan check ((menggantikan_id is null) = (dikonfirmasi_oleh is null))
);

create unique index turunan_unik on turunan (pernyataan_id, atas_rencana_id, atas_kode) where menggantikan_id is null;

-- The first tier of STR-13: a link must match a rule of aturan_turunan, point to a statement that
-- exists in the version it names, and, for 'induk', to a plan of the same year when both have one.
create function periksa_turunan() returns trigger
    language plpgsql as $$
declare
    b record;
    a record;
    atas_jenis varchar;
begin
    select p.jenis, p.versi_rencana_id, r.id as rencana_id, r.unit_id, r.periode, r.jenis as jenis_rencana
    into b from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id join rencana r on r.id = v.rencana_id
    where p.id = new.pernyataan_id;
    select r.id, r.unit_id, r.periode into a from rencana r where r.id = new.atas_rencana_id;
    if not exists (select 1 from versi_rencana where id = new.versi_dikonfirmasi_id and rencana_id = new.atas_rencana_id) then
        perform tolak('turunan_versi_sah', 'Versi yang dirujuk bukan versi rencana ' || new.atas_rencana_id || '.');
    end if;
    select jenis into atas_jenis from pernyataan
    where versi_rencana_id = new.versi_dikonfirmasi_id and kode = new.atas_kode;
    if atas_jenis is null then
        perform tolak('turunan_atas_tidak_ada', 'Pernyataan ' || new.atas_kode || ' tidak ada pada versi yang dirujuk.');
    end if;
    if not exists (
        select 1 from aturan_turunan t
        where t.jenis_bawah = b.jenis and t.jenis_atas = atas_jenis
          and ((t.tingkat = 'rencana' and a.id = b.rencana_id and new.versi_dikonfirmasi_id = b.versi_rencana_id)
            or (t.tingkat = 'naik' and a.id <> b.rencana_id
                and a.unit_id in (select unit_id from jalur_unit(b.unit_id, coalesce(lower(b.periode), current_date))))
            or (t.tingkat = 'induk' and a.unit_id = (select induk_id from unit_induk
                                                     where unit_id = b.unit_id
                                                       and berlaku @> coalesce(lower(b.periode), current_date))
                and (a.periode is null or b.periode is null or a.periode = b.periode)))) then
        perform tolak('turunan_tingkat_sah',
            'Pernyataan ' || b.jenis || ' tidak dapat diturunkan dari ' || atas_jenis || ' pada rencana itu.');
    end if;
    return new;
end;
$$;

create trigger turunan_periksa before insert on turunan for each row execute function periksa_turunan();

-- 2. Indicators, targets, realization (STR-20 to STR-25).
create table skala (
    kode varchar(30) primary key,
    nama text not null
);

create table nilai_skala (
    skala_kode varchar(30) not null references skala,
    peringkat int not null,
    nama text not null,
    primary key (skala_kode, peringkat),
    constraint nilai_skala_nama_unik unique (skala_kode, nama)
);

insert into skala (kode, nama) values ('akreditasi', 'Peringkat akreditasi');
insert into nilai_skala (skala_kode, peringkat, nama) values
    ('akreditasi', 1, 'Baik'), ('akreditasi', 2, 'Baik Sekali'), ('akreditasi', 3, 'Unggul');

create table indikator (
    id uuid primary key,
    kode varchar(40) not null constraint indikator_kode_sah check (kode ~ '^[A-Z0-9][A-Z0-9-]*$'),
    nama text not null constraint indikator_nama_isi check (btrim(nama) <> ''),
    definisi text not null constraint indikator_definisi_isi check (btrim(definisi) <> ''),
    satuan varchar(10) not null constraint indikator_satuan_sah check (satuan in ('persen', 'jumlah', 'skor', 'peringkat')),
    skala_kode varchar(30) references skala,
    arah varchar(5) not null constraint indikator_arah_sah check (arah in ('naik', 'turun')),
    -- Null only for an indicator recorded as it was (arsip): listed as a finding (STR-13).
    metode varchar(15) constraint indikator_metode_sah check (metode in ('hitung', 'lapor', 'aplikasi_lain')),
    pengukur varchar(40),
    parameter jsonb,
    sumber_luar varchar(10) constraint indikator_sumber_luar_sah check (sumber_luar in ('pddikti', 'sister', 'silincah', 'hris')),
    rujukan_luar text,
    jenis_periode varchar(15) not null constraint indikator_jenis_periode_sah
        check (jenis_periode in ('tahun', 'tahun_akademik', 'semester')),
    jabatan_id uuid references jabatan,
    fungsi varchar(40) references fungsi,
    agregasi varchar(15) not null constraint indikator_agregasi_sah
        check (agregasi in ('jumlah', 'rata_tertimbang', 'minimum', 'tidak_ada')),
    bobot_indikator varchar(40),
    arsip boolean not null,
    berlaku daterange not null constraint indikator_berlaku_sah check (periode_sah(berlaku)),
    constraint indikator_metode_wajib check (metode is not null or arsip),
    constraint indikator_hitung_lengkap check ((metode = 'hitung') = (pengukur is not null)),
    constraint indikator_parameter_hitung check (parameter is null or metode = 'hitung'),
    constraint indikator_luar_lengkap check ((metode = 'aplikasi_lain') = (sumber_luar is not null)),
    constraint indikator_skala_peringkat check ((satuan = 'peringkat') = (skala_kode is not null)),
    constraint indikator_penanggung_tunggal check ((jabatan_id is null) <> (fungsi is null)),
    constraint indikator_bobot_tertimbang check ((agregasi = 'rata_tertimbang') = (bobot_indikator is not null)),
    constraint indikator_peringkat_agregasi check (satuan <> 'peringkat' or agregasi in ('minimum', 'tidak_ada')),
    constraint indikator_berlaku_tunggal exclude using gist (kode with =, berlaku with &&)
);

create table indikator_rencana (
    versi_rencana_id uuid not null references versi_rencana,
    pernyataan_id uuid not null references pernyataan,
    indikator_kode varchar(40) not null,
    klasifikasi varchar(3) not null constraint indikator_rencana_klasifikasi_sah check (klasifikasi in ('iku', 'ikt')),
    primary key (versi_rencana_id, pernyataan_id, indikator_kode)
);

create table target_indikator (
    id uuid primary key,
    versi_rencana_id uuid not null references versi_rencana,
    indikator_kode varchar(40) not null,
    unit_id uuid not null references unit,
    periode varchar(9) not null constraint target_periode_sah check (periode ~ '^([0-9]{4}|[0-9]{4}/[0-9]{4}|[0-9]{4}[12])$'),
    nilai numeric,
    nilai_peringkat int,
    constraint target_nilai_tunggal check ((nilai is null) <> (nilai_peringkat is null)),
    constraint target_unik unique (versi_rencana_id, indikator_kode, unit_id, periode)
);

create table capaian_indikator (
    id uuid primary key,
    indikator_kode varchar(40) not null,
    unit_id uuid not null references unit,
    periode varchar(9) not null constraint capaian_periode_sah check (periode ~ '^([0-9]{4}|[0-9]{4}/[0-9]{4}|[0-9]{4}[12])$'),
    nilai numeric,
    nilai_peringkat int,
    asal varchar(12) not null constraint capaian_asal_sah check (asal in ('lapor', 'hitung_beku', 'baseline')),
    bukti text[] not null,
    berkas_sha256 varchar(64),
    berkas_nama text,
    menggantikan_id uuid constraint capaian_menggantikan_unik unique references capaian_indikator,
    alasan text,
    constraint capaian_nilai_tunggal check ((nilai is null) <> (nilai_peringkat is null)),
    constraint capaian_lapor_berbukti check (asal = 'hitung_beku' or cardinality(bukti) > 0 or berkas_sha256 is not null),
    constraint capaian_koreksi_beralasan check ((menggantikan_id is null) = (alasan is null)),
    constraint capaian_alasan_isi check (alasan is null or btrim(alasan) <> '')
);

-- A period of an indicator, closed: its computed values are stored (A4).
create table periode_tertutup (
    indikator_kode varchar(40) not null,
    periode varchar(9) not null,
    ditutup_tanggal date not null,
    primary key (indikator_kode, periode)
);

-- 3. Suspected findings (STR-13 third tier, STR-15; A5). Subjects are references
-- (pernyataan:<id>, turunan:<id>, indikator:<id>); jejak_teks is a hash of their texts when filed
-- or judged, so a judged finding opens again when a text changes.
create table dugaan_rantai (
    id uuid primary key,
    jenis varchar(20) not null constraint dugaan_jenis_sah
        check (jenis in ('duplikat', 'kontradiksi', 'tidak_sesuai', 'kontribusi_kosong', 'teks_berbeda')),
    subjek text[] not null constraint dugaan_subjek_isi check (cardinality(subjek) > 0),
    alasan text not null constraint dugaan_alasan_isi check (btrim(alasan) <> ''),
    sumber varchar(10) not null constraint dugaan_sumber_sah check (sumber in ('kemiripan', 'agen', 'orang')),
    jejak_teks varchar(32) not null,
    status varchar(10) not null constraint dugaan_status_sah check (status in ('terbuka', 'diterima', 'ditolak')),
    diputuskan_oleh uuid references orang,
    diputuskan_pada date,
    catatan_putusan text,
    constraint dugaan_putusan_lengkap check (
        (status = 'terbuka') = (diputuskan_oleh is null) and (status = 'terbuka') = (diputuskan_pada is null)
        and (status = 'terbuka' or nullif(btrim(catatan_putusan), '') is not null))
);

-- 4. Documents that quote a statement (STR-30).
create table kutipan_pernyataan (
    id uuid primary key,
    rencana_id uuid not null references rencana,
    kode varchar(30) not null,
    dokumen text not null constraint kutipan_dokumen_isi check (btrim(dokumen) <> ''),
    constraint kutipan_unik unique (rencana_id, kode, dokumen)
);

-- 5. Problems told to the administrators once each (a parent unit without a head, TS-43).
create table masalah_strategi (
    kunci text primary key,
    dikirim_tanggal date not null
);

-- 6. Activities cite plan lines (STR-41; Module 5 ACT-02).
alter table dasar_kegiatan drop constraint dasar_kegiatan_jenis_sah;
alter table dasar_kegiatan
    add constraint dasar_kegiatan_jenis_sah check (jenis in ('eksternal', 'renop')),
    add column pernyataan_id uuid references pernyataan,
    add constraint dasar_kegiatan_renop check ((jenis = 'renop') = (pernyataan_id is not null));

-- A cited plan line belongs to a Renop version in force on the activity's start, in the plan's year.
create function periksa_dasar_renop() returns trigger
    language plpgsql as $$
declare
    v_mulai date;
begin
    if new.jenis <> 'renop' then
        return new;
    end if;
    select k.mulai into v_mulai from kegiatan k where k.id = new.kegiatan_id;
    if not exists (select 1 from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id
                   where p.id = new.pernyataan_id and p.jenis = 'butir' and v.status in ('berlaku', 'digantikan')
                     and v.berlaku @> v_mulai) then
        perform tolak('dasar_renop_berlaku', 'Kegiatan hanya dapat merujuk butir rencana operasional yang berlaku pada tanggal mulainya.');
    end if;
    if not exists (select 1 from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id
                   join rencana r on r.id = v.rencana_id where p.id = new.pernyataan_id and r.periode @> v_mulai) then
        perform tolak('dasar_renop_tahun', 'Kegiatan dimulai di luar tahun rencana operasional butir itu.');
    end if;
    return new;
end;
$$;

create trigger dasar_kegiatan_renop before insert or update on dasar_kegiatan
    for each row execute function periksa_dasar_renop();

do $$
declare
    t text;
begin
    foreach t in array array['rencana', 'versi_rencana', 'pernyataan', 'turunan', 'indikator', 'indikator_rencana',
                             'target_indikator', 'capaian_indikator', 'periode_tertutup', 'dugaan_rantai',
                             'kutipan_pernyataan', 'masalah_strategi']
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
