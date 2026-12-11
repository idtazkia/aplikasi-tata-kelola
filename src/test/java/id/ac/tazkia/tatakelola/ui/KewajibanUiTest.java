package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Obligation pages: adding an obligation with its schedule, the calendar of occurrences, an owner's
 * own page, the report, and holidays (docs/modules/07-obligations/test-scenarios.md).
 */
class KewajibanUiTest extends SejarahUiTestBase {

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
        akses.beriPeran(h.id("wati"), "admin_organisasi", "Pengelola data organisasi");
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

    @Test
    void tambahKewajiban() {
        masuk(ADMIN);
        siapkan();
        page.navigate(url("/kewajiban"));
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Kewajiban")))
            .containsText("Audit mutu internal");

        page.navigate(url("/kewajiban/baru"));
        page.getByLabel("Kode (huruf kecil, angka, garis bawah; tetap antarversi)").fill("evaluasi_dosen");
        page.getByLabel("Judul").fill("Evaluasi dosen oleh mahasiswa");
        page.getByLabel("Sumber (dokumen, butir, dan versinya)").fill("Standar Mutu Contoh, standar dosen butir 2, rev 00");
        page.locator("#jenisKegiatan").selectOption(new SelectOption().setLabel("Survei Kepuasan"));
        page.locator("#pemilik").selectOption("fungsi");
        page.locator("#fungsi").selectOption("penjaminan_mutu");
        page.locator("#unitId").selectOption(new SelectOption().setLabel("STMIK Tazkia"));
        page.locator("#jadwal").selectOption("akademik");
        page.locator("#acuan").selectOption("uas");
        page.locator("#geserHari").fill("-7");
        page.locator("#hariSebelum").fill("21");
        page.locator("#hariIngat").fill("7");
        page.locator("#tempat").fill("Daring");
        page.locator("#moda").selectOption("daring");
        page.locator("#dijadwalkanSejak").fill("2027-02-01");
        page.locator("#mulai").fill("2027-02-01");
        klik("Tambah kewajiban");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Kewajiban evaluasi_dosen ditambahkan.");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Versi kewajiban")))
            .containsText("Standar Mutu Contoh, standar dosen butir 2, rev 00");
    }

    @Test
    void kalenderDanLaporan() {
        masuk(ADMIN);
        siapkan();
        page.navigate(url("/kewajiban/kalender?dari=2027-02-01&sampai=2027-07-31&unit=" + h.id("si")));
        var tabel = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Jatuh tempo"));
        assertThat(tabel).containsText("Pengumpulan RPS dan kontrak kuliah");
        assertThat(tabel).containsText("Sistem Informasi");
        assertThat(tabel).not().containsText("Teknik Informatika");

        tabel.getByRole(AriaRole.LINK).first().click();
        assertThat(page.locator("h1")).containsText("Pengumpulan RPS dan kontrak kuliah 2026/2027-genap");
        assertThat(page.locator("dl")).containsText("Sari Contoh");

        page.navigate(url("/kewajiban/laporan?dari=2027-01-01&sampai=2027-06-30"));
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Laporan kewajiban")))
            .containsText("Teknik Informatika");

        page.navigate(url("/kewajiban/libur"));
        assertThat(page.getByText("29 Januari 2027: Libur contoh Januari")).isVisible();
        page.getByLabel("Tahun").fill("2028");
        page.getByLabel("Dasar (keputusan bersama menteri, keputusan Ketua)").fill("Keputusan bersama contoh 2028");
        page.getByLabel("Satu baris per hari: TTTT-BB-HH keterangan").fill("2028-01-01 Tahun baru contoh");
        klik("Tetapkan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Hari libur tahun 2028 ditetapkan.");
        assertThat(page.getByText("1 Januari 2028: Tahun baru contoh")).isVisible();
    }

    @Test
    void kewajibanSaya() {
        masuk(ADMIN);
        siapkan();
        masuk("sari@contoh.invalid");
        page.navigate(url("/kewajiban/saya"));
        var tabel = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Kewajiban saya"));
        assertThat(tabel).containsText("Pengumpulan RPS dan kontrak kuliah");
        assertThat(tabel).not().containsText("Audit mutu internal");
    }
}
