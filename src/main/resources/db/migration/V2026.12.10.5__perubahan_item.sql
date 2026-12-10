-- Change set lifecycle and items (ORG-21 to ORG-25); data that two test scenarios showed missing.

-- Lifecycle. Approval states (diajukan, dalam_persetujuan, disetujui, ditolak) arrive with the
-- approval steps, after the Access module.
alter table perubahan
    add column status varchar(15) not null
        constraint perubahan_status check (status in ('draf', 'diberlakukan', 'ditarik')),
    add column waktu_diberlakukan timestamptz,
    add constraint perubahan_waktu_diberlakukan
        check ((status = 'diberlakukan') = (waktu_diberlakukan is not null));

-- Items as instructions (design, "Drafts do not touch facts"): one record per item, as JSON,
-- applied to the fact tables only when the change set is previewed or enacted.
create table item_perubahan (
    id uuid primary key,
    perubahan_id uuid not null references perubahan,
    urutan int not null,
    jenis varchar(40) not null,
    isi jsonb not null,
    constraint item_perubahan_urutan_unik unique (perubahan_id, urutan)
);

-- Scenario TS-25 (term limits, ORG-15): which positions the limit applies to, and how many
-- consecutive terms. Null: the statute sets no limit for the position.
alter table jabatan
    add column periode_maks int constraint jabatan_periode_maks_positif check (periode_maks > 0);

-- Scenario TS-26 (ORG-12b): the order in which positions stand in as Plh, e.g. the statute's
-- Wakil Ketua I, then Wakil Ketua II, for the Ketua. Changed through change sets.
create table urutan_plh (
    id uuid primary key,
    jabatan_id uuid not null references jabatan,
    urutan int not null,
    pengganti_id uuid not null references jabatan,
    berlaku daterange not null constraint urutan_plh_berlaku_sah check (periode_sah(berlaku)),
    perubahan_buka uuid not null references perubahan,
    perubahan_tutup uuid references perubahan,
    constraint urutan_plh_bukan_diri check (jabatan_id <> pengganti_id),
    constraint urutan_plh_tumpang_tindih
        exclude using gist (jabatan_id with =, urutan with =, berlaku with &&)
);
