-- Module 10: Accreditation (docs/modules/10-accreditation/design.md). Instruments are data (C1);
-- evidence is a list of references, institution-wide items once per batch (C4); an acceptance keeps
-- a hash of the evidence it judged, and readiness is computed when read (C5). Decisions of
-- accreditors stay in Module 6.

-- 1. Instruments (AKR-01 to AKR-04).
create table instrumen (
    id uuid primary key,
    kode varchar(60) not null,
    versi varchar(20) not null,
    lembaga varchar(30) not null references lembaga_akreditasi,
    nama text not null constraint instrumen_nama_isi check (btrim(nama) <> ''),
    jenjang text not null constraint instrumen_jenjang_isi check (btrim(jenjang) <> ''),
    skema text not null constraint instrumen_skema_isi check (btrim(skema) <> ''),
    skor_maks int not null constraint instrumen_skor_maks_sah check (skor_maks > 1),
    sumber text not null constraint instrumen_sumber_isi check (btrim(sumber) <> ''),
    constraint instrumen_unik unique (kode, versi)
);

create table kriteria_instrumen (
    instrumen_id uuid not null references instrumen,
    kode varchar(20) not null,
    nama text not null constraint kriteria_nama_isi check (btrim(nama) <> ''),
    urutan int not null,
    primary key (instrumen_id, kode)
);

create table ambang_peringkat (
    instrumen_id uuid not null references instrumen,
    peringkat text not null,
    batas_bawah numeric(8, 2) not null,
    termasuk boolean not null,
    primary key (instrumen_id, peringkat),
    constraint ambang_batas_unik unique (instrumen_id, batas_bawah)
);

-- A weight is null when the instrument states none (R5).
create table indikator_instrumen (
    id uuid primary key,
    instrumen_id uuid not null references instrumen,
    kriteria_kode varchar(20) not null,
    kode varchar(20) not null,
    teks text not null constraint indikator_instrumen_teks_isi check (btrim(teks) <> ''),
    urutan int not null,
    kunci varchar(10) not null constraint indikator_instrumen_kunci_sah check (kunci in ('pita', 'terpenuhi', 'rubrik')),
    bobot numeric(8, 2) constraint indikator_instrumen_bobot_positif check (bobot > 0),
    indikator_kode varchar(60),
    pita jsonb,
    constraint indikator_instrumen_unik unique (instrumen_id, kode),
    constraint indikator_instrumen_milik unique (instrumen_id, id),
    constraint indikator_instrumen_kriteria foreign key (instrumen_id, kriteria_kode) references kriteria_instrumen,
    constraint indikator_instrumen_pita check ((kunci = 'pita') = (pita is not null) and (kunci = 'pita') = (indikator_kode is not null))
);

create table butir_instrumen (
    id uuid primary key,
    instrumen_id uuid not null references instrumen,
    nomor int not null constraint butir_instrumen_nomor_positif check (nomor > 0),
    indikator_id uuid not null,
    sub_kriteria text,
    bukti_diminta text not null constraint butir_instrumen_bukti_isi check (btrim(bukti_diminta) <> ''),
    lingkup varchar(10) not null constraint butir_instrumen_lingkup_sah check (lingkup in ('institusi', 'prodi')),
    jenis_bukti varchar(10) not null constraint butir_instrumen_jenis_sah check (jenis_bukti in ('aplikasi', 'luar')),
    pencari varchar(60),
    parameter jsonb,
    constraint butir_instrumen_unik unique (instrumen_id, nomor),
    constraint butir_instrumen_indikator foreign key (instrumen_id, indikator_id) references indikator_instrumen (instrumen_id, id),
    constraint butir_instrumen_pencari check ((jenis_bukti = 'aplikasi') = (pencari is not null) and (pencari is null) = (parameter is null))
);

create function jaga_instrumen() returns trigger
    language plpgsql as $$
begin
    perform tolak('instrumen_tetap', 'instrumen yang sudah dimuat tidak diubah; muat versi baru');
    return null;
end;
$$;

do $$
declare
    t text;
begin
    foreach t in array array['instrumen', 'kriteria_instrumen', 'ambang_peringkat', 'indikator_instrumen', 'butir_instrumen'] loop
        execute format('create trigger %I before update or delete on %I for each row execute function jaga_instrumen()',
                       t || '_tetap', t);
    end loop;
end;
$$;

-- The statement that answers an item (AKR-04): the institution's mapping, not part of the instrument.
create table butir_pernyataan (
    butir_id uuid not null references butir_instrumen,
    rencana_id uuid not null references rencana,
    pernyataan_kode varchar(30) not null,
    primary key (butir_id, rencana_id, pernyataan_kode)
);

-- 2. Batches, rounds, evidence (AKR-10 to AKR-15, AKR-20 to AKR-22).
create table gelombang (
    id uuid primary key,
    kode varchar(60) not null constraint gelombang_kode_unik unique constraint gelombang_kode_isi check (btrim(kode) <> ''),
    instrumen_id uuid not null references instrumen,
    tinjauan daterange not null constraint gelombang_tinjauan_sah check (periode_sah(tinjauan) and not upper_inf(tinjauan))
);

