-- Module 1, part 2: positions over time, persons, holdings, absences, acting policy, corrections.
-- Design: docs/modules/01-organization/design.md. Requirements: ORG-07 to ORG-15, ORG-27.
--
-- As in part 1, rules over several rows are one deferred function per position (periksa_jabatan),
-- run at commit for every position touched, directly or through its unit, superior, holders,
-- or their persons.

-- Identity of a position and its overall validity (established, abolished: ORG-07b).
-- kode_tawqi: the position's code in the signing application; Tawqi never changes or reuses it.
create table jabatan (
    id uuid primary key,
    berlaku daterange not null constraint jabatan_berlaku_sah check (periode_sah(berlaku)),
    kode_tawqi varchar(50) constraint jabatan_kode_tawqi_unik unique
);

create table jabatan_nama (
    id uuid primary key,
    jabatan_id uuid not null references jabatan,
    kode varchar(30) not null,
    nama varchar(200) not null,
    berlaku daterange not null constraint jabatan_nama_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    constraint jabatan_nama_tumpang_tindih exclude using gist (jabatan_id with =, berlaku with &&),
    constraint jabatan_nama_kode_unik exclude using gist (kode with =, berlaku with &&)
);

-- The unit a position belongs to, over time (ORG-07a).
create table jabatan_unit (
    id uuid primary key,
    jabatan_id uuid not null references jabatan,
    unit_id uuid not null references unit,
    berlaku daterange not null constraint jabatan_unit_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    constraint jabatan_unit_tumpang_tindih exclude using gist (jabatan_id with =, berlaku with &&)
);

create index jabatan_unit_unit on jabatan_unit (unit_id);

-- Reporting line, over time (ORG-08): a relation between positions, separate from the unit tree.
create table garis_lapor (
    id uuid primary key,
    jabatan_id uuid not null references jabatan,
    atasan_id uuid not null references jabatan,
    berlaku daterange not null constraint garis_lapor_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    constraint garis_lapor_bukan_diri check (jabatan_id <> atasan_id),
    constraint garis_lapor_tumpang_tindih exclude using gist (jabatan_id with =, berlaku with &&)
);

create index garis_lapor_atasan on garis_lapor (atasan_id);

-- Person: the minimal employee record (ORG-10), or an external person such as the Foundation's
-- personnel (ORG-10a). Name and contact details are corrected, not versioned; titles keep history.
create table orang (
    id uuid primary key,
    jenis varchar(10) not null constraint orang_jenis check (jenis in ('pegawai', 'eksternal')),
    nama varchar(200) not null,
    email varchar(254) not null
        constraint orang_email_unik unique
        constraint orang_email_huruf_kecil check (email = lower(email)),
    ponsel varchar(20) not null,
    nip varchar(30) constraint orang_nip_unik unique,
    nidn varchar(10)
        constraint orang_nidn_unik unique
        constraint orang_nidn_format check (nidn ~ '^[0-9]{10}$'),
    constraint orang_pegawai_nip check (jenis <> 'pegawai' or nip is not null),
    constraint orang_eksternal_tanpa_nip check (jenis <> 'eksternal' or (nip is null and nidn is null))
);

-- Academic titles over time (design D1): printed in signature blocks as of the document's date.
create table orang_gelar (
    id uuid primary key,
    orang_id uuid not null references orang,
    gelar_depan varchar(50),
    gelar_belakang varchar(100),
    berlaku daterange not null constraint orang_gelar_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    constraint orang_gelar_tumpang_tindih exclude using gist (orang_id with =, berlaku with &&)
);

-- Holding (ORG-11, ORG-12, ORG-12a): definitive and Plt exclude each other; Plh only other Plh.
create table pemegang_jabatan (
    id uuid primary key,
    jabatan_id uuid not null references jabatan,
    orang_id uuid not null references orang,
    status varchar(10) not null constraint pemegang_status check (status in ('definitif', 'plt', 'plh')),
    berlaku daterange not null constraint pemegang_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    constraint pemegang_definitif_tunggal exclude using gist (jabatan_id with =, berlaku with &&)
        where (status <> 'plh'),
    constraint pemegang_plh_tunggal exclude using gist (jabatan_id with =, berlaku with &&)
        where (status = 'plh')
);

create index pemegang_jabatan_orang on pemegang_jabatan (orang_id);

-- Absence of a holder (ORG-12b): the holder stays in office; a Plh may stand in.
create table ketidakhadiran (
    id uuid primary key,
    pemegang_jabatan_id uuid not null references pemegang_jabatan,
    berlaku daterange not null constraint ketidakhadiran_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    constraint ketidakhadiran_tumpang_tindih exclude using gist (pemegang_jabatan_id with =, berlaku with &&)
);

