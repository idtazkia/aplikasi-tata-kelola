package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.organisasi.AturanInduk;
import id.ac.tazkia.tatakelola.organisasi.AturanIndukRepository;
import id.ac.tazkia.tatakelola.organisasi.JenisUnit;
import id.ac.tazkia.tatakelola.organisasi.JenisUnitRepository;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** The unit type pages as a user sees them. */
class JenisUnitUiTest extends PlaywrightTestBase {

    @Autowired
    JenisUnitRepository repo;

    @Autowired
    AturanIndukRepository aturanRepo;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate tx;

    @BeforeEach
    void kosongkan() {
        // The server runs in its own thread, so tests cannot roll back its transactions.
        // Each test starts from clean tables instead; wrapped in one transaction so deferred
        // coverage triggers see the unit and its rows removed together.
        tx.executeWithoutResult(status -> {
            jdbc.update("delete from unit_induk");
            jdbc.update("delete from unit_nama");
            jdbc.update("delete from unit");
            jdbc.update("delete from perubahan");
            aturanRepo.deleteAllInBatch();
            repo.deleteAllInBatch();
        });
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

        assertThat(page.locator(".galat")).hasText("kode sudah dipakai");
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

        assertThat(page.locator(".galat")).hasText("kode sudah dipakai");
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

    @Test
    void aturanIndukDitampilkanDanDiubah() {
        JenisUnit yayasan = repo.save(new JenisUnit("yayasan", "Yayasan"));
        repo.save(new JenisUnit("fakultas", "Fakultas"));

        page.navigate(url("/jenis-unit/baru"));
        page.getByLabel("Kode").fill("prodi");
        page.getByLabel("Nama").fill("Program Studi");
        page.getByLabel("Fakultas (fakultas)").check();
        klikSimpan();

        assertThat(baris("yayasan")).containsText("Akar");
        assertThat(baris("prodi")).containsText("fakultas");

        baris("prodi").getByText("Ubah").click();
        assertThat(page.getByLabel("Fakultas (fakultas)")).isChecked();
        page.getByLabel("Yayasan (yayasan)").check();
        klikSimpan();

        assertThat(baris("prodi")).containsText("fakultas, yayasan");
        baris("prodi").getByText("Ubah").click();
        assertThat(page.getByLabel("Fakultas (fakultas)")).isChecked();
        assertThat(page.getByLabel("Yayasan (yayasan)")).isChecked();
    }

    @Test
    void hapusJenisYangDipakaiAturanIndukDitolak() {
        JenisUnit yayasan = repo.save(new JenisUnit("yayasan", "Yayasan"));
        JenisUnit institusi = repo.save(new JenisUnit("institusi", "Institusi"));
        aturanRepo.save(new AturanInduk(institusi, yayasan));

        page.navigate(url("/jenis-unit"));
        page.onceDialog(dialog -> dialog.accept());
        baris("yayasan").getByText("Hapus").click();

        assertThat(page.getByRole(AriaRole.ALERT)).containsText("tidak dapat dihapus karena masih dipakai");
        assertThat(baris("yayasan")).isVisible();
    }

    @Test
    void hapusJenisYangDipakaiUnitDitolak() {
        JenisUnit yayasan = repo.save(new JenisUnit("yayasan", "Yayasan"));
        tx.executeWithoutResult(status -> {
            UUID perubahan = UUID.randomUUID();
            UUID unitYayasan = UUID.randomUUID();
            jdbc.update("""
                insert into perubahan (id, judul, tanggal_berlaku, presisi_tanggal, jenis_dasar,
                                       keterangan_dasar, rute)
                values (?, 'Pendirian', ?, 'hari', 'sk', 'SK 1', 'catat_saja')""",
                perubahan, LocalDate.of(2020, 1, 1));
            jdbc.update("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, '[2020-01-01,)')",
                unitYayasan, yayasan.getId());
            jdbc.update("""
                insert into unit_nama (id, unit_id, kode, nama, berlaku, perubahan_buka)
                values (?, ?, 'YYS', 'Yayasan', '[2020-01-01,)', ?)""",
                UUID.randomUUID(), unitYayasan, perubahan);
        });

        page.navigate(url("/jenis-unit"));
        page.onceDialog(dialog -> dialog.accept());
        baris("yayasan").getByText("Hapus").click();

        assertThat(page.getByRole(AriaRole.ALERT)).containsText("tidak dapat dihapus karena masih dipakai");
        assertThat(baris("yayasan")).isVisible();
    }

    @Test
    void hapusAturanIndukYangDipakaiUnitDitolak() {
        JenisUnit yayasan = repo.save(new JenisUnit("yayasan", "Yayasan"));
        JenisUnit institusi = repo.save(new JenisUnit("institusi", "Institusi"));
        aturanRepo.save(new AturanInduk(institusi, yayasan));

        tx.executeWithoutResult(status -> {
            UUID perubahan = UUID.randomUUID();
            UUID unitYayasan = UUID.randomUUID();
            UUID unitInstitusi = UUID.randomUUID();
            jdbc.update("""
                insert into perubahan (id, judul, tanggal_berlaku, presisi_tanggal, jenis_dasar,
                                       keterangan_dasar, rute)
                values (?, 'Pendirian', ?, 'hari', 'sk', 'SK 1', 'persetujuan')""",
                perubahan, LocalDate.of(2020, 1, 1));
            jdbc.update("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, '[2020-01-01,)')",
                unitYayasan, yayasan.getId());
            jdbc.update("""
                insert into unit_nama (id, unit_id, kode, nama, berlaku, perubahan_buka)
                values (?, ?, 'YYS', 'Yayasan', '[2020-01-01,)', ?)""",
                UUID.randomUUID(), unitYayasan, perubahan);
            jdbc.update("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, '[2020-01-01,)')",
                unitInstitusi, institusi.getId());
            jdbc.update("""
                insert into unit_nama (id, unit_id, kode, nama, berlaku, perubahan_buka)
                values (?, ?, 'INST', 'Institusi', '[2020-01-01,)', ?)""",
                UUID.randomUUID(), unitInstitusi, perubahan);
            jdbc.update("""
                insert into unit_induk (id, unit_id, induk_id, berlaku, perubahan_buka)
                values (?, ?, ?, '[2020-01-01,)', ?)""",
                UUID.randomUUID(), unitInstitusi, unitYayasan, perubahan);
        });

        page.navigate(url("/jenis-unit"));
        baris("institusi").getByText("Ubah").click();
        page.getByLabel("Yayasan (yayasan)").uncheck();
        klikSimpan();

        assertThat(page.locator(".galat")).containsText("masih dipakai oleh unit yang ada");
    }
}
