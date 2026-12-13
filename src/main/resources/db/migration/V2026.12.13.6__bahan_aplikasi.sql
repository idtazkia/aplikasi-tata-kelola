-- Module 14, step 3: applications that read interview material (docs/modules/14-reference-data/design.md, section 5).

-- No application registered so far may read it; each registration states it from now on.
alter table aplikasi add column baca_bahan boolean;
update aplikasi set baca_bahan = false;
alter table aplikasi alter column baca_bahan set not null;

alter table peristiwa_aplikasi drop constraint peristiwa_sah;
alter table peristiwa_aplikasi add constraint peristiwa_sah
    check (peristiwa in ('naskah.ditandatangani', 'naskah.ditolak', 'naskah.dicabut', 'organisasi.berubah',
                         'bahan-wawancara.terbit', 'bahan-wawancara.diganti', 'bahan-wawancara.ditarik'));
-- Only the events of a document belong to a request.
alter table peristiwa_aplikasi drop constraint peristiwa_naskah_berpermintaan;
alter table peristiwa_aplikasi add constraint peristiwa_naskah_berpermintaan
    check ((peristiwa like 'naskah.%') = (permintaan_id is not null));
