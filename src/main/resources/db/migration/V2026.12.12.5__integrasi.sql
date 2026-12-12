-- Integration (Module 11): applications, their keys and permissions, documents they ask this
-- application to issue, and the events sent to them (docs/modules/11-integration/design.md).

create table aplikasi (
    id uuid primary key,
    -- The account's sistem is 'app:' and this code, within its 20 characters.
    kode varchar(16) not null constraint aplikasi_kode_unik unique
        constraint aplikasi_kode_sah check (kode ~ '^[a-z][a-z0-9-]*$'),
    nama varchar(100) not null constraint aplikasi_nama_isi check (btrim(nama) <> ''),
    penanggung_jawab_id uuid not null references orang,
    url_callback varchar(500) not null,
    versi_rahasia int not null constraint aplikasi_versi_rahasia_sah check (versi_rahasia > 0),
    baca_organisasi boolean not null,
    dinonaktifkan_pada timestamptz,
    akun_id uuid not null constraint aplikasi_akun_unik unique references akun,
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

create table kunci_aplikasi (
    id uuid primary key,
    aplikasi_id uuid not null references aplikasi,
    nama varchar(100) not null constraint kunci_aplikasi_nama_isi check (btrim(nama) <> ''),
    hash char(64) not null constraint kunci_aplikasi_hash_unik unique,
    berakhir date not null,
    dicabut_pada timestamptz,
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

create table izin_aplikasi (
    id uuid primary key,
    aplikasi_id uuid not null references aplikasi,
    jenis varchar(10) not null references jenis_naskah,
    penerbit varchar(10) not null references penerbit,
    klas varchar(10) not null references klasifikasi,
    constraint izin_aplikasi_unik unique (aplikasi_id, jenis, penerbit, klas),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

-- A document another application asked this one to issue (design section 2).
create table permintaan_naskah (
    id uuid primary key,
    aplikasi_id uuid not null references aplikasi,
    referensi varchar(100) not null constraint permintaan_referensi_isi check (btrim(referensi) <> ''),
    jenis varchar(10) not null references jenis_naskah,
    subjenis varchar(30) references subjenis_surat,
    penerbit varchar(10) not null references penerbit,
    klas varchar(10) not null references klasifikasi,
    bentuk varchar(12) not null
        constraint permintaan_bentuk_sah check (bentuk in ('keterangan', 'surat', 'memo', 'keputusan')),
    perihal text not null constraint permintaan_perihal_isi check (btrim(perihal) <> ''),
    isi jsonb not null,
    isi_sha256 char(64) not null,
    tertutup boolean not null,
    diminta_oleh varchar(200) not null,
    menggantikan_id uuid references permintaan_naskah,
    status varchar(24) not null
        constraint permintaan_status_sah check (status in ('diterima', 'diperiksa', 'menunggu_tanda_tangan',
                                                           'ditandatangani', 'ditolak', 'ditarik', 'dicabut')),
    tertunda_karena text,
    coba_lagi_pada timestamptz,
    alasan text,
    tanggal date,
    nomor_id uuid references nomor,
    nomor_teks text,
    penandatangan_orang_id uuid references orang,
    penandatangan_nama text,
    penandatangan_sebutan text,
    draf_sha256 char(64),
    berkas_sha256 char(64),
    keputusan_id uuid constraint permintaan_keputusan_unik unique references keputusan,
    -- When the request last changed for its sender; the list for catching up reads it in order.
    berubah_pada timestamptz not null,
    constraint permintaan_referensi_unik unique (aplikasi_id, referensi),
    constraint permintaan_berakhir_beralasan check ((status in ('ditolak', 'ditarik', 'dicabut')) = (alasan is not null)),
    constraint permintaan_tertanda_lengkap check (status not in ('ditandatangani', 'dicabut')
        or (nomor_teks is not null and tanggal is not null and berkas_sha256 is not null)),
    constraint permintaan_keputusan_berdraf check ((bentuk = 'keputusan') = (keputusan_id is not null)),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

create index permintaan_berubah on permintaan_naskah (aplikasi_id, berubah_pada, id);
create index permintaan_menunggu on permintaan_naskah (status, coba_lagi_pada);

-- Submission rounds gain a third owner.
alter table pengajuan_tawqi
    add column permintaan_id uuid references permintaan_naskah,
    add constraint pengajuan_permintaan_putaran_unik unique (permintaan_id, putaran);
alter table pengajuan_tawqi
    drop constraint pengajuan_pemilik_tunggal,
    add constraint pengajuan_pemilik_tunggal check (num_nonnulls(keputusan_id, naskah_id, permintaan_id) = 1);

-- Closed documents (design section 3). Numbers given before this migration are open; from now on
-- every insert states it.
alter table nomor add column perihal_tertutup boolean not null default false;
alter table nomor alter column perihal_tertutup drop default;

-- Outbox of events for applications (design section 4).
create table peristiwa_aplikasi (
    id uuid primary key,
    aplikasi_id uuid not null references aplikasi,
    permintaan_id uuid references permintaan_naskah,
    peristiwa varchar(30) not null
        constraint peristiwa_sah check (peristiwa in ('naskah.ditandatangani', 'naskah.ditolak', 'naskah.dicabut',
                                                      'organisasi.berubah')),
    -- The body as sent, byte for byte in every attempt.
    isi text not null,
    status varchar(10) not null constraint peristiwa_status_sah check (status in ('menunggu', 'terkirim', 'gagal')),
    percobaan int not null constraint peristiwa_percobaan_sah check (percobaan >= 0),
    kirim_pada timestamptz not null,
    terkirim_pada timestamptz,
    galat text,
    constraint peristiwa_naskah_berpermintaan check ((peristiwa = 'organisasi.berubah') = (permintaan_id is null)),
    constraint peristiwa_terkirim_bertanggal check ((status = 'terkirim') = (terkirim_pada is not null)),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

create index peristiwa_menunggu on peristiwa_aplikasi (status, kirim_pada);
