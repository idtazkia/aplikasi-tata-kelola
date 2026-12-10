package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.organisasi.KoreksiRepository;
import id.ac.tazkia.tatakelola.organisasi.Orang;
import id.ac.tazkia.tatakelola.organisasi.OrangRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** Person management pages as a user sees them (ORG-10, ORG-10a, ORG-27). */
class OrangUiTest extends PlaywrightTestBase {

    @Autowired
    OrangRepository repo;

    @Autowired
    KoreksiRepository koreksiRepo;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate tx;

    @BeforeEach
    void kosongkan() {
        tx.executeWithoutResult(status -> {
            jdbc.update("delete from ketidakhadiran");
            jdbc.update("delete from pemegang_jabatan");
            jdbc.update("delete from orang_gelar");
            koreksiRepo.deleteAllInBatch();
            repo.deleteAllInBatch();
        });
    }

    @Test
    void tambahPegawaiDanEksternal() {
        page.navigate(url("/orang/baru"));
        page.getByLabel("Nama Lengkap (tanpa gelar)").fill("Ahmad Fauzi");
        page.getByLabel("Email").fill("Ahmad@Tazkia.Invalid");
        page.getByLabel("Ponsel").fill("08123456789");
        page.getByLabel("NIP (wajib untuk pegawai, kosongkan untuk eksternal)").fill("199102032021011001");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Simpan")).click();

        assertThat(page).hasURL(url("/orang"));
        assertThat(page.locator("tr[data-email='ahmad@tazkia.invalid']")).containsText("Ahmad Fauzi");

        page.navigate(url("/orang/baru"));
        page.getByLabel("Jenis").selectOption("eksternal");
        page.getByLabel("Nama Lengkap (tanpa gelar)").fill("Ketua Yayasan");
        page.getByLabel("Email").fill("ketua@yayasan.invalid");
        page.getByLabel("Ponsel").fill("08129999999");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Simpan")).click();

        assertThat(page).hasURL(url("/orang"));
        assertThat(page.locator("tr[data-email='ketua@yayasan.invalid']")).containsText("Eksternal");
    }

    @Test
    void pegawaiTanpaNipDitolak() {
        page.navigate(url("/orang/baru"));
        page.getByLabel("Nama Lengkap (tanpa gelar)").fill("Siti Aminah");
        page.getByLabel("Email").fill("siti@tazkia.invalid");
        page.getByLabel("Ponsel").fill("0812000000");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Simpan")).click();

        assertThat(page.locator(".galat")).containsText("pegawai wajib memiliki NIP");
    }

    @Test
    void koreksiWajibAlasanDanTercatatDiRincian() {
        Orang orang = repo.save(new Orang("pegawai", "Nama Lama", "nama@tazkia.invalid", "08123", "NIP-99", null));

        page.navigate(url("/orang/" + orang.getId() + "/koreksi"));
        page.getByLabel("Nama Lengkap (tanpa gelar)").fill("Nama Baru");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Simpan")).click();

        assertThat(page.locator(".galat")).containsText("alasan koreksi wajib diisi");

        page.getByLabel("Alasan Koreksi").fill("Salah ketik saat entri awal");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Simpan")).click();

        assertThat(page).hasURL(url("/orang/" + orang.getId()));
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Nama Baru"))).isVisible();
        assertThat(page.locator("body")).containsText("Salah ketik saat entri awal");
    }
}
