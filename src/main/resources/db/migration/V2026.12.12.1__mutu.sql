-- Module 9: Quality cycle (docs/modules/09-quality/design.md). The standards book is a plan of
-- Module 8 (B1); an audit is a plan with auditees, teams, a checklist, answers, and findings (B3,
-- B4); a nonconformity's follow-up waits for verification before it closes (B5); an RTM's inputs
-- are frozen when it is held (B6).

-- 1. Standards as a plan kind (QC-01 to QC-05, B1).
alter table rencana drop constraint rencana_jenis_sah;
alter table rencana add constraint rencana_jenis_sah check (jenis in ('vmts', 'rip', 'renstra', 'renop', 'standar'));
alter table rencana drop constraint rencana_periode_wajib;
alter table rencana add constraint rencana_periode_wajib check ((jenis in ('vmts', 'standar')) = (periode is null));

alter table jenis_pernyataan alter column jenis type varchar(20);
alter table pernyataan alter column jenis type varchar(20);
alter table aturan_turunan alter column jenis_bawah type varchar(20), alter column jenis_atas type varchar(20);

insert into jenis_pernyataan (jenis, jenis_rencana, nama) values
    ('standar', 'standar', 'Standar'),
    ('butir_standar', 'standar', 'Pernyataan standar');

-- A statement of a standard belongs to a standard of the same version (induk_kode); a standard is
-- SN-Dikti or set beyond it (kelompok); ABCD parts where the source gives them.
alter table pernyataan
    add column induk_kode varchar(30),
    add column kelompok varchar(10) constraint pernyataan_kelompok_sah check (kelompok in ('sn_dikti', 'melampaui')),
    add column abcd jsonb,
    add constraint pernyataan_standar_kelompok check ((jenis = 'standar') = (kelompok is not null)),
    add constraint pernyataan_butir_standar_induk check ((jenis = 'butir_standar') = (induk_kode is not null)),
    add constraint pernyataan_abcd_standar check (abcd is null or jenis = 'butir_standar');

insert into aturan_turunan (jenis_bawah, jenis_atas, tingkat) values
    ('butir_standar', 'misi', 'naik'), ('butir_standar', 'tujuan', 'naik'), ('butir_standar', 'sasaran', 'naik');

-- B2: the Yayasan's approval of a standards version, a reference to an incoming document or an
-- external decree.
alter table versi_rencana add column persetujuan_yayasan text;

create table rujukan_standar (
    id uuid primary key,
    pernyataan_id uuid not null references pernyataan,
    jenis varchar(15) not null constraint rujukan_standar_jenis_sah check (jenis in ('regulasi', 'akreditasi')),
    rujukan text not null constraint rujukan_standar_isi check (btrim(rujukan) <> ''),
    constraint rujukan_standar_unik unique (pernyataan_id, jenis, rujukan)
);

-- QC-60: what moved a statement changed in a draft version.
create table alasan_revisi (
    id uuid primary key,
    pernyataan_id uuid not null references pernyataan,
    rujukan text not null constraint alasan_revisi_rujukan_isi check (btrim(rujukan) <> ''),
    catatan text,
    constraint alasan_revisi_unik unique (pernyataan_id, rujukan)
);

-- Finding limits per category (QC-31), policy data with an effective date; a standard may set its own.
create table kebijakan_temuan (
    kategori varchar(15) not null constraint kebijakan_temuan_kategori_sah check (kategori in ('kts_mayor', 'kts_minor', 'observasi')),
    batas_hari int not null constraint kebijakan_temuan_batas_positif check (batas_hari > 0),
    berlaku daterange not null constraint kebijakan_temuan_berlaku_sah check (periode_sah(berlaku)),
    constraint kebijakan_temuan_tumpang_tindih exclude using gist (kategori with =, berlaku with &&)
);

insert into kebijakan_temuan (kategori, batas_hari, berlaku) values
    ('kts_mayor', 30, daterange('2024-01-01', null)),
    ('kts_minor', 90, daterange('2024-01-01', null)),
    ('observasi', 180, daterange('2024-01-01', null));

create table batas_temuan_standar (
    id uuid primary key,
    rencana_id uuid not null references rencana,
    pernyataan_kode varchar(30) not null,
    kategori varchar(15) not null constraint batas_standar_kategori_sah check (kategori in ('kts_mayor', 'kts_minor', 'observasi')),
    batas_hari int not null constraint batas_standar_positif check (batas_hari > 0),
    berlaku daterange not null constraint batas_standar_berlaku_sah check (periode_sah(berlaku)),
    constraint batas_standar_tumpang_tindih exclude using gist (rencana_id with =, pernyataan_kode with =, kategori with =, berlaku with &&)
);

