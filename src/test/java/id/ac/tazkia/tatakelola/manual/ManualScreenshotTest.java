package id.ac.tazkia.tatakelola.manual;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.register.LayananAgenda;
import id.ac.tazkia.tatakelola.register.LayananRegister;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import com.microsoft.playwright.options.SelectOption;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import id.ac.tazkia.tatakelola.ui.PlaywrightTestBase;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Takes every screenshot of the user manual (docs/manual), one test per chapter, each on the
 * imported fabricated history (src/test/resources/organisasi/sejarah-contoh.yaml): invented
 * persons, invented emails. No other test takes manual screenshots (UserManualCoverageTest), so
 * nothing a functional test creates shows up in the manual. Dates are fixed, so the pictures do
 * not change with the day the build runs.
 *
 * <pre>./mvnw test -Dtest=ManualScreenshotTest</pre>
 */
class ManualScreenshotTest extends PlaywrightTestBase {

    private static final Path KELUARAN = UserManualGenerator.OUTPUT;
    private static final String TANGGAL = "2026-12-01";

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah impor;
    @Autowired
    LayananAkses akses;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;
    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananRegister register;
    @Autowired
    LayananAgenda agenda;

    ImporSejarah.Hasil h;

    @BeforeEach
    void sejarah() throws IOException {
        // A short viewport with full-page captures: each picture is as tall as its page's content.
        page.setViewportSize(1280, 360);
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        try (InputStream in = getClass().getResourceAsStream("/organisasi/sejarah-contoh.yaml")) {
            h = impor.impor(in);
        }
    }

    @AfterEach
    void kosongkan() {
        DataUji.kosongkan(db);
    }

    /** Screenshot for the manual, referenced from docs/manual as {@code screenshots/<nama>.png}. */
    private void manualScreenshot(String nama) {
        page.screenshot(new Page.ScreenshotOptions().setPath(KELUARAN.resolve("screenshots").resolve(nama + ".png"))
            .setFullPage(true));
    }

