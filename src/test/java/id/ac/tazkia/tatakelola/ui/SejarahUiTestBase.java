package id.ac.tazkia.tatakelola.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import java.io.IOException;
import java.io.InputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Browser tests that start from the imported fabricated history. The server commits in its own
 * threads, so tables are emptied before and after each test instead of rolled back. The test
 * thread acts as the installation account ({@link DataUji}); the browser signs in as a person.
 */
abstract class SejarahUiTestBase extends PlaywrightTestBase {

    static final String BERKAS = "/organisasi/sejarah-contoh.yaml";
    /** The administrator of organization data in these tests: Wati Contoh, head of HR in the history. */
    static final String ADMIN = "wati@contoh.invalid";

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah impor;
    @Autowired
    LayananAkses akses;

    ImporSejarah.Hasil h;

    @BeforeEach
    void sejarah() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        try (InputStream in = getClass().getResourceAsStream(BERKAS)) {
            h = impor.impor(in);
        }
    }

    @AfterEach
    void kosongkan() {
        tutupKonteks();
        DataUji.kosongkan(db);
    }

    /** Grants Wati the role of administrator of organization data and signs her in. */
    void masukSebagaiAdmin() {
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        masuk(ADMIN);
    }

    /** Empties every table mid-test, as a new installation, and signs in as its first administrator. */
    void mulaiKosong() {
        DataUji.kosongkan(db);
        masukSebagaiPemasang();
    }

    /**
     * A page on which an official decides, on a phone (Module 13, TU-44): nothing beside the screen,
     * and the decision after everything it is about. The page stays narrow for the decision itself.
     */
    void diLayarSempit(Page p) {
        p.setViewportSize(360, 800);
        assertThat((Boolean) p.evaluate("() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
            .as("tanpa gulir mendatar").isTrue();
        assertThat((Boolean) p.evaluate("""
                () => {
                    const setuju = Array.from(document.querySelectorAll('main button')).filter(b => b.textContent.trim() === 'Setujui').pop()
                    const atas = setuju.getBoundingClientRect().top
                    return Array.from(document.querySelectorAll('main table')).every(t => t.getBoundingClientRect().bottom <= atas)
                }""")).as("putusan sesudah isi").isTrue();
        assertThat((Boolean) p.evaluate("""
                () => Array.from(document.querySelectorAll('main table.susun td'))
                    .every(c => c.dataset.kolom !== undefined && getComputedStyle(c).display !== 'table-cell')"""))
            .as("baris tabel tersusun").isTrue();
    }

    void klik(String tombol) {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(tombol).setExact(true)).click();
    }
}
