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
        page.locator("#kode").fill("evaluasi_dosen");
        page.locator("#judul").fill("Evaluasi dosen oleh mahasiswa");
        page.locator("#sumber").fill("Standar Mutu Contoh, standar dosen butir 2, rev 00");
        page.locator("#jenisKegiatan").selectOption(new SelectOption().setLabel("Survei Kepuasan"));
        page.locator("#cakupan").selectOption("unit");
        page.locator("#pemilik").selectOption("fungsi");
        page.locator("#fungsi").selectOption("penjaminan_mutu");
        page.locator("#unitId").selectOption(new SelectOption().setLabel("STMIK Tazkia"));
        page.locator("#jadwal").selectOption("akademik");
        page.locator("#acuan").selectOption("uas");
        page.locator("#geserHari").fill("-7");
        // Only the fields of the schedule chosen are shown and sent.
        assertThat(page.locator("#hariSesudah")).isHidden();
        page.locator("#hariSebelum").fill("21");
        page.locator("#hariIngat").fill("7");
        page.locator("#tempat").fill("Daring");
        page.locator("#moda").selectOption("daring");
        page.locator("#dijadwalkanSejak").fill("2027-02-01");
        page.locator("#mulai").fill("2027-02-01");
        klik("Tambah kewajiban");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Kewajiban ditambahkan.");
        assertThat(page.locator("dl")).containsText("7 hari sebelum ujian akhir semester");
        page.navigate(url("/kewajiban/v/evaluasi_dosen?bagian=versi"));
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

        // Only an activity of the same type and unit can be chosen, by its date and title; there is none here.
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Tautkan kegiatan"))).hasCount(0);
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Tutup jatuh tempo")).click();
        page.getByLabel("Alasan").fill("Unit belum beroperasi");
        klik("Tutup jatuh tempo");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Jatuh tempo ditutup.");
        assertThat(page.locator("dl")).containsText("Unit belum beroperasi");

        page.navigate(url("/kewajiban/laporan?dari=2027-01-01&sampai=2027-06-30"));
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Laporan kewajiban")))
            .containsText("Teknik Informatika");
        hitunganMembukaDaftarnya("Laporan kewajiban", "Jatuh tempo");
        page.navigate(url("/ringkasan/2027?bagian=kewajiban"));
        hitunganMembukaDaftarnya("Kewajiban", "Jatuh tempo");

        page.navigate(url("/kewajiban/libur"));
        assertThat(page.getByRole(AriaRole.TABLE)).containsText("Awal perkuliahan");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Hari libur").setExact(true)).click();
        var libur = page.getByRole(AriaRole.TABLE);
        assertThat(libur).containsText("29 Januari 2027");
        assertThat(libur).containsText("Libur contoh Januari");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Tetapkan hari libur")).click();
        page.getByLabel("Tahun").fill("2028");
        page.getByLabel("Dasar").fill("Keputusan bersama contoh 2028");
        page.locator("#daftar").fill("1 Januari 2028 Tahun baru contoh");
        klik("Tetapkan hari libur");
        // Refused: the form is shown again with what was typed (UI-44).
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Awali setiap baris dengan tanggal");
        assertThat(page.getByLabel("Dasar")).hasValue("Keputusan bersama contoh 2028");
        assertThat(page.locator("#daftar")).hasValue("1 Januari 2028 Tahun baru contoh");
        page.locator("#daftar").fill("2028-01-01 Tahun baru contoh");
        klik("Tetapkan hari libur");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Hari libur tahun 2028 ditetapkan.");
        assertThat(page.getByRole(AriaRole.TABLE)).containsText("1 Januari 2028");
        page.getByLabel("Tahun").selectOption("2027");
        klik("Tampilkan");
        assertThat(page.getByRole(AriaRole.TABLE)).containsText("Libur contoh Januari");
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

    /** TU-79: each count of the table opens a list of that many rows. */
    private void hitunganMembukaDaftarnya(String tabel, String daftar) {
        java.util.Map<String, Integer> jumlah = new java.util.LinkedHashMap<>();
        page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName(tabel).setExact(true)).locator("a.hitungan").all()
            .forEach(a -> jumlah.put(a.getAttribute("href"), Integer.valueOf(a.innerText())));
        org.assertj.core.api.Assertions.assertThat(jumlah).isNotEmpty();
        jumlah.forEach((alamat, n) -> {
            page.navigate(url(alamat));
            assertThat(page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Halaman daftar"))).containsText("dari " + n);
            assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName(daftar)).locator("tbody tr")).hasCount(Math.min(n, 25));
        });
    }
}