    private void klik(String tombol) {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(tombol).setExact(true)).click();
    }

    @Test
    void masuk() {
        page.navigate(url("/masuk"));
        manualScreenshot("masuk/halaman-masuk");

        masuk("hadi@contoh.invalid");
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        manualScreenshot("masuk/ditolak");

        masuk("budi@contoh.invalid");
        page.navigate(url("/saya?tanggal=2026-05-12"));
        manualScreenshot("masuk/akses-saya");

        page.navigate(url("/perubahan"));
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Tidak berwenang"))).isVisible();
        manualScreenshot("masuk/tidak-berwenang");
        // The 403 answer is also reported on the browser console; expected on this page.
        galatHalaman.removeIf(g -> g.contains("status of 403"));
    }

    @Test
    void struktur() {
        masuk("eko@contoh.invalid");
        page.navigate(url("/organisasi?tanggal=" + TANGGAL));
        manualScreenshot("struktur/struktur");

        page.navigate(url("/organisasi/unit/" + h.id("lab") + "?tanggal=" + TANGGAL));
        manualScreenshot("struktur/unit");

        page.navigate(url("/organisasi/orang/" + h.id("rina")));
        manualScreenshot("struktur/orang");

        page.navigate(url("/organisasi/fakta-tanpa-sk?tanggal=" + TANGGAL));
        manualScreenshot("struktur/fakta-tanpa-sk");
    }

    @Test
    void adminSistem() {
        akses.beriPeran(h.id("tono"), Peran.ADMIN_SISTEM, "Pengelola akses aplikasi");
        masuk("tono@contoh.invalid");
        page.navigate(url("/akses"));
        manualScreenshot("admin-sistem/daftar-akses");

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Wati Contoh")).click();
        page.getByLabel("Peran", new Page.GetByLabelOptions().setExact(true)).selectOption(Peran.ADMIN_ORGANISASI);
        page.getByLabel("Alasan", new Page.GetByLabelOptions().setExact(true)).fill("Pengelola data organisasi");
        klik("Beri peran");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("Peran diberikan");
        manualScreenshot("admin-sistem/akses-orang");

        page.navigate(url("/akses/jejak"));
        manualScreenshot("admin-sistem/jejak");
    }

    @Test
    void perubahan() {
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        masuk("wati@contoh.invalid");
        page.navigate(url("/perubahan"));
        manualScreenshot("perubahan/daftar");

        page.navigate(url("/perubahan/baru"));
        page.getByLabel("Judul").fill("Bagian SDM menjadi Bagian Kepegawaian");
        page.getByLabel("Tanggal berlaku").fill("2027-01-01");
        page.getByLabel("Ketepatan tanggal").selectOption("hari");
        page.getByLabel("Dasar", new Page.GetByLabelOptions().setExact(true)).selectOption("sk");
        page.getByLabel("Keterangan dasar").fill("SK Ketua tentang perubahan nama Bagian SDM");
        page.getByLabel("Rute").selectOption("persetujuan");
        manualScreenshot("perubahan/baru");
        klik("Buat draf");

        page.getByLabel("Tambah butir").selectOption(new SelectOption().setLabel("Ganti nama unit"));
        klik("Lanjut");
        page.getByLabel("Unit").selectOption(new SelectOption().setLabel("Bagian Sumber Daya Manusia [SDM]"));
        page.getByLabel("Kode baru").fill("SDM");
        page.getByLabel("Nama baru").fill("Bagian Kepegawaian");
        klik("Tambahkan");
        assertThat(page.getByLabel("Rute persetujuan")).isVisible();
        manualScreenshot("perubahan/draf");

        page.onceDialog(d -> d.accept());
        klik("Ajukan");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("diajukan");
        manualScreenshot("perubahan/diajukan");

        UUID id = UUID.fromString(page.url().replaceAll(".*/perubahan/([0-9a-f-]+).*", "$1"));
        setujuiSebagai("rina", id);
        page.reload();
        page.getByLabel("Rujukan dokumen putusan").fill("Surat Yayasan Tazkia Cendekia tentang persetujuan perubahan nama");
        manualScreenshot("perubahan/atas-nama");
    }

    @Test
    void persetujuan() {
        UUID id = perubahan.buatDraf(new Perubahan(null, "Bagian SDM menjadi Bagian Kepegawaian", LocalDate.of(2027, 1, 1),
            "hari", "sk", "SK Ketua tentang perubahan nama Bagian SDM", "persetujuan"));
        perubahan.tambahItem(id, new ItemPerubahan.GantiNamaUnit(h.id("sdm"), "SDM", "Bagian Kepegawaian"));
        persetujuan.ajukan(id);

        masuk("rina@contoh.invalid");
        page.navigate(url("/persetujuan"));
        manualScreenshot("persetujuan/tugas");

        page.getByLabel("Tugas persetujuan").getByText("Bagian SDM menjadi Bagian Kepegawaian").click();
        assertThat(page.getByLabel("Keputusan")).isVisible();
        manualScreenshot("persetujuan/keputusan");

        page.navigate(url("/pemberitahuan"));
        manualScreenshot("persetujuan/pemberitahuan");
    }

    @Test
    void register() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 10, 9, 0));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        // Signing in creates her account; the numbers below are then allocated under it.
        masuk("wati@contoh.invalid");
        UUID wati = new PersetujuanUji(db, perubahan, persetujuan).akun(h.id("wati"));
        UUID kurikulum = Pelaku.sebagai(wati, () -> {
            UUID id = register.alokasi(new LayananRegister.Permintaan("SK", "KET", "AK", null, LocalDate.of(2027, 1, 10),
                "Penetapan kurikulum Program Studi Sistem Informasi 2024", "keputusan/2027/sk-kurikulum-si", null));
            register.lampirkan(id, "sk-kurikulum-si.pdf", "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII));
            register.alokasi(new LayananRegister.Permintaan("SK", "KET", "KP", null, LocalDate.of(2027, 1, 10),
                "Pengangkatan dosen tetap Program Studi Teknik Informatika", null, null));
            register.alokasi(new LayananRegister.Permintaan("S", "SI", "AK", "undangan", LocalDate.of(2027, 1, 10),
                "Undangan rapat dosen awal semester", null, null));
            agenda.catatMasuk(new LayananAgenda.Masuk("012/SK-YTC/I/2027", "Yayasan Tazkia Cendekia", LocalDate.of(2027, 1, 8),
                LocalDate.of(2027, 1, 10), "Penetapan RKAT 2027", null));
            agenda.dokumenBaru("SOP", "PM", "SOP Audit Mutu Internal", id);
            return id;
        });

        page.navigate(url("/register/alokasi"));
        page.getByLabel("Jenis naskah").selectOption("SK");
        page.getByLabel("Penerbit").selectOption("KET");
        page.getByLabel("Klasifikasi").selectOption("TK");
        page.getByLabel("Perihal").fill("Pembentukan panitia penerimaan mahasiswa baru 2027");
        klik("Pratinjau");
        assertThat(page.getByText("003/SK-KET/TK/STMIK-TZK/2027")).isVisible();
        manualScreenshot("register/alokasi");

        page.navigate(url("/register/nomor/" + kurikulum));
        manualScreenshot("register/nomor");

        page.navigate(url("/register?teks=&cari=1"));
        manualScreenshot("register/cari");

        page.navigate(url("/register/kode"));
        manualScreenshot("register/kode");

        page.navigate(url("/register/masuk"));
        manualScreenshot("register/masuk");

        page.navigate(url("/register/dokumen"));
        manualScreenshot("register/dokumen");
    }

    /** The holder approves their step through the service, as they would in their own browser. */
    private void setujuiSebagai(String ref, UUID id) {
        PersetujuanUji uji = new PersetujuanUji(db, perubahan, persetujuan);
        UUID akun = uji.akun(h.id(ref));
        Pengguna p = new Pengguna(akun, h.id(ref), ref, ref + "@contoh.invalid", Set.of());
        Pelaku.sebagai(akun, () -> {
            persetujuan.putuskan(id, "setuju", null, null, p);
            return null;
        });
    }
}
