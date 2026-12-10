-- Module 2: Access. Accounts, roles, sign-in blocks, the audit trail, and who wrote each row
-- (docs/modules/02-access/design.md).

-- Design A3: the audit columns below are not null, and rows written before this migration have no
-- recorded author. Nothing has been deployed, so only developer databases can hold such rows.
do $$
begin
    if exists (select 1 from perubahan) or exists (select 1 from jenis_unit) or exists (select 1 from orang) then
        raise exception 'Basis data ini berisi data Modul 1 tanpa pencatat pembuatnya. '
            'Buat ulang basis data pengembangan (docker compose down -v) lalu jalankan lagi.';
    end if;
end;
$$;

-- Account: a Google subject linked to a person (ACC-04). The installation account (design A1) has
-- no person until the first administrator's email is recorded as an employee.
create table akun (
    id uuid primary key,
    subjek varchar(255) not null constraint akun_subjek_unik unique,
    orang_id uuid constraint akun_orang_unik unique references orang,
    instalasi boolean not null,
    dibuat_pada timestamptz not null,
    constraint akun_berorang check (orang_id is not null or instalasi)
);

create unique index akun_instalasi_tunggal on akun (instalasi) where orang_id is null;

-- Role grants with history (ACC-12). diberikan_oleh null: granted by the installation's
-- configuration (ACC-15).
create table peran_orang (
    id uuid primary key,
    orang_id uuid not null references orang,
    peran varchar(30) not null constraint peran_sah check (peran in ('admin_organisasi', 'admin_sistem')),
    diberikan_pada timestamptz not null,
    diberikan_oleh uuid references akun,
    alasan_beri text not null constraint peran_alasan_isi check (btrim(alasan_beri) <> ''),
    dicabut_pada timestamptz,
    dicabut_oleh uuid references akun,
    alasan_cabut text,
    constraint peran_dicabut_lengkap check (
        (dicabut_pada is null and dicabut_oleh is null and alasan_cabut is null)
        or (dicabut_pada is not null and dicabut_oleh is not null and btrim(alasan_cabut) <> ''))
);

create unique index peran_aktif_tunggal on peran_orang (orang_id, peran) where dicabut_pada is null;

-- Sign-in block (ACC-05, design A2): until an HR application supplies the end of employment.
create table blokir_masuk (
    id uuid primary key,
    orang_id uuid not null references orang,
    dari timestamptz not null,
    oleh uuid not null references akun,
    alasan text not null constraint blokir_alasan_isi check (btrim(alasan) <> ''),
    sampai timestamptz,
    dibuka_oleh uuid references akun,
    alasan_buka text,
    constraint blokir_dibuka_lengkap check (
        (sampai is null and dibuka_oleh is null and alasan_buka is null)
        or (sampai is not null and dibuka_oleh is not null and btrim(alasan_buka) <> ''))
);

create unique index blokir_aktif_tunggal on blokir_masuk (orang_id) where sampai is null;

-- Audit trail (ACC-21 to ACC-24): append-only. akun_id is null for a refused sign-in, which
-- records the email given instead. uraian is written when the action happens, with the names of
-- that moment.
create table jejak (
    id uuid primary key,
    waktu timestamptz not null,
    akun_id uuid references akun,
    email varchar(254),
    kapasitas varchar(30),
    aksi varchar(30) not null,
    objek varchar(63),
    objek_id uuid,
    uraian text not null,
    constraint jejak_pelaku check (akun_id is not null or aksi = 'masuk_ditolak' or kapasitas = 'konfigurasi')
);

create index jejak_waktu on jejak (waktu desc);
create index jejak_akun on jejak (akun_id);

create function jejak_tetap() returns trigger
    language plpgsql as $$
begin
    perform tolak('jejak_tidak_diubah', 'jejak audit tidak dapat diubah atau dihapus');
    return null;
end;
$$;

create trigger jejak_tetap before update or delete on jejak
    for each row execute function jejak_tetap();

-- Who wrote each row (ACC-20). The acting account comes from the setting tatakelola.akun, which
-- the application sets on every pooled connection; a write without one is refused, never
-- attributed to a default user.
create function catat_pelaku() returns trigger
    language plpgsql as $$
declare
    v_akun uuid := nullif(current_setting('tatakelola.akun', true), '')::uuid;
begin
    if v_akun is null then
        perform tolak('pelaku_tidak_diketahui', format('penulisan ke %s tanpa akun pelaku', tg_table_name));
    end if;
    if tg_op = 'INSERT' then
        new.dibuat_oleh := v_akun;
        new.dibuat_pada := now();
        new.diubah_oleh := null;
        new.diubah_pada := null;
    else
        new.dibuat_oleh := old.dibuat_oleh;
        new.dibuat_pada := old.dibuat_pada;
        new.diubah_oleh := v_akun;
        new.diubah_pada := now();
    end if;
    return new;
end;
$$;

do $$
declare
    t text;
begin
    foreach t in array array['jenis_unit', 'aturan_induk', 'perubahan', 'item_perubahan', 'unit', 'unit_nama',
                             'unit_induk', 'unit_pendahulu', 'jabatan', 'jabatan_nama', 'jabatan_unit',
                             'garis_lapor', 'urutan_plh', 'orang', 'orang_gelar', 'pemegang_jabatan',
                             'ketidakhadiran', 'kebijakan_pelaksana', 'koreksi']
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

-- Positions a person exercises on a date (ACC-11, Q1): a definitive or Plt holding, except during
-- the holder's recorded absence; and a Plh holding.
create function jabatan_berwenang(p_orang uuid, p_tanggal date)
    returns table (jabatan_id uuid, status varchar, sebutan_jabatan text)
    language sql stable as $$
    select p.jabatan_id,
           p.status,
           case p.status when 'plh' then 'Plh. ' when 'plt' then 'Plt. ' else '' end || jn.nama
    from pemegang_jabatan p
    join jabatan_nama jn on jn.jabatan_id = p.jabatan_id and jn.berlaku @> p_tanggal
    where p.orang_id = p_orang
      and p.berlaku @> p_tanggal
      and (p.status = 'plh'
           or not exists (select 1 from ketidakhadiran k
                          where k.pemegang_jabatan_id = p.id and k.berlaku @> p_tanggal))
    order by jn.nama;
$$;