-- The period of each banded indicator's figure: the figures of one batch do not share a kind of
-- period (a ratio per academic year, research per calendar year).
create table periode_figur (
    gelombang_id uuid not null references gelombang,
    indikator_id uuid not null references indikator_instrumen,
    periode varchar(20) not null constraint periode_figur_isi check (btrim(periode) <> ''),
    primary key (gelombang_id, indikator_id)
);

create table pengajuan (
    id uuid primary key,
    gelombang_id uuid not null references gelombang,
    unit_id uuid not null references unit,
    akreditasi_id uuid constraint pengajuan_akreditasi_unik unique references akreditasi,
    constraint pengajuan_unit_unik unique (gelombang_id, unit_id),
    constraint pengajuan_milik unique (gelombang_id, id)
);

create table tahap_pengajuan (
    pengajuan_id uuid not null references pengajuan,
    tahap varchar(20) not null constraint tahap_pengajuan_sah
        check (tahap in ('pendaftaran', 'penyerahan', 'asesmen_kecukupan', 'asesmen_lapangan')),
    tanggal date not null,
    kegiatan_id uuid references kegiatan,
    primary key (pengajuan_id, tahap)
);

create table isian_butir (
    id uuid primary key,
    butir_id uuid not null references butir_instrumen,
    gelombang_id uuid not null references gelombang,
    pengajuan_id uuid,
    absen_alasan text constraint isian_absen_alasan_isi check (btrim(absen_alasan) <> ''),
    putusan varchar(12) constraint isian_putusan_sah check (putusan in ('diterima', 'dikembalikan')),
    putusan_oleh uuid references akun,
    putusan_pada timestamptz,
    putusan_hash char(64),
    catatan_kembali text,
    constraint isian_pengajuan foreign key (gelombang_id, pengajuan_id) references pengajuan (gelombang_id, id),
    constraint isian_unik unique nulls not distinct (butir_id, gelombang_id, pengajuan_id),
    constraint isian_putusan_lengkap check (
        (putusan is null) = (putusan_oleh is null) and (putusan is null) = (putusan_pada is null)
        and (putusan is null) = (putusan_hash is null)),
    constraint isian_kembali_beralasan check (
        (putusan is not distinct from 'dikembalikan') = (btrim(coalesce(catatan_kembali, '')) <> ''))
);

create table bukti_butir (
    isian_id uuid not null references isian_butir,
    rujukan text not null,
    dikutip_oleh uuid not null references akun,
    dikutip_pada timestamptz not null,
    primary key (isian_id, rujukan)
);

-- Met / not met and rubric keys, judged by a person; a band is computed (C7). An indicator whose
-- items are all institution-wide is scored once for the batch (pengajuan_id null).
create table skor_indikator (
    id uuid primary key,
    indikator_id uuid not null references indikator_instrumen,
    gelombang_id uuid not null references gelombang,
    pengajuan_id uuid,
    skor int not null constraint skor_indikator_positif check (skor > 0),
    catatan text,
    dinilai_oleh uuid not null references akun,
    dinilai_pada timestamptz not null,
    constraint skor_pengajuan foreign key (gelombang_id, pengajuan_id) references pengajuan (gelombang_id, id),
    constraint skor_unik unique nulls not distinct (indikator_id, gelombang_id, pengajuan_id)
);

create table temuan_asesmen (
    id uuid primary key,
    pengajuan_id uuid not null,
    tahap varchar(20) not null constraint temuan_asesmen_tahap_sah check (tahap in ('asesmen_kecukupan', 'asesmen_lapangan')),
    kriteria_kode varchar(20) not null,
    uraian text not null constraint temuan_asesmen_uraian_isi check (btrim(uraian) <> ''),
    tindak_lanjut_id uuid constraint temuan_asesmen_tl_unik unique references tindak_lanjut,
    constraint temuan_asesmen_tahap foreign key (pengajuan_id, tahap) references tahap_pengajuan
);

-- 3. Packages (AKR-30 to AKR-32).
create table zona_rujukan (
    rujukan text primary key,
    zona varchar(10) not null constraint zona_sah check (zona in ('publik', 'terbatas')),
    alasan text,
    ditetapkan_oleh uuid not null references akun,
    ditetapkan_pada timestamptz not null,
    constraint zona_terbatas_beralasan check (zona <> 'terbatas' or btrim(coalesce(alasan, '')) <> '')
);

create table paket (
    id uuid primary key,
    pengajuan_id uuid not null references pengajuan,
    nomor int not null,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    indeks jsonb not null,
    berkas_sha256 char(64) not null constraint paket_berkas_sha256 check (berkas_sha256 ~ '^[0-9a-f]{64}$'),
    constraint paket_nomor_unik unique (pengajuan_id, nomor)
);
