package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.HariKerja;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberAcara;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Home page: what an internal audit asks of the Ketua, the auditee's head, the audit team, and
 * quality assurance (HOM-10), and audit visits that have no activity yet (HOM-20).
 */
@Component
class BerandaMutu implements SumberTugas, SumberAcara {

    private final JdbcClient db;
    private final KueriMutu kueri;
    private final HariKerja hariKerja;
    private final PengaturanMutu pengaturan;

    BerandaMutu(JdbcClient db, KueriMutu kueri, HariKerja hariKerja, PengaturanMutu pengaturan) {
        this.db = db;
        this.kueri = kueri;
        this.hariKerja = hariKerja;
        this.pengaturan = pengaturan;
    }

    private record Temuan(UUID id, String kode, String unit, String statusKonfirmasi, UUID tindakLanjutId, String statusTindakLanjut,
                          String kategori, LocalDate laporanFinalPada, boolean kepala, boolean ketuaAuditor) {
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        if (p.orangId() == null) {
            return List.of();
        }
        List<Tugas> hasil = new ArrayList<>();
        if (kueri.pelaksanaKetua(t).contains(p.orangId())) {
            for (KueriMutu.Audit a : kueri.daftarAudit()) {
                if (a.status().equals("diajukan") && !a.arsip()) {
                    hasil.add(new Tugas(SumberTugas.Jenis.persetujuan, "Setujui rencana audit " + a.kode(), a.tujuan(), null, "/mutu/audit/" + a.id()));
                }
            }
        }
        for (UUID id : db.sql("""
                select x.id from auditi x join audit_mutu a on a.id = x.audit_id
                where a.status = 'disetujui' and not a.arsip and x.laporan_final_pada is null and x.mulai <= ? order by x.mulai""")
                .param(batas).query(UUID.class).list()) {
            KueriMutu.Auditi x = kueri.auditi(id);
            if (kueri.kepala(p.akunId(), x.unitId())) {
                long kosong = kueri.jawaban(id).stream().filter(j -> j.terpenuhi() == null).count();
                if (kosong > 0) {
                    hasil.add(new Tugas(SumberTugas.Jenis.mutu, "Jawab daftar periksa audit " + x.unit(), kosong + " butir belum dijawab", x.mulai(), "/mutu/auditi/" + id));
                }
            }
            if (kueri.tim(id).stream().anyMatch(o -> o.orangId().equals(p.orangId()))) {
                hasil.add(new Tugas(SumberTugas.Jenis.mutu, "Audit " + x.unit() + ": nilai butir dan selesaikan laporan", "Sebagai auditor", x.selesai(),
                    "/mutu/auditi/" + id));
            }
        }
        boolean mutu = kueri.pembawaMutuOrang(p.orangId(), t);
        for (Temuan x : temuan(p.orangId(), t)) {
            String tautan = "/mutu/temuan/" + x.id();
            if (x.kepala() && x.statusKonfirmasi().equals("diusulkan")) {
                hasil.add(new Tugas(SumberTugas.Jenis.mutu, "Tanggapi temuan " + x.kode(), x.unit(), null, tautan));
            } else if (x.kepala() && x.tindakLanjutId() == null && x.laporanFinalPada() != null && !x.kategori().equals("praktik_baik")
                    && !x.statusKonfirmasi().equals("disanggah")) {
                hasil.add(new Tugas(SumberTugas.Jenis.mutu, "Susun RTL temuan " + x.kode(), x.unit(),
                    hariKerja.tambah(x.laporanFinalPada(), pengaturan.hariRtl()).tanggal(), tautan));
            }
            if (mutu && x.statusKonfirmasi().equals("disanggah")) {
                hasil.add(new Tugas(SumberTugas.Jenis.mutu, "Putuskan sanggahan temuan " + x.kode(), x.unit(), null, tautan));
            }
            if (x.ketuaAuditor() && "menunggu_verifikasi".equals(x.statusTindakLanjut())) {
                hasil.add(new Tugas(SumberTugas.Jenis.mutu, "Verifikasi penutupan temuan " + x.kode(), x.unit(), null, tautan));
            }
        }
        return hasil;
    }

    /** Findings that still need someone, with the person's part in each. */
    private List<Temuan> temuan(UUID orang, LocalDate t) {
        return db.sql("""
                select f.id, f.kode, (select nama from nama_unit_pada(x.unit_id, x.mulai)) as unit, f.status_konfirmasi, f.tindak_lanjut_id,
                       tl.status as status_tindak_lanjut, f.kategori, x.laporan_final_pada,
                       :orang in (select orang_id from pelaksana_jabatan(kepala_unit_pada(x.unit_id, :t), :t)) as kepala,
                       exists (select 1 from auditor_auditi o where o.auditi_id = x.id and o.orang_id = :orang and o.peran = 'ketua') as ketua_auditor
                from temuan_audit f join auditi x on x.id = f.auditi_id join audit_mutu a on a.id = x.audit_id
                left join tindak_lanjut tl on tl.id = f.tindak_lanjut_id
                where not a.arsip and (f.tindak_lanjut_id is null or tl.status = 'menunggu_verifikasi') order by f.kode""")
            .param("orang", orang).param("t", t).query(Temuan.class).list();
    }

    @Override
    public List<Acara> acara(LocalDate dari, LocalDate sampai) {
        return db.sql("""
                select x.audit_id, x.mulai, x.selesai, x.unit_id, (select nama from nama_unit_pada(x.unit_id, x.mulai)) as unit
                from auditi x join audit_mutu a on a.id = x.audit_id
                where x.kegiatan_id is null and not a.arsip and a.status = 'disetujui' and x.mulai <= ? and x.selesai >= ?
                order by x.mulai""").params(sampai, dari)
            .query((rs, i) -> new Acara(SumberAcara.Jenis.kegiatan, rs.getObject("mulai", LocalDate.class), rs.getObject("selesai", LocalDate.class),
                "Audit mutu internal", rs.getObject("unit_id", UUID.class), rs.getString("unit"), null,
                "/mutu/audit/" + rs.getObject("audit_id", UUID.class))).list();
    }
}
