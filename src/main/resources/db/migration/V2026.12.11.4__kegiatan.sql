-- Module 5: Activities and evidence (docs/modules/05-activities/design.md).

-- 1. Types and artefact kinds (ACT-10, ACT-11). Codes are primary keys, never reused.
create table jenis_artefak (
    kode varchar(30) primary key constraint jenis_artefak_kode_sah check (kode ~ '^[a-z_]+$'),
    nama varchar(200) not null,
    berkas varchar(10) not null constraint jenis_artefak_berkas_sah check (berkas in ('dokumen', 'foto', 'rekaman')),
    -- The Typst template an internal document of this kind is issued from (ACT-71); null when none.
    naskah varchar(20) constraint jenis_artefak_naskah_sah
        check (naskah in ('undangan', 'surat_tugas', 'berita_acara', 'notulen')),
    -- Register codes when the document is numbered (ACT-73).
    jenis_naskah varchar(10) references jenis_naskah,
    subjenis varchar(30) references subjenis_surat,
    -- Whether a document of this kind is internal by default (ACT-70).
    internal_bawaan boolean not null,
    berlaku daterange not null constraint jenis_artefak_berlaku_sah check (periode_sah(berlaku)),
    constraint jenis_artefak_naskah_dokumen check (naskah is null or berkas = 'dokumen'),
    constraint jenis_artefak_subjenis_bernomor check (subjenis is null or jenis_naskah is not null)
);

create table jenis_kegiatan (
    kode varchar(30) primary key constraint jenis_kegiatan_kode_sah check (kode ~ '^[a-z_]+$'),
    nama varchar(200) not null,
    hari_lengkap int not null constraint jenis_kegiatan_hari_positif check (hari_lengkap > 0),
    butuh_tindak_lanjut boolean not null,
    berlaku daterange not null constraint jenis_kegiatan_berlaku_sah check (periode_sah(berlaku))
);

create table artefak_jenis_kegiatan (
    id uuid primary key,
    jenis_kegiatan varchar(30) not null references jenis_kegiatan,
    jenis_artefak varchar(30) not null references jenis_artefak,
    wajib boolean not null,
    berlaku daterange not null constraint artefak_jenis_berlaku_sah check (periode_sah(berlaku)),
    constraint artefak_jenis_tumpang_tindih exclude using gist (
        jenis_kegiatan with =, jenis_artefak with =, berlaku with &&)
);

-- 2. The activity (ACT-01 to ACT-05). Status is computed (design A1); only cancellation is stored.
create table kegiatan (
    id uuid primary key,
    unit_id uuid not null references unit,
    jenis varchar(30) not null references jenis_kegiatan,
    judul text not null constraint kegiatan_judul_isi check (btrim(judul) <> ''),
    mulai date not null,
    selesai date not null,
    tempat text not null constraint kegiatan_tempat_isi check (btrim(tempat) <> ''),
    moda varchar(10) not null constraint kegiatan_moda_sah check (moda in ('luring', 'daring', 'hibrida')),
    uraian text,
    penanggung_jawab uuid not null references orang,
    -- The registration date in the institution's time zone, written by the application from its clock.
    didaftarkan_tanggal date not null,
    alasan_terlambat text,
    dibatalkan_pada timestamptz,
    alasan_batal text,
    asal varchar(10) not null constraint kegiatan_asal_sah check (asal in ('dicatat', 'arsip')),
    rekonstruksi boolean not null,
    constraint kegiatan_tanggal_urut check (selesai >= mulai),
    constraint kegiatan_terlambat_beralasan check (
        asal = 'arsip' or didaftarkan_tanggal <= mulai or btrim(coalesce(alasan_terlambat, '')) <> ''),
    constraint kegiatan_batal_lengkap check (
        (dibatalkan_pada is null and alasan_batal is null)
        or (dibatalkan_pada is not null and btrim(coalesce(alasan_batal, '')) <> '')),
    constraint kegiatan_rekonstruksi_arsip check (not rekonstruksi or asal = 'arsip')
);

