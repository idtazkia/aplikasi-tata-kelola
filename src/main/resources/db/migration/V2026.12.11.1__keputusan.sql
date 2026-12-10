-- Module 4: Decrees (docs/modules/04-decrees/design.md).

-- A system account acts for Tawqi's webhook and the poll (design section 2): every write needs an
-- actor (catat_pelaku). It has no person and cannot sign in: Google subjects never start with
-- "sistem:".
alter table akun
    add column sistem varchar(20) constraint akun_sistem_unik unique,
    drop constraint akun_berorang,
    add constraint akun_berorang check (orang_id is not null or instalasi or sistem is not null),
    add constraint akun_sistem_tanpa_orang check (sistem is null or (orang_id is null and not instalasi));
drop index akun_instalasi_tunggal;
create unique index akun_instalasi_tunggal on akun (instalasi) where orang_id is null and sistem is null;

create table keputusan (
    id uuid primary key,
    asal varchar(12) not null constraint keputusan_asal_sah check (asal in ('diterbitkan', 'eksternal', 'arsip')),
    status varchar(25) not null
        constraint keputusan_status_sah check (status in ('draf', 'menunggu_tanda_tangan', 'ditetapkan', 'dicatat')),
    penerbit varchar(10) references penerbit (kode),
    penerbit_luar varchar(200),
    klas varchar(10) references klasifikasi (kode),
    tentang text not null constraint keputusan_tentang_isi check (btrim(tentang) <> ''),
    tempat varchar(100),
    tanggal_berlaku date,
    berlaku_sampai date,
    nomor_id uuid constraint keputusan_nomor_unik unique references nomor,
    nomor_arsip_id uuid references nomor_arsip,
    nomor_teks varchar(200),
    agenda varchar(20),
    tanggal_ditetapkan date,
    penandatangan_orang_id uuid references orang,
    penandatangan_nama text,
    penandatangan_sebutan text,
    perubahan_id uuid constraint keputusan_perubahan_unik unique references perubahan,
    draf_sha256 char(64),
    berkas_sha256 char(64),
    berkas_nama text,
    tanda_tangan_tangan boolean,
    alasan_kembali text,
    constraint keputusan_penerbit_sah check (
        case asal when 'eksternal' then penerbit is null and nullif(btrim(penerbit_luar), '') is not null
                  else penerbit is not null and penerbit_luar is null end),
    constraint keputusan_status_asal check (
        case asal when 'diterbitkan' then status in ('draf', 'menunggu_tanda_tangan', 'ditetapkan')
                  else status in ('draf', 'dicatat') end),
    -- A draft has no number, no date set, no signer (DEC-03); a decree past the draft has all three.
    constraint keputusan_draf_tanpa_nomor check (
        asal <> 'diterbitkan'
        or (status = 'draf') = (nomor_id is null)
           and (status = 'draf') = (tanggal_ditetapkan is null)
           and (status = 'draf') = (penandatangan_orang_id is null)
           and (status = 'draf') = (draf_sha256 is null)),
    constraint keputusan_ditetapkan_berberkas check (status not in ('ditetapkan', 'dicatat') or berkas_sha256 is not null),
    constraint keputusan_dicatat_lengkap check (
        status <> 'dicatat' or (nullif(btrim(nomor_teks), '') is not null or nomor_arsip_id is not null)
                               and tanggal_ditetapkan is not null and tanggal_berlaku is not null),
    constraint keputusan_arsip_tangan check ((asal = 'arsip') = coalesce(tanda_tangan_tangan, false)),
    constraint keputusan_eksternal_agenda check ((asal = 'eksternal' and status = 'dicatat') = (agenda is not null)),
    constraint keputusan_masa_berlaku check (berlaku_sampai is null or berlaku_sampai >= tanggal_berlaku),
    constraint keputusan_diterbitkan_klas check (asal <> 'diterbitkan' or klas is not null)
);

