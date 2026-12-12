package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import org.junit.jupiter.api.Test;

/** The home page in the browser (docs/modules/12-home/test-scenarios.md, TB-30), on the data of the obligation pages. */
class BerandaUiTest extends KewajibanUiTestBase {

    private Locator kalender() {
        return page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Kalender"));
    }

    private void tautan(String nama) {
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(nama).setExact(true)).click();
    }

    @Test
    void tb30SesudahMasuk() {
        masuk(ADMIN);
        siapkan();
        masuk("sari@contoh.invalid");
        assertThat(page).hasTitle("Beranda — Tata Kelola");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Kalender Februari 2027"))).isVisible();
        Locator tugas = page.getByRole(AriaRole.LIST, new Page.GetByRoleOptions().setName("Tugas").setExact(true));
        assertThat(tugas.getByRole(AriaRole.LISTITEM).first()).containsText("Pengumpulan RPS dan kontrak kuliah");
        assertThat(tugas.getByRole(AriaRole.LISTITEM).first()).containsText("21 hari lagi, 22 Februari 2027");
        assertThat(kalender()).containsText("Awal semester genap 2026/2027");
        assertThat(kalender()).containsText("Libur contoh Februari");
        assertThat(kalender().locator("td[aria-current=date]")).containsText("1 Februari 2027");
        Locator rps = kalender().getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("Pengumpulan RPS"));
        assertThat(rps).containsText("2 unit");

        page.getByLabel("Unit").selectOption(new SelectOption().setLabel("Sistem Informasi"));
        klik("Tampilkan");
        assertThat(rps).containsText("Sistem Informasi");
        assertThat(kalender()).containsText("Libur contoh Februari");

        tautan("Bulan berikutnya");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Kalender Maret 2027"))).isVisible();
        assertThat(page.getByLabel("Unit")).not().hasValue("");
        tautan("Satu tahun");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Juni 2027").setExact(true)))
            .containsText("Audit mutu internal");
        tautan("Per bulan");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Kalender Februari 2027"))).isVisible();

        rps.click();
        assertThat(page.locator("h1")).containsText("Pengumpulan RPS dan kontrak kuliah");
    }

    @Test
    void tb04TanpaTugas() {
        masuk(ADMIN);
        siapkan();
        masuk("eko@contoh.invalid");
        assertThat(page.getByText("Tidak ada tugas sampai 30 hari ke depan.")).isVisible();
        page.setViewportSize(390, 800);
        assertThat(kalender()).containsText("Libur contoh Februari");
        assertThat(kalender().getByText("17 Februari 2027", new Locator.GetByTextOptions().setExact(true))).isVisible();
    }
}