create index kegiatan_unit on kegiatan (unit_id, mulai);

-- The artefact list the activity was registered with (ACT-11), copied so it cannot drift.
create table artefak_kegiatan (
    kegiatan_id uuid not null references kegiatan,
    jenis_artefak varchar(30) not null references jenis_artefak,
    wajib boolean not null,
    primary key (kegiatan_id, jenis_artefak)
);

-- Corrections once the activity has started (ACT-05).
create table koreksi_kegiatan (
    id uuid primary key,
    kegiatan_id uuid not null references kegiatan,
    kolom varchar(20) not null constraint koreksi_kegiatan_kolom_sah check (kolom in ('unit_id', 'jenis', 'mulai', 'selesai')),
    lama text not null,
    baru text not null,
    alasan text not null constraint koreksi_kegiatan_alasan_isi check (btrim(alasan) <> '')
);

create table peserta_kegiatan (
    kegiatan_id uuid not null references kegiatan,
    orang_id uuid not null references orang,
    primary key (kegiatan_id, orang_id)
);

-- Sources (ACT-02). Plan lines and obligations add their own kind and key in Modules 8 and 7.
create table dasar_kegiatan (
    id uuid primary key,
    kegiatan_id uuid not null references kegiatan,
    jenis varchar(20) not null constraint dasar_kegiatan_jenis_sah check (jenis in ('eksternal')),
    jenis_luar varchar(20) constraint dasar_kegiatan_jenis_luar_sah
        check (jenis_luar in ('hibah', 'regulasi', 'undangan', 'permintaan_mitra', 'asesmen_eksternal')),
    keterangan text not null constraint dasar_kegiatan_keterangan_isi check (btrim(keterangan) <> ''),
    naskah_masuk_id uuid references naskah_masuk,
    keputusan_id uuid references keputusan,
    constraint dasar_kegiatan_eksternal check (jenis <> 'eksternal' or jenis_luar is not null)
);

create index dasar_kegiatan_kegiatan on dasar_kegiatan (kegiatan_id);

-- 3. Recorder grants per unit (R2, design A2), the shape of peran_orang.
create table perekam_unit (
    id uuid primary key,
    orang_id uuid not null references orang,
    unit_id uuid not null references unit,
    diberikan_pada timestamptz not null,
    diberikan_oleh uuid not null references akun,
    alasan_beri text not null constraint perekam_alasan_isi check (btrim(alasan_beri) <> ''),
    dicabut_pada timestamptz,
    dicabut_oleh uuid references akun,
    alasan_cabut text,
    constraint perekam_dicabut_lengkap check (
        (dicabut_pada is null and dicabut_oleh is null and alasan_cabut is null)
        or (dicabut_pada is not null and dicabut_oleh is not null and btrim(alasan_cabut) <> ''))
);

create unique index perekam_aktif_tunggal on perekam_unit (orang_id, unit_id) where dicabut_pada is null;

-- 6. Internal documents (ACT-70 to ACT-76). Content is one JSON value per document (design A6).
create table naskah_kegiatan (
    id uuid primary key,
    kegiatan_id uuid not null references kegiatan,
    jenis_artefak varchar(30) not null references jenis_artefak,
    isi jsonb not null,
    penerbit varchar(10) references penerbit,
    klas varchar(10) references klasifikasi,
    tanggal date,
    status varchar(25) not null constraint naskah_kegiatan_status_sah
        check (status in ('draf', 'menunggu_tanda_tangan', 'ditandatangani', 'dicabut')),
    nomor_id uuid constraint naskah_kegiatan_nomor_unik unique references nomor,
    nomor_teks text,
    draf_sha256 char(64),
    berkas_sha256 char(64),
    alasan_kembali text,
    alasan_cabut text,
    constraint naskah_kegiatan_diajukan_lengkap check (
        status = 'draf' or (tanggal is not null and draf_sha256 is not null)),
    constraint naskah_kegiatan_tertanda_berberkas check (
        status not in ('ditandatangani', 'dicabut') or berkas_sha256 is not null),
    constraint naskah_kegiatan_cabut_beralasan check ((status = 'dicabut') = (btrim(coalesce(alasan_cabut, '')) <> ''))
);

