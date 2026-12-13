package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FormData;
import com.microsoft.playwright.options.RequestOptions;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.bersama.Peran;
import java.util.UUID;
import java.util.regex.Pattern;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * The Access scenarios that have a page (docs/modules/02-access/test-scenarios.md). Every test
 * starts from the imported history with nobody signed in; Eko Contoh has no role, Wati Contoh is
 * the administrator of organization data where a test needs one, Tono Contoh the system
 * administrator.
 */
class AksesUiTest extends SejarahUiTestBase {

    static final String EKO = "eko@contoh.invalid";
    static final String TONO = "tono@contoh.invalid";
    static final String SEMUA_PEGAWAI = "Hanya pegawai institusi yang tercatat yang dapat masuk.";

    private void masukSebagaiAdminSistem(Page p) {
        akses.beriPeran(h.id("tono"), Peran.ADMIN_SISTEM, "Pengelola akses");
        masuk(p, TONO);
    }

    private int jejak(String aksi) {
        return db.sql("select count(*) from jejak where aksi = ?").param(aksi).query(Integer.class).single();
    }

    private Locator alert(Page p) {
        return p.getByRole(AriaRole.ALERT);
    }

    /** The page answers 403, which the browser also reports on the console: expected here, so not a page error. */
    private void tidakBerwenang(Page p, String path) {
        p.navigate(url(path));
        assertThat(p.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Tidak berwenang"))).isVisible();
        galatHalaman.removeIf(g -> g.contains("status of 403"));
    }

    @Test
    void ta01HalamanMemintaMasukLaluKembali() {
        page.navigate(url("/organisasi"));
        assertThat(page).hasURL(Pattern.compile("/masuk$"));
        masuk(EKO);
        assertThat(page).hasURL(Pattern.compile("/organisasi"));
        assertThat(page.locator("header")).containsText("Eko Contoh");
        Assertions.assertThat(jejak("masuk")).isEqualTo(1);
    }

    @Test
    void ta02SurelBelumTerverifikasi() {
        masuk(page, EKO, EKO, false, "contoh.invalid");
        assertThat(alert(page)).containsText("belum terverifikasi");
        Assertions.assertThat(jejak("masuk_ditolak")).isEqualTo(1);
    }

    @Test
    void ta03DomainLainDanAkunPribadi() {
        masuk(page, "lain", "seseorang@lain.invalid", true, "lain.invalid");
        assertThat(alert(page)).containsText("Hanya akun Google institusi");
        masuk(page, "pribadi", EKO, true, null);
        assertThat(alert(page)).containsText("Hanya akun Google institusi");
    }

    @Test
    void ta04PihakLuarDanSurelTakDikenalSamaPesannya() {
        masuk("hadi@contoh.invalid");
        String pesanHadi = alert(page).textContent();
        masuk("tidak.ada@contoh.invalid");
        assertThat(alert(page)).hasText(pesanHadi);
        Assertions.assertThat(pesanHadi).contains(SEMUA_PEGAWAI);
    }

    @Test
    void ta05SubjekYangSamaDiterimaSubjekLainDitolak() {
        masuk(EKO);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Keluar")).click();
        masuk(EKO);
        assertThat(page.locator("header")).containsText("Eko Contoh");

        Page lain = halamanLain();
        masuk(lain, "subjek-lain", EKO, true, "contoh.invalid");
        assertThat(alert(lain)).containsText("tidak cocok dengan akun yang tercatat");
    }

    @Test
    void ta06Keluar() {
        masuk(EKO);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Keluar")).click();
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("Sudah keluar");
        page.navigate(url("/organisasi"));
        assertThat(page).hasURL(Pattern.compile("/masuk$"));
        Assertions.assertThat(jejak("keluar")).isEqualTo(1);
    }

    @Test
    void ta08InstalasiBaruAdministratorPertama() {
        DataUji.kosongkan(db);
        masukSebagaiPemasang();
        assertThat(page.locator("header")).containsText("Administrator instalasi");
        page.navigate(url("/impor"));
        assertThat(page.getByLabel("Berkas YAML")).isVisible();
        assertThat(page.getByRole(AriaRole.NAVIGATION)).containsText("Akses");

        Page lain = halamanLain();
        masuk(lain, EKO);
        assertThat(alert(lain)).containsText(SEMUA_PEGAWAI);
    }

    @Test
    void ta09AkunInstalasiBerakhirSetelahAdaAdministratorSistem() {
        masukSebagaiPemasang();
        page.navigate(url("/akses"));
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Sari Contoh")).click();
        page.getByLabel("Peran", new Page.GetByLabelOptions().setExact(true)).selectOption(Peran.ADMIN_SISTEM.kode());
        page.getByLabel("Alasan", new Page.GetByLabelOptions().setExact(true)).fill("Administrator sistem institusi");
        klik("Beri peran");
        String berakhir = "Akun instalasi berakhir karena institusi sudah memiliki administrator sistem";
        assertThat(alert(page)).containsText(berakhir);
        masukSebagaiPemasang();
        assertThat(alert(page)).containsText(berakhir);
    }

    @Test
    void ta11TanpaPeranHanyaMembaca() {
        masuk(EKO);
        page.navigate(url("/organisasi"));
        assertThat(page.locator(".unit").first()).isVisible();
        assertThat(page.getByRole(AriaRole.NAVIGATION)).not().containsText("Perubahan");
        assertThat(page.getByRole(AriaRole.NAVIGATION)).not().containsText("Akses");
        tidakBerwenang(page, "/perubahan");
        tidakBerwenang(page, "/impor");
        tidakBerwenang(page, "/jenis-unit");
        tidakBerwenang(page, "/akses");
        page.navigate(url("/organisasi/orang/" + h.id("rina")));
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Koreksi data"))).not().isVisible();
    }

    @Test
    void ta12Ta13PeranBerlakuPadaKlikBerikutnya() {
        Page eko = halamanLain();
        masuk(eko, EKO);
        tidakBerwenang(eko, "/perubahan");

        masukSebagaiAdminSistem(page);
        page.navigate(url("/akses/orang/" + h.id("eko")));
        page.getByLabel("Peran", new Page.GetByLabelOptions().setExact(true)).selectOption(Peran.ADMIN_ORGANISASI.kode());
        page.getByLabel("Alasan", new Page.GetByLabelOptions().setExact(true)).fill("Membantu impor data");
        klik("Beri peran");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Riwayat peran")))
            .containsText("oleh Tono Contoh: Membantu impor data");

        eko.navigate(url("/perubahan"));
        assertThat(eko.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Perubahan Organisasi"))).isVisible();

        page.getByLabel("Alasan pencabutan").fill("Impor selesai");
        klik("Cabut");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Riwayat peran")))
            .containsText("oleh Tono Contoh: Impor selesai");
        tidakBerwenang(eko, "/perubahan");
    }

    @Test
    void ta14PemberianPeranYangDitolak() {
        masukSebagaiAdminSistem(page);
        page.navigate(url("/akses/orang/" + h.id("eko")));
        klik("Beri peran");
        assertThat(alert(page)).containsText("Alasan pemberian peran wajib diisi");

        page.getByLabel("Alasan", new Page.GetByLabelOptions().setExact(true)).fill("Pertama");
        klik("Beri peran");
        page.getByLabel("Alasan", new Page.GetByLabelOptions().setExact(true)).fill("Kedua");
        klik("Beri peran");
        assertThat(alert(page)).containsText("sudah memegang peran tersebut");

        page.navigate(url("/akses/orang/" + h.id("hadi")));
        page.getByLabel("Alasan", new Page.GetByLabelOptions().setExact(true)).fill("Bukan pegawai");
        klik("Beri peran");
        assertThat(alert(page)).containsText("Peran hanya dapat diberikan kepada pegawai");
    }

    @Test
    void ta15PlhMenjalankanJabatanPemegangBerhalangan() {
        Page budi = halamanLain();
        masuk(budi, "budi@contoh.invalid");
        masuk("rina@contoh.invalid");

        budi.navigate(url("/saya?tanggal=2026-05-12"));
        var jabatanBudi = budi.getByRole(AriaRole.LIST, new Page.GetByRoleOptions().setName("Jabatan yang dijalankan"));
        assertThat(jabatanBudi).containsText("Plh. Ketua");
        assertThat(jabatanBudi).containsText("Wakil Ketua I");
        page.navigate(url("/saya?tanggal=2026-05-12"));
        assertThat(page.getByText("Tidak menjalankan jabatan pada tanggal ini.")).isVisible();

        budi.navigate(url("/saya?tanggal=2026-05-16"));
        assertThat(jabatanBudi).not().containsText("Plh.");
        page.navigate(url("/saya?tanggal=2026-05-16"));
        assertThat(page.getByRole(AriaRole.LIST, new Page.GetByRoleOptions().setName("Jabatan yang dijalankan")))
            .hasText("Ketua");
    }

    @Test
    void ta16PltDenganNamaJabatanHariIni() {
        masuk("sari@contoh.invalid");
        page.navigate(url("/saya"));
        var jabatan = page.getByRole(AriaRole.LIST, new Page.GetByRoleOptions().setName("Jabatan yang dijalankan"));
        assertThat(jabatan).containsText("Wakil Ketua Bidang Sumberdaya dan Kerjasama");
        assertThat(jabatan).containsText("Plt. Koordinator Program Studi Sistem Informasi");
    }

    @Test
    void ta17BlokirMengakhiriSesiDanMenolakMasuk() {
        Page eko = halamanLain();
        masuk(eko, EKO);

        masukSebagaiAdminSistem(page);
        page.navigate(url("/akses/orang/" + h.id("eko")));
        page.getByLabel("Alasan pemblokiran").fill("Mengundurkan diri");
        klik("Blokir");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("diblokir");

        eko.navigate(url("/organisasi"));
        assertThat(alert(eko)).containsText("Akses akun ini diblokir");
        masuk(eko, EKO);
        assertThat(alert(eko)).containsText("Akses akun ini diblokir");

        page.getByLabel("Alasan membuka blokir").fill("Kembali bekerja");
        klik("Buka blokir");
        masuk(eko, EKO);
        assertThat(eko.locator("header")).containsText("Eko Contoh");
    }

    @Test
    void ta18DataPribadiOrangLainTersembunyi() {
        masuk(EKO);
        page.navigate(url("/organisasi/orang/" + h.id("rina")));
        assertThat(page.locator("dl.data")).containsText("rina@contoh.invalid");
        assertThat(page.locator("dl.data")).not().containsText("Ponsel");
        assertThat(page.locator("dl.data")).not().containsText("NIP");
        page.navigate(url("/organisasi/orang/" + h.id("eko")));
        assertThat(page.locator("dl.data")).containsText("Ponsel");
        assertThat(page.locator("dl.data")).containsText("T-0001");
        Assertions.assertThat(jejak("lihat_data_pribadi")).isZero();
    }

    @Test
    void ta19AdministratorMelihatDanDicatat() {
        masukSebagaiAdmin();
        page.navigate(url("/organisasi/orang/" + h.id("rina")));
        assertThat(page.locator("dl.data")).containsText("T-0002");
        page.navigate(url("/organisasi/orang/" + h.id("wati")));
        Assertions.assertThat(db.sql("""
                select j.uraian from jejak j join akun a on a.id = j.akun_id join orang o on o.id = a.orang_id
                where j.aksi = 'lihat_data_pribadi' and o.email = ?""").param(ADMIN).query(String.class).list())
            .containsExactly("Melihat data pribadi Rina Contoh");
    }

    @Test
    void ta22JejakMenampilkanTindakanDanPelakunya() {
        masukSebagaiAdmin();
        page.navigate(url("/organisasi/unit/" + h.id("lab") + "?tanggal=2026-01-01"));
        page.getByLabel("Nama yang benar").fill("Laboratorium Komputasi");
        page.getByLabel("Alasan").fill("Salah ketik pada SOTK");
        page.onceDialog(d -> d.accept());
        klik("Koreksi");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("Laboratorium Komputasi");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Keluar")).click();

        masukSebagaiAdminSistem(page);
        page.navigate(url("/akses/jejak"));
        var tabel = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Jejak audit"));
        var koreksi = tabel.locator("tr", new Locator.LocatorOptions().setHasText("Mengoreksi"));
        assertThat(koreksi).containsText("Wati Contoh");
        assertThat(koreksi).containsText("Administrator data organisasi");
        assertThat(koreksi).containsText("Laboratorium Komputasi");
        var impor = tabel.locator("tr", new Locator.LocatorOptions().setHasText("Mengimpor sejarah"));
        assertThat(impor).containsText("Administrator instalasi");

        page.getByLabel("Tindakan").selectOption("koreksi");
        klik("Tampilkan");
        assertThat(tabel.locator("tbody tr")).hasCount(1);
    }

    @Test
    void ta25FormulirTanpaTokenDitolak() {
        masukSebagaiAdminSistem(page);
        UUID eko = h.id("eko");
        APIResponse r = page.request().post(url("/akses/orang/" + eko + "/blokir"),
            RequestOptions.create().setForm(FormData.create().set("alasan", "Tanpa token")).setMaxRedirects(0));
        Assertions.assertThat(r.status()).isEqualTo(403);
        Assertions.assertThat(
            db.sql("select count(*) from blokir_masuk").query(Integer.class).single()).isZero();
    }

    @Test
    void ta26KebijakanKeamananKonten() {
        masuk(EKO);
        Response r = page.navigate(url("/organisasi/orang"));
        Assertions.assertThat(r.headers().get("content-security-policy"))
            .contains("script-src 'self'").contains("frame-ancestors 'none'");
    }
}
