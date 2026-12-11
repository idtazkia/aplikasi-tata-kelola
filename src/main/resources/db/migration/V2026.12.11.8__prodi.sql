-- Module 6: Study programs (docs/modules/06-study-programs/design.md). A program is recorded
-- from its proposal to its closure; its stage is stored as dated changes, each resting on its
-- document (A1); it becomes a unit of the tree through a Module 1 change set from the permit's
-- effective date (A2); accreditation belongs to the unit, the program's or the institution's (A5).

create table program_studi (
    id uuid primary key,
    jenjang varchar(10) not null constraint program_jenjang_sah check (jenjang in ('D3', 'D4', 'S1', 'S2', 'S3', 'profesi')),
    asal varchar(12) not null constraint program_asal_sah check (asal in ('usulan', 'terpasang', 'pindahan')),
    unit_id uuid constraint program_unit_unik unique references unit,
    rencana_induk varchar(200),
    kegiatan_usulan_id uuid references kegiatan,
    diputuskan date,
    dasar_keputusan text,
    kode_pddikti varchar(20) constraint program_kode_pddikti_unik unique,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint program_usulan_berdosir check (asal <> 'usulan' or kegiatan_usulan_id is not null),
    constraint program_keputusan_lengkap check ((diputuskan is null) = (dasar_keputusan is null))
);

create trigger program_studi_catat_pelaku before insert or update on program_studi
    for each row execute function catat_pelaku();

-- Name, degree title, and cluster over time (PRG-03). From the permit on the unit's name in
-- Module 1 is the program's name; this table keeps what Module 1 does not hold.
create table nama_program (
    id uuid primary key,
    program_id uuid not null references program_studi,
    nama varchar(200) not null constraint nama_program_isi check (btrim(nama) <> ''),
    gelar varchar(30) not null,
    rumpun varchar(100) not null,
    berlaku daterange not null constraint nama_program_berlaku_sah check (periode_sah(berlaku)),
    keputusan_id uuid references keputusan,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint nama_program_tunggal exclude using gist (program_id with =, berlaku with &&)
);

create trigger nama_program_catat_pelaku before insert or update on nama_program
    for each row execute function catat_pelaku();

-- Submissions to a ministry portal (PRG-20) and the revisions requested (PRG-21).
create table pengajuan_prodi (
    id uuid primary key,
    program_id uuid not null references program_studi,
    portal varchar(20) not null constraint pengajuan_prodi_portal_sah check (portal in ('siaga')),
    id_portal varchar(50) not null,
    diajukan date not null,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint pengajuan_prodi_portal_unik unique (portal, id_portal)
);

create trigger pengajuan_prodi_catat_pelaku before insert or update on pengajuan_prodi
    for each row execute function catat_pelaku();

create table revisi_pengajuan (
    id uuid primary key,
    pengajuan_id uuid not null references pengajuan_prodi,
    diterima date not null,
    permintaan text not null constraint revisi_permintaan_isi check (btrim(permintaan) <> ''),
    tenggat date not null,
    dijawab date,
    jawaban text,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint revisi_tenggat_sah check (tenggat >= diterima),
    constraint revisi_jawaban_lengkap check ((dijawab is null) = (jawaban is null) and (dijawab is null or dijawab >= diterima))
);

create trigger revisi_pengajuan_catat_pelaku before insert or update on revisi_pengajuan
    for each row execute function catat_pelaku();

-- The stage as dated changes, each resting on its document (A1).
create table tahap_program (
    id uuid primary key,
    program_id uuid not null references program_studi,
    tahap varchar(12) not null constraint tahap_sah
        check (tahap in ('usulan', 'diajukan', 'ditolak', 'beroperasi', 'penutupan', 'ditutup')),
    mulai date not null,
    keputusan_id uuid references keputusan,
    naskah_masuk_id uuid references naskah_masuk,
    pengajuan_id uuid references pengajuan_prodi,
    catatan text,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint tahap_dokumen check (case tahap
        when 'usulan' then num_nonnulls(keputusan_id, naskah_masuk_id, pengajuan_id) = 0
        when 'diajukan' then pengajuan_id is not null and keputusan_id is null and naskah_masuk_id is null
        when 'ditolak' then naskah_masuk_id is not null and keputusan_id is null and pengajuan_id is null
        else keputusan_id is not null and naskah_masuk_id is null and pengajuan_id is null end),
    constraint tahap_tanggal_unik unique (program_id, mulai, tahap)
);