-- Acting policy (ORG-12c, ORG-12f). Document-type rules arrive with the Register module (design D4).
create table kebijakan_pelaksana (
    id uuid primary key,
    batas_hari_plh int not null constraint kebijakan_batas_hari_plh_positif check (batas_hari_plh > 0),
    berlaku daterange not null constraint kebijakan_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    constraint kebijakan_pelaksana_tumpang_tindih exclude using gist (berlaku with &&)
);

-- Correction log (ORG-27): an update made in place, with the value before and after and a reason.
-- Who corrected is added with the Access module.
create table koreksi (
    id uuid primary key,
    tabel varchar(63) not null,
    baris_id uuid not null,
    kolom varchar(63) not null,
    nilai_lama text,
    nilai_baru text,
    alasan text not null constraint koreksi_alasan_isi check (btrim(alasan) <> ''),
    waktu timestamptz not null
);

create function periksa_jabatan(p_jabatan uuid) returns void
    language plpgsql as $$
declare
    j jabatan;
    r record;
begin
    select * into j from jabatan where id = p_jabatan;
    if not found then
        return;
    end if;

    -- Names lie within the position and cover it.
    if exists (select 1 from jabatan_nama where jabatan_id = j.id and not berlaku <@ j.berlaku) then
        perform tolak('jabatan_nama_di_luar_jabatan', format('nama jabatan %s berlaku di luar masa jabatannya', j.id));
    end if;
    if (select coalesce(range_agg(berlaku), '{}'::datemultirange) from jabatan_nama where jabatan_id = j.id)
            <> multirange(j.berlaku) then
        perform tolak('jabatan_nama_menutup_jabatan', format('jabatan %s tidak bernama pada sebagian masanya', j.id));
    end if;

    -- Unit links lie within the position and within the unit, and cover the position.
    for r in select ju.berlaku, u.berlaku as berlaku_unit
             from jabatan_unit ju join unit u on u.id = ju.unit_id where ju.jabatan_id = j.id loop
        if not r.berlaku <@ j.berlaku then
            perform tolak('jabatan_unit_di_luar_jabatan', format('unit jabatan %s berlaku di luar masa jabatannya', j.id));
        end if;
        if not r.berlaku <@ r.berlaku_unit then
            perform tolak('jabatan_unit_di_luar_unit', format('jabatan %s melekat pada unit di luar masa unit itu', j.id));
        end if;
    end loop;
    if (select coalesce(range_agg(berlaku), '{}'::datemultirange) from jabatan_unit where jabatan_id = j.id)
            <> multirange(j.berlaku) then
        perform tolak('jabatan_unit_menutup_jabatan', format('jabatan %s tanpa unit pada sebagian masanya', j.id));
    end if;

    -- Reporting lines lie within the position and its superior; no position reports to itself.
    for r in select gl.*, a.berlaku as berlaku_atasan
             from garis_lapor gl join jabatan a on a.id = gl.atasan_id where gl.jabatan_id = j.id loop
        if not (r.berlaku <@ j.berlaku and r.berlaku <@ r.berlaku_atasan) then
            perform tolak('garis_lapor_di_luar_masa', format('garis lapor jabatan %s di luar masa jabatan atau atasannya', j.id));
        end if;
        if exists (
            with recursive atas(id) as (
                select r.atasan_id
                union
                select gl2.atasan_id from garis_lapor gl2 join atas a on gl2.jabatan_id = a.id
                where gl2.berlaku && r.berlaku
            )
            select 1 from atas where id = j.id
        ) then
            perform tolak('garis_lapor_siklus', format('jabatan %s melapor kepada dirinya sendiri', j.id));
        end if;
    end loop;

    -- Holdings lie within the position (ORG-14); a signing position is held by employees (ORG-10b).
    if exists (select 1 from pemegang_jabatan where jabatan_id = j.id and not berlaku <@ j.berlaku) then
        perform tolak('pemegang_di_luar_jabatan', format('pemegang jabatan %s di luar masa jabatannya', j.id));
    end if;
    if j.kode_tawqi is not null and exists (
            select 1 from pemegang_jabatan p join orang o on o.id = p.orang_id
            where p.jabatan_id = j.id and o.jenis <> 'pegawai') then
        perform tolak('pemegang_tawqi_bukan_pegawai', format('jabatan penanda tangan %s hanya untuk pegawai', j.id));
    end if;

    -- Absences lie within their holding; a Plh lies within absences of the position's holder.
    if exists (select 1 from ketidakhadiran k join pemegang_jabatan p on p.id = k.pemegang_jabatan_id
               where p.jabatan_id = j.id and not k.berlaku <@ p.berlaku) then
        perform tolak('ketidakhadiran_di_luar_pemegang', format('ketidakhadiran pemegang jabatan %s di luar masa jabatannya', j.id));
    end if;
    if exists (
        select 1 from pemegang_jabatan plh
        where plh.jabatan_id = j.id and plh.status = 'plh'
          and not coalesce((select range_agg(k.berlaku)
                            from ketidakhadiran k join pemegang_jabatan p on p.id = k.pemegang_jabatan_id
                            where p.jabatan_id = j.id and p.status <> 'plh'), '{}'::datemultirange)
                  @> plh.berlaku
    ) then
        perform tolak('plh_tanpa_ketidakhadiran', format('Plh jabatan %s berlaku di luar ketidakhadiran pemegangnya', j.id));
    end if;
