package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.organisasi.JenisUnit;
import id.ac.tazkia.tatakelola.organisasi.JenisUnitRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The unit type pages as a user sees them. */
class JenisUnitUiTest extends PlaywrightTestBase {

    @Autowired
    JenisUnitRepository repo;
    @Autowired
    JdbcClient db;

    /**
     * The server runs in its own thread, so tests cannot roll back its transactions. Each test
     * starts from empty tables instead, as a new installation, signed in as its first administrator.
     */
    @BeforeEach
    void kosongkan() {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        masukSebagaiPemasang();
    }

    @AfterEach
    void bersihkan() {
        tutupKonteks();
        DataUji.kosongkan(db);
    }

    private Locator baris(String kode) {
        return page.locator("tr[data-kode='" + kode + "']");
    }

    private void klikSimpan() {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Simpan")).click();
    }

    private void isiDanSimpan(String kode, String nama) {
        page.getByLabel("Kode").fill(kode);
        page.getByLabel("Nama").fill(nama);
        klikSimpan();
    }

    @Test
    void tambahMunculDiDaftar() {
        page.navigate(url("/jenis-unit/baru"));
        isiDanSimpan("prodi", "Program Studi");

        assertThat(page).hasURL(url("/jenis-unit"));
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("prodi disimpan");
        assertThat(baris("prodi")).containsText("Program Studi");
    }

    @Test
    void kodeGandaDitolak() {
        repo.save(new JenisUnit("prodi", "Program Studi"));

        page.navigate(url("/jenis-unit/baru"));
        isiDanSimpan("prodi", "Nama Lain");

        assertThat(page.locator(".galat")).hasText("kode sudah digunakan");
        assertThat(page.getByLabel("Nama")).hasValue("Nama Lain");
    }

    @Test
    void isianTidakSahMenampilkanPesanPerKolom() {
        page.navigate(url("/jenis-unit/baru"));
        isiDanSimpan("Prodi", "");

        assertThat(page.locator(".galat")).hasCount(2);
        assertThat(page.locator(".galat").first()).containsText("huruf kecil");
        assertThat(page.locator(".galat").last()).hasText("wajib diisi");
    }

    @Test
    void ubahKodeDanNama() {
        repo.save(new JenisUnit("upt", "UPT"));

        page.navigate(url("/jenis-unit"));
        baris("upt").getByText("Ubah").click();
        isiDanSimpan("upt_pusat", "UPT Pusat");

        assertThat(baris("upt_pusat")).containsText("UPT Pusat");
        assertThat(baris("upt")).hasCount(0);
    }

    @Test
    void ubahKeKodeYangSudahDipakaiDitolak() {
        repo.save(new JenisUnit("prodi", "Program Studi"));
        repo.save(new JenisUnit("upt", "UPT"));

        page.navigate(url("/jenis-unit"));
        baris("upt").getByText("Ubah").click();
        isiDanSimpan("prodi", "UPT");

        assertThat(page.locator(".galat")).hasText("kode sudah digunakan");
        page.navigate(url("/jenis-unit"));
        assertThat(baris("upt")).isVisible();
    }

    @Test
    void hapusSetelahKonfirmasi() {
        repo.save(new JenisUnit("biro", "Biro"));

        page.navigate(url("/jenis-unit"));
        page.onceDialog(dialog -> dialog.accept());
        baris("biro").getByText("Hapus").click();

        assertThat(page.getByRole(AriaRole.STATUS)).containsText("biro dihapus");
        assertThat(page.getByText("Belum ada jenis unit.")).isVisible();
    }

    @Test
    void hapusDibatalkanTidakMenghapus() {
        repo.save(new JenisUnit("biro", "Biro"));

        page.navigate(url("/jenis-unit"));
        page.onceDialog(dialog -> dialog.dismiss());
        baris("biro").getByText("Hapus").click();

        assertThat(baris("biro")).isVisible();
    }
}
