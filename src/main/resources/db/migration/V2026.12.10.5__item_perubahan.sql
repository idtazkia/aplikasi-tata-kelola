-- Module 1, part 3: change set status and change items (ORG-21 to ORG-25h).
-- Design: docs/modules/01-organization/design.md.

alter table perubahan
    add column status varchar(20) not null default 'draf'
    constraint perubahan_status check (status in (
        'draf', 'diajukan', 'disetujui', 'diberlakukan', 'dikembalikan', 'ditolak', 'ditarik'
    ));

create table item_perubahan (
    id uuid primary key,
    perubahan_id uuid not null references perubahan,
    urutan int not null,
    jenis varchar(40) not null,
    isi jsonb not null,
    constraint item_perubahan_urutan_unik unique (perubahan_id, urutan)
);

create index item_perubahan_perubahan on item_perubahan (perubahan_id);
