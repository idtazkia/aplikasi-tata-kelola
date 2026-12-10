-- Register (Module 3): code lists, issuers, managers, registers, numbers, archive, incoming
-- documents, controlled documents (docs/modules/03-register/design.md).

-- Code lists (REG-03). A code is the primary key, so it is unique for all time: a retired code
-- (its period closed) cannot be given to something else.
create table jenis_naskah (
    kode varchar(10) primary key constraint jenis_naskah_kode_sah check (kode ~ '^[A-Z]+$'),
    nama varchar(200) not null,
    -- S, BA, ND, MEMO may be issued by every issuer (PENOMORAN-NASKAH §3.1).
    semua_penerbit boolean not null,
    berlaku daterange not null constraint jenis_naskah_berlaku_sah check (periode_sah(berlaku))
);

create table klasifikasi (
    kode varchar(10) primary key constraint klasifikasi_kode_sah check (kode ~ '^[A-Z]+$'),
    nama varchar(200) not null,
    berlaku daterange not null constraint klasifikasi_berlaku_sah check (periode_sah(berlaku))
);

create table subjenis_surat (
    kode varchar(30) primary key constraint subjenis_kode_sah check (kode ~ '^[a-z_]+$'),
    nama varchar(200) not null,
    berlaku daterange not null constraint subjenis_berlaku_sah check (periode_sah(berlaku))
);

-- Controlled documents: SOP, forms, standards, ... (REG-31).
create table jenis_dokumen (
    kode varchar(10) primary key constraint jenis_dokumen_kode_sah check (kode ~ '^[A-Z]+$'),
    nama varchar(200) not null,
    berlaku daterange not null constraint jenis_dokumen_berlaku_sah check (periode_sah(berlaku))
);

-- Issuers are positions (REG-04, design section 1).
create table penerbit (
    kode varchar(10) primary key constraint penerbit_kode_sah check (kode ~ '^[A-Z0-9]+$'),
    jabatan_id uuid not null references jabatan,
    berlaku daterange not null constraint penerbit_berlaku_sah check (periode_sah(berlaku))
);

create table izin_penerbit (
    jenis varchar(10) not null references jenis_naskah,
    penerbit varchar(10) not null references penerbit,
    primary key (jenis, penerbit)
);

-- Which system manages a register (REG-05, design A1). A row naming the issuer takes precedence
-- over the row for every issuer of the type.
create table pengelola_register (
    id uuid primary key,
    jenis varchar(10) not null references jenis_naskah,
    penerbit varchar(10) references penerbit,
    pengelola varchar(10) not null constraint pengelola_sah check (pengelola in ('aplikasi', 'silincah')),
    berlaku daterange not null constraint pengelola_berlaku_sah check (periode_sah(berlaku)),
    keterangan text,
    constraint pengelola_register_tumpang_tindih exclude using gist (
        jenis with =, coalesce(penerbit, '') with =, berlaku with &&)
);

-- One sequence (REG-02). The format is copied at creation, so a later configuration change does
-- not change how an existing register composes its numbers.
create table register (
    id uuid primary key,
    jenis varchar(10) not null references jenis_naskah,
    penerbit varchar(10) not null references penerbit,
    tahun int not null,
    format text not null constraint register_format_urut check (format like '%{URUT}%'),
    constraint register_unik unique (jenis, penerbit, tahun)
);

create table nomor (
    id uuid primary key,
    register_id uuid not null references register,
    urut int not null constraint nomor_urut_positif check (urut > 0),
    sisipan char(1) constraint nomor_sisipan_huruf check (sisipan ~ '^[A-Z]$'),
    klas varchar(10) references klasifikasi,
    subjenis varchar(30) references subjenis_surat,
    tanggal date not null,
    perihal text not null constraint nomor_perihal_isi check (btrim(perihal) <> ''),
    teks text not null,
    penandatangan_jabatan_id uuid references jabatan,
    penandatangan_orang_id uuid references orang,
    penandatangan_sebagai text,
    status varchar(12) not null constraint nomor_status_sah check (status in ('dicadangkan', 'ditetapkan', 'batal')),
    rujukan_dokumen text,
    merujuk_nomor_id uuid references nomor,
    asal varchar(12) not null constraint nomor_asal_sah check (asal in ('dialokasikan', 'dicatat', 'impor')),
    alasan_batal text,
    alasan_sisipan text,
    berkas_sha256 char(64) constraint nomor_berkas_sha256 check (berkas_sha256 ~ '^[0-9a-f]{64}$'),
    berkas_nama text,
    berkas_pada timestamptz,
    constraint nomor_unik unique nulls not distinct (register_id, urut, sisipan),
    constraint nomor_batal_beralasan check ((status = 'batal') = (alasan_batal is not null and btrim(alasan_batal) <> '')),
    constraint nomor_sisipan_beralasan check (
        sisipan is null or asal <> 'dialokasikan' or btrim(coalesce(alasan_sisipan, '')) <> ''),
    constraint nomor_ditetapkan_berberkas check (status <> 'ditetapkan' or berkas_sha256 is not null),
    constraint nomor_berkas_lengkap check (
        (berkas_sha256 is null) = (berkas_nama is null) and (berkas_sha256 is null) = (berkas_pada is null)),
    constraint nomor_dialokasikan_berpenandatangan check (
        asal <> 'dialokasikan'
        or (penandatangan_jabatan_id is not null and penandatangan_orang_id is not null
            and penandatangan_sebagai is not null))
);