-- 2. Audits (QC-20 to QC-31, B3 to B5).
create table audit_mutu (
    id uuid primary key,
    kode varchar(30) not null constraint audit_kode_unik unique constraint audit_kode_sah check (kode ~ '^[A-Z0-9][A-Z0-9-]*$'),
    tahun_akademik varchar(9) not null constraint audit_tahun_sah check (tahun_akademik ~ '^[0-9]{4}/[0-9]{4}$'),
    tujuan text not null constraint audit_tujuan_isi check (btrim(tujuan) <> ''),
    -- The period whose records the audit examines (evidence searches, QC-23).
    tinjauan daterange not null constraint audit_tinjauan_sah check (periode_sah(tinjauan) and not upper_inf(tinjauan)),
    rencana_standar_id uuid not null references rencana,
    status varchar(10) not null constraint audit_status_sah check (status in ('draf', 'diajukan', 'disetujui')),
    catatan_kembali text,
    disetujui_oleh uuid references orang,
    disetujui_pada date,
    keputusan_tim_id uuid references keputusan,
    arsip boolean not null,
    constraint audit_disetujui_lengkap check ((status = 'disetujui') = (disetujui_pada is not null)),
    constraint audit_penyetuju check (disetujui_oleh is null or status = 'disetujui')
);

create table auditi (
    id uuid primary key,
    audit_id uuid not null references audit_mutu,
    unit_id uuid not null references unit,
    mulai date not null,
    selesai date not null,
    standar text[] not null constraint auditi_standar_isi check (cardinality(standar) > 0),
    tempat text not null constraint auditi_tempat_isi check (btrim(tempat) <> ''),
    moda varchar(10) not null constraint auditi_moda_sah check (moda in ('luring', 'daring', 'hibrida')),
    kegiatan_id uuid constraint auditi_kegiatan_unik unique references kegiatan,
    laporan_final_pada date,
    constraint auditi_unik unique (audit_id, unit_id),
    constraint auditi_tanggal_urut check (selesai >= mulai)
);

create table auditor_auditi (
    auditi_id uuid not null references auditi,
    orang_id uuid not null references orang,
    peran varchar(10) not null constraint auditor_peran_sah check (peran in ('ketua', 'anggota')),
    primary key (auditi_id, orang_id)
);

create unique index auditor_ketua_tunggal on auditor_auditi (auditi_id) where peran = 'ketua';

create table butir_periksa (
    id uuid primary key,
    audit_id uuid not null references audit_mutu,
    kode varchar(20) not null,
    pernyataan_kode varchar(30) not null,
    pertanyaan text not null constraint butir_periksa_pertanyaan_isi check (btrim(pertanyaan) <> ''),
    jenis_bukti varchar(10) not null constraint butir_periksa_jenis_sah check (jenis_bukti in ('aplikasi', 'unggah')),
    pencari varchar(40),
    parameter jsonb,
    uraian_bukti text,
    constraint butir_periksa_kode_unik unique (audit_id, kode),
    constraint butir_periksa_bentuk check (
        (jenis_bukti = 'aplikasi' and pencari is not null and parameter is not null and uraian_bukti is null)
        or (jenis_bukti = 'unggah' and pencari is null and parameter is null and btrim(coalesce(uraian_bukti, '')) <> ''))
);

-- The self-assessment answer (QC-24) and the auditor's outcome (QC-25). Evidence of an item of the
-- first kind is references only; of the second kind a file only (checked against the item by the service).
create table jawaban_periksa (
    id uuid primary key,
    butir_id uuid not null references butir_periksa,
    auditi_id uuid not null references auditi,
    terpenuhi boolean,
    catatan text,
    bukti text[] not null,
    berkas_sha256 char(64) constraint jawaban_berkas_sha256 check (berkas_sha256 ~ '^[0-9a-f]{64}$'),
    berkas_nama text,
    dijawab_oleh uuid references orang,
    dijawab_pada timestamptz,
    diliput boolean not null,
    hasil varchar(15) constraint jawaban_hasil_sah check (hasil in ('melampaui', 'mencapai', 'belum_mencapai', 'menyimpang')),
    dinilai_oleh uuid references orang,
    dinilai_pada timestamptz,
    constraint jawaban_unik unique (butir_id, auditi_id),
    constraint jawaban_dijawab_lengkap check ((terpenuhi is null) = (dijawab_pada is null) and (dijawab_pada is null) = (dijawab_oleh is null)),
    constraint jawaban_dinilai_lengkap check ((hasil is null) = (dinilai_pada is null) and (dinilai_pada is null) = (dinilai_oleh is null)),
    constraint jawaban_bukti_satu_jenis check (cardinality(bukti) = 0 or berkas_sha256 is null),
    constraint jawaban_berkas_bernama check ((berkas_sha256 is null) = (berkas_nama is null))
);

