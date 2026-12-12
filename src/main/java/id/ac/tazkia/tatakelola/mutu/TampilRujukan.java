package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import org.springframework.stereotype.Component;

/** Link and title of a reference for the quality pages ({@code @rujukan} in templates). */
@Component("rujukan")
class TampilRujukan {

    private final KueriKegiatan kegiatan;

    TampilRujukan(KueriKegiatan kegiatan) {
        this.kegiatan = kegiatan;
    }

    public String tautan(String rujukan) {
        return Rujukan.halaman(rujukan);
    }

    public String judul(String rujukan) {
        return kegiatan.status(rujukan).judul();
    }
}
