package id.ac.tazkia.tatakelola.strategi;

import id.ac.tazkia.tatakelola.keputusan.AkibatKeputusan;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Plans adopted by a decree (STR-03, STR-14; design section 5): the gate runs when the decree is
 * sent for signature, and the version comes into force on the decree's effective date when it is set.
 */
@Component
class AdopsiRencana implements AkibatKeputusan {

    private final JdbcClient db;
    private final KueriStrategi kueri;
    private final LayananStrategi layanan;

    AdopsiRencana(JdbcClient db, KueriStrategi kueri, LayananStrategi layanan) {
        this.db = db;
        this.kueri = kueri;
        this.layanan = layanan;
    }

    @Override
    public void periksaSebelumAjukan(UUID keputusan) {
        for (KueriStrategi.Versi v : kueri.versiKeputusan(keputusan)) {
            if (v.draf()) {
                layanan.gerbang(v.id());
            }
        }
    }

    @Override
    public void ditetapkan(UUID keputusan) {
        LocalDate mulai = db.sql("select tanggal_berlaku from keputusan where id = ?").param(keputusan).query(LocalDate.class).single();
        for (KueriStrategi.Versi v : kueri.versiKeputusan(keputusan)) {
            if (v.draf()) {
                layanan.berlakukan(v.id(), mulai);
            }
        }
    }
}
