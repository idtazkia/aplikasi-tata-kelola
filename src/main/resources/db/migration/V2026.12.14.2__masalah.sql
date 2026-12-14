-- What was decided about a problem in the data (docs/modules/16-discrepancies/design.md). The
-- problems themselves are computed on every visit; only their handling is stored, under a key that
-- names the same problem each time. A problem written down by hand exists only here.
create table penanganan_masalah (
    id uuid primary key,
    kunci text not null constraint penanganan_masalah_kunci_unik unique,
    jenis varchar(20) not null,
    judul text not null constraint penanganan_masalah_judul_isi check (btrim(judul) <> ''),
    uraian text not null constraint penanganan_masalah_uraian_isi check (btrim(uraian) <> ''),
    penanggung_jawab_id uuid references orang,
    tenggat date,
    ditutup_pada timestamptz,
    ditutup_oleh uuid references akun,
    alasan text,
    dokumen text,
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint penanganan_masalah_tugas check ((penanggung_jawab_id is null) = (tenggat is null)),
    constraint penanganan_masalah_tutup check (
        case when ditutup_pada is null then num_nonnulls(ditutup_oleh, alasan, dokumen) = 0
             else ditutup_oleh is not null and btrim(coalesce(alasan, '')) <> '' end)
);

create index penanganan_masalah_penanggung on penanganan_masalah (penanggung_jawab_id) where ditutup_pada is null;

insert into peran_izin (peran, izin, di_menu) values ('admin_organisasi', 'KELOLA_MASALAH', true);
