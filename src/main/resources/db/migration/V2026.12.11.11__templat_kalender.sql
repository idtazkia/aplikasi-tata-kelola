-- Module 7: the academic calendar is an internal document with its own template (design A2).
-- Module 5 limited templates to its four; V2026.12.11.10 added the template without widening this.
alter table jenis_artefak drop constraint jenis_artefak_naskah_sah;
alter table jenis_artefak add constraint jenis_artefak_naskah_sah
    check (naskah in ('undangan', 'surat_tugas', 'berita_acara', 'notulen', 'kalender_akademik'));