-- Considerations, legal basis, matters noted, copies (design section 1).
create table keputusan_bagian (
    id uuid primary key,
    keputusan_id uuid not null references keputusan,
    jenis varchar(15) not null
        constraint keputusan_bagian_jenis_sah check (jenis in ('menimbang', 'mengingat', 'memperhatikan', 'tembusan')),
    urutan int not null,
    teks text not null constraint keputusan_bagian_teks_isi check (btrim(teks) <> ''),
    merujuk_keputusan_id uuid references keputusan,
    constraint keputusan_bagian_urutan_unik unique (keputusan_id, jenis, urutan),
    constraint keputusan_bagian_rujukan_mengingat check (merujuk_keputusan_id is null or jenis = 'mengingat'),
    constraint keputusan_bagian_bukan_diri check (merujuk_keputusan_id is null or merujuk_keputusan_id <> keputusan_id)
);

create table diktum (
    id uuid primary key,
    keputusan_id uuid not null references keputusan,
    urutan int not null,
    teks text not null constraint diktum_teks_isi check (btrim(teks) <> ''),
    constraint diktum_urutan_unik unique (keputusan_id, urutan)
);

create table lampiran_keputusan (
    id uuid primary key,
    keputusan_id uuid not null references keputusan,
    urutan int not null,
    judul text not null constraint lampiran_judul_isi check (btrim(judul) <> ''),
    berkas_sha256 char(64) not null,
    berkas_nama text not null,
    constraint lampiran_urutan_unik unique (keputusan_id, urutan)
);

-- Amends and revokes (DEC-20). diktum null: the whole decree.
create table relasi_keputusan (
    id uuid primary key,
    keputusan_id uuid not null references keputusan,
    terhadap_id uuid not null references keputusan,
    jenis varchar(10) not null constraint relasi_jenis_sah check (jenis in ('mengubah', 'mencabut')),
    diktum int constraint relasi_diktum_sah check (diktum is null or diktum > 0),
    constraint relasi_bukan_diri check (keputusan_id <> terhadap_id),
    constraint relasi_unik unique nulls not distinct (keputusan_id, terhadap_id, diktum)
);

-- Controlled-document revisions a decree adopts (design section 4): an existing document, or a new one.
create table keputusan_dokumen (
    id uuid primary key,
    keputusan_id uuid not null references keputusan,
    dokumen_terkendali_id uuid references dokumen_terkendali,
    jenis_dokumen varchar(10) references jenis_dokumen (kode),
    klas varchar(10) references klasifikasi (kode),
    judul text,
    constraint keputusan_dokumen_bentuk check (
        (dokumen_terkendali_id is not null and jenis_dokumen is null and klas is null and judul is null)
        or (dokumen_terkendali_id is null and jenis_dokumen is not null and klas is not null
            and nullif(btrim(judul), '') is not null))
);

-- Who may read a decree (DEC-50, DEC-53, design section 6).
create table pembaca_keputusan (
    id uuid primary key,
    keputusan_id uuid not null references keputusan,
    jenis varchar(15) not null
        constraint pembaca_jenis_sah check (jenis in ('semua_pegawai', 'jabatan', 'unit', 'orang')),
    jabatan_id uuid references jabatan,
    unit_id uuid references unit,
    orang_id uuid references orang,
    alasan text,
    constraint pembaca_sasaran check (
        case jenis when 'semua_pegawai' then num_nonnulls(jabatan_id, unit_id, orang_id) = 0
                   when 'jabatan' then jabatan_id is not null and num_nonnulls(unit_id, orang_id) = 0
                   when 'unit' then unit_id is not null and num_nonnulls(jabatan_id, orang_id) = 0
                   else orang_id is not null and num_nonnulls(jabatan_id, unit_id) = 0 end),
    constraint pembaca_unik unique nulls not distinct (keputusan_id, jenis, jabatan_id, unit_id, orang_id)
);

-- One submission round to Tawqi (design section 2).
create table pengajuan_tawqi (
    id uuid primary key,
    keputusan_id uuid not null references keputusan,
    putaran int not null constraint pengajuan_putaran_sah check (putaran > 0),
    referensi varchar(100) not null constraint pengajuan_referensi_unik unique,
    kode_jabatan varchar(50) not null,
    -- The signature box of the rendered PDF, sent with it (design section 3).
    kotak_halaman int not null,
    kotak_x numeric not null,
    kotak_y numeric not null,
    kotak_lebar numeric not null,
    kotak_tinggi numeric not null,
    status varchar(15) not null
        constraint pengajuan_status_sah check (status in ('disiapkan', 'gagal_kirim', 'menunggu', 'ditandatangani',
                                                          'ditolak', 'berakhir', 'ditarik')),
    dokumen_tawqi_id varchar(100) constraint pengajuan_dokumen_unik unique,
    kode_dokumen varchar(100),
    galat text,
    alasan text,
    dikirim_pada timestamptz,
    selesai_pada timestamptz,
    constraint pengajuan_putaran_unik unique (keputusan_id, putaran),
    constraint pengajuan_menunggu_berdokumen check (status not in ('menunggu', 'ditandatangani', 'ditolak', 'berakhir')
                                                    or dokumen_tawqi_id is not null)
);