create index tahap_program_program on tahap_program (program_id, mulai);

create trigger tahap_program_catat_pelaku before insert or update on tahap_program
    for each row execute function catat_pelaku();

-- Stage changes are appended, never edited or removed.
create function jaga_tahap_program() returns trigger
    language plpgsql as $$
declare
    akhir tahap_program;
    k record;
begin
    if tg_op in ('UPDATE', 'DELETE') then
        perform tolak('tahap_tidak_diubah', 'perubahan tahap program studi tidak diubah atau dihapus');
    end if;
    select * into akhir from tahap_program where program_id = new.program_id order by mulai desc, dibuat_pada desc limit 1;
    if akhir.id is null then
        if new.tahap not in ('usulan', 'beroperasi') then
            perform tolak('tahap_urutan', format('program %s dimulai dari usulan, atau beroperasi bila sudah ada', new.program_id));
        end if;
    else
        if new.mulai < akhir.mulai then
            perform tolak('tahap_tanggal_mundur', format('tahap %s pada %s mendahului tahap terakhir pada %s', new.tahap, new.mulai, akhir.mulai));
        end if;
        if not (akhir.tahap, new.tahap) in (('usulan', 'diajukan'), ('diajukan', 'beroperasi'), ('diajukan', 'ditolak'),
                                             ('ditolak', 'diajukan'), ('beroperasi', 'penutupan'), ('penutupan', 'ditutup')) then
            perform tolak('tahap_urutan', format('dari %s tidak dapat ke %s', akhir.tahap, new.tahap));
        end if;
    end if;
    -- A permit or a closure takes effect on its decree's date; a program closes (ditutup) when its
    -- last student has left, later than the closure decree it rests on.
    if new.keputusan_id is not null and new.tahap in ('beroperasi', 'penutupan') then
        select tanggal_berlaku into k from keputusan where id = new.keputusan_id;
        if k.tanggal_berlaku is null or k.tanggal_berlaku <> new.mulai then
            perform tolak('tahap_tanggal_keputusan',
                format('tahap %s mulai %s, sedangkan keputusannya berlaku %s', new.tahap, new.mulai, k.tanggal_berlaku));
        end if;
    end if;
    if new.pengajuan_id is not null
       and not exists (select 1 from pengajuan_prodi where id = new.pengajuan_id and program_id = new.program_id) then
        perform tolak('tahap_pengajuan_lain', 'pengajuan itu milik program studi lain');
    end if;
    return new;
end;
$$;

create trigger tahap_program_jaga before insert or update or delete on tahap_program
    for each row execute function jaga_tahap_program();

-- The unit and the stage stay in step (A2): an operating program has its unit, of type prodi,
-- founded on the date it starts operating; a closed one has its unit dissolved by then. Checked
-- at commit, so the unit's change set and the stage change may be made together.
create function periksa_unit_program(p_program uuid) returns void
    language plpgsql as $$
declare
    p program_studi;
    t tahap_program;
    u record;
begin
    select * into p from program_studi where id = p_program;
    for t in select * from tahap_program where program_id = p_program and tahap in ('beroperasi', 'ditutup') loop
        if p.unit_id is null then
            perform tolak('program_tanpa_unit', format('program %s %s tanpa unit', p_program, t.tahap));
        end if;
        select un.berlaku, ju.kode as jenis into u
        from unit un join jenis_unit ju on ju.id = un.jenis_unit_id where un.id = p.unit_id;
        if u.jenis <> 'prodi' then
            perform tolak('program_unit_bukan_prodi', format('unit %s bukan program studi', p.unit_id));
        end if;
        if t.tahap = 'beroperasi' and lower(u.berlaku) <> t.mulai then
            perform tolak('program_unit_tanggal_izin',
                format('unit %s didirikan %s, sedangkan program beroperasi sejak %s', p.unit_id, lower(u.berlaku), t.mulai));
        end if;
        if t.tahap = 'ditutup' and (upper(u.berlaku) is null or upper(u.berlaku) > t.mulai) then
            perform tolak('program_unit_belum_bubar', format('unit %s belum dibubarkan pada %s', p.unit_id, t.mulai));
        end if;
    end loop;
