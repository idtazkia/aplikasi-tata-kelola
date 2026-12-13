package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.RequestOptions;
import id.ac.tazkia.tatakelola.akses.LayananToken;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Peran;
import java.time.LocalDate;
import java.util.UUID;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The page Peran dan izin and the refusals (docs/modules/13-user-interface/test-scenarios.md, TU-07, TU-14, TU-25). */
class PeranUiTest extends SejarahUiTestBase {

    @Autowired
    LayananToken token;

    private void masukSebagaiAdminSistem() {
        akses.beriPeran(h.id("tono"), Peran.ADMIN_SISTEM, "Pengelola akses");
        masuk("tono@contoh.invalid");
    }

    private boolean menggulirMendatar() {
        return (Boolean) page.evaluate("() => document.documentElement.scrollWidth > document.documentElement.clientWidth");
    }

    @Test
    void tu25UbahIzin() {
        masukSebagaiAdminSistem();
        page.navigate(url("/akses/peran"));
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Izin Pegawai"))).containsText("Nomor naskah");
        Assertions.assertThat(menggulirMendatar()).isFalse();
        page.navigate(url("/akses/peran?peran=wakil_ketua&aksi=ubah"));
        assertThat(page.getByLabel("Nomor naskah", new Page.GetByLabelOptions().setExact(true)))
            .hasAccessibleDescription("semua pegawai: boleh, di menu");
        page.navigate(url("/akses/peran"));
        page.setViewportSize(360, 800);
        Assertions.assertThat(menggulirMendatar()).isFalse();
        try {
            page.getByLabel("Peran", new Page.GetByLabelOptions().setExact(true)).selectOption("pegawai");
            page.getByLabel("Bagian").selectOption("MUTU");
            klik("Tampilkan");
            page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Ubah izin")).click();
            page.getByLabel("Rapat tinjauan manajemen").selectOption("MENU");
            Assertions.assertThat(menggulirMendatar()).isFalse();
            klik("Simpan izin");
            assertThat(page.getByRole(AriaRole.STATUS)).containsText("1 izin Pegawai diubah.");
            assertThat(page.getByRole(AriaRole.ROW, new Page.GetByRoleOptions().setName("Rapat tinjauan manajemen"))).containsText("Ya");
            page.navigate(url("/akses/jejak"));
            assertThat(page.locator("main")).containsText("Pegawai, izin Rapat tinjauan manajemen: boleh menjadi boleh, di menu");
        } finally {
            db.sql("update peran_izin set di_menu = false where peran = 'pegawai' and izin = 'LIHAT_RTM'").update();
        }
    }

    @Test
    void tu07Tu14TanpaIzin() {
        masuk("eko@contoh.invalid");
        page.navigate(url("/akses/peran"));
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Tidak berwenang"))).isVisible();
        assertThat(page.locator("main")).containsText("Izin yang diperlukan: Peran dan izin.");
        galatHalaman.removeIf(g -> g.contains("status of 403"));

        Pelaku.tetapkan(db.sql("select id from akun where orang_id = ?").param(h.id("eko")).query(UUID.class).single());
        String kunci = token.buat("Agen uji", LocalDate.of(2027, 1, 10));
        APIResponse r = page.request().post(url("/api/v1/prodi/usulan"), RequestOptions.create()
            .setHeader("Authorization", "Bearer " + kunci).setHeader("Content-Type", "application/json").setData("{}"));
        Assertions.assertThat(r.status()).isEqualTo(403);
        Assertions.assertThat(r.text()).contains("\"izin_kurang\"", "Catat usulan");
        APIResponse boleh = page.request().get(url("/api/v1/unit?cari=si"), RequestOptions.create().setHeader("Authorization", "Bearer " + kunci));
        Assertions.assertThat(boleh.status()).isEqualTo(200);
    }
}
