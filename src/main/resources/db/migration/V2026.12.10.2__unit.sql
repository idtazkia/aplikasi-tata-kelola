-- Module 1, part 1: change sets (header only), unit type rules, units over time.
-- Design: docs/modules/01-organization/design.md. Requirements: ORG-02 to ORG-06b, ORG-21.
--
-- Validity periods are half-open date ranges [from, to) with a start: '[2027-01-01,2028-01-01)'
-- is valid from 1 Jan 2027 up to and including 31 Dec 2027; '[2027-01-01,)' is open-ended.
--
-- Rules over several rows are checked by deferred constraint triggers, at commit: a rename
-- closes one name row and opens the next in two statements, and the unit has no name for the
-- new dates in between. A transaction that wants the verdict before committing (preview of a
-- change set) runs `set constraints all immediate`. Every rule raises check_violation with a
-- constraint name, so the application recognises it the same way as a table constraint.

create extension if not exists btree_gist;

create function periode_sah(p daterange) returns boolean
    language sql immutable
    return not isempty(p) and not lower_inf(p);

-- Change set (ORG-21). Its items, states beyond enactment, and approval come later; the header
-- is needed now because every period row records the change set that opened and closed it.
create table perubahan (
    id uuid primary key,
    judul varchar(200) not null,
    tanggal_berlaku date not null,
    presisi_tanggal varchar(10) not null
        constraint perubahan_presisi_tanggal check (presisi_tanggal in ('hari', 'bulan', 'tahun')),
    jenis_dasar varchar(25) not null
        constraint perubahan_jenis_dasar check (jenis_dasar in ('sk', 'bukti_lain', 'tidak_terdokumentasi')),
    keterangan_dasar text not null
        constraint perubahan_keterangan_dasar_isi check (btrim(keterangan_dasar) <> ''),
    rute varchar(15) not null
        constraint perubahan_rute check (rute in ('persetujuan', 'catat_saja'))
);

-- Allowed parent types (ORG-02). A type with no rule is a root type.
create table aturan_induk (
    id uuid primary key,
    jenis_unit_id uuid not null references jenis_unit,
    jenis_induk_id uuid not null references jenis_unit,
    constraint aturan_induk_unik unique (jenis_unit_id, jenis_induk_id)
);

create index aturan_induk_induk on aturan_induk (jenis_induk_id);

-- Identity of a unit and its overall validity (established, dissolved). The type does not
-- change: a change of type is a new unit that succeeds the old one (design D2).
create table unit (
    id uuid primary key,
    jenis_unit_id uuid not null references jenis_unit,
    berlaku daterange not null constraint unit_berlaku_sah check (periode_sah(berlaku))
);

-- Code and name over time (ORG-05). Code and name change together, so they share a row.
create table unit_nama (
    id uuid primary key,
    unit_id uuid not null references unit,
    kode varchar(30) not null,
    nama varchar(200) not null,
    berlaku daterange not null constraint unit_nama_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    constraint unit_nama_tumpang_tindih exclude using gist (unit_id with =, berlaku with &&),
    constraint unit_nama_kode_unik exclude using gist (kode with =, berlaku with &&)
);

-- Parent over time (ORG-04).
create table unit_induk (
    id uuid primary key,
    unit_id uuid not null references unit,
    induk_id uuid not null references unit,
    berlaku daterange not null constraint unit_induk_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    constraint unit_induk_bukan_diri check (unit_id <> induk_id),
    constraint unit_induk_tumpang_tindih exclude using gist (unit_id with =, berlaku with &&)
);

create index unit_induk_induk on unit_induk (induk_id);

-- Predecessors after a merge or split (ORG-06b).
create table unit_pendahulu (
    id uuid primary key,
    unit_id uuid not null references unit,
    pendahulu_id uuid not null references unit,
    perubahan_buka uuid not null references perubahan,
    constraint unit_pendahulu_bukan_diri check (unit_id <> pendahulu_id),
    constraint unit_pendahulu_unik unique (unit_id, pendahulu_id)
);

create function tolak(nama_aturan text, pesan text) returns void
    language plpgsql as $$
begin
    raise exception '%', pesan using errcode = 'check_violation', constraint = nama_aturan;
end;
$$;

create function jenis_akar(p_jenis uuid) returns boolean
    language sql stable
    return not exists (select 1 from aturan_induk where jenis_unit_id = p_jenis);

-- Every rule about one unit, run at commit for each unit touched by the transaction.
create function periksa_unit(p_unit uuid) returns void
    language plpgsql as $$
declare
    u unit;
    r record;
