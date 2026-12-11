-- A program may change stage twice on one day (refused, then resubmitted the same day): the order
-- of changes is kept by their insertion time and the order rules of jaga_tahap_program, not by a
-- unique date per stage.
alter table tahap_program drop constraint tahap_tanggal_unik;
