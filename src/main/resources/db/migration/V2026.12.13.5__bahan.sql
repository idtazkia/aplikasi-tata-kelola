-- Module 14, step 2: interview material (docs/modules/14-reference-data/design.md, section 3).

create table bahan (
    id uuid primary key,
    -- The audit plan or accreditation round: audit:<id>, akreditasi:<id>.
    keperluan varchar(60) not null,
    kelompok varchar(10) not null constraint bahan_kelompok_sah check (kelompok in ('tendik', 'dosen', 'mahasiswa')),
    program_id uuid references program_studi,
    ditarik_pada timestamptz,
    ditarik_oleh uuid references akun,
    alasan_tarik text,
    constraint bahan_program_kelompok check ((kelompok = 'tendik') = (program_id is null)),
    constraint bahan_tarik_lengkap check (
        (ditarik_pada is null) = (ditarik_oleh is null)
        and (ditarik_pada is null) = (nullif(btrim(alasan_tarik), '') is null)),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);
create index bahan_keperluan on bahan (keperluan);

-- Staff material limited to units; no row means every unit.
create table unit_bahan (
    bahan_id uuid not null references bahan,
    unit_id uuid not null references unit,
    primary key (bahan_id, unit_id),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

-- A draft holds references (bagian_bahan, butir_bahan); a published version holds its text in isi (E8).
create table versi_bahan (
    id uuid primary key,
    bahan_id uuid not null references bahan,
    nomor int constraint versi_bahan_nomor_sah check (nomor > 0),
    judul varchar(150) not null constraint versi_bahan_judul_isi check (btrim(judul) <> ''),
    kegiatan varchar(150) not null constraint versi_bahan_kegiatan_isi check (btrim(kegiatan) <> ''),
    mulai date not null,
    selesai date not null,
    terbit_pada timestamptz,
    terbit_oleh uuid references akun,
    isi jsonb,
    -- When quality assurance was told that something cited has changed (E10): once per version.
    berubah_diberitahukan timestamptz,
    constraint versi_bahan_nomor_unik unique (bahan_id, nomor),
    constraint versi_bahan_periode_sah check (selesai >= mulai),
    constraint versi_bahan_terbit_lengkap check (
        (terbit_pada is null) = (nomor is null) and (terbit_pada is null) = (isi is null) and (terbit_pada is null) = (terbit_oleh is null)),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);
create unique index versi_bahan_draf_tunggal on versi_bahan (bahan_id) where terbit_pada is null;

create table bagian_bahan (
    id uuid primary key,
    versi_id uuid not null references versi_bahan,
    urutan int not null,
    judul varchar(150) not null constraint bagian_bahan_judul_isi check (btrim(judul) <> ''),
    constraint bagian_bahan_urutan_unik unique (versi_id, urutan),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

create table butir_bahan (
    id uuid primary key,
    bagian_id uuid not null references bagian_bahan,
    urutan int not null,
    jenis varchar(10) not null constraint butir_bahan_jenis_sah
        check (jenis in ('lembar', 'vmts', 'indikator', 'survei', 'dokumen', 'temuan', 'teks')),
    -- A record, or the code of an indicator.
    rujukan varchar(100),
    -- Whose vision, or whose figure.
    unit_id uuid references unit,
    periode varchar(9),
    teks text,
    constraint butir_bahan_urutan_unik unique (bagian_id, urutan),
    constraint butir_bahan_isi check (case jenis
        when 'vmts' then rujukan is null and unit_id is not null and periode is null
        when 'indikator' then rujukan is not null and unit_id is not null and periode is not null
        when 'teks' then rujukan is null and unit_id is null and periode is null and nullif(btrim(teks), '') is not null
        else rujukan is not null and unit_id is null and periode is null end),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

insert into peran_izin (peran, izin, di_menu) values
    ('pegawai', 'LIHAT_BAHAN', true);
