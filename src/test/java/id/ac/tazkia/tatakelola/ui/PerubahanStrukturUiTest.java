package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.organisasi.AturanInduk;
import id.ac.tazkia.tatakelola.organisasi.AturanIndukRepository;
import id.ac.tazkia.tatakelola.organisasi.JenisUnit;
import id.ac.tazkia.tatakelola.organisasi.JenisUnitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** End-to-end Playwright test for change sets, preview, enactment, and structure views. */
class PerubahanStrukturUiTest extends PlaywrightTestBase {

    @Autowired
    JenisUnitRepository jenisRepo;

    @Autowired
    AturanIndukRepository aturanRepo;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate tx;

    @BeforeEach
    void kosongkan() {
        tx.executeWithoutResult(status -> {
            jdbc.update("delete from ketidakhadiran");
            jdbc.update("delete from pemegang_jabatan");
            jdbc.update("delete from garis_lapor");
            jdbc.update("delete from jabatan_unit");
            jdbc.update("delete from jabatan_nama");
            jdbc.update("delete from jabatan");
            jdbc.update("delete from unit_pendahulu");
            jdbc.update("delete from unit_induk");
            jdbc.update("delete from unit_nama");
            jdbc.update("delete from unit");
            jdbc.update("delete from item_perubahan");
            jdbc.update("delete from perubahan");
            aturanRepo.deleteAllInBatch();
            jenisRepo.deleteAllInBatch();
        });
    }

    @Test
    void buatDrafPratinjauBerlakukanDanLihatStruktur() {
        JenisUnit yayasan = jenisRepo.save(new JenisUnit("yayasan", "Yayasan"));
        JenisUnit institusi = jenisRepo.save(new JenisUnit("institusi", "Institusi"));
        aturanRepo.save(new AturanInduk(institusi, yayasan));

        page.navigate(url("/perubahan/baru"));
        page.getByLabel("Judul Perubahan").fill("Pendirian Awal");
        page.getByLabel("Tanggal Berlaku").fill("2020-01-01");
        page.getByLabel("Jenis Dasar (pilih secara eksplisit)").selectOption("tidak_terdokumentasi");
        page.getByLabel("Keterangan Dasar").fill("Arsip sejarah pendirian");
        page.getByLabel("Rute").selectOption("impor");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Buat Draf")).click();

        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Pendirian Awal"))).isVisible();

        page.locator("summary", new Page.LocatorOptions().setHasText("Dirikan Unit")).click();
        page.locator("#du-jenis").selectOption(yayasan.getId().toString());
        page.locator("#du-kode").fill("YYS");
        page.locator("#du-nama").fill("Yayasan Tazkia");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Tambah Dirikan Unit")).click();

        assertThat(page.locator("body")).containsText("YYS — Yayasan Tazkia (Yayasan)");

        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Berlakukan perubahan")).click();
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("Perubahan diberlakukan");

        page.navigate(url("/struktur?tanggal=2025-01-01"));
        assertThat(page.locator("body")).containsText("YYS — Yayasan Tazkia");

        page.navigate(url("/struktur/tanpa-sk?tanggal=2025-01-01&impor=true"));
        assertThat(page.locator("body")).containsText("Arsip sejarah pendirian");
    }
}
