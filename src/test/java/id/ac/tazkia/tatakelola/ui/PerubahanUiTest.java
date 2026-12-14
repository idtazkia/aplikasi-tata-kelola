package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Change set pages beyond the main flow of OrganisasiUiTest: every item kind described in words,
 * form validation, removing an item, withdrawing a draft, removing a person, correcting a unit
 * name, and the import page's refusals.
 */
class PerubahanUiTest extends SejarahUiTestBase {

    @BeforeEach
    void admin() {
        masukSebagaiAdmin();
    }


    static final Pattern UUID_TEKS = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;

    UUID draf(String judul, ItemPerubahan... item) {
        UUID id = perubahan.buatDraf(new Perubahan(null, judul, LocalDate.of(2027, 1, 1), "hari", "sk", "SK uji", "persetujuan"));
        for (ItemPerubahan i : item) {
            perubahan.tambahItem(id, i);
        }
        return id;
    }

    @Test
    void setiapJenisButirDiuraikanDenganNama() {
        UUID orang = Uuid7.baru();
        UUID unit = Uuid7.baru();
        UUID jabatan = Uuid7.baru();
        UUID id = draf("Semua jenis butir",
            new ItemPerubahan.CatatOrang(orang, "pegawai", "Rudi Contoh", "rudi@contoh.invalid", "000-0000-0000",
                "T-0100", null, null, "S.Kom."),
            new ItemPerubahan.DirikanUnit(unit, "bagian", "HUMAS-2", "Bagian Humas", h.id("stmik"), List.of(h.id("humas"))),
            new ItemPerubahan.GantiNamaUnit(h.id("lab"), "LAB", "Laboratorium Terpadu"),
            new ItemPerubahan.PindahUnit(h.id("lppm"), h.id("stmik")),
            new ItemPerubahan.BubarkanUnit(h.id("humas")),
            new ItemPerubahan.DirikanJabatan(jabatan, unit, "KABAG-HUMAS", "Kepala Bagian Humas", h.id("wk2"), "kabag.humas", null),
            new ItemPerubahan.GantiNamaJabatan(h.id("kabag_lab"), "KABAG-LAB", "Kepala Laboratorium Terpadu"),
            new ItemPerubahan.PindahJabatan(h.id("operator_pddikti"), h.id("aak")),
            new ItemPerubahan.UbahGarisLapor(h.id("kepala_lppm"), h.id("wk1")),
            new ItemPerubahan.HapusJabatan(h.id("sekretaris_lpm")),
            new ItemPerubahan.TetapkanUrutanPlh(h.id("ketua"), List.of(h.id("wk1"), h.id("wk2"))),
            new ItemPerubahan.Angkat(jabatan, orang, "plt", LocalDate.of(2027, 6, 30)),
            new ItemPerubahan.Akhiri(h.id("kabag_perpus"), h.id("joko")),
            new ItemPerubahan.CatatKetidakhadiran(h.id("wk2"), h.id("sari"), LocalDate.of(2027, 1, 10)),
            new ItemPerubahan.UbahGelar(h.id("sari"), "Dr.", "M.Kom."),
            new ItemPerubahan.UbahKebijakanPelaksana(14));

        page.navigate(url("/perubahan/" + id));
        Locator butir = page.locator("ol.butir > li");
        assertThat(butir).hasCount(16);
        assertThat(butir.nth(0)).containsText("Catat pegawai Rudi Contoh (NIP T-0100)");
        assertThat(butir.nth(1)).containsText("Dirikan bagian Bagian Humas [HUMAS-2] di bawah STMIK Tazkia, meneruskan Sekretariat Humas dan Protokoler");
        assertThat(butir.nth(2)).containsText("Ganti nama Laboratorium Komputer menjadi Laboratorium Terpadu [LAB]");
        assertThat(butir.nth(3)).containsText("Pindahkan Bagian Penelitian dan Pengabdian kepada Masyarakat dan LSP ke bawah STMIK Tazkia");
        assertThat(butir.nth(4)).containsText("Bubarkan Sekretariat Humas dan Protokoler");
        assertThat(butir.nth(5)).containsText("Dirikan jabatan Kepala Bagian Humas [KABAG-HUMAS] di Bagian Humas, melapor kepada Wakil Ketua Bidang Sumberdaya dan Kerjasama, kode Tawqi kabag.humas");
        assertThat(butir.nth(6)).containsText("Ganti nama jabatan Kepala Laboratorium Komputer menjadi Kepala Laboratorium Terpadu");
        assertThat(butir.nth(7)).containsText("Pindahkan jabatan Operator PDDikti ke Bagian Administrasi Akademik dan Kemahasiswaan");
        assertThat(butir.nth(8)).containsText("melapor kepada Wakil Ketua Bidang Akademik dan Kemahasiswaan");
        assertThat(butir.nth(9)).containsText("Hapus jabatan Sekretaris Lembaga Penjaminan Mutu");
        assertThat(butir.nth(10)).containsText("Plh Ketua, menurut urutan: Wakil Ketua Bidang Akademik dan Kemahasiswaan, Wakil Ketua Bidang Sumberdaya dan Kerjasama");
        assertThat(butir.nth(11)).containsText("Angkat Rudi Contoh sebagai Plt. Kepala Bagian Humas hingga 30 Juni 2027");
        assertThat(butir.nth(12)).containsText("Akhiri Joko Contoh sebagai Kepala Perpustakaan");
        assertThat(butir.nth(13)).containsText("Sari Contoh (Wakil Ketua Bidang Sumberdaya dan Kerjasama) berhalangan hingga 10 Januari 2027");
        assertThat(butir.nth(14)).containsText("Gelar Sari Contoh menjadi: Dr. / M.Kom.");
        assertThat(butir.nth(15)).containsText("Batas hari Plh menjadi 14");
        assertThat(page.locator("ol.butir")).not().containsText(Pattern.compile(UUID_TEKS.pattern()));
    }

