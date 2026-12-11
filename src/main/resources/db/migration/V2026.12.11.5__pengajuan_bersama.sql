-- One signing pipeline for decrees and activity documents (Module 5 design A5, section 6).
-- A submission belongs to a decree or to an activity document; its signers move to their own
-- table, one row per signer with its box. Decree submissions keep their single signer as row 1.

alter table pengajuan_tawqi
    alter column keputusan_id drop not null,
    add column naskah_id uuid references naskah_kegiatan,
    add constraint pengajuan_pemilik_tunggal check (num_nonnulls(keputusan_id, naskah_id) = 1),
    add constraint pengajuan_naskah_putaran_unik unique (naskah_id, putaran);

create table penanda_pengajuan (
    pengajuan_id uuid not null references pengajuan_tawqi,
    urutan int not null constraint penanda_pengajuan_urutan_positif check (urutan > 0),
    kode_jabatan varchar(50) not null,
    kotak_halaman int not null,
    kotak_x numeric not null,
    kotak_y numeric not null,
    kotak_lebar numeric not null,
    kotak_tinggi numeric not null,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    primary key (pengajuan_id, urutan),
    constraint penanda_pengajuan_kode_unik unique (pengajuan_id, kode_jabatan)
);

create trigger penanda_pengajuan_catat_pelaku before insert or update on penanda_pengajuan
    for each row execute function catat_pelaku();

-- Existing rows keep their authors: the copy takes the submission's own audit columns, written
-- without the trigger, which would stamp the migration's (absent) actor.
alter table penanda_pengajuan disable trigger penanda_pengajuan_catat_pelaku;
insert into penanda_pengajuan (pengajuan_id, urutan, kode_jabatan, kotak_halaman, kotak_x, kotak_y, kotak_lebar,
                               kotak_tinggi, dibuat_oleh, dibuat_pada)
select id, 1, kode_jabatan, kotak_halaman, kotak_x, kotak_y, kotak_lebar, kotak_tinggi, dibuat_oleh, dibuat_pada
from pengajuan_tawqi;
alter table penanda_pengajuan enable trigger penanda_pengajuan_catat_pelaku;

alter table pengajuan_tawqi
    drop column kode_jabatan,
    drop column kotak_halaman,
    drop column kotak_x,
    drop column kotak_y,
    drop column kotak_lebar,
    drop column kotak_tinggi;

-- Personal API tokens (ACT-81, design section 12): the secret is never stored, only its SHA-256.
create table token_api (
    id uuid primary key,
    orang_id uuid not null references orang,
    nama varchar(100) not null constraint token_api_nama_isi check (btrim(nama) <> ''),
    hash char(64) not null constraint token_api_hash_unik unique,
    berakhir date not null,
    dicabut_pada timestamptz,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint token_api_nama_unik unique (orang_id, nama)
);

create trigger token_api_catat_pelaku before insert or update on token_api
    for each row execute function catat_pelaku();

-- The audit trail names the token an action came through (ACT-81).
alter table jejak add column token varchar(100);