begin
    select * into u from unit where id = p_unit;
    if not found then
        return;
    end if;

    -- Names lie within the unit and cover it without gaps.
    if exists (select 1 from unit_nama where unit_id = u.id and not berlaku <@ u.berlaku) then
        perform tolak('unit_nama_di_luar_unit', format('nama unit %s berlaku di luar masa unitnya', u.id));
    end if;
    if (select coalesce(range_agg(berlaku), '{}'::datemultirange) from unit_nama where unit_id = u.id)
            <> multirange(u.berlaku) then
        perform tolak('unit_nama_menutup_unit', format('unit %s tidak bernama pada sebagian masanya', u.id));
    end if;

    -- Parents: within this unit and within the parent, of an allowed type, without gaps unless root.
    -- (A link outside the parent's period is the parent's rule, unit_anak_di_luar_masa, below.)
    for r in select ui.*, p.jenis_unit_id as jenis_induk
             from unit_induk ui join unit p on p.id = ui.induk_id where ui.unit_id = u.id loop
        if not r.berlaku <@ u.berlaku then
            perform tolak('unit_induk_di_luar_masa', format('induk unit %s berlaku di luar masa unit itu', u.id));
        end if;
        if not exists (select 1 from aturan_induk
                       where jenis_unit_id = u.jenis_unit_id and jenis_induk_id = r.jenis_induk) then
            perform tolak('unit_induk_jenis', format('jenis %s tidak boleh berinduk ke jenis %s',
                (select kode from jenis_unit where id = u.jenis_unit_id),
                (select kode from jenis_unit where id = r.jenis_induk)));
        end if;
        if exists (
            with recursive leluhur(id) as (
                select r.induk_id
                union
                select ui2.induk_id from unit_induk ui2 join leluhur l on ui2.unit_id = l.id
                where ui2.berlaku && r.berlaku
            )
            select 1 from leluhur where id = u.id
        ) then
            perform tolak('unit_induk_siklus', format('unit %s menjadi leluhurnya sendiri', u.id));
        end if;
    end loop;

    if jenis_akar(u.jenis_unit_id) then
        if exists (select 1 from unit_induk where unit_id = u.id) then
            perform tolak('unit_akar_berinduk', format('unit akar %s tidak boleh berinduk', u.id));
        end if;
        if exists (select 1 from unit o where o.id <> u.id and jenis_akar(o.jenis_unit_id)
                   and o.berlaku && u.berlaku) then
            perform tolak('unit_akar_tunggal', 'hanya satu unit akar boleh berlaku pada satu tanggal');
        end if;
    elsif (select coalesce(range_agg(berlaku), '{}'::datemultirange) from unit_induk where unit_id = u.id)
            <> multirange(u.berlaku) then
        perform tolak('unit_induk_menutup_unit', format('unit %s tanpa induk pada sebagian masanya', u.id));
    end if;

    -- Links to this unit as parent lie within its period: a child cannot sit under a unit not yet
    -- established, nor stay after it is dissolved (ORG-06a).
    if exists (select 1 from unit_induk where induk_id = u.id and not berlaku <@ u.berlaku) then
        perform tolak('unit_anak_di_luar_masa', format('unit %s menjadi induk di luar masanya (belum berdiri atau sudah bubar)', u.id));
    end if;
end;
$$;

create function periksa_unit_pemicu() returns trigger
    language plpgsql as $$
begin
    if tg_table_name = 'unit' then
        perform periksa_unit(coalesce(new.id, old.id));
    elsif tg_table_name = 'unit_induk' then
        perform periksa_unit(coalesce(new.unit_id, old.unit_id));
        perform periksa_unit(coalesce(new.induk_id, old.induk_id));
        if tg_op = 'UPDATE' then
            perform periksa_unit(old.induk_id);
        end if;
    else
        perform periksa_unit(coalesce(new.unit_id, old.unit_id));
    end if;
    return null;
end;
$$;

create constraint trigger unit_periksa after insert or update on unit
    deferrable initially deferred for each row execute function periksa_unit_pemicu();
create constraint trigger unit_nama_periksa after insert or update or delete on unit_nama
    deferrable initially deferred for each row execute function periksa_unit_pemicu();
create constraint trigger unit_induk_periksa after insert or update or delete on unit_induk
    deferrable initially deferred for each row execute function periksa_unit_pemicu();

-- Name and code of a unit on a date (ORG-19): for other modules showing documents.
create function nama_unit_pada(p_unit uuid, p_tanggal date)
    returns table (kode varchar, nama varchar)
    language sql stable as $$
    select kode, nama from unit_nama where unit_id = p_unit and berlaku @> p_tanggal;
$$;

-- Path from a unit up to the root on a date; kedalaman 0 is the unit itself (ORG-06).
create function jalur_unit(p_unit uuid, p_tanggal date)
    returns table (kedalaman int, unit_id uuid, kode varchar, nama varchar)
    language sql stable as $$
    with recursive naik(kedalaman, unit_id) as (
        select 0, p_unit
        union all
        select n.kedalaman + 1, ui.induk_id
        from naik n join unit_induk ui on ui.unit_id = n.unit_id and ui.berlaku @> p_tanggal
    )
    select n.kedalaman, n.unit_id, un.kode, un.nama
    from naik n join unit_nama un on un.unit_id = n.unit_id and un.berlaku @> p_tanggal
    order by n.kedalaman;
$$;