create table temuan_audit (
    id uuid primary key,
    auditi_id uuid not null references auditi,
    kode varchar(40) not null constraint temuan_kode_unik unique,
    pernyataan_kode varchar(30) not null,
    kategori varchar(15) not null constraint temuan_kategori_sah check (kategori in ('kts_mayor', 'kts_minor', 'observasi', 'praktik_baik')),
    kondisi text not null constraint temuan_kondisi_isi check (btrim(kondisi) <> ''),
    akar_penyebab text,
    akibat text,
    rekomendasi text,
    bukti text[] not null,
    status_konfirmasi varchar(12) not null
        constraint temuan_konfirmasi_sah check (status_konfirmasi in ('diusulkan', 'diterima', 'disanggah', 'diputuskan')),
    alasan_sanggah text,
    putusan_sanggah text,
    tindak_lanjut_id uuid constraint temuan_tindak_lanjut_unik unique references tindak_lanjut,
    dicatat_oleh uuid not null references orang,
    constraint temuan_kts_lengkap check (kategori not in ('kts_mayor', 'kts_minor')
        or (btrim(coalesce(akar_penyebab, '')) <> '' and btrim(coalesce(akibat, '')) <> '' and btrim(coalesce(rekomendasi, '')) <> '')),
    constraint temuan_observasi_lengkap check (kategori <> 'observasi' or btrim(coalesce(rekomendasi, '')) <> ''),
    constraint temuan_praktik_baik check (kategori <> 'praktik_baik' or tindak_lanjut_id is null),
    constraint temuan_sanggah_beralasan check (status_konfirmasi not in ('disanggah', 'diputuskan') or btrim(coalesce(alasan_sanggah, '')) <> ''),
    constraint temuan_putusan_lengkap check ((status_konfirmasi = 'diputuskan') = (btrim(coalesce(putusan_sanggah, '')) <> ''))
);

-- B5: a follow-up of a nonconformity waits for verification before it closes.
alter table tindak_lanjut alter column status type varchar(20);
alter table tindak_lanjut drop constraint tindak_lanjut_status_sah;
alter table tindak_lanjut add constraint tindak_lanjut_status_sah check (status in ('terbuka', 'menunggu_verifikasi', 'selesai'));
alter table tindak_lanjut drop constraint tindak_lanjut_tutup_lengkap;
alter table tindak_lanjut add constraint tindak_lanjut_tutup_lengkap check (
    (status = 'terbuka' and ditutup_pada is null and catatan_tutup is null and ditutup_dengan is null)
    or (status in ('menunggu_verifikasi', 'selesai') and ditutup_pada is not null and btrim(coalesce(catatan_tutup, '')) <> ''
        and btrim(coalesce(ditutup_dengan, '')) <> ''));
-- What an RTM decision answers (QC-51): a finding, an indicator, a previous decision.
alter table tindak_lanjut add column menjawab text;

alter table riwayat_tindak_lanjut alter column aksi type varchar(15);
alter table riwayat_tindak_lanjut drop constraint riwayat_tl_aksi_sah;
alter table riwayat_tindak_lanjut add constraint riwayat_tl_aksi_sah
    check (aksi in ('tutup', 'buka', 'ajukan_tutup', 'terima', 'kembalikan', 'perpanjang'));

