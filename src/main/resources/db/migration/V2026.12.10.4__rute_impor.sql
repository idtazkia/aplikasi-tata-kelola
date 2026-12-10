-- Route for history imported at go-live (ORG-25h, review R17): enacted without approval steps,
-- since the approval happened outside this application, and kept apart from the record-only route
-- so that imported history can be told from facts entered afterwards.
--
-- A new migration rather than an edit of V2026.12.10.2: that one is already pushed, and any
-- database it ran on records its checksum; Flyway refuses to start when an applied migration changes.
alter table perubahan drop constraint perubahan_rute;
alter table perubahan add constraint perubahan_rute check (rute in ('persetujuan', 'catat_saja', 'impor'));
