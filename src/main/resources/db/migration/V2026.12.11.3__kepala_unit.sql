-- Head of a unit (ORG-07d, added by Module 5 review R7): one dated fact per unit, set by change
-- set, never derived from reporting lines (docs/modules/05-activities/design.md, section 5).

create table kepala_unit (
    id uuid primary key,
    unit_id uuid not null references unit,
    jabatan_id uuid not null references jabatan,
    berlaku daterange not null constraint kepala_unit_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint kepala_unit_tunggal exclude using gist (unit_id with =, berlaku with &&)
);

create index kepala_unit_jabatan on kepala_unit (jabatan_id);

create trigger kepala_unit_catat_pelaku before insert or update on kepala_unit
    for each row execute function catat_pelaku();

-- The head position belongs to the unit for the whole period (ORG-07a), and lies within the
-- unit's own period. Checked at commit, so a change set may move a position and name a new head
-- in the same transaction.
create function periksa_kepala_unit(p_unit uuid) returns void
    language plpgsql as $$
declare
    r record;
begin
    for r in select * from kepala_unit where unit_id = p_unit loop
        if not r.berlaku <@ (select berlaku from unit where id = r.unit_id) then
            perform tolak('kepala_unit_di_luar_masa', format('kepala unit %s berlaku di luar masa unitnya', r.unit_id));
        end if;
        if not multirange(r.berlaku) <@ (select coalesce(range_agg(ju.berlaku), '{}'::datemultirange)
                                         from jabatan_unit ju
                                         where ju.jabatan_id = r.jabatan_id and ju.unit_id = r.unit_id) then
            perform tolak('kepala_unit_jabatan_lain',
                format('jabatan %s bukan jabatan unit %s sepanjang masa kepemimpinannya', r.jabatan_id, r.unit_id));
        end if;
    end loop;
end;
$$;

create function periksa_kepala_unit_pemicu() returns trigger
    language plpgsql as $$
begin
    if tg_table_name = 'kepala_unit' then
        perform periksa_kepala_unit(coalesce(new.unit_id, old.unit_id));
    elsif tg_table_name = 'jabatan_unit' then
        perform periksa_kepala_unit(coalesce(new.unit_id, old.unit_id));
        if tg_op = 'UPDATE' then
            perform periksa_kepala_unit(old.unit_id);
        end if;
    else
        perform periksa_kepala_unit(coalesce(new.id, old.id));
    end if;
    return null;
end;
$$;

create constraint trigger kepala_unit_periksa after insert or update or delete on kepala_unit
    deferrable initially deferred for each row execute function periksa_kepala_unit_pemicu();
create constraint trigger jabatan_unit_periksa_kepala after insert or update or delete on jabatan_unit
    deferrable initially deferred for each row execute function periksa_kepala_unit_pemicu();
create constraint trigger unit_periksa_kepala after update on unit
    deferrable initially deferred for each row execute function periksa_kepala_unit_pemicu();

-- The head position of a unit on a date; no row when none is recorded.
create function kepala_unit_pada(p_unit uuid, p_tanggal date)
    returns uuid
    language sql stable as $$
    select jabatan_id from kepala_unit where unit_id = p_unit and berlaku @> p_tanggal;
$$;
