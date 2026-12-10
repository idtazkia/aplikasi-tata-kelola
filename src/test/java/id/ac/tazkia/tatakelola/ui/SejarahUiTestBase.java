package id.ac.tazkia.tatakelola.ui;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import java.io.IOException;
import java.io.InputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Browser tests that start from the imported fabricated history. The server commits in its own
 * threads, so tables are emptied before and after each test instead of rolled back.
 */
abstract class SejarahUiTestBase extends PlaywrightTestBase {

    static final String BERKAS = "/organisasi/sejarah-contoh.yaml";

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah impor;

    ImporSejarah.Hasil h;

    @BeforeEach
    void sejarah() throws IOException {
        kosongkan();
        try (InputStream in = getClass().getResourceAsStream(BERKAS)) {
            h = impor.impor(in);
        }
    }

    @AfterEach
    void kosongkan() {
        db.sql("""
            truncate koreksi, kebijakan_pelaksana, ketidakhadiran, pemegang_jabatan, urutan_plh, garis_lapor,
                     jabatan_unit, jabatan_nama, jabatan, orang_gelar, orang, unit_pendahulu, unit_induk,
                     unit_nama, unit, aturan_induk, jenis_unit, item_perubahan, perubahan""").update();
    }

    void klik(String tombol) {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(tombol).setExact(true)).click();
    }
}