    @Test
    void formPerubahanKosongMenampilkanGalatPerKolom() {
        page.navigate(url("/perubahan/baru"));
        klik("Buat perubahan");
        assertThat(page.locator(".galat")).hasCount(6);
        assertThat(page.locator(".galat").first()).hasText("wajib diisi");
    }

    @Test
    void butirTanpaIsianWajibMenampilkanGalatDanMenyimpanIsian() {
        UUID id = draf("Ganti nama");
        page.navigate(url("/perubahan/" + id + "/item/baru?jenis=ganti_nama_unit"));
        page.getByLabel("Kode baru").fill("SDM");
        klik("Tambah butir");
        assertThat(page.locator(".galat")).hasCount(2);
        assertThat(page.getByLabel("Kode baru")).hasValue("SDM");
    }

    @Test
    void butirDihapusLaluDrafDitarik() {
        UUID id = draf("Akan ditarik", new ItemPerubahan.GantiNamaUnit(h.id("lab"), "LAB", "Laboratorium Terpadu"),
            new ItemPerubahan.GantiNamaUnit(h.id("humas"), "HUMAS", "Bagian Humas"));
        page.navigate(url("/perubahan/" + id));
        page.locator("ol.butir").getByText("Hapus").first().click();
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("Butir dihapus");
        // The second item keeps its stored number after the first is gone, and can be removed too.
        assertThat(page.locator("ol.butir > li")).hasCount(1);
        assertThat(page.locator("ol.butir")).containsText("Bagian Humas");
        page.locator("ol.butir").getByText("Hapus").click();
        assertThat(page.getByText("Belum ada butir.")).isVisible();

        page.onceDialog(d -> d.accept());
        klik("Tarik draf");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("Draf ditarik");
        assertThat(page.locator("dl.data")).containsText("Ditarik");
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Tambah butir"))).hasCount(0);
    }

