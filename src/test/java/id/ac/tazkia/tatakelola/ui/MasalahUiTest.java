package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** TM-20 of docs/modules/16-discrepancies/test-scenarios.md: the list, and a problem from assignment to closing. */
class MasalahUiTest extends SejarahUiTestBase {

    @Autowired
    ImporRegister imporRegister;

    @BeforeEach
    void register() throws IOException {
        for (String f : new String[] {"register-contoh", "arsip-contoh"}) {
            try (InputStream in = getClass().getResourceAsStream("/register/" + f + ".yaml")) {
                imporRegister.impor(in);
            }
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
    }

    Locator baris() {
        return page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Daftar masalah")).locator("tbody tr");
    }

    void tautan(String nama) {
        page.locator("main").getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName(nama).setExact(true)).click();
    }

    @Test
    void tm20TugaskanTutupBuka() {
        masukSebagaiAdmin();
        page.navigate(url("/masalah"));
        page.getByLabel("Jenis").selectOption("nomor_ganda");
        klik("Tampilkan");
        assertThat(baris()).hasCount(1);
        baris().getByRole(AriaRole.LINK).click();
        assertThat(page.locator("main")).containsText("Nomor pada naskah yang sudah ditandatangani tidak diubah.");
        String masalah = page.url();

        tautan("Tugaskan");
        page.getByLabel("Penanggung jawab").selectOption(new SelectOption().setLabel("Lina Contoh"));
        page.getByLabel("Tenggat").fill("2027-01-20");
        klik("Tugaskan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Penanggung jawab disimpan.");
        tautan("Buka datanya");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Arsip nomor lama")).locator("tbody tr")).hasCount(2);

        masuk("lina@contoh.invalid");
        Assertions.assertThat(page.request().get(url("/masalah")).status()).isEqualTo(403);
        page.setViewportSize(390, 800);
        page.locator("ol[aria-label=Tugas]").getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("Bereskan: ")).click();
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Ganti penanggung jawab"))).hasCount(0);
        Assertions.assertThat((Boolean) page.evaluate("() => document.documentElement.scrollWidth <= document.documentElement.clientWidth")).isTrue();
        tautan("Tutup masalah");
        page.getByLabel("Alasan atau penyelesaian").fill("Dibedakan menurut perihal");
        page.getByLabel("Dokumen pendukung").fill("BA contoh");
        klik("Tutup masalah");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Masalah ditutup.");
        assertThat(page.locator("main")).containsText("Dibedakan menurut perihal");
        page.setViewportSize(1280, 800);

        masuk("eko@contoh.invalid");
        Assertions.assertThat(page.request().get(masalah).status()).isEqualTo(404);

        masuk(ADMIN);
        page.navigate(url("/masalah?ditutup=true"));
        baris().getByRole(AriaRole.LINK).click();
        tautan("Buka kembali");
        page.getByLabel("Alasan").fill("Berita acaranya keliru");
        klik("Buka kembali");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Masalah dibuka kembali.");
    }

    @Test
    void catatMasalahLain() {
        masukSebagaiAdmin();
        page.navigate(url("/masalah"));
        tautan("Catat masalah lain");
        page.getByLabel("Masalah", new Page.GetByLabelOptions().setExact(true)).fill("NIP berbeda pada dua SK");
        page.getByLabel("Penjelasan").fill("SK contoh 1 dan SK contoh 2");
        klik("Catat");
        assertThat(page.locator("h1")).hasText("NIP berbeda pada dua SK");
        page.navigate(url("/masalah?jenis=catatan"));
        assertThat(baris()).hasCount(1);
    }
}
