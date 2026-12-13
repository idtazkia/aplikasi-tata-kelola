package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import org.springframework.stereotype.Component;

/**
 * Link and title of a reference in templates ({@code @rujukan}), as the signed-in person may read
 * it (UI-32). An indicator is referred to by its code, {@code indikator:IKU-1}; it has no id.
 */
@Component("rujukan")
public class TampilRujukan {

    private static final String INDIKATOR = "indikator:";

    private final KueriKegiatan kegiatan;

    TampilRujukan(KueriKegiatan kegiatan) {
        this.kegiatan = kegiatan;
    }

    public boolean terbaca(String rujukan) {
        return rujukan.startsWith(INDIKATOR) || kegiatan.bolehBaca(Pelaku.wajib(), rujukan);
    }

    public String tautan(String rujukan) {
        return rujukan.startsWith(INDIKATOR) ? "/strategi/indikator/" + rujukan.substring(INDIKATOR.length()) : Rujukan.halaman(rujukan);
    }

    public String judul(String rujukan) {
        return rujukan.startsWith(INDIKATOR) ? "Indikator " + rujukan.substring(INDIKATOR.length())
            : kegiatan.statusUntuk(Pelaku.wajib(), rujukan).judul();
    }
}