-- Signers by position, in order (ACT-72); the name and title are written at submission.
create table penanda_naskah (
    naskah_id uuid not null references naskah_kegiatan,
    urutan int not null constraint penanda_naskah_urutan_positif check (urutan > 0),
    jabatan_id uuid not null references jabatan,
    orang_id uuid references orang,
    nama text,
    sebutan text,
    primary key (naskah_id, urutan),
    constraint penanda_naskah_jabatan_unik unique (naskah_id, jabatan_id)
);

-- 4. Evidence (ACT-20 to ACT-23, ACT-82). Never replaced: a newer version supersedes.
create table bukti (
    id uuid primary key,
    kegiatan_id uuid not null references kegiatan,
    jenis_artefak varchar(30) not null references jenis_artefak,
    sumber varchar(12) not null constraint bukti_sumber_sah
        check (sumber in ('berkas', 'nomor', 'keputusan', 'agenda', 'naskah')),
    berkas_sha256 char(64) constraint bukti_berkas_sha256 check (berkas_sha256 ~ '^[0-9a-f]{64}$'),
    nama_asli text,
    media varchar(100),
    ukuran bigint,
    nomor_id uuid references nomor,
    keputusan_id uuid references keputusan,
    naskah_masuk_id uuid references naskah_masuk,
    naskah_id uuid constraint bukti_naskah_unik unique references naskah_kegiatan,
    status varchar(10) not null constraint bukti_status_sah check (status in ('draf', 'final', 'dicabut')),
    menggantikan_id uuid constraint bukti_menggantikan_unik unique references bukti,
    isi_tanggal date,
    isi_nomor text,
    isi_penandatangan text,
    isi_ringkasan text,
    constraint bukti_sumber_berkas check ((sumber = 'berkas') = (berkas_sha256 is not null)
        and (berkas_sha256 is null) = (nama_asli is null) and (berkas_sha256 is null) = (media is null)
        and (berkas_sha256 is null) = (ukuran is null)),
    constraint bukti_sumber_nomor check ((sumber = 'nomor') = (nomor_id is not null)),
    constraint bukti_sumber_keputusan check ((sumber = 'keputusan') = (keputusan_id is not null)),
    constraint bukti_sumber_agenda check ((sumber = 'agenda') = (naskah_masuk_id is not null)),
    constraint bukti_sumber_naskah check ((sumber = 'naskah') = (naskah_id is not null)),
    constraint bukti_dicabut_naskah check (status <> 'dicabut' or sumber = 'naskah'),
    constraint bukti_bukan_diri check (menggantikan_id <> id)
);

create index bukti_kegiatan on bukti (kegiatan_id);
create index bukti_hash on bukti (berkas_sha256) where berkas_sha256 is not null;

-- The file and the reference never change, nothing is deleted, and an uploaded document is final
-- only with what it says (ACT-21, ACT-82). Status moves only forward.
create function jaga_bukti() returns trigger
    language plpgsql as $$
declare
    v_berkas varchar;
