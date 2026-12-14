package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import com.microsoft.playwright.options.SelectOption;
import java.io.IOException;
import java.io.InputStream;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The organization pages, driven through the scenarios of test-scenarios.md that a page adds
 * something to: the tree, the Plh prefix, warnings, the draft-preview-enact flow, refusals in
 * words, the ordered choice, corrections, and the import page. The service tests cover the rules
 * themselves.
 */
class OrganisasiUiTest extends SejarahUiTestBase {

    @BeforeEach
    void admin() {
        masukSebagaiAdmin();
    }


    Locator unit(String kode) {
        return page.locator(".unit[data-kode='" + kode + "']");
    }

    Locator jabatan(String kode) {
        return page.locator("ul.jabatan > li[data-kode='" + kode + "']");
    }

    @Test
    void kebijakanKeamananKontenDikirim() {
        Response r = page.navigate(url("/organisasi?tanggal=2026-01-01"));
        assertThat(r.headers().get("content-security-policy")).contains("script-src 'self'").doesNotContain("unsafe");
    }

    @Test
    void ts03StrukturMasaPendiriBertingkat() {
        page.navigate(url("/organisasi?tanggal=2010-01-01&bagian=unit"));
        assertThat(page.locator(".unit")).hasCount(3);
        // TI sits in the list under STMIK, which sits under the foundation.
        assertThat(page.locator(".pohon .pohon .pohon .unit[data-kode='TI']")).hasCount(1);
        assertThat(unit("STMIK-BC")).containsText("STMIK Bahari Contoh");
    }

    @Test
    void tanggalDiubahStrukturDiperbaruiTanpaMemuatUlang() {
        page.navigate(url("/organisasi?tanggal=2010-01-01&bagian=unit"));
        page.getByLabel("Per tanggal").fill("2024-03-01");
        assertThat(unit("LPM")).isVisible();
        assertThat(page).hasURL(Pattern.compile("tanggal=2024-03-01"));
        assertThat(unit("STMIK-TZK")).containsText("STMIK Tazkia");
    }

    @Test
    void ts21PlhDicetakDenganAwalanDanPejabatBerhalangan() {
        page.navigate(url("/organisasi?tanggal=2026-05-13&bagian=unit"));
        assertThat(jabatan("KETUA")).containsText("Budi Contoh, M.Kom.");
        assertThat(jabatan("KETUA")).containsText("Plh. Ketua");
        assertThat(jabatan("KETUA")).containsText("berhalangan");
    }

    /** TS-12 on the page: the chart follows the reporting lines of the date, the structure page opens with it. */
    @Test
    void ts12BaganMengikutiGarisLapor() {
        page.navigate(url("/organisasi?tanggal=2026-05-31"));
        Locator bagan = page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Bagan organisasi"));
        assertThat(bagan.locator("li:has(> [data-kode='WK1']) > ul > li > [data-kode='KABAG-APK']")).hasCount(1);
        page.getByLabel("Per tanggal").fill("2026-06-01");
        assertThat(page).hasURL(Pattern.compile("tanggal=2026-06-01"));
        assertThat(bagan.locator("li:has(> [data-kode='WK2']) > ul > li > [data-kode='KABAG-APK']")).hasCount(1);
        assertThat(bagan.locator("[data-kode='KETUA']")).containsText("Contoh");
        page.setViewportSize(390, 800);
        assertThat((Boolean) page.evaluate("() => document.querySelector('.bagan').scrollWidth <= document.querySelector('.bagan').clientWidth")).isTrue();
    }

    @Test
    void ts23PeringatanPlhMelebihiBatas() {
        page.navigate(url("/organisasi?tanggal=2026-07-31"));
        assertThat(page.getByLabel("Peringatan")).containsText("Plh 45 hari, melebihi batas 30 hari");
        page.navigate(url("/organisasi?tanggal=2026-05-13&bagian=unit"));
        assertThat(page.getByLabel("Peringatan")).hasCount(0);
    }

    @Test
    void ts07RiwayatUnitDenganKetepatanTanggal() {
        page.navigate(url("/organisasi?tanggal=2024-03-01&bagian=unit"));
        unit("STMIK-TZK").getByRole(AriaRole.LINK).click();
        assertThat(page.locator("h1")).hasText("STMIK Tazkia");
                Locator baris = page.locator("table.riwayat tbody tr");
        assertThat(baris).hasCount(4);
        assertThat(baris.nth(0)).containsText("10 Juni 2003");
        assertThat(baris.nth(3)).containsText("Maret 2023");
        assertThat(baris.nth(3)).containsText("STMIK Tazkia");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Koreksi nama")).click();
        assertThat(page.getByLabel("Nama yang benar")).hasValue("STMIK Tazkia");
    }

