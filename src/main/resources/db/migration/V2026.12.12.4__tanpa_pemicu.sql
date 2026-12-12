-- No triggers (ADR-0003, revised 12 Dec 2026). What each group of triggers did, and what does it now:
--
--   author columns          column defaults on insert; every UPDATE in the code names its author
--   "belongs to the same"   composite foreign keys, below
--   organization over time  organisasi.AturanOrganisasi, at the end of every change set
--   state and immutability  the service that owns the table, with the row locked

-- The tables of Modules 9 and 10, and the list of accreditors, were created without author columns,
-- which ACC-20 asks of every table. The two policy tables hold rows seeded by their migration, which have no author.
do $$
declare
    t text;
begin
    foreach t in array array[
        'rujukan_standar', 'alasan_revisi', 'batas_temuan_standar', 'audit_mutu', 'auditi', 'auditor_auditi', 'butir_periksa',
        'jawaban_periksa', 'temuan_audit', 'penilaian_monev', 'monev', 'survei', 'rtm', 'masukan_rtm', 'putusan_rtm_temuan',
        'masalah_mutu', 'kebijakan_temuan', 'kebijakan_survei',
        'instrumen', 'kriteria_instrumen', 'ambang_peringkat', 'indikator_instrumen', 'butir_instrumen', 'butir_pernyataan',
        'gelombang', 'periode_figur', 'pengajuan', 'tahap_pengajuan', 'isian_butir', 'bukti_butir', 'skor_indikator',
        'temuan_asesmen', 'zona_rujukan', 'lembaga_akreditasi'] loop
        execute format('alter table %1$I
                            add column dibuat_oleh uuid %2$s references akun,
                            add column dibuat_pada timestamptz %2$s,
                            add column diubah_oleh uuid references akun,
                            add column diubah_pada timestamptz',
                       t, case when t like 'kebijakan_%' then '' else 'not null' end);
    end loop;
end $$;

-- Who wrote a row (ACC-20). The application puts the acting account on every connection
-- (SumberDataBerpelaku). Without one the default is null, and the not-null column refuses the row.
do $$
declare
    t text;
begin
    for t in select c.table_name from information_schema.columns c
             where c.table_schema = 'public' and c.column_name = 'dibuat_oleh' loop
        execute format('alter table %I
                            alter column dibuat_oleh set default nullif(current_setting(''tatakelola.akun'', true), '''')::uuid,
                            alter column dibuat_pada set default now()', t);
    end loop;
end $$;

-- A row and the row it refers to have the same owner.
alter table bukti
    add constraint bukti_kegiatan_unik unique (id, kegiatan_id),
    add constraint bukti_ganti_kegiatan_lain foreign key (menggantikan_id, kegiatan_id) references bukti (id, kegiatan_id);
alter table akreditasi
    add constraint akreditasi_unit_unik unique (id, unit_id),
    add constraint akreditasi_menggantikan_lain foreign key (menggantikan_id, unit_id) references akreditasi (id, unit_id);
alter table pengajuan_prodi
    add constraint pengajuan_prodi_program_unik unique (id, program_id);
alter table tahap_program
    add constraint tahap_pengajuan_lain foreign key (pengajuan_id, program_id) references pengajuan_prodi (id, program_id);
alter table versi_rencana
    add constraint versi_rencana_rencana_unik unique (id, rencana_id);
alter table turunan
    add constraint turunan_versi_sah foreign key (versi_dikonfirmasi_id, atas_rencana_id) references versi_rencana (id, rencana_id);

-- Dropping a trigger function with cascade drops its triggers.
drop function
    catat_pelaku(), jejak_tetap(), jaga_nomor(), jaga_keputusan(), jaga_bagian_keputusan(), jaga_pembaca_keputusan(),
    jaga_bukti(), jaga_tahap_program(), jaga_akreditasi(), jaga_bubar_prodi(), jaga_instrumen(),
    periksa_turunan(), periksa_dasar_renop(), periksa_penugasan_fungsi(),
    periksa_unit_pemicu(), periksa_jabatan_pemicu(), periksa_kepala_unit_pemicu(), periksa_badan_pemicu(),
    periksa_unit_program_pemicu()
    cascade;
drop function periksa_unit(uuid), periksa_jabatan(uuid), periksa_kepala_unit(uuid), periksa_badan(uuid),
    periksa_unit_program(uuid);
drop function tolak(text, text);
drop function jenis_akar(uuid);
