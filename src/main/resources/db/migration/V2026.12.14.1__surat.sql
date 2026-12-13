-- Letters and memos written here (docs/modules/15-letters/design.md).

create table surat (
    id uuid primary key,
    -- The drafting unit; whoever records for it writes the letter.
    unit_id uuid not null references unit,
    jenis varchar(10) not null references jenis_naskah
        constraint surat_jenis_sah check (jenis in ('S', 'MEMO', 'ND', 'SE')),
    subjenis varchar(30) references subjenis_surat,
    penerbit varchar(10) not null references penerbit,
    klas varchar(10) not null references klasifikasi,
    perihal text not null constraint surat_perihal_isi check (btrim(perihal) <> ''),
    tempat varchar(100) not null constraint surat_tempat_isi check (btrim(tempat) <> ''),
    isi jsonb not null,
    alamat_luar text constraint surat_alamat_luar_isi check (btrim(alamat_luar) <> ''),
    tembusan_luar text constraint surat_tembusan_luar_isi check (btrim(tembusan_luar) <> ''),
    tertutup boolean not null,
    status varchar(24) not null constraint surat_status_sah
        check (status in ('draf', 'diajukan', 'menunggu_tanda_tangan', 'ditandatangani', 'dicabut', 'dibatalkan')),
    tertunda_karena text,
    coba_lagi_pada timestamptz,
    alasan_kembali text,
    alasan_cabut text,
    -- Whoever submitted it: the outcome is told to this person.
    diajukan_oleh uuid references akun,
    tanggal date,
    nomor_id uuid references nomor,
    nomor_teks text,
    penandatangan_orang_id uuid references orang,
    penandatangan_nama text,
    penandatangan_sebutan text,
    draf_sha256 char(64),
    berkas_sha256 char(64),
    ditandatangani_pada timestamptz,
    constraint surat_subjenis_surat check ((jenis = 'S') = (subjenis is not null)),
    constraint surat_luar_hanya_surat check (jenis = 'S' or num_nonnulls(alamat_luar, tembusan_luar) = 0),
    constraint surat_bernomor check ((status in ('draf', 'diajukan', 'dibatalkan')) = (nomor_id is null)),
    constraint surat_nomor_lengkap check ((nomor_id is null) = (nomor_teks is null)
        and (nomor_id is null) = (tanggal is null) and (nomor_id is null) = (penandatangan_orang_id is null)
        and (nomor_id is null) = (draf_sha256 is null)),
    constraint surat_tertanda_lengkap check ((status in ('ditandatangani', 'dicabut')) = (berkas_sha256 is not null)
        and (berkas_sha256 is null) = (ditandatangani_pada is null)),
    constraint surat_cabut_beralasan check ((status = 'dicabut') = (alasan_cabut is not null)),
    constraint surat_diajukan_oleh_ada check (status = 'draf' or diajukan_oleh is not null),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

create index surat_unit on surat (unit_id, dibuat_pada);
create index surat_menunggu on surat (status, coba_lagi_pada);

-- Whom it is for and who gets a copy, as chosen in the form.
create table tujuan_surat (
    id uuid primary key,
    surat_id uuid not null references surat,
    peran varchar(10) not null constraint tujuan_peran_sah check (peran in ('kepada', 'tembusan')),
    urutan int not null constraint tujuan_urutan_sah check (urutan > 0),
    jenis varchar(15) not null constraint tujuan_jenis_sah check (jenis in ('semua_pegawai', 'jabatan', 'unit', 'orang')),
    jabatan_id uuid references jabatan,
    unit_id uuid references unit,
    orang_id uuid references orang,
    constraint tujuan_sasaran check (
        case jenis when 'semua_pegawai' then num_nonnulls(jabatan_id, unit_id, orang_id) = 0
                   when 'jabatan' then jabatan_id is not null and num_nonnulls(unit_id, orang_id) = 0
                   when 'unit' then unit_id is not null and num_nonnulls(jabatan_id, orang_id) = 0
                   else orang_id is not null and num_nonnulls(jabatan_id, unit_id) = 0 end),
    constraint tujuan_urutan_unik unique (surat_id, peran, urutan),
    constraint tujuan_unik unique nulls not distinct (surat_id, jenis, jabatan_id, unit_id, orang_id),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

create table lampiran_surat (
    id uuid primary key,
    surat_id uuid not null references surat,
    urutan int not null constraint lampiran_surat_urutan_sah check (urutan > 0),
    judul text not null constraint lampiran_surat_judul_isi check (btrim(judul) <> ''),
    berkas_sha256 char(64) not null,
    berkas_nama text not null,
    constraint lampiran_surat_urutan_unik unique (surat_id, urutan),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

-- Who received it, as of the day of the signature (L10).
create table penerima_surat (
    surat_id uuid not null references surat,
    orang_id uuid not null references orang,
    primary key (surat_id, orang_id),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

create index penerima_surat_orang on penerima_surat (orang_id);

-- Submission rounds gain a fourth owner.
alter table pengajuan_tawqi
    add column surat_id uuid references surat,
    add constraint pengajuan_surat_putaran_unik unique (surat_id, putaran);
alter table pengajuan_tawqi
    drop constraint pengajuan_pemilik_tunggal,
    add constraint pengajuan_pemilik_tunggal check (num_nonnulls(keputusan_id, naskah_id, permintaan_id, surat_id) = 1);

-- A number whose document was revoked (L8).
alter table nomor
    add column dicabut_pada timestamptz,
    add column alasan_cabut text,
    add constraint nomor_cabut_lengkap check ((dicabut_pada is null) = (alasan_cabut is null)),
    add constraint nomor_cabut_ditetapkan check (dicabut_pada is null or status = 'ditetapkan');

-- Evidence that names a revoked number no longer counts; only the branch for numbers differs.
create or replace function status_bukti(p_bukti uuid, p_tanggal date)
    returns varchar
    language sql stable as $$
    select case
        when exists (select 1 from bukti g where g.menggantikan_id = b.id) then 'digantikan'
        when b.sumber in ('berkas', 'naskah') then b.status
        when b.sumber = 'nomor' then
            (select case when n.dicabut_pada is not null then 'dicabut' when n.status = 'ditetapkan' then 'final'
                         when n.status = 'batal' then 'batal' else 'draf' end
             from nomor n where n.id = b.nomor_id)
        when b.sumber = 'keputusan' then
            (select case when k.status not in ('ditetapkan', 'dicatat') then 'draf'
                         when k.id in (select keputusan_berlaku(p_tanggal)) then 'final'
                         else 'tidak_berlaku' end
             from keputusan k where k.id = b.keputusan_id)
        when b.sumber = 'agenda' then 'final'
    end
    from bukti b where b.id = p_bukti;
$$;

insert into peran_izin (peran, izin, di_menu) values
    ('pegawai', 'LIHAT_SURAT', true),
    ('perekam', 'TULIS_SURAT', true),
    ('kepala_unit', 'TULIS_SURAT', true),
    ('admin_organisasi', 'TULIS_SURAT', true),
    ('admin_organisasi', 'KELOLA_SURAT_SEMUA', false);
