package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import org.junit.jupiter.api.Test;

/**
 * Obligation pages: adding an obligation with its schedule, the calendar of occurrences, an owner's
 * own page, the report, and holidays (docs/modules/07-obligations/test-scenarios.md).
 */
class KewajibanUiTest extends KewajibanUiTestBase {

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
        // TU-31: the former page leads to the filter of the to-do list, with what is due later below it.
        assertThat(page).hasURL(url("/?tugas=kewajiban"));
        var tugas = page.locator(".beranda .tugas");
        assertThat(tugas).containsText("Pengumpulan RPS dan kontrak kuliah");
        assertThat(tugas).not().containsText("Audit mutu internal");
    }
}