end;
$$;

create function periksa_unit_program_pemicu() returns trigger
    language plpgsql as $$
begin
    if tg_table_name = 'program_studi' then
        perform periksa_unit_program(new.id);
    elsif tg_table_name = 'tahap_program' then
        perform periksa_unit_program(new.program_id);
    else
        perform periksa_unit_program(p.id) from program_studi p where p.unit_id = new.id;
    end if;
    return null;
end;
$$;

create constraint trigger program_studi_periksa_unit after insert or update on program_studi
    deferrable initially deferred for each row execute function periksa_unit_program_pemicu();
create constraint trigger tahap_program_periksa_unit after insert on tahap_program
    deferrable initially deferred for each row execute function periksa_unit_program_pemicu();
create constraint trigger unit_periksa_program after update on unit
    deferrable initially deferred for each row execute function periksa_unit_program_pemicu();

-- The stage of a program on a date: the latest change by then; null before the first.
create function tahap_pada(p_program uuid, p_tanggal date)
    returns varchar
    language sql stable as $$
    select tahap from tahap_program where program_id = p_program and mulai <= p_tanggal
    order by mulai desc, dibuat_pada desc limit 1;
$$;

create table kurikulum_rujukan (
    id uuid primary key,
    program_id uuid not null references program_studi,
    jalur text not null,
    tag varchar(100) not null,
    dicatat date not null,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

create trigger kurikulum_rujukan_catat_pelaku before insert or update on kurikulum_rujukan
    for each row execute function catat_pelaku();

create table dosen_usulan (
    program_id uuid not null references program_studi,
    orang_id uuid not null references orang,
    peran varchar(100) not null,
    keterangan text,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    primary key (program_id, orang_id)
);

create trigger dosen_usulan_catat_pelaku before insert or update on dosen_usulan
    for each row execute function catat_pelaku();

-- Accreditation (A5): on the unit, the program's or the institution's.
create table lembaga_akreditasi (
    kode varchar(30) primary key constraint lembaga_kode_sah check (kode ~ '^[a-z_]+$'),
    nama varchar(200) not null,
    berlaku daterange not null constraint lembaga_berlaku_sah check (periode_sah(berlaku))
);

create table akreditasi (
    id uuid primary key,
    unit_id uuid not null references unit,
    lembaga varchar(30) not null references lembaga_akreditasi,
    nomor varchar(200) not null,
    peringkat varchar(100) not null constraint akreditasi_peringkat_isi check (btrim(peringkat) <> ''),
    berlaku daterange not null constraint akreditasi_berlaku_sah check (periode_sah(berlaku) and not upper_inf(berlaku)),
    keputusan_id uuid not null references keputusan,
    menggantikan_id uuid constraint akreditasi_menggantikan_unik unique references akreditasi,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint akreditasi_nomor_unik unique (lembaga, nomor),
    constraint akreditasi_bukan_diri check (menggantikan_id is null or menggantikan_id <> id)
);

create trigger akreditasi_catat_pelaku before insert or update on akreditasi
    for each row execute function catat_pelaku();

-- Only the institution or a program's unit is accredited; a replaced decision is of the same unit.
create function jaga_akreditasi() returns trigger
    language plpgsql as $$
begin
    if not exists (select 1 from unit u join jenis_unit j on j.id = u.jenis_unit_id
                   where u.id = new.unit_id and j.kode in ('institusi', 'prodi')) then
        perform tolak('akreditasi_bukan_prodi_atau_institusi', format('unit %s bukan program studi atau institusi', new.unit_id));
    end if;
    if new.menggantikan_id is not null
       and not exists (select 1 from akreditasi where id = new.menggantikan_id and unit_id = new.unit_id) then
        perform tolak('akreditasi_menggantikan_lain', 'keputusan yang digantikan milik unit lain');
    end if;
    return new;
end;
$$;

create trigger akreditasi_jaga before insert or update on akreditasi
    for each row execute function jaga_akreditasi();

-- The decision in force on a date: its period covers the date and no decision taking effect by
-- then replaces it.
create function akreditasi_pada(p_unit uuid, p_tanggal date)
    returns setof akreditasi
    language sql stable as $$
    select a.* from akreditasi a
    where a.unit_id = p_unit and a.berlaku @> p_tanggal
      and not exists (select 1 from akreditasi g where g.menggantikan_id = a.id and lower(g.berlaku) <= p_tanggal)
    order by lower(a.berlaku) desc limit 1;
$$;

create table penanggung_akreditasi (
    id uuid primary key,
    program_id uuid not null references program_studi,
    lembaga varchar(30) not null references lembaga_akreditasi,
    berlaku daterange not null constraint penanggung_berlaku_sah check (periode_sah(berlaku)),
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint penanggung_tunggal exclude using gist (program_id with =, berlaku with &&)
);

create trigger penanggung_akreditasi_catat_pelaku before insert or update on penanggung_akreditasi
    for each row execute function catat_pelaku();

-- Reminders sent (PRG-32): one per decision and lead time; bulan 0 is the expiry notice.
create table pengingat_akreditasi (
    akreditasi_id uuid not null references akreditasi,
    bulan int not null constraint pengingat_bulan_sah check (bulan >= 0),
    dikirim_pada timestamptz not null,
    primary key (akreditasi_id, bulan)
);

-- Transfer and closure (PRG-35, PRG-40, PRG-41).
create table pindahan_prodi (
    program_id uuid primary key references program_studi,
    pt_asal varchar(200) not null,
    izin_asal varchar(200) not null,
    akreditasi_asal varchar(200) not null,
    jumlah_mahasiswa int not null constraint pindahan_jumlah_sah check (jumlah_mahasiswa >= 0),
    keputusan_id uuid not null references keputusan,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

create trigger pindahan_prodi_catat_pelaku before insert or update on pindahan_prodi
    for each row execute function catat_pelaku();

create table penutupan_prodi (
    program_id uuid primary key references program_studi,
    keputusan_id uuid not null references keputusan,
    berhenti_menerima date not null,
    rencana text not null constraint penutupan_rencana_isi check (btrim(rencana) <> ''),
    perkiraan_selesai date not null,
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

create trigger penutupan_prodi_catat_pelaku before insert or update on penutupan_prodi
    for each row execute function catat_pelaku();

create table sisa_mahasiswa (
    id uuid primary key,
    program_id uuid not null references program_studi,
    tanggal date not null,
    jumlah int not null constraint sisa_jumlah_sah check (jumlah >= 0),
    sumber varchar(10) not null constraint sisa_sumber_sah check (sumber in ('manual', 'siakad')),
    dibuat_oleh uuid not null references akun,
    dibuat_pada timestamptz not null,
    diubah_oleh uuid references akun,
    diubah_pada timestamptz,
    constraint sisa_tanggal_unik unique (program_id, tanggal)
);

create trigger sisa_mahasiswa_catat_pelaku before insert or update on sisa_mahasiswa
    for each row execute function catat_pelaku();

-- A program's unit is not dissolved while students remain (PRG-41): refused when the change set
-- that dissolves it is enacted, so its preview shows the refusal.
create function jaga_bubar_prodi() returns trigger
    language plpgsql as $$
declare
    sisa int;
begin
    if upper(new.berlaku) is not distinct from upper(old.berlaku) or upper(new.berlaku) is null then
        return new;
    end if;
    select s.jumlah into sisa from program_studi p join sisa_mahasiswa s on s.program_id = p.id
    where p.unit_id = new.id order by s.tanggal desc limit 1;
    if sisa is not null and sisa > 0 then
        perform tolak('prodi_masih_bermahasiswa',
            format('unit %s masih memiliki %s mahasiswa; dibubarkan setelah mahasiswa terakhir selesai', new.id, sisa));
    end if;
    return new;
end;
$$;

create trigger unit_jaga_bubar_prodi before update on unit
    for each row execute function jaga_bubar_prodi();