end;
$$;

create function periksa_jabatan_pemicu() returns trigger
    language plpgsql as $$
declare
    baris record := coalesce(new, old);
    id_jabatan uuid;
begin
    case tg_table_name
        when 'jabatan' then
            perform periksa_jabatan(baris.id);
            -- Positions reporting to this one check their lines against its new period.
            for id_jabatan in select jabatan_id from garis_lapor where atasan_id = baris.id loop
                perform periksa_jabatan(id_jabatan);
            end loop;
        when 'garis_lapor' then
            perform periksa_jabatan(baris.jabatan_id);
        when 'ketidakhadiran' then
            perform periksa_jabatan((select jabatan_id from pemegang_jabatan where id = baris.pemegang_jabatan_id));
        when 'unit' then
            for id_jabatan in select jabatan_id from jabatan_unit where unit_id = baris.id loop
                perform periksa_jabatan(id_jabatan);
            end loop;
        when 'orang' then
            for id_jabatan in select jabatan_id from pemegang_jabatan where orang_id = baris.id loop
                perform periksa_jabatan(id_jabatan);
            end loop;
        else
            perform periksa_jabatan(baris.jabatan_id);
    end case;
    -- A row moved to another position leaves the old one to be checked too.
    if tg_op = 'UPDATE' and tg_table_name in ('jabatan_nama', 'jabatan_unit', 'garis_lapor', 'pemegang_jabatan') then
        if old.jabatan_id <> new.jabatan_id then
            perform periksa_jabatan(old.jabatan_id);
        end if;
    end if;
    return null;
end;
$$;

create constraint trigger jabatan_periksa after insert or update on jabatan
    deferrable initially deferred for each row execute function periksa_jabatan_pemicu();
create constraint trigger jabatan_nama_periksa after insert or update or delete on jabatan_nama
    deferrable initially deferred for each row execute function periksa_jabatan_pemicu();
create constraint trigger jabatan_unit_periksa after insert or update or delete on jabatan_unit
    deferrable initially deferred for each row execute function periksa_jabatan_pemicu();
create constraint trigger garis_lapor_periksa after insert or update or delete on garis_lapor
    deferrable initially deferred for each row execute function periksa_jabatan_pemicu();
create constraint trigger pemegang_jabatan_periksa after insert or update or delete on pemegang_jabatan
    deferrable initially deferred for each row execute function periksa_jabatan_pemicu();
create constraint trigger ketidakhadiran_periksa after insert or update or delete on ketidakhadiran
    deferrable initially deferred for each row execute function periksa_jabatan_pemicu();
create constraint trigger unit_jabatan_periksa after update on unit
    deferrable initially deferred for each row execute function periksa_jabatan_pemicu();
create constraint trigger orang_jabatan_periksa after update on orang
    deferrable initially deferred for each row execute function periksa_jabatan_pemicu();

-- Code and name of a position on a date (ORG-19).
create function nama_jabatan_pada(p_jabatan uuid, p_tanggal date)
    returns table (kode varchar, nama varchar)
    language sql stable as $$
    select kode, nama from jabatan_nama where jabatan_id = p_jabatan and berlaku @> p_tanggal;
$$;

-- Holders of a position on a date (ORG-16), as printed: name with the titles of that date, and
-- the position's title of that date, prefixed for an acting holder (ORG-12e).
create function pemegang_jabatan_pada(p_jabatan uuid, p_tanggal date)
    returns table (orang_id uuid, status varchar, nama_lengkap text, sebutan_jabatan text)
    language sql stable as $$
    select o.id,
           p.status,
           concat_ws(', ', concat_ws(' ', g.gelar_depan, o.nama), nullif(g.gelar_belakang, '')),
           case p.status when 'plh' then 'Plh. ' when 'plt' then 'Plt. ' else '' end || jn.nama
    from pemegang_jabatan p
    join orang o on o.id = p.orang_id
    join jabatan_nama jn on jn.jabatan_id = p.jabatan_id and jn.berlaku @> p_tanggal
    left join orang_gelar g on g.orang_id = o.id and g.berlaku @> p_tanggal
    where p.jabatan_id = p_jabatan and p.berlaku @> p_tanggal
    order by p.status;
$$;