create index nomor_register on nomor (register_id, urut);
create index nomor_merujuk on nomor (merujuk_nomor_id) where merujuk_nomor_id is not null;

-- A number, once given, keeps what it says (REG-21). Only these change: the status, once, from
-- reserved; the signed file, once; the classification and its text, by a correction (REG-16).
create function jaga_nomor() returns trigger
    language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        perform tolak('nomor_tidak_dihapus', 'Nomor ' || old.teks || ' tidak dapat dihapus; batalkan dengan alasan.');
    end if;
    if (new.register_id, new.urut, new.sisipan, new.subjenis, new.tanggal, new.perihal,
        new.penandatangan_jabatan_id, new.penandatangan_orang_id, new.penandatangan_sebagai,
        new.rujukan_dokumen, new.merujuk_nomor_id, new.asal, new.alasan_sisipan)
       is distinct from
       (old.register_id, old.urut, old.sisipan, old.subjenis, old.tanggal, old.perihal,
        old.penandatangan_jabatan_id, old.penandatangan_orang_id, old.penandatangan_sebagai,
        old.rujukan_dokumen, old.merujuk_nomor_id, old.asal, old.alasan_sisipan) then
        perform tolak('nomor_tetap', 'Isi nomor ' || old.teks || ' tidak dapat diubah.');
    end if;
    if new.status is distinct from old.status and old.status <> 'dicadangkan' then
        perform tolak('nomor_status_final', 'Nomor ' || old.teks || ' sudah ' || old.status || '.');
    end if;
    if old.berkas_sha256 is not null
       and (new.berkas_sha256, new.berkas_nama, new.berkas_pada)
           is distinct from (old.berkas_sha256, old.berkas_nama, old.berkas_pada) then
        perform tolak('nomor_berkas_tetap', 'Berkas nomor ' || old.teks || ' sudah tersimpan.');
    end if;
    return new;
end;
$$;

create trigger nomor_jaga before update or delete on nomor for each row execute function jaga_nomor();

-- Read-back numbers of 2024–2026 (REG-50): history as read, never forced into registers.
create table nomor_arsip (
    id uuid primary key,
    teks text,
    tanggal date,
    perihal text not null constraint nomor_arsip_perihal_isi check (btrim(perihal) <> ''),
    sumber text,
    masalah text,
    -- Entries that share a number: same group, each with its own subject.
    kelompok_konflik int,
    constraint nomor_arsip_tak_terbaca check (teks is not null or btrim(coalesce(masalah, '')) <> '')
);

-- Incoming documents (REG-30): agenda number M-{TAHUN}-{URUT}.
create table naskah_masuk (
    id uuid primary key,
    tahun int not null,
    urut int not null constraint naskah_masuk_urut_positif check (urut > 0),
    nomor_asli text,
    pengirim text not null constraint naskah_masuk_pengirim_isi check (btrim(pengirim) <> ''),
    tanggal_naskah date,
    diterima date not null,
    perihal text not null constraint naskah_masuk_perihal_isi check (btrim(perihal) <> ''),
    rujukan_dokumen text,
    constraint naskah_masuk_unik unique (tahun, urut),
    constraint naskah_masuk_tahun check (extract(year from diterima) = tahun)
);

-- Controlled documents (REG-31): fixed code {JENIS}-{KLAS}-{NN}, revisions put in force by a decree.
create table dokumen_terkendali (
    id uuid primary key,
    jenis varchar(10) not null references jenis_dokumen,
    klas varchar(10) not null references klasifikasi,
    nn int not null constraint dokumen_nn_positif check (nn > 0),
    judul text not null constraint dokumen_judul_isi check (btrim(judul) <> ''),
    constraint dokumen_terkendali_unik unique (jenis, klas, nn)
);

create table revisi_dokumen (
    id uuid primary key,
    dokumen_id uuid not null references dokumen_terkendali,
    rev int not null constraint revisi_rev_sah check (rev >= 0),
    nomor_id uuid not null references nomor,
    constraint revisi_unik unique (dokumen_id, rev)
);

-- The register clerk role was dropped in review (R3): allocation is the administrator's until
-- documents are issued through the application.

do $$
declare
    t text;
begin
    foreach t in array array['jenis_naskah', 'klasifikasi', 'subjenis_surat', 'jenis_dokumen', 'penerbit',
                             'izin_penerbit', 'pengelola_register', 'register', 'nomor', 'nomor_arsip',
                             'naskah_masuk', 'dokumen_terkendali', 'revisi_dokumen']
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
