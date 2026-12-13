package id.ac.tazkia.tatakelola.surat;

import id.ac.tazkia.tatakelola.bersama.AkunSistem;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Tries again the letters that wait for a signer or for Tawqi, on the schedule of Module 11 (L6). */
@Component
public class PemrosesSurat {

    private final LayananSurat surat;
    private final AkunSistem akun;

    PemrosesSurat(LayananSurat surat, AkunSistem akun) {
        this.surat = surat;
        this.akun = akun;
    }

    /** The schedule "-" turns it off; tests call the method. */
    @Scheduled(cron = "${tatakelola.integrasi.jadwal-proses}")
    public void proses() {
        Pelaku.sebagai(akun.penjadwal(), () -> {
            surat.proses();
            return null;
        });
    }
}
