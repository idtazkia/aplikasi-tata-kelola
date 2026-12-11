-- Bodies and functions (ORG-09a to ORG-09f, added 11 Dec 2026 with Module 6 design A3).
-- PP 4/2014 Pasal 28-29 (Permendikbud 139/2014): an institution consists of five elements and
-- its minimum organs are bodies with members (Senat, Satuan Pengawas Internal, Dewan Penyantun).
-- A body is not a unit: it has members, not subordinate units. A function is a responsibility
-- assigned to a unit, a position, or a body, for a scope of the unit tree.

-- A body, with its scope (a unit of the tree), period, and its own membership rules (ORG-09c).
create table badan (
    id uuid primary key,
    jenis varchar(20) not null constraint badan_jenis_sah
        check (jenis in ('senat', 'spi', 'dewan_penyantun', 'tim')),
    kode varchar(30) not null,
    nama varchar(200) not null constraint badan_nama_isi check (btrim(nama) <> ''),
    unit_id uuid not null references unit,
    berlaku daterange not null constraint badan_berlaku_sah check (periode_sah(berlaku)),
    wajib_ketua boolean not null,
    wajib_sekretaris boolean not null,
    min_anggota int constraint badan_min_anggota_positif check (min_anggota is null or min_anggota > 0),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint badan_kode_unik exclude using gist (kode with =, berlaku with &&)
);

create trigger badan_catat_pelaku before insert or update on badan
    for each row execute function catat_pelaku();

