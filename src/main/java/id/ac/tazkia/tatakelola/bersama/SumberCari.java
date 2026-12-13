package id.ac.tazkia.tatakelola.bersama;

import java.util.List;

/**
 * What the search field finds (Module 13, UI-16). Each module answers for its own records with the
 * rule of its list page, so a search shows nothing the list would not.
 */
public interface SumberCari {

    /** In the order of the result page. */
    enum Jenis {
        orang("Orang"),
        keputusan("Keputusan"),
        surat("Surat dan memo"),
        nomor("Nomor naskah"),
        kegiatan("Kegiatan");

        private final String nama;

        Jenis(String nama) {
            this.nama = nama;
        }

        public String nama() {
            return nama;
        }
    }

    record Hasil(String judul, String keterangan, String tautan) {
    }

    Jenis jenis();

    /** At most {@code batas} records that contain {@code teks} and that the person may open. */
    List<Hasil> cari(Pengguna p, String teks, int batas);
}
