package id.ac.tazkia.tatakelola.ui;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.kewajiban.LayananKewajiban;
import id.ac.tazkia.tatakelola.kewajiban.PemeriksaKewajiban;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;

/** Browser tests on the fabricated history with the sample obligations and the academic calendar of 2026/2027. */
abstract class KewajibanUiTestBase extends SejarahUiTestBase {

    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananJenisKegiatan jenis;
    @Autowired
    LayananKegiatan kegiatan;
    @Autowired
    LayananKewajiban layanan;
    @Autowired
    PemeriksaKewajiban pemeriksa;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;

    @BeforeEach
    void kewajiban() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        for (String berkas : List.of("/kegiatan/jenis-kegiatan.yaml", "/kewajiban/jenis-kegiatan-kewajiban.yaml")) {
            try (InputStream in = getClass().getResourceAsStream(berkas)) {
                jenis.impor(in.readAllBytes());
            }
        }
        perubahan.berlakukanLangsung(new Perubahan(null, "Kepala TI", LocalDate.of(2027, 1, 1), "hari", "sk", "SOTK", "impor"),
            List.of(new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        JamUji.pada(LocalDateTime.of(2027, 2, 1, 9, 0));
    }

    /** Wati's account exists once she has signed in; the calendar and the starting list are entered as her. */
    void siapkan() {
        UUID wati = new PersetujuanUji(db, perubahan, persetujuan).akun(h.id("wati"));
        Pelaku.sebagai(wati, () -> {
            UUID arsip = kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("stmik"), "penyusunan_kalender", "Kalender 2026/2027",
                LocalDate.of(2026, 7, 20), LocalDate.of(2026, 7, 20), "Ruang", "luring", null, h.id("lina"), List.of(),
                List.of(), null, "arsip", false));
            layanan.catatKalenderArsip("2026/2027", List.of(
                new LayananKewajiban.Semester("ganjil", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 14),
                    LocalDate.of(2026, 11, 2), LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 31)),
                new LayananKewajiban.Semester("genap", LocalDate.of(2027, 2, 15), LocalDate.of(2027, 3, 1),
                    LocalDate.of(2027, 4, 19), LocalDate.of(2027, 6, 14), LocalDate.of(2027, 6, 30))), arsip,
                LocalDate.of(2026, 7, 25));
            try (InputStream in = getClass().getResourceAsStream("/kewajiban/kewajiban-contoh.yaml")) {
                return layanan.impor(in.readAllBytes());
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        pemeriksa.periksa();
    }
}
