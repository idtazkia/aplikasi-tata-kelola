-- Module 14, step 1: sheets of facts a unit declares, and who asked for them
-- (docs/modules/14-reference-data/design.md, sections 1 and 2).

-- The memo made from a sheet has its own template, as the academic calendar does.
alter table jenis_artefak drop constraint jenis_artefak_naskah_sah;
alter table jenis_artefak add constraint jenis_artefak_naskah_sah
    check (naskah in ('undangan', 'surat_tugas', 'berita_acara', 'notulen', 'kalender_akademik', 'memo_data'));

create table topik_rujukan (
    id uuid primary key,
    unit_id uuid not null references unit,
    nama varchar(150) not null constraint topik_nama_isi check (btrim(nama) <> ''),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);
create unique index topik_unik on topik_rujukan (unit_id, lower(nama));

-- One version of a topic's sheet (E1). Its state is computed (E2).
create table lembar (
    id uuid primary key,
    topik_id uuid not null references topik_rujukan,
    nomor int constraint lembar_nomor_sah check (nomor > 0),
    per_tanggal date not null,
    -- The memo made from this sheet, while it is not published yet and after.
    naskah_id uuid constraint lembar_naskah_unik unique references naskah_kegiatan,
    -- What the published values rest on (RUJ-02): naskah, bukti, keputusan, or dokumen, with its id.
    sumber varchar(60),
    terbit_pada timestamptz,
    constraint lembar_nomor_unik unique (topik_id, nomor),
    constraint lembar_terbit_lengkap check (
        (terbit_pada is null) = (nomor is null) and (terbit_pada is null) = (sumber is null)),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);
create unique index lembar_draf_tunggal on lembar (topik_id) where terbit_pada is null;

-- A value is empty only while the sheet is a draft.
create table baris_lembar (
    lembar_id uuid not null references lembar,
    urutan int not null,
    label varchar(150) not null constraint baris_lembar_label_isi check (btrim(label) <> ''),
    nilai varchar(300),
    satuan varchar(50),
    keterangan varchar(300),
    primary key (lembar_id, urutan),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);
create unique index baris_lembar_label_unik on baris_lembar (lembar_id, lower(label));

create table permintaan_data (
    id uuid primary key,
    -- The audit plan or accreditation round: audit:<id>, akreditasi:<id>.
    keperluan varchar(60) not null,
    topik_id uuid not null references topik_rujukan,
    tenggat date not null,
    -- The version that answers it (E7).
    lembar_id uuid references lembar,
    dibatalkan_pada timestamptz,
    alasan_batal text,
    constraint permintaan_data_batal_beralasan check (
        (dibatalkan_pada is null) = (nullif(btrim(alasan_batal), '') is null)),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);
create unique index permintaan_data_unik on permintaan_data (keperluan, topik_id) where dibatalkan_pada is null;
create index permintaan_data_topik on permintaan_data (topik_id);

insert into peran_izin (peran, izin, di_menu) values
    ('pegawai', 'LIHAT_DATA_RUJUKAN', true),
    ('perekam', 'ISI_DATA_RUJUKAN', true),
    ('kepala_unit', 'ISI_DATA_RUJUKAN', true),
    ('penjaminan_mutu', 'KELOLA_BAHAN', false),
    ('admin_organisasi', 'ISI_DATA_RUJUKAN', false),
    ('admin_organisasi', 'KELOLA_BAHAN', false);