    /** The list is filtered, then read page by page. */
    @Test
    void daftarDisaringDanBerhalaman() {
        for (int i = 1; i <= 27; i++) {
            draf("Draf contoh " + i);
        }
        page.navigate(url("/perubahan"));
        page.getByLabel("Judul atau dasar").fill("draf contoh");
        page.getByLabel("Status").selectOption("draf");
        klik("Tampilkan");
        Locator baris = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Perubahan organisasi")).locator("tbody tr");
        assertThat(baris).hasCount(25);
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Berikutnya")).click();
        assertThat(baris).hasCount(2);
        assertThat(page.getByLabel("Judul atau dasar")).hasValue("draf contoh");
    }

    @Test
    void ts43OrangSalahInputDihapus() {
        UUID salah = Uuid7.baru();
        new PersetujuanUji(db, perubahan, persetujuan).berlakukan(new Perubahan(null, "Salah input",
                LocalDate.of(2027, 1, 1), "hari", "bukti_lain", "Formulir pegawai", "persetujuan"),
            List.of(new ItemPerubahan.CatatOrang(salah, "pegawai", "Salah Contoh", "salah@contoh.invalid",
                "000-0000-0000", "T-0999", null, null, null)));
        page.navigate(url("/organisasi/orang/" + salah));
        page.onceDialog(d -> d.accept());
        page.getByText("Hapus orang").click();
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("Orang dihapus");
        assertThat(page.locator("table")).not().containsText("Salah Contoh");
    }

    @Test
    void ts42KoreksiNamaUnit() {
        page.navigate(url("/organisasi/unit/" + h.id("lab") + "?tanggal=2026-01-01&aksi=koreksi"));
        page.getByLabel("Nama yang benar").fill("Laboratorium Komputasi");
        page.getByLabel("Alasan").fill("Salah ketik pada SOTK");
        page.onceDialog(d -> d.accept());
        klik("Koreksi nama");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("Laboratorium Komputasi");
        page.navigate(url("/organisasi?tanggal=2024-03-01&bagian=unit"));
        assertThat(page.locator(".unit[data-kode='LAB']")).containsText("Laboratorium Komputasi");
    }

    @Test
    void halamanTanpaTanggalMenujuHariIni() {
        page.navigate(url("/organisasi"));
        assertThat(page).hasURL(Pattern.compile("/organisasi\\?tanggal=\\d{4}-\\d{2}-\\d{2}$"));
        page.navigate(url("/organisasi/fakta-tanpa-sk"));
        assertThat(page).hasURL(Pattern.compile("tanggal=\\d{4}-\\d{2}-\\d{2}$"));
        page.navigate(url("/organisasi/unit/" + h.id("lab")));
        assertThat(page).hasURL(Pattern.compile("tanggal=\\d{4}-\\d{2}-\\d{2}$"));
    }

    @Test
    void ts02ImporBerhentiPadaPerubahanYangDitolak() throws IOException {
        mulaiKosong();
        String berkas;
        try (InputStream in = getClass().getResourceAsStream(BERKAS)) {
            berkas = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        byte[] tanpaPembubaran = berkas.replace("      - {jenis: bubarkan_unit, unit: ybc}\n", "").getBytes(StandardCharsets.UTF_8);
        page.navigate(url("/impor"));
        page.getByLabel("File YAML").setInputFiles(new FilePayload("sejarah.yaml", "application/yaml", tanpaPembubaran));
        klik("Impor");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Impor berhenti pada perubahan ke-3");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Hanya boleh ada satu unit puncak");
    }

    @Test
    void berkasImporTidakSesuaiFormat() {
        mulaiKosong();
        page.navigate(url("/impor"));
        page.getByLabel("File YAML").setInputFiles(new FilePayload("salah.yaml", "application/yaml",
            "jenis_unit: []\n".getBytes(StandardCharsets.UTF_8)));
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Impor")).click();
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("File tidak sesuai format: isian wajib tidak ada: perubahan");
    }
}
