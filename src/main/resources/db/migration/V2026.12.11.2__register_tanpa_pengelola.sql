-- Register review R5: the application goes live after the integration phase and holds every
-- register; no other system numbers documents, so register managers and recorded numbers go.
-- Numbers issued before go-live are imported (asal impor). A 'dicatat' row fails the new check.

drop table pengelola_register;

alter table nomor drop constraint nomor_asal_sah;
alter table nomor add constraint nomor_asal_sah check (asal in ('dialokasikan', 'impor'));