-- Positions that may not hold the ketua or sekretaris seat of a body (the Senate's are not the
-- institution's leaders, Permendikbud 139/2014). A person sitting in person is refused while they
-- hold such a position.
create table larangan_peran_badan (
    badan_id uuid not null references badan,
    jabatan_id uuid not null references jabatan,
    primary key (badan_id, jabatan_id)
);

-- A dated seat: ex officio by a position (whoever exercises it on the date) or in person.
create table anggota_badan (
    id uuid primary key,
    badan_id uuid not null references badan,
    peran varchar(12) not null constraint anggota_peran_sah check (peran in ('ketua', 'sekretaris', 'anggota')),
    jabatan_id uuid references jabatan,
    orang_id uuid references orang,
    berlaku daterange not null constraint anggota_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint anggota_satu_cara check ((jabatan_id is null) <> (orang_id is null)),
    constraint anggota_ketua_tunggal exclude using gist (badan_id with =, berlaku with &&) where (peran = 'ketua'),
    constraint anggota_sekretaris_tunggal exclude using gist (badan_id with =, berlaku with &&) where (peran = 'sekretaris'),
    constraint anggota_jabatan_tunggal exclude using gist (badan_id with =, jabatan_id with =, berlaku with &&)
        where (jabatan_id is not null),
    constraint anggota_orang_tunggal exclude using gist (badan_id with =, orang_id with =, berlaku with &&)
        where (orang_id is not null)
);

create index anggota_badan_badan on anggota_badan (badan_id);

create trigger anggota_badan_catat_pelaku before insert or update on anggota_badan
    for each row execute function catat_pelaku();

-- Functions the institution must carry (ORG-09d): reference data, extended by later modules.
create table fungsi (
    kode varchar(40) primary key constraint fungsi_kode_sah check (kode ~ '^[a-z_]+$'),
    nama varchar(200) not null
);

insert into fungsi (kode, nama) values ('penjaminan_mutu', 'Penjaminan mutu');

-- Who carries a function for a scope, over time: a unit (its officials), a position, or a body.
create table penugasan_fungsi (
    id uuid primary key,
    fungsi varchar(40) not null references fungsi,
    cakupan_unit_id uuid not null references unit,
    unit_id uuid references unit,
    jabatan_id uuid references jabatan,
    badan_id uuid references badan,
    berlaku daterange not null constraint penugasan_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint penugasan_satu_pembawa check (num_nonnulls(unit_id, jabatan_id, badan_id) = 1),
    constraint penugasan_tunggal exclude using gist (fungsi with =, cakupan_unit_id with =, berlaku with &&)
);

create trigger penugasan_fungsi_catat_pelaku before insert or update on penugasan_fungsi
    for each row execute function catat_pelaku();

-- A body's rules over its whole period, checked at commit so that a change set may form a body
-- and seat its members together (ORG-09c).
create function periksa_badan(p_badan uuid) returns void
    language plpgsql as $$
declare
    b badan;
    r record;
    titik date;
    jumlah int;
begin
    select * into b from badan where id = p_badan;
    if not found then
        return;
    end if;
    for r in select * from anggota_badan where badan_id = p_badan loop
        if not r.berlaku <@ b.berlaku then
            perform tolak('anggota_di_luar_badan', format('keanggotaan %s berlaku di luar masa badan %s', r.id, b.nama));
        end if;
        if r.peran in ('ketua', 'sekretaris') then
            if r.jabatan_id is not null
               and exists (select 1 from larangan_peran_badan l where l.badan_id = p_badan and l.jabatan_id = r.jabatan_id) then
                perform tolak('badan_peran_terlarang',
                    format('jabatan %s tidak boleh menjadi %s %s', r.jabatan_id, r.peran, b.nama));
            end if;
            if r.orang_id is not null and exists (
                    select 1 from pemegang_jabatan p join larangan_peran_badan l on l.jabatan_id = p.jabatan_id
                    where l.badan_id = p_badan and p.orang_id = r.orang_id and p.berlaku && r.berlaku) then
                perform tolak('badan_peran_terlarang',
                    format('orang %s memegang jabatan yang tidak boleh menjadi %s %s', r.orang_id, r.peran, b.nama));
            end if;
        end if;
    end loop;
    if b.wajib_ketua and not multirange(b.berlaku) <@ (select coalesce(range_agg(berlaku), '{}'::datemultirange)
            from anggota_badan where badan_id = p_badan and peran = 'ketua') then
        perform tolak('badan_ketua_wajib', format('%s harus memiliki ketua sepanjang masanya', b.nama));
    end if;
    if b.wajib_sekretaris and not multirange(b.berlaku) <@ (select coalesce(range_agg(berlaku), '{}'::datemultirange)
            from anggota_badan where badan_id = p_badan and peran = 'sekretaris') then
        perform tolak('badan_sekretaris_wajib', format('%s harus memiliki sekretaris sepanjang masanya', b.nama));
    end if;
    if b.min_anggota is not null then
        -- The count changes only where a seat starts or ends: checking those dates covers the period.
        for titik in select lower(b.berlaku)
                     union select lower(berlaku) from anggota_badan where badan_id = p_badan and b.berlaku @> lower(berlaku)
                     union select upper(berlaku) from anggota_badan
                           where badan_id = p_badan and upper(berlaku) is not null and b.berlaku @> upper(berlaku) loop
            select count(*) into jumlah from anggota_badan where badan_id = p_badan and berlaku @> titik;
            if jumlah < b.min_anggota then
                perform tolak('badan_anggota_minimum',
                    format('%s beranggota %s pada %s; paling sedikit %s', b.nama, jumlah, titik, b.min_anggota));
            end if;
        end loop;
    end if;
end;
$$;

create function periksa_badan_pemicu() returns trigger
    language plpgsql as $$
begin
    if tg_table_name = 'badan' then
        perform periksa_badan(coalesce(new.id, old.id));
    else
        perform periksa_badan(coalesce(new.badan_id, old.badan_id));
    end if;
    return null;
end;
$$;

create constraint trigger badan_periksa after insert or update on badan
    deferrable initially deferred for each row execute function periksa_badan_pemicu();
create constraint trigger anggota_badan_periksa after insert or update or delete on anggota_badan
    deferrable initially deferred for each row execute function periksa_badan_pemicu();
create constraint trigger larangan_peran_badan_periksa after insert or delete on larangan_peran_badan
    deferrable initially deferred for each row execute function periksa_badan_pemicu();

-- An assignment lies within the period of its scope and of what carries it (ORG-09d).
create function periksa_penugasan_fungsi() returns trigger
    language plpgsql as $$
declare
    p penugasan_fungsi;
begin
    for p in select * from penugasan_fungsi where id = coalesce(new.id, old.id) loop
        if not p.berlaku <@ (select berlaku from unit where id = p.cakupan_unit_id) then
            perform tolak('penugasan_di_luar_cakupan', format('penugasan %s berlaku di luar masa unit cakupannya', p.id));
        end if;
        if not p.berlaku <@ coalesce((select berlaku from unit where id = p.unit_id),
                                     (select berlaku from jabatan where id = p.jabatan_id),
                                     (select berlaku from badan where id = p.badan_id)) then
            perform tolak('penugasan_di_luar_pembawa', format('penugasan %s berlaku di luar masa pembawanya', p.id));
        end if;
    end loop;
    return null;
end;
$$;

create constraint trigger penugasan_fungsi_periksa after insert or update on penugasan_fungsi
    deferrable initially deferred for each row execute function periksa_penugasan_fungsi();

-- The members of a body on a date, each resolved to a person (ORG-09b).
create function anggota_badan_pada(p_badan uuid, p_tanggal date)
    returns table (orang_id uuid, peran varchar, jabatan_id uuid)
    language sql stable as $$
    select a.orang_id, a.peran, null::uuid
    from anggota_badan a where a.badan_id = p_badan and a.berlaku @> p_tanggal and a.orang_id is not null
    union all
    select x.orang_id, a.peran, a.jabatan_id
    from anggota_badan a cross join lateral pelaksana_jabatan(a.jabatan_id, p_tanggal) x
    where a.badan_id = p_badan and a.berlaku @> p_tanggal and a.jabatan_id is not null;
$$;

-- Who carries a function for a unit on a date (ORG-09e): the assignment whose scope is nearest
-- above the unit, resolved to persons. Empty when none: callers that need someone report it.
create function pembawa_fungsi(p_fungsi varchar, p_unit uuid, p_tanggal date)
    returns table (orang_id uuid)
    language sql stable as $$
    with tugas as (
        select pf.* from penugasan_fungsi pf
        join jalur_unit(p_unit, p_tanggal) j on j.unit_id = pf.cakupan_unit_id
        where pf.fungsi = p_fungsi and pf.berlaku @> p_tanggal
        order by j.kedalaman limit 1
    )
    select distinct o.orang_id from (
        select x.orang_id from tugas t
        join jabatan_unit ju on ju.unit_id = t.unit_id and ju.berlaku @> p_tanggal
        cross join lateral pelaksana_jabatan(ju.jabatan_id, p_tanggal) x
        union all
        select x.orang_id from tugas t cross join lateral pelaksana_jabatan(t.jabatan_id, p_tanggal) x
        where t.jabatan_id is not null
        union all
        select a.orang_id from tugas t cross join lateral anggota_badan_pada(t.badan_id, p_tanggal) a
        where t.badan_id is not null
    ) o;
$$;

-- Module 5, ACT-51 (revised 11 Dec 2026): evidence is also read by whoever carries quality
-- assurance for the holding unit.
create or replace function boleh_baca_bukti(p_kegiatan uuid, p_orang uuid, p_tanggal date)
    returns boolean
    language sql stable as $$
    select boleh_catat_kegiatan(k.unit_id, p_orang, p_tanggal)
        or k.penanggung_jawab = p_orang
        or exists (select 1 from peserta_kegiatan p where p.kegiatan_id = k.id and p.orang_id = p_orang)
        or p_orang in (select orang_id from pembawa_fungsi('penjaminan_mutu', k.unit_id, p_tanggal))
    from kegiatan k where k.id = p_kegiatan;
$$;