-- Webhook deliveries already taken (DEC-14): a repeated delivery ID is answered without acting.
create table kiriman_tawqi (
    id varchar(100) primary key,
    diterima_pada timestamptz not null,
    dokumen_tawqi_id varchar(100) not null,
    status varchar(15) not null
);

-- Candidate links rejected by the administrator (design section 7): not offered again.
create table tautan_ditolak (
    perubahan_id uuid not null references perubahan,
    keputusan_id uuid not null references keputusan,
    primary key (perubahan_id, keputusan_id)
);

-- Change sets carried by decrees (design A4): the decree is their basis; the signature enacts them.
-- jabatan_tanda_tangan: the decree's issuing position, whose route step the signature completes.
alter table perubahan
    add column keputusan_id uuid constraint perubahan_keputusan_unik unique references keputusan,
    add column jabatan_tanda_tangan uuid references jabatan,
    add constraint perubahan_tanda_tangan_berkeputusan check (jabatan_tanda_tangan is null or keputusan_id is not null),
    drop constraint perubahan_status,
    add constraint perubahan_status
        check (status in ('draf', 'diajukan', 'dalam_persetujuan', 'disetujui', 'diberlakukan', 'ditolak', 'ditarik')),
    add constraint perubahan_disetujui_berkeputusan check (status <> 'disetujui' or keputusan_id is not null);

-- A step completed by the signature in Tawqi (design A4): the signer may have no account here.
alter table langkah_persetujuan add column lewat_tanda_tangan boolean;
update langkah_persetujuan set lewat_tanda_tangan = false where keputusan is not null;
alter table langkah_persetujuan
    drop constraint langkah_diputuskan_lengkap,
    add constraint langkah_diputuskan_lengkap
        check ((keputusan is null) = (lewat_tanda_tangan is null)
           and (keputusan is null) = (pemegang_jabatan_id is null)
           and (keputusan is null) = (atas_nama is null)
           and (keputusan is null) = (waktu is null)
           and (keputusan is null or lewat_tanda_tangan) = (akun_id is null)),
    add constraint langkah_tanda_tangan_berujukan
        check (not coalesce(lewat_tanda_tangan, false) or nullif(btrim(rujukan), '') is not null);

-- A decree past its draft does not change (DEC-04), except the moves of design section 1. Its
-- parts change only while it is a draft. Nothing is deleted once submitted.
create function jaga_keputusan() returns trigger
    language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if old.status <> 'draf' then
            perform tolak('keputusan_tidak_dihapus', 'keputusan ' || old.id || ' sudah diajukan atau dicatat');
        end if;
        return old;
    end if;
    if old.status in ('ditetapkan', 'dicatat') then
        perform tolak('keputusan_tetap', 'keputusan ' || old.id || ' sudah ' || old.status);
    end if;
    if old.status = 'menunggu_tanda_tangan' then
        if new.status not in ('menunggu_tanda_tangan', 'ditetapkan', 'draf')
           or (new.asal, new.penerbit, new.penerbit_luar, new.klas, new.tentang, new.tempat, new.tanggal_berlaku,
               new.berlaku_sampai, new.perubahan_id)
              is distinct from
              (old.asal, old.penerbit, old.penerbit_luar, old.klas, old.tentang, old.tempat, old.tanggal_berlaku,
               old.berlaku_sampai, old.perubahan_id)
           or (new.status = 'ditetapkan'
               and (new.nomor_id, new.tanggal_ditetapkan, new.penandatangan_orang_id)
                   is distinct from (old.nomor_id, old.tanggal_ditetapkan, old.penandatangan_orang_id)) then
            perform tolak('keputusan_tetap', 'keputusan ' || old.id || ' menunggu tanda tangan');
        end if;
    end if;
    return new;