-- QC-21: why a person may not audit a unit on a date, or null. A position in the unit or below it;
-- membership of a body of the unit or below it; a position above one of the unit's positions in the
-- reporting line.
create function konflik_auditor(p_orang uuid, p_unit uuid, p_tanggal date)
    returns text
    language sql stable as $$
    with recursive bawah as (
        select u.id as unit_id from unit u where p_unit in (select unit_id from jalur_unit(u.id, p_tanggal))
    ),
    jabatan_unit_ini as (
        select ju.jabatan_id from jabatan_unit ju where ju.berlaku @> p_tanggal and ju.unit_id in (select unit_id from bawah)
    ),
    atas(jabatan_id) as (
        select g.atasan_id from garis_lapor g where g.berlaku @> p_tanggal and g.jabatan_id in (select jabatan_id from jabatan_unit_ini)
        union
        select g.atasan_id from garis_lapor g join atas a on a.jabatan_id = g.jabatan_id where g.berlaku @> p_tanggal
    )
    select coalesce(
        (select 'memegang jabatan ' || j.sebutan_jabatan from jabatan_berwenang(p_orang, p_tanggal) j
         where j.jabatan_id in (select jabatan_id from jabatan_unit_ini) limit 1),
        (select 'anggota ' || b.nama from badan b where b.berlaku @> p_tanggal and b.unit_id in (select unit_id from bawah)
           and exists (select 1 from anggota_badan_pada(b.id, p_tanggal) a where a.orang_id = p_orang) limit 1),
        (select 'atasan dalam garis lapor sebagai ' || j.sebutan_jabatan from jabatan_berwenang(p_orang, p_tanggal) j
         where j.jabatan_id in (select jabatan_id from atas) limit 1));
$$;

-- 3. Monitoring and surveys (QC-10, QC-11, QC-40 to QC-42).
create table penilaian_monev (
    id uuid primary key,
    indikator_kode varchar(40) not null,
    unit_id uuid not null references unit,
    periode varchar(9) not null,
    menyimpang boolean not null,
    alasan_menyimpang text,
    analisis text,
    tindak_lanjut_id uuid references tindak_lanjut,
    constraint penilaian_monev_unik unique (indikator_kode, unit_id, periode),
    constraint penilaian_menyimpang_beralasan check (not menyimpang or btrim(coalesce(alasan_menyimpang, '')) <> '')
);

-- A monitoring report covers one period of the standards' indicators (QC-11).
create table monev (
    kegiatan_id uuid primary key references kegiatan,
    periode varchar(9) not null
);

create table survei (
    kegiatan_id uuid primary key references kegiatan,
    kelompok varchar(10) not null
        constraint survei_kelompok_sah check (kelompok in ('mahasiswa', 'dosen', 'tendik', 'alumni', 'pengguna', 'mitra')),
    periode varchar(9) not null,
    populasi int not null constraint survei_populasi_positif check (populasi > 0),
    responden int not null constraint survei_responden_sah check (responden >= 0),
    constraint survei_responden_populasi check (responden <= populasi)
);

create table kebijakan_survei (
    kelompok varchar(10) not null
        constraint kebijakan_survei_kelompok_sah check (kelompok in ('mahasiswa', 'dosen', 'tendik', 'alumni', 'pengguna', 'mitra')),
    tingkat_minimum numeric(5, 2) not null constraint kebijakan_survei_tingkat_sah check (tingkat_minimum > 0 and tingkat_minimum <= 100),
    berlaku daterange not null constraint kebijakan_survei_berlaku_sah check (periode_sah(berlaku)),
    constraint kebijakan_survei_tumpang_tindih exclude using gist (kelompok with =, berlaku with &&)
);

insert into kebijakan_survei (kelompok, tingkat_minimum, berlaku) values
    ('mahasiswa', 60, daterange('2024-01-01', null)),
    ('dosen', 90, daterange('2024-01-01', null)),
    ('tendik', 90, daterange('2024-01-01', null)),
    ('alumni', 20, daterange('2024-01-01', null)),
    ('pengguna', 30, daterange('2024-01-01', null)),
    ('mitra', 50, daterange('2024-01-01', null));

-- 4. RTM (QC-50 to QC-52, B6). The review period and the snapshot of its inputs.
create table rtm (
    kegiatan_id uuid primary key references kegiatan,
    tinjauan daterange not null constraint rtm_tinjauan_sah check (periode_sah(tinjauan)),
    dibekukan_pada timestamptz
);

create table masukan_rtm (
    kegiatan_id uuid not null references rtm,
    bagian varchar(30) not null,
    isi jsonb not null,
    primary key (kegiatan_id, bagian)
);

create table putusan_rtm_temuan (
    id uuid primary key,
    kegiatan_id uuid not null references rtm,
    temuan_id uuid not null references temuan_audit,
    putusan varchar(12) not null constraint putusan_rtm_sah check (putusan in ('terima_rtl', 'perpanjang', 'eskalasi')),
    tenggat_baru date,
    catatan text not null constraint putusan_rtm_catatan_isi check (btrim(catatan) <> ''),
    constraint putusan_rtm_perpanjang check ((putusan = 'perpanjang') = (tenggat_baru is not null))
);

-- Notices sent once (QC-28: a missing RTL).
create table masalah_mutu (
    kunci text primary key,
    dikirim_tanggal date not null
);
