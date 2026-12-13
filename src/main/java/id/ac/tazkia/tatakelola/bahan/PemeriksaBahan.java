package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.AkunSistem;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.mutu.KueriMutu;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** The daily comparison of published material with its sources; quality assurance is told once per version (E10). */
@Component
class PemeriksaBahan {

    private static final Logger LOG = LoggerFactory.getLogger(PemeriksaBahan.class);

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final KueriBahan kueri;
    private final KueriMutu mutu;
    private final Pemberitahuan pemberitahuan;
    private final AkunSistem akun;

    PemeriksaBahan(JdbcClient db, PlatformTransactionManager tm, Clock jam, KueriBahan kueri, KueriMutu mutu, Pemberitahuan pemberitahuan,
                   AkunSistem akun) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.kueri = kueri;
        this.mutu = mutu;
        this.pemberitahuan = pemberitahuan;
        this.akun = akun;
    }

    @Scheduled(cron = "${tatakelola.bahan.jadwal-periksa}")
    void terjadwal() {
        periksa();
    }

    /** Runs the check as the scheduler's system account; tests call it directly. */
    void periksa() {
        Pelaku.sebagai(akun.penjadwal(), () -> {
            for (KueriBahan.Bahan b : kueri.beredar()) {
                KueriBahan.Versi v = kueri.terbit(b.id()).orElseThrow();
                if (v.berubahDiberitahukan() == null && !kueri.perubahan(v.id()).isEmpty()) {
                    transaksi.executeWithoutResult(tx -> beritahu(b, v));
                }
            }
            return null;
        });
    }

    private void beritahu(KueriBahan.Bahan b, KueriBahan.Versi v) {
        List<UUID> penerima = mutu.pembawaMutu(LocalDate.now(jam));
        if (penerima.isEmpty()) {
            // Not marked as told, so the next run tries again once somebody carries the function.
            LOG.error("Data pada bahan wawancara {} berubah sejak terbit, tetapi tidak ada pembawa fungsi penjaminan mutu.", b.id());
            return;
        }
        for (UUID o : penerima) {
            pemberitahuan.kirimRujukan(o, "Data pada bahan wawancara %s berubah sejak versi %d terbit. Periksa, lalu terbitkan pengganti bila perlu."
                .formatted(v.judul(), v.nomor()), "bahan:" + b.id());
        }
        db.sql("update versi_bahan set " + Pelaku.UBAH + ", berubah_diberitahukan = ? where id = ?").params(OffsetDateTime.now(jam), v.id()).update();
    }
}