end;
$$;

create trigger jaga_keputusan before update or delete on keputusan
    for each row execute function jaga_keputusan();

create function jaga_bagian_keputusan() returns trigger
    language plpgsql as $$
declare
    k uuid := case when tg_op = 'DELETE' then old.keputusan_id else new.keputusan_id end;
begin
    if (select status from keputusan where id = k) <> 'draf' then
        perform tolak('keputusan_tetap', 'bagian keputusan ' || k || ' hanya diubah selama draf');
    end if;
    return case when tg_op = 'DELETE' then old else new end;
end;
$$;

-- Readers are widened after the draft, never narrowed (DEC-53): inserts stay allowed.
create function jaga_pembaca_keputusan() returns trigger
    language plpgsql as $$
begin
    if (select status from keputusan where id = old.keputusan_id) <> 'draf' then
        perform tolak('pembaca_tidak_dikurangi', 'pembaca keputusan ' || old.keputusan_id || ' tidak dapat dikurangi');
    end if;
    return case when tg_op = 'DELETE' then old else new end;
end;
$$;

do $$
declare
    t text;
begin
    foreach t in array array['keputusan_bagian', 'diktum', 'lampiran_keputusan', 'relasi_keputusan', 'keputusan_dokumen']
    loop
        execute format('create trigger %I before insert or update or delete on %I
                            for each row execute function jaga_bagian_keputusan()', t || '_jaga', t);
    end loop;
end;
$$;

create trigger pembaca_keputusan_jaga before update or delete on pembaca_keputusan
    for each row execute function jaga_pembaca_keputusan();

-- Who may read a decree on a date, besides the administrator (design section 6).
create function boleh_baca_keputusan(p_keputusan uuid, p_orang uuid, p_tanggal date)
    returns boolean
    language sql stable as $$
    select exists (select 1 from keputusan k where k.id = p_keputusan and k.penandatangan_orang_id = p_orang)
        or exists (select 1 from perubahan p join item_perubahan i on i.perubahan_id = p.id
                   where p.keputusan_id = p_keputusan
                     and (i.isi ->> 'orang' = p_orang::text or (i.jenis = 'catat_orang' and i.isi ->> 'id' = p_orang::text)))
        or exists (select 1 from pembaca_keputusan pk join orang o on o.id = p_orang
                   where pk.keputusan_id = p_keputusan and pk.jenis = 'semua_pegawai' and o.jenis = 'pegawai')
        or exists (select 1 from pembaca_keputusan pk
                   where pk.keputusan_id = p_keputusan
                     and ((pk.jenis = 'orang' and pk.orang_id = p_orang)
                          or (pk.jenis = 'jabatan'
                              and exists (select 1 from pelaksana_jabatan(pk.jabatan_id, p_tanggal) x where x.orang_id = p_orang))
                          or (pk.jenis = 'unit'
                              and exists (select 1 from jabatan_unit ju
                                          cross join lateral jalur_unit(ju.unit_id, p_tanggal) j
                                          cross join lateral pelaksana_jabatan(ju.jabatan_id, p_tanggal) x
                                          where ju.berlaku @> p_tanggal and j.unit_id = pk.unit_id
                                            and x.orang_id = p_orang))));
$$;

-- In force on a date (design section 5): set or recorded, effective, not ended, not wholly revoked
-- by a decree in force on that date.
create function keputusan_berlaku(p_tanggal date)
    returns setof uuid
    language sql stable as $$
    with recursive sah as (
        select k.id from keputusan k
        where k.status in ('ditetapkan', 'dicatat') and k.tanggal_berlaku <= p_tanggal
          and (k.berlaku_sampai is null or k.berlaku_sampai >= p_tanggal)
    )
    select s.id from sah s
    where not exists (select 1 from relasi_keputusan r join sah c on c.id = r.keputusan_id
                      where r.terhadap_id = s.id and r.jenis = 'mencabut' and r.diktum is null);
$$;

do $$
declare
    t text;
begin
    foreach t in array array['keputusan', 'keputusan_bagian', 'diktum', 'lampiran_keputusan', 'relasi_keputusan',
                             'keputusan_dokumen', 'pembaca_keputusan', 'pengajuan_tawqi', 'kiriman_tawqi',
                             'tautan_ditolak']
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
