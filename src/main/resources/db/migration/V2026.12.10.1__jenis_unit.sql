-- Unit types: institusi, fakultas, prodi, ... (filled through the application).
-- Keys follow ADR-0004: a generated UUID identifies the row; the code is an editable unique column.
create table jenis_unit (
    id uuid primary key,
    kode varchar(20) not null,
    nama varchar(100) not null,
    constraint jenis_unit_kode_unik unique (kode)
);
