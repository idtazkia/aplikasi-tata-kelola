-- Integration with Tawqi: position holders sent from here, and Plh as signers.
-- Design: docs/modules/04-decrees/tawqi-integration.md, "Pushing holders to Tawqi" (P1 to P8).

-- One row per holding, created when something about sending it is recorded. Written only by
-- LayananPemegang, which sets the author columns itself: no trigger.
create table pemegang_tawqi (
    pemegang_jabatan_id uuid primary key references pemegang_jabatan,
    -- The appointment document of a holding whose change set has no decree (P2).
    dokumen_nomor varchar(200) constraint pemegang_tawqi_nomor_isi check (btrim(dokumen_nomor) <> ''),
    dokumen_tanggal date,
    dokumen_sha256 char(64),
    -- What a person confirmed: this email is printed in this file (P3).
    email_surel varchar(254),
    email_sha256 char(64),
    -- As Tawqi holds it: its holder id, and the values last sent.
    tawqi_id uuid constraint pemegang_tawqi_id_unik unique,
    nip varchar(30),
    nidn varchar(10),
    sampai date,
    dikirim_pada timestamptz,
    diakhiri_pada timestamptz,
    -- Tawqi's refusal, with the hash of what it refused: sent again only when that changes (P6).
    galat text,
    galat_muatan char(64),
    diberitahu_pada timestamptz,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint pemegang_tawqi_dokumen_utuh check (num_nonnulls(dokumen_nomor, dokumen_tanggal, dokumen_sha256) in (0, 3)),
    constraint pemegang_tawqi_email_utuh check (num_nonnulls(email_surel, email_sha256) in (0, 2)),
    constraint pemegang_tawqi_terkirim_utuh check (num_nonnulls(tawqi_id, nip, sampai, dikirim_pada) in (0, 4)),
    constraint pemegang_tawqi_akhir_terkirim check (diakhiri_pada is null or tawqi_id is not null),
    constraint pemegang_tawqi_galat_utuh check (num_nonnulls(galat, galat_muatan) in (0, 2))
);

-- Whether the signer is the position's Plh (Tawqi's signers[].acting). No round sent before this
-- migration had one: a Plh was refused.
alter table penanda_pengajuan add column plh boolean not null default false;
alter table penanda_pengajuan alter column plh drop default;