begin
    if tg_op = 'DELETE' then
        perform tolak('bukti_tidak_dihapus', 'bukti tidak dapat dihapus; unggah versi baru yang menggantikannya');
    end if;
    if tg_op = 'UPDATE' then
        if new.kegiatan_id <> old.kegiatan_id or new.jenis_artefak <> old.jenis_artefak or new.sumber <> old.sumber
           or new.berkas_sha256 is distinct from old.berkas_sha256 or new.nomor_id is distinct from old.nomor_id
           or new.keputusan_id is distinct from old.keputusan_id or new.naskah_masuk_id is distinct from old.naskah_masuk_id
           or new.naskah_id is distinct from old.naskah_id or new.menggantikan_id is distinct from old.menggantikan_id then
            perform tolak('bukti_tidak_diganti', 'berkas dan rujukan bukti tidak dapat diubah; unggah versi baru');
        end if;
        if old.status = 'final' and new.status = 'draf' or old.status = 'dicabut' and new.status <> 'dicabut' then
            perform tolak('bukti_status_mundur', format('status bukti tidak dapat kembali dari %s ke %s', old.status, new.status));
        end if;
    end if;
    select berkas into v_berkas from jenis_artefak where kode = new.jenis_artefak;
    if new.status = 'final' and new.sumber = 'berkas' and v_berkas = 'dokumen'
       and (new.isi_tanggal is null or btrim(coalesce(new.isi_ringkasan, '')) = '') then
        perform tolak('bukti_isi_wajib', 'tanggal dan ringkasan isi dokumen wajib diisi sebelum ditandai final');
    end if;
    if new.menggantikan_id is not null
       and (select kegiatan_id from bukti where id = new.menggantikan_id) <> new.kegiatan_id then
        perform tolak('bukti_ganti_kegiatan_lain', 'bukti hanya dapat menggantikan bukti kegiatan yang sama');
    end if;
    return new;
end;
$$;

create trigger bukti_jaga before insert or update or delete on bukti
    for each row execute function jaga_bukti();

-- 7. Follow-ups (ACT-40 to ACT-43). The owner is a position; whoever exercises it acts.
create table tindak_lanjut (
    id uuid primary key,
    kegiatan_id uuid not null references kegiatan,
    uraian text not null constraint tindak_lanjut_uraian_isi check (btrim(uraian) <> ''),
    jabatan_id uuid not null references jabatan,
    tenggat date not null,
    status varchar(10) not null constraint tindak_lanjut_status_sah check (status in ('terbuka', 'selesai')),
    ditutup_pada timestamptz,
    catatan_tutup text,
    ditutup_dengan text,
    constraint tindak_lanjut_tutup_lengkap check (
        (status = 'terbuka' and ditutup_pada is null and catatan_tutup is null and ditutup_dengan is null)
        or (status = 'selesai' and ditutup_pada is not null and btrim(coalesce(catatan_tutup, '')) <> ''
            and btrim(coalesce(ditutup_dengan, '')) <> ''))
);

create index tindak_lanjut_kegiatan on tindak_lanjut (kegiatan_id);
create index tindak_lanjut_jabatan on tindak_lanjut (jabatan_id) where status = 'terbuka';

create table riwayat_tindak_lanjut (
    id uuid primary key,
    tindak_lanjut_id uuid not null references tindak_lanjut,
    aksi varchar(10) not null constraint riwayat_tl_aksi_sah check (aksi in ('tutup', 'buka')),
    catatan text not null constraint riwayat_tl_catatan_isi check (btrim(catatan) <> ''),
    rujukan text,
    waktu timestamptz not null
);

-- Notices sent once (design section 5).
create table peringatan_kegiatan (
    id uuid primary key,
    kegiatan_id uuid references kegiatan,
    tindak_lanjut_id uuid references tindak_lanjut,
    jenis varchar(15) not null constraint peringatan_jenis_sah check (jenis in ('terlambat', 'lewat_tenggat')),
    dikirim_pada timestamptz not null,
    constraint peringatan_sasaran check (num_nonnulls(kegiatan_id, tindak_lanjut_id) = 1),
    constraint peringatan_kegiatan_unik unique nulls distinct (kegiatan_id, jenis),
    constraint peringatan_tl_unik unique nulls distinct (tindak_lanjut_id, jenis)
);

-- Notifications link to what they are about.
alter table pemberitahuan add column rujukan text;

do $$
declare
    t text;
begin
    foreach t in array array['jenis_artefak', 'jenis_kegiatan', 'artefak_jenis_kegiatan', 'kegiatan', 'artefak_kegiatan',
                             'koreksi_kegiatan', 'peserta_kegiatan', 'dasar_kegiatan', 'perekam_unit', 'naskah_kegiatan',
                             'penanda_naskah', 'bukti', 'tindak_lanjut', 'riwayat_tindak_lanjut', 'peringatan_kegiatan']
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

