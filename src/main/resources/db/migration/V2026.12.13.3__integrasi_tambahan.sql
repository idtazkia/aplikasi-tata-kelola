-- Additions to the API for other applications (docs/modules/11-integration/design.md, sections 2 and 5).

-- A decree that takes effect on the date it is set: no date while it is a draft, then the date set.
alter table keputusan add column berlaku_sejak_ditetapkan boolean not null default false;
alter table keputusan alter column berlaku_sejak_ditetapkan drop default;
alter table keputusan
    add constraint keputusan_berlaku_sejak_ditetapkan check (
        not berlaku_sejak_ditetapkan or tanggal_berlaku is not distinct from tanggal_ditetapkan),
    add constraint keputusan_tanggal_berlaku_ada check (berlaku_sejak_ditetapkan or tanggal_berlaku is not null);

-- Tawqi's public page of the document; it answers from the signature on. Null for rounds sent before
-- this column and for rounds Tawqi has not accepted.
alter table pengajuan_tawqi add column url_verifikasi varchar(1000);
