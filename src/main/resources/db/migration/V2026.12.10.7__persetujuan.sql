-- Approval of change sets (ORG-25a to ORG-25g; design, section 4).

-- Lifecycle with approval. A returned change set goes back to 'draf'; the final approval enacts it.
alter table perubahan drop constraint perubahan_status;
alter table perubahan alter column status type varchar(20);
alter table perubahan
    add constraint perubahan_status
        check (status in ('draf', 'diajukan', 'dalam_persetujuan', 'diberlakukan', 'ditolak', 'ditarik')),
    add column putaran int,
    add column diajukan_oleh uuid references akun,
    add column diajukan_pada timestamptz;
update perubahan set putaran = 0;
alter table perubahan
    alter column putaran set not null,
    add constraint perubahan_putaran_sah check (putaran >= 0),
    -- Only the approval route is submitted; the other routes are enacted by the administrator.
    add constraint perubahan_diajukan_berute
        check (status not in ('diajukan', 'dalam_persetujuan', 'ditolak') or rute = 'persetujuan'),
    add constraint perubahan_diajukan_lengkap
        check ((diajukan_oleh is null) = (diajukan_pada is null)),
    add constraint perubahan_diajukan_tercatat
        check (status not in ('diajukan', 'dalam_persetujuan', 'ditolak') or diajukan_oleh is not null);

-- Routes (ORG-25b): per item kind, optionally per target position, the proposing, considering
-- (Senate), and deciding positions. A period table, changed by the item tetapkan_rute.
create table rute_persetujuan (
    id uuid primary key,
    jenis_item varchar(40) not null,
    jabatan_sasaran uuid references jabatan,
    usul uuid not null references jabatan,
    pertimbangan uuid references jabatan,
    putusan uuid not null references jabatan,
    berlaku daterange not null constraint rute_persetujuan_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    constraint rute_persetujuan_tumpang_tindih
        exclude using gist (jenis_item with =,
                            (coalesce(jabatan_sasaran, '00000000-0000-0000-0000-000000000000'::uuid)) with =,
                            berlaku with &&)
);

-- Steps of one round, written at submission (design: steps are fixed at submission).
create table langkah_persetujuan (
    id uuid primary key,
    perubahan_id uuid not null references perubahan,
    putaran int not null,
    urutan int not null,
    peran varchar(15) not null constraint langkah_peran_sah check (peran in ('usul', 'pertimbangan', 'putusan')),
    jabatan_id uuid not null references jabatan,
    keputusan varchar(15) constraint langkah_keputusan_sah check (keputusan in ('setuju', 'kembalikan', 'tolak')),
    akun_id uuid references akun,
    pemegang_jabatan_id uuid references pemegang_jabatan,
    atas_nama boolean,
    catatan text,
    rujukan text,
    waktu timestamptz,
    constraint langkah_urutan_unik unique (perubahan_id, putaran, urutan),
    constraint langkah_diputuskan_lengkap
        check ((keputusan is null) = (akun_id is null)
           and (keputusan is null) = (pemegang_jabatan_id is null)
           and (keputusan is null) = (atas_nama is null)
           and (keputusan is null) = (waktu is null)),
    -- ORG-25d: return and reject say why.
    constraint catatan_wajib
        check (keputusan not in ('kembalikan', 'tolak') or nullif(btrim(catatan), '') is not null),
    -- ORG-25c and Q9: a Senate step cites the minutes; a step recorded on someone's behalf cites the decree.
    constraint rujukan_wajib
        check (keputusan is null or (peran <> 'pertimbangan' and not atas_nama)
               or nullif(btrim(rujukan), '') is not null)
);

-- ORG-25f: notifications kept in the application until the integration phase.
create table pemberitahuan (
    id uuid primary key,
    orang_id uuid not null references orang,
    waktu timestamptz not null,
    teks text not null,
    perubahan_id uuid references perubahan,
    dibaca_pada timestamptz
);

create index pemberitahuan_belum_dibaca on pemberitahuan (orang_id) where dibaca_pada is null;

do $$
declare
    t text;
begin
    foreach t in array array['rute_persetujuan', 'langkah_persetujuan', 'pemberitahuan']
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

-- Who exercises a position on a date (ORG-25c): its holders who are not recorded absent, and its
-- Plh. Steps are offered to them, and they are notified.
create function pelaksana_jabatan(p_jabatan uuid, p_tanggal date)
    returns table (pemegang_jabatan_id uuid, orang_id uuid, status varchar, sebutan_jabatan text)
    language sql stable as $$
    select p.id,
           p.orang_id,
           p.status,
           case p.status when 'plh' then 'Plh. ' when 'plt' then 'Plt. ' else '' end || jn.nama
    from pemegang_jabatan p
    join jabatan_nama jn on jn.jabatan_id = p.jabatan_id and jn.berlaku @> p_tanggal
    where p.jabatan_id = p_jabatan
      and p.berlaku @> p_tanggal
      and (p.status = 'plh'
           or not exists (select 1 from ketidakhadiran k
                          where k.pemegang_jabatan_id = p.id and k.berlaku @> p_tanggal));
$$;