-- Status of an activity on a date (design A1).
create function status_kegiatan(p_kegiatan uuid, p_tanggal date)
    returns varchar
    language sql stable as $$
    select case when dibatalkan_pada is not null then 'batal'
                when mulai > p_tanggal then 'direncanakan'
                else 'terlaksana' end
    from kegiatan where id = p_kegiatan;
$$;

-- State of one evidence on a date (ACT-22): a reference follows its source, read every time.
create function status_bukti(p_bukti uuid, p_tanggal date)
    returns varchar
    language sql stable as $$
    select case
        when exists (select 1 from bukti g where g.menggantikan_id = b.id) then 'digantikan'
        when b.sumber in ('berkas', 'naskah') then b.status
        when b.sumber = 'nomor' then
            (select case when n.status = 'ditetapkan' then 'final' when n.status = 'batal' then 'batal' else 'draf' end
             from nomor n where n.id = b.nomor_id)
        when b.sumber = 'keputusan' then
            (select case when k.status in ('draf', 'menunggu_tanda_tangan') then 'draf'
                         when k.id in (select keputusan_berlaku(p_tanggal)) then 'final'
                         else 'tidak_berlaku' end
             from keputusan k where k.id = b.keputusan_id)
        when b.sumber = 'agenda' then 'final'
    end
    from bukti b where b.id = p_bukti;
$$;

-- Completeness on a date (ACT-30, ACT-31): every required artefact has a final evidence that is
-- not superseded; overdue past the end date plus the type's days.
create function kelengkapan_kegiatan(p_kegiatan uuid, p_tanggal date)
    returns varchar
    language sql stable as $$
    select case
        when k.dibatalkan_pada is not null then 'batal'
        when not exists (
            select 1 from artefak_kegiatan a
            where a.kegiatan_id = k.id and a.wajib
              and not exists (select 1 from bukti b where b.kegiatan_id = k.id and b.jenis_artefak = a.jenis_artefak
                                                      and status_bukti(b.id, p_tanggal) = 'final')) then 'lengkap'
        when k.selesai + jk.hari_lengkap < p_tanggal then 'terlambat'
        else 'belum_lengkap'
    end
    from kegiatan k join jenis_kegiatan jk on jk.kode = k.jenis
    where k.id = p_kegiatan;
$$;

-- Who may record for a unit on a date (R2, design section 3): the organization data administrator,
-- whoever exercises a position of the unit or an ancestor, and an open recorder grant on either.
create function boleh_catat_kegiatan(p_unit uuid, p_orang uuid, p_tanggal date)
    returns boolean
    language sql stable as $$
    select exists (select 1 from peran_orang where orang_id = p_orang and peran = 'admin_organisasi' and dicabut_pada is null)
        or exists (select 1 from jabatan_berwenang(p_orang, p_tanggal) w
                   join jabatan_unit ju on ju.jabatan_id = w.jabatan_id and ju.berlaku @> p_tanggal
                   join jalur_unit(p_unit, p_tanggal) j on j.unit_id = ju.unit_id)
        or exists (select 1 from perekam_unit r join jalur_unit(p_unit, p_tanggal) j on j.unit_id = r.unit_id
                   where r.orang_id = p_orang and r.dicabut_pada is null);
$$;

-- Who reads an activity's evidence files (ACT-51, R3): recorders of its unit, its participants,
-- and its person in charge. The activity record itself is read by every employee.
create function boleh_baca_bukti(p_kegiatan uuid, p_orang uuid, p_tanggal date)
    returns boolean
    language sql stable as $$
    select boleh_catat_kegiatan(k.unit_id, p_orang, p_tanggal)
        or k.penanggung_jawab = p_orang
        or exists (select 1 from peserta_kegiatan p where p.kegiatan_id = k.id and p.orang_id = p_orang)
    from kegiatan k where k.id = p_kegiatan;
$$;
