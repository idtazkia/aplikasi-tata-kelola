package id.ac.tazkia.tatakelola.integrasi;

import id.ac.tazkia.tatakelola.bersama.AkunSistem;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Issues the requests that wait and sends the events that are due (design sections 2 and 4). */
@Component
public class PemrosesIntegrasi {

    private final LayananPermintaan permintaan;
    private final LayananPeristiwa peristiwa;
    private final AkunSistem akun;

    PemrosesIntegrasi(LayananPermintaan permintaan, LayananPeristiwa peristiwa, AkunSistem akun) {
        this.permintaan = permintaan;
        this.peristiwa = peristiwa;
        this.akun = akun;
    }

    /** The schedule "-" turns it off; tests call the method. */
    @Scheduled(cron = "${tatakelola.integrasi.jadwal-proses}")
    public void proses() {
        Pelaku.sebagai(akun.penjadwal(), () -> {
            permintaan.proses();
            peristiwa.kirimMenunggu();
            return null;
        });
    }
}
