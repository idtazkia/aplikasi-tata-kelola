-- Drafting by units and review before signing (Module 4, DEC-60 to DEC-68; design section 10).

alter table keputusan
    -- The unit that drafts it; null for a draft of the administrator or of another application.
    add column unit_penyusun_id uuid references unit,
    -- Who sent the current round for review: that person decides none of its steps.
    add column telaah_diajukan_oleh uuid references akun,
    -- Why the administrator sent it to its signer without a review (DEC-65).
    add column alasan_tanpa_telaah text,
    -- Who returned the draft, as shown beside alasan_kembali.
    add column dikembalikan_oleh text;

-- Until now only a signer returned a draft.
update keputusan set dikembalikan_oleh = 'penanda tangan' where alasan_kembali is not null;

alter table keputusan
    drop constraint keputusan_status_sah,
    add constraint keputusan_status_sah check (
        status in ('draf', 'ditelaah', 'disetujui', 'menunggu_tanda_tangan', 'ditetapkan', 'dicatat')),
    drop constraint keputusan_status_asal,
    add constraint keputusan_status_asal check (
        case asal when 'diterbitkan' then status in ('draf', 'ditelaah', 'disetujui', 'menunggu_tanda_tangan', 'ditetapkan')
                  else status in ('draf', 'dicatat') end),
    -- No number, date set, or signer until it goes to its signer (DEC-03).
    drop constraint keputusan_draf_tanpa_nomor,
    add constraint keputusan_draf_tanpa_nomor check (
        asal <> 'diterbitkan'
        or (status in ('draf', 'ditelaah', 'disetujui')) = (nomor_id is null)
           and (status in ('draf', 'ditelaah', 'disetujui')) = (tanggal_ditetapkan is null)
           and (status in ('draf', 'ditelaah', 'disetujui')) = (penandatangan_orang_id is null)
           and (status in ('draf', 'ditelaah', 'disetujui')) = (draf_sha256 is null)),
    add constraint keputusan_telaah_berpengaju check (
        status not in ('ditelaah', 'disetujui') or telaah_diajukan_oleh is not null),
    add constraint keputusan_kembali_berasal check ((alasan_kembali is null) = (dikembalikan_oleh is null));

-- Who is to review a draft: chosen while it is a draft, copied into steps when it is sent.
create table penelaah_keputusan (
    id uuid primary key,
    keputusan_id uuid not null references keputusan,
    peran varchar(15) not null constraint penelaah_peran_sah check (peran in ('telaah', 'pertimbangan')),
    jabatan_id uuid not null references jabatan,
    constraint penelaah_unik unique (keputusan_id, jabatan_id),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

-- One step of one review round. Considerations ('pertimbangan', the Senate's) open after every review.
create table telaah_keputusan (
    id uuid primary key,
    keputusan_id uuid not null references keputusan,
    putaran int not null constraint telaah_putaran_sah check (putaran > 0),
    peran varchar(15) not null constraint telaah_peran_sah check (peran in ('telaah', 'pertimbangan')),
    jabatan_id uuid not null references jabatan,
    hasil varchar(10) constraint telaah_hasil_sah check (hasil in ('setuju', 'kembalikan')),
    orang_id uuid references orang,
    -- Name and position as they were when it was decided.
    nama text,
    sebutan text,
    catatan text,
    rujukan text,
    waktu timestamptz,
    constraint telaah_unik unique (keputusan_id, putaran, jabatan_id),
    constraint telaah_diputuskan_lengkap check (
        (hasil is null) = (orang_id is null) and (hasil is null) = (nama is null)
        and (hasil is null) = (sebutan is null) and (hasil is null) = (waktu is null)),
    constraint telaah_kembali_bercatatan check (hasil is distinct from 'kembalikan' or nullif(btrim(catatan), '') is not null),
    constraint telaah_pertimbangan_berujukan check (
        peran <> 'pertimbangan' or hasil is null or nullif(btrim(rujukan), '') is not null),
    dibuat_oleh uuid not null default nullif(current_setting('tatakelola.akun', true), '')::uuid references akun,
    dibuat_pada timestamptz not null default now(),
    diubah_oleh uuid references akun,
    diubah_pada timestamptz
);

-- A decree under review is not evidence yet (ACT-22).
create or replace function status_bukti(p_bukti uuid, p_tanggal date)
    returns varchar
    language sql stable as $$
    select case
        when exists (select 1 from bukti g where g.menggantikan_id = b.id) then 'digantikan'
        when b.sumber in ('berkas', 'naskah') then b.status
        when b.sumber = 'nomor' then
            (select case when n.status = 'ditetapkan' then 'final' when n.status = 'batal' then 'batal' else 'draf' end
             from nomor n where n.id = b.nomor_id)
        when b.sumber = 'keputusan' then
            (select case when k.status not in ('ditetapkan', 'dicatat') then 'draf'
                         when k.id in (select keputusan_berlaku(p_tanggal)) then 'final'
                         else 'tidak_berlaku' end
             from keputusan k where k.id = b.keputusan_id)
        when b.sumber = 'agenda' then 'final'
    end
    from bukti b where b.id = p_bukti;
$$;