    @Test
    void ts30FaktaTanpaSk() {
        page.navigate(url("/organisasi/fakta-tanpa-sk?tanggal=2026-04-01&impor=true"));
        assertThat(page.locator("table")).containsText("Joko Contoh sebagai Kepala Perpustakaan (definitif)");
        assertThat(page.locator("table")).containsText("Sekretaris Program Studi Sistem Informasi");
    }

    @Test
    void ts33Ts34DrafPratinjauBerlakukan() {
        buatDraf("Bagian SDM menjadi Bagian Kepegawaian", "2027-01-01");
        tambahButir("Ganti nama unit");
        page.getByLabel("Unit").selectOption(new SelectOption()
            .setLabel("Bagian Sumber Daya Manusia [SDM]"));
        page.getByLabel("Kode baru").fill("SDM");
        page.getByLabel("Nama baru").fill("Bagian Kepegawaian");
        klik("Tambah butir");

        assertThat(page.locator("ol.butir")).containsText("Ganti nama Bagian Sumber Daya Manusia menjadi Bagian Kepegawaian");
        bagian("Pratinjau");
        assertThat(page.locator("table.selisih")).containsText("Bagian Kepegawaian [SDM]");
        page.navigate(url("/organisasi?tanggal=2027-02-01&bagian=unit"));
        assertThat(unit("SDM")).containsText("Bagian Sumber Daya Manusia");

        page.goBack();
        bagian("Persetujuan");
        assertThat(page.getByLabel("Rute persetujuan")).containsText("Ketua Yayasan Tazkia Cendekia");
        assertThat(page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Berlakukan"))).hasCount(0);
        page.onceDialog(d -> d.accept());
        klik("Ajukan");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("diajukan untuk persetujuan");
        assertThat(page.getByLabel("Keputusan")).hasCount(0);

        // TS-47 to TS-51 in the browser: the Ketua proposes, the administrator records the Foundation's decree.
        Page rina = halamanLain();
        masuk(rina, "rina@contoh.invalid");
        rina.navigate(url("/persetujuan"));
        assertThat(rina).hasURL(url("/?tugas=persetujuan"));
        rina.getByText("Putuskan perubahan: Bagian SDM menjadi Bagian Kepegawaian").click();
        diLayarSempit(rina);
        rina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Setujui")).click();
        assertThat(rina.getByRole(AriaRole.STATUS)).containsText("Langkah disetujui");
        // The test clock stands at 10 December 2026 09:00 in Jakarta; times are shown in that zone.
        assertThat(rina.getByLabel("Langkah persetujuan")).containsText("Rina Contoh, sebagai Ketua, 10 Desember 2026 09:00");

        page.navigate(url("/pemberitahuan"));
        assertThat(page.locator("ul.pemberitahuan")).containsText("Ketua Yayasan Tazkia Cendekia");
        page.navigate(url("/persetujuan"));
        page.getByText("Putuskan perubahan: Bagian SDM menjadi Bagian Kepegawaian").click();
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Setujui")).click();
        assertThat(page.getByLabel("Rujukan dokumen putusan")).hasAttribute("required", "");
        page.getByLabel("Rujukan dokumen putusan").fill("SK Yayasan uji");
        klik("Setujui");
        assertThat(page.locator("dl.data")).containsText("Diberlakukan");
        assertThat(page.getByLabel("Langkah persetujuan")).containsText("SK Yayasan uji");
        page.navigate(url("/organisasi?tanggal=2027-01-01&bagian=unit"));
        assertThat(unit("SDM")).containsText("Bagian Kepegawaian");
    }

    @Test
    void ts24PenolakanDijelaskanDenganNama() {
        buatDraf("Ketua kedua", "2027-01-01");
        tambahButir("Angkat pemegang jabatan");
        page.getByLabel("Jabatan").selectOption(new SelectOption().setLabel("Ketua"));
        page.getByLabel("Orang").selectOption(new SelectOption().setLabel("Dedi Contoh"));
        page.getByLabel("Status").selectOption("definitif");
        klik("Tambah butir");

        bagian("Pratinjau");
        Locator penolakan = page.locator("#pratinjau .penolakan");
        assertThat(penolakan).containsText("sudah dipegang pejabat definitif");
        assertThat(penolakan).containsText("Bentrok dengan Rina Contoh, M.Kom. (definitif), 1 April 2025 hingga 31 Maret 2030.");
        assertThat(penolakan).not().containsText("constraint");
        assertThat(penolakan).not().containsText(h.id("ketua").toString());
        assertThat(page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Berlakukan"))).hasCount(0);
    }

    @Test
    void ts26UrutanPlhDisusunDenganNaikTurun() {
        buatDraf("Urutan Plh Ketua", "2027-01-01");
        tambahButir("Tetapkan urutan Plh");
        page.getByLabel("Jabatan", new Page.GetByLabelOptions().setExact(true))
            .selectOption(new SelectOption().setLabel("Ketua"));
        Locator urutan = page.locator("fieldset.urutan");
        Locator pilih = urutan.locator("select");
        pilih.selectOption(new SelectOption().setLabel("Wakil Ketua Bidang Sumberdaya dan Kerjasama"));
        urutan.getByText("Tambahkan ke urutan").click();
        pilih.selectOption(new SelectOption().setLabel("Wakil Ketua Bidang Akademik dan Kemahasiswaan"));
        urutan.getByText("Tambahkan ke urutan").click();
        urutan.locator("li").nth(1).getByText("Naik").click();
        assertThat(urutan.locator("li").first()).containsText("Akademik");
        klik("Tambah butir");

        assertThat(page.locator("ol.butir")).containsText(
            "Plh Ketua, menurut urutan: Wakil Ketua Bidang Akademik dan Kemahasiswaan, Wakil Ketua Bidang Sumberdaya dan Kerjasama");
    }

    @Test
    void ts41KoreksiNipDanTs43OrangBerjabatanTidakDihapus() {
        page.navigate(url("/organisasi/orang/" + h.id("tono") + "?aksi=koreksi"));
        page.getByLabel("Data").selectOption("nip");
        page.getByLabel("Nilai yang benar").fill("T-0070");
        page.getByLabel("Alasan").fill("Salah ketik saat impor");
        klik("Koreksi data");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("dikoreksi");
        assertThat(page.locator("dl.data")).containsText("T-0070");

        page.navigate(url("/organisasi/orang/" + h.id("joko")));
        assertThat(page.getByText("Hapus orang")).hasCount(0);
    }

    @Test
    void ts44JenisUnitTerpakaiDitolakDenganPesan() {
        page.navigate(url("/jenis-unit"));
        page.onceDialog(d -> d.accept());
        page.locator("tr[data-kode='bagian']").getByText("Hapus").click();
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("digunakan unit");
        assertThat(page.locator("tr[data-kode='bagian']")).isVisible();
    }

    @Test
    void imporKeAplikasiKosongDanPenolakanImporKedua() throws IOException {
        byte[] isi;
        try (InputStream in = getClass().getResourceAsStream(BERKAS)) {
            isi = in.readAllBytes();
        }
        page.navigate(url("/impor"));
        page.getByLabel("File YAML").setInputFiles(new FilePayload("sejarah.yaml", "application/yaml", isi));
        klik("Impor");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("belum memiliki perubahan");

        mulaiKosong();
        page.navigate(url("/impor"));
        page.getByLabel("File YAML").setInputFiles(new FilePayload("sejarah.yaml", "application/yaml", isi));
        klik("Impor");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("19 perubahan organisasi diimpor");
        assertThat(page.locator("table tbody tr")).hasCount(19);
    }

    private void buatDraf(String judul, String tanggal) {
        page.navigate(url("/perubahan/baru"));
        page.getByLabel("Judul").fill(judul);
        page.getByLabel("Tanggal berlaku").fill(tanggal);
        page.getByLabel("Ketepatan tanggal").selectOption("hari");
        page.getByLabel("Dasar", new Page.GetByLabelOptions().setExact(true)).selectOption("sk");
        page.getByLabel("Keterangan dasar").fill("SK uji");
        page.getByLabel("Rute").selectOption("persetujuan");
        klik("Buat perubahan");
        assertThat(page.locator("h1")).hasText(judul);
    }

    /** Opens a tab of the change set. */
    private void bagian(String nama) {
        Locator tab = page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Bagian perubahan"))
            .getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName(nama));
        tab.click();
        assertThat(tab).hasAttribute("aria-current", "page");
    }

    private void tambahButir(String jenis) {
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Tambah butir")).click();
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(jenis).setExact(true)).click();
        assertThat(page.locator("h1")).hasText(jenis);
    }
}
