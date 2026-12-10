package id.ac.tazkia.tatakelola.manual;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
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
}
