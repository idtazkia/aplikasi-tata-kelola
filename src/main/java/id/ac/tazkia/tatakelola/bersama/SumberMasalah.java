package id.ac.tazkia.tatakelola.bersama;

import java.time.LocalDate;
import java.util.List;

/**
 * Problems in the recorded data (Module 16). Each module finds them in its own tables, so the page
 * that lists them knows no module's tables. They are computed on every visit: a problem is gone as
 * soon as the data is right.
 */
public interface SumberMasalah {

    /** In the order of the list. {@code dapatDitutup}: correct data cannot make it go away, so a decision may close it. */
    enum Jenis {
        dasar_gugur("Dasar tidak berlaku lagi", false,
            "Catat keputusan penggantinya, atau akhiri data itu melalui perubahan organisasi."),
        segera_berakhir("Segera berakhir", false,
            "Siapkan keputusan perpanjangan atau penggantinya sebelum tanggal berakhir."),
        nomor_ganda("Nomor ganda", true,
            "Nomor pada naskah yang sudah ditandatangani tidak diubah. Catat cara membedakan naskahnya, lalu tutup masalah ini dengan dokumen pendukungnya."),
        salinan_tidak_ada("Salinan tidak ada atau tidak terbaca", true,
            "Minta salinan bertanda tangan yang terbaca kepada penanda tangan atau unit penyusunnya, lalu muat melalui Impor arsip keputusan. Jika salinannya tidak ditemukan, tutup masalah ini dengan alasannya."),
        nomor_tanpa_file("Nomor tanpa file", false,
            "Lampirkan naskah bertanda tangan pada nomornya, atau batalkan nomor itu."),
        sk_belum_dimuat("SK belum dimuat", true,
            "Muat SK-nya melalui Impor arsip keputusan atau Catat keputusan pihak luar, lalu hubungkan di Tautan arsip. Jika SK tidak ditemukan, tutup masalah ini dengan alasannya."),
        tanpa_sk("Tanpa SK", true,
            "Terbitkan SK-nya, lalu catat perubahan organisasi dengan dasar SK itu. Jika SK tidak akan diterbitkan, tutup masalah ini dengan alasannya."),
        jabatan_kosong("Jabatan kosong", false,
            "Catat pejabat definitif atau Plt. melalui perubahan organisasi, atau hapus jabatan yang tidak digunakan lagi."),
        batas_masa("Melebihi batas masa jabatan", true,
            "Akhiri masa jabatannya melalui perubahan organisasi. Jika kelebihan itu disetujui, tutup masalah ini dengan dokumen persetujuannya."),
        data_pegawai("Data pegawai belum lengkap", false,
            "Isi data yang benar melalui Koreksi data pada halaman pegawai."),
        catatan("Dicatat manual", true,
            "Perbaiki datanya, lalu tutup masalah ini dengan penyelesaiannya.");

        private final String nama;
        private final boolean dapatDitutup;
        private final String cara;

        Jenis(String nama, boolean dapatDitutup, String cara) {
            this.nama = nama;
            this.dapatDitutup = dapatDitutup;
            this.cara = cara;
        }

        public String nama() {
            return nama;
        }

        public boolean dapatDitutup() {
            return dapatDitutup;
        }

        public String cara() {
            return cara;
        }
    }

    /**
     * One problem. {@code kunci} names the same problem on every visit; {@code tanggal}: when it
     * takes effect, null when it already has; {@code tautan}: the record it is about.
     */
    record Masalah(Jenis jenis, String kunci, String judul, String uraian, LocalDate tanggal, String tautan) {
    }

    List<Masalah> masalah(LocalDate t);
}
