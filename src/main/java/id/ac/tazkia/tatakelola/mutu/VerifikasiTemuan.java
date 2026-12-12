package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.kegiatan.SyaratFinal;
import id.ac.tazkia.tatakelola.kegiatan.VerifikasiTindakLanjut;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Module 9's rules on Module 5's records: the follow-up of a nonconformity waits for verification
 * (QC-29, B5); a monitoring report is final only when each shortfall of its period has an analysis
 * and a follow-up (QC-10).
 */
@Component
class VerifikasiTemuan implements VerifikasiTindakLanjut, SyaratFinal {

    private final JdbcClient db;
    private final KueriMutu mutu;

    VerifikasiTemuan(JdbcClient db, KueriMutu mutu) {
        this.db = db;
        this.mutu = mutu;
    }

    @Override
    public boolean perlu(UUID tindakLanjut) {
        return db.sql("select exists (select 1 from temuan_audit where tindak_lanjut_id = ? and kategori in ('kts_mayor', 'kts_minor'))")
            .param(tindakLanjut).query(Boolean.class).single();
    }

    @Override
    public void periksa(UUID kegiatan, String jenisArtefak) {
        String periode = db.sql("select periode from monev where kegiatan_id = ?").param(kegiatan).query(String.class).optional().orElse(null);
        if (periode == null) {
            return;
        }
        List<String> kurang = mutu.monev(periode).stream().filter(KueriMutu.BarisMonev::perluTindakan)
            .filter(b -> b.analisis() == null || b.tindakLanjutId() == null)
            .map(b -> b.indikatorKode() + " " + b.unit() + " " + b.periode()).toList();
        if (!kurang.isEmpty()) {
            throw new PerubahanDitolak("monev_belum_ditindaklanjuti",
                "Laporan monev belum dapat final: " + String.join(", ", kurang) + " belum memiliki analisis dan tindak lanjut.");
        }
    }
}
