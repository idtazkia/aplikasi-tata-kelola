package id.ac.tazkia.tatakelola.manual;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.akreditasi.KueriAkreditasi;
import id.ac.tazkia.tatakelola.akreditasi.LayananAkreditasi;
import id.ac.tazkia.tatakelola.akreditasi.LayananInstrumen;
import id.ac.tazkia.tatakelola.akreditasi.LayananPaket;
import id.ac.tazkia.tatakelola.bahan.KueriLembar;
import id.ac.tazkia.tatakelola.bahan.LayananBahan;
import id.ac.tazkia.tatakelola.bahan.LayananLembar;
import id.ac.tazkia.tatakelola.bahan.LayananPermintaanData;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananNaskahKegiatan;
import id.ac.tazkia.tatakelola.akses.LayananToken;
import id.ac.tazkia.tatakelola.prodi.LayananProdi;
import id.ac.tazkia.tatakelola.kewajiban.LayananKewajiban;
import id.ac.tazkia.tatakelola.kewajiban.PemeriksaKewajiban;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.register.LayananAgenda;
import id.ac.tazkia.tatakelola.register.LayananRegister;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import com.microsoft.playwright.options.SelectOption;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import id.ac.tazkia.tatakelola.ui.PlaywrightTestBase;
import id.ac.tazkia.tatakelola.naskah.Blok;
import id.ac.tazkia.tatakelola.surat.JenisSurat;
import id.ac.tazkia.tatakelola.surat.LayananSurat;
import id.ac.tazkia.tatakelola.surat.Tujuan;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import id.ac.tazkia.tatakelola.strategi.RantaiUji;
import id.ac.tazkia.tatakelola.mutu.LayananAudit;
import id.ac.tazkia.tatakelola.mutu.LayananMutu;
import id.ac.tazkia.tatakelola.mutu.KueriMutu;
import id.ac.tazkia.tatakelola.integrasi.LayananAplikasi;
import id.ac.tazkia.tatakelola.integrasi.PemrosesIntegrasi;
import id.ac.tazkia.tatakelola.integrasi.PermintaanUji;
import tools.jackson.databind.json.JsonMapper;
import java.math.BigDecimal;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Takes every screenshot of the user manual (docs/manual), one test per chapter, each on the
 * imported fabricated history (src/test/resources/organisasi/sejarah-contoh.yaml): invented
 * persons, invented emails. No other test takes manual screenshots (UserManualCoverageTest), so
 * nothing a functional test creates shows up in the manual. Dates are fixed, so the pictures do
 * not change with the day the build runs.
 *
 * <pre>./mvnw test -Dtest=ManualScreenshotTest</pre>
 */
class ManualScreenshotTest extends PlaywrightTestBase {

    private static final Path KELUARAN = UserManualGenerator.OUTPUT;
    private static final String TANGGAL = "2026-12-01";

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah impor;
    @Autowired
    LayananAkses akses;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;
    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananRegister register;
    @Autowired
    LayananAgenda agenda;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    id.ac.tazkia.tatakelola.keputusan.LayananTelaah telaah;
    @Autowired
    LayananJenisKegiatan jenisKegiatan;
    @Autowired
    LayananKegiatan kegiatan;
    @Autowired
    LayananNaskahKegiatan naskahKegiatan;
    @Autowired
    LayananToken token;
    @Autowired
    LayananProdi prodi;
    @Autowired
    LayananKewajiban kewajiban;
    @Autowired
    LayananStrategi strategi;
    @Autowired
    KueriStrategi kueriStrategi;
    @Autowired
    PemeriksaKewajiban pemeriksaKewajiban;
    @Autowired
    LayananAudit audit;
    @Autowired
    LayananMutu mutu;
    @Autowired
    KueriMutu kueriMutu;
    @Autowired
    LayananInstrumen instrumen;
    @Autowired
    LayananAkreditasi akreditasi;
    @Autowired
    LayananPaket paketAkreditasi;
    @Autowired
    KueriAkreditasi kueriAkreditasi;
    @Autowired
    LayananAplikasi aplikasi;
    @Autowired
    PemrosesIntegrasi pemrosesIntegrasi;
    @Autowired
    LayananLembar lembar;
    @Autowired
    LayananPermintaanData permintaanData;
    @Autowired
    LayananBahan bahan;
    @Autowired
    LayananSurat surat;

    ImporSejarah.Hasil h;

    @BeforeEach
    void sejarah() throws IOException {
        // A short viewport with full-page captures: each picture is as tall as its page's content.
        page.setViewportSize(1280, 360);
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        try (InputStream in = getClass().getResourceAsStream("/organisasi/sejarah-contoh.yaml")) {
            h = impor.impor(in);
        }
    }

    @AfterEach
    void kosongkan() {
        tutupKonteks();
        DataUji.kosongkan(db);
    }

    /** Screenshot for the manual, referenced from docs/manual as {@code screenshots/<nama>.png}. */
    private void manualScreenshot(String nama) {
        manualScreenshot(page, nama);
    }

    /** The same, from another signed-in browser page (another person). */
    private void manualScreenshot(Page p, String nama) {
        p.screenshot(new Page.ScreenshotOptions().setPath(KELUARAN.resolve("screenshots").resolve(nama + ".png"))
            .setFullPage(true));
    }

    private void klik(String tombol) {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(tombol).setExact(true)).click();
    }

    @Test
    void masuk() {
        page.navigate(url("/masuk"));
        manualScreenshot("masuk/halaman-masuk");

        masuk("hadi@contoh.invalid");
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        manualScreenshot("masuk/ditolak");

        masuk("budi@contoh.invalid");
        page.navigate(url("/saya?tanggal=2026-05-12"));
        manualScreenshot("masuk/akses-saya");

        page.navigate(url("/perubahan"));
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Tidak berwenang"))).isVisible();
        manualScreenshot("masuk/tidak-berwenang");
        // The 403 answer is also reported on the browser console; expected on this page.
        galatHalaman.removeIf(g -> g.contains("status of 403"));
    }

    @Test
    void struktur() {
        masuk("eko@contoh.invalid");
        page.navigate(url("/organisasi?tanggal=" + TANGGAL));
        manualScreenshot("struktur/struktur");
        page.navigate(url("/organisasi?bagian=unit&tanggal=" + TANGGAL));
        manualScreenshot("struktur/unit-jabatan");

        page.navigate(url("/organisasi/unit/" + h.id("lab") + "?tanggal=" + TANGGAL));
        manualScreenshot("struktur/unit");

        page.navigate(url("/organisasi/orang/" + h.id("rina")));
        manualScreenshot("struktur/orang");

        page.navigate(url("/organisasi/fakta-tanpa-sk?tanggal=" + TANGGAL));
        manualScreenshot("struktur/fakta-tanpa-sk");
    }

    @Test
    void imporKoreksi() {
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        masuk("wati@contoh.invalid");
        page.navigate(url("/impor"));
        manualScreenshot("impor-koreksi/impor");
        page.navigate(url("/organisasi/unit/" + h.id("lab") + "?aksi=koreksi&tanggal=" + TANGGAL));
        manualScreenshot("impor-koreksi/koreksi-unit");
        page.navigate(url("/organisasi/orang/" + h.id("joko") + "?aksi=koreksi"));
        manualScreenshot("impor-koreksi/koreksi-orang");
    }

    @Test
    void masalah() throws IOException {
        for (String f : List.of("register-contoh", "arsip-contoh")) {
            try (InputStream in = getClass().getResourceAsStream("/register/" + f + ".yaml")) {
                imporRegister.impor(in);
            }
        }
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        masuk("wati@contoh.invalid");
        page.navigate(url("/masalah"));
        manualScreenshot("masalah/daftar");
        page.navigate(url("/masalah?jenis=nomor_ganda"));
        page.locator("main tbody a").first().click();
        manualScreenshot("masalah/rinci");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Tugaskan").setExact(true)).click();
        manualScreenshot("masalah/tugaskan");
        page.goBack();
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Tutup masalah").setExact(true)).click();
        manualScreenshot("masalah/tutup");
    }

    @Test
    void adminSistem() {
        akses.beriPeran(h.id("tono"), Peran.ADMIN_SISTEM, "Pengelola akses aplikasi");
        masuk("tono@contoh.invalid");
        page.navigate(url("/akses"));
        manualScreenshot("admin-sistem/daftar-akses");

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Wati Contoh")).click();
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Beri peran")).click();
        page.getByLabel("Peran", new Page.GetByLabelOptions().setExact(true)).selectOption(Peran.ADMIN_ORGANISASI.kode());
        page.getByLabel("Alasan", new Page.GetByLabelOptions().setExact(true)).fill("Pengelola data organisasi");
        klik("Beri peran");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("Peran diberikan");
        manualScreenshot("admin-sistem/akses-orang");

        page.navigate(url("/akses/peran"));
        manualScreenshot("admin-sistem/peran-izin");
        page.navigate(url("/akses/peran?peran=wakil_ketua&bagian=MUTU&aksi=ubah"));
        manualScreenshot("admin-sistem/ubah-izin");

        page.navigate(url("/akses/jejak"));
        manualScreenshot("admin-sistem/jejak");
    }

    @Test
    void perubahan() {
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        masuk("wati@contoh.invalid");
        page.navigate(url("/perubahan"));
        manualScreenshot("perubahan/daftar");

        page.navigate(url("/perubahan/baru"));
        page.getByLabel("Judul").fill("Bagian SDM menjadi Bagian Kepegawaian");
        page.getByLabel("Tanggal berlaku").fill("2027-01-01");
        page.getByLabel("Ketepatan tanggal").selectOption("hari");
        page.getByLabel("Dasar", new Page.GetByLabelOptions().setExact(true)).selectOption("sk");
        page.getByLabel("Keterangan dasar").fill("SK Ketua tentang perubahan nama Bagian SDM");
        page.getByLabel("Rute").selectOption("persetujuan");
        manualScreenshot("perubahan/baru");
        klik("Buat perubahan");

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Tambah butir")).click();
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Ganti nama unit")).click();
        page.getByLabel("Unit").selectOption(new SelectOption().setLabel("Bagian Sumber Daya Manusia [SDM]"));
        page.getByLabel("Kode baru").fill("SDM");
        page.getByLabel("Nama baru").fill("Bagian Kepegawaian");
        klik("Tambah butir");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("Butir ditambahkan");
        String halaman = page.url();
        page.navigate(halaman + "?bagian=pratinjau");
        assertThat(page.locator("table.selisih")).isVisible();
        manualScreenshot("perubahan/draf");

        page.navigate(halaman + "?bagian=persetujuan");
        page.onceDialog(d -> d.accept());
        klik("Ajukan");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("diajukan");
        manualScreenshot("perubahan/diajukan");

        UUID id = UUID.fromString(page.url().replaceAll(".*/perubahan/([0-9a-f-]+).*", "$1"));
        setujuiSebagai("rina", id);
        page.navigate(url("/perubahan/" + id + "?aksi=setujui"));
        page.getByLabel("Rujukan dokumen putusan").fill("Surat Yayasan Tazkia Cendekia tentang persetujuan perubahan nama");
        manualScreenshot("perubahan/atas-nama");
    }

    @Test
    void persetujuan() {
        UUID id = perubahan.buatDraf(new Perubahan(null, "Bagian SDM menjadi Bagian Kepegawaian", LocalDate.of(2027, 1, 1),
            "hari", "sk", "SK Ketua tentang perubahan nama Bagian SDM", "persetujuan"));
        perubahan.tambahItem(id, new ItemPerubahan.GantiNamaUnit(h.id("sdm"), "SDM", "Bagian Kepegawaian"));
        persetujuan.ajukan(id);

        masuk("rina@contoh.invalid");
        page.navigate(url("/persetujuan"));
        manualScreenshot("persetujuan/tugas");

        page.getByText("Putuskan perubahan: Bagian SDM menjadi Bagian Kepegawaian").click();
        assertThat(page.locator("section.keputusan")).isVisible();
        manualScreenshot("persetujuan/keputusan");

        page.navigate(url("/pemberitahuan"));
        manualScreenshot("persetujuan/pemberitahuan");
    }

    @Test
    void register() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 10, 9, 0));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        // Signing in creates her account; the numbers below are then allocated under it.
        masuk("wati@contoh.invalid");
        UUID wati = new PersetujuanUji(db, perubahan, persetujuan).akun(h.id("wati"));
        UUID kurikulum = Pelaku.sebagai(wati, () -> {
            UUID id = register.alokasi(new LayananRegister.Permintaan("SK", "KET", "AK", null, LocalDate.of(2027, 1, 10),
                "Penetapan kurikulum Program Studi Sistem Informasi 2024", "keputusan/2027/sk-kurikulum-si", null, false));
            register.lampirkan(id, "sk-kurikulum-si.pdf", "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII));
            register.alokasi(new LayananRegister.Permintaan("SK", "KET", "KP", null, LocalDate.of(2027, 1, 10),
                "Pengangkatan dosen tetap Program Studi Teknik Informatika", null, null, false));
            register.alokasi(new LayananRegister.Permintaan("S", "SI", "AK", "undangan", LocalDate.of(2027, 1, 10),
                "Undangan rapat dosen awal semester", null, null, false));
            agenda.catatMasuk(new LayananAgenda.Masuk("012/SK-YTC/I/2027", "Yayasan Tazkia Cendekia", LocalDate.of(2027, 1, 8),
                LocalDate.of(2027, 1, 10), "Penetapan RKAT 2027", null));
            agenda.dokumenBaru("SOP", "PM", "SOP Audit Mutu Internal", id);
            return id;
        });

        page.navigate(url("/register/alokasi"));
        page.getByLabel("Jenis naskah").selectOption("SK");
        page.getByLabel("Penerbit").selectOption("KET");
        page.getByLabel("Klasifikasi").selectOption("TK");
        page.getByLabel("Perihal").fill("Pembentukan panitia penerimaan mahasiswa baru 2027");
        klik("Pratinjau");
        assertThat(page.getByText("003/SK-KET/TK/STMIK-TZK/2027")).isVisible();
        manualScreenshot("register/alokasi");

        page.navigate(url("/register/nomor/" + kurikulum));
        manualScreenshot("register/nomor");

        page.navigate(url("/register"));
        manualScreenshot("register/cari");

        page.navigate(url("/register/kode"));
        manualScreenshot("register/kode");

        page.navigate(url("/register/masuk"));
        manualScreenshot("register/masuk");

        page.navigate(url("/register/dokumen"));
        manualScreenshot("register/dokumen");
    }

    @Test
    void keputusan() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        TawqiUji.kosongkan();
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Eko Contoh", "eko@contoh.invalid", true);
        TawqiUji.posisi("wk2", "Wakil Ketua II", "Sari Contoh", "sari@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", "Sari Contoh", "sari@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.ti", "Koordinator Program Studi TI", "Dedi Contoh", "dedi@contoh.invalid", false);
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        masuk("wati@contoh.invalid");
        UUID wati = new PersetujuanUji(db, perubahan, persetujuan).akun(h.id("wati"));
        UUID[] id = Pelaku.sebagai(wati, () -> {
            UUID lab = keputusan.buatDraf(new LayananKeputusan.Draf("KET", "KP",
                "Penunjukan Koordinator Laboratorium Komputer", "Kota Contoh", LocalDate.of(2027, 1, 11), null));
            keputusan.simpanBagian(lab, "menimbang", List.of(
                new LayananKeputusan.Bagian("bahwa laboratorium komputer memerlukan koordinator", null),
                new LayananKeputusan.Bagian("bahwa koordinator ditunjuk dengan keputusan Ketua", null)));
            keputusan.simpanBagian(lab, "mengingat", List.of(
                new LayananKeputusan.Bagian("Undang-Undang Nomor 12 Tahun 2012 tentang Pendidikan Tinggi", null)));
            keputusan.simpanDiktum(lab, List.of("Menunjuk Joko Contoh sebagai Koordinator Laboratorium Komputer.",
                "Koordinator bertanggung jawab kepada Wakil Ketua I.", "Keputusan ini berlaku sejak tanggal ditetapkan."));
            keputusan.tambahPembaca(lab, new LayananKeputusan.Pembaca("semua_pegawai", null));
            keputusan.ajukan(lab, "Penunjukan rutin");
            UUID kalender = keputusan.buatDraf(new LayananKeputusan.Draf("KET", "AK",
                "Kalender Akademik Semester Genap 2026/2027", "Kota Contoh", LocalDate.of(2027, 2, 1), null));
            keputusan.simpanDiktum(kalender, List.of("Menetapkan kalender akademik sebagaimana tercantum dalam lampiran."));
            keputusan.tambahPembaca(kalender, new LayananKeputusan.Pembaca("semua_pegawai", null));
            return new UUID[] {lab, kalender};
        });
        TawqiUji.Webhook w = TawqiUji.tandatangani(TawqiUji.satuDokumen());
        HttpRequest r = HttpRequest.newBuilder(URI.create(url("/tawqi/webhook")))
            .header("Content-Type", "application/json").header("X-Tawqi-Signature", w.tanda())
            .header("X-Tawqi-Delivery", w.kiriman()).POST(HttpRequest.BodyPublishers.ofString(w.isi())).build();
        org.assertj.core.api.Assertions.assertThat(HttpClient.newHttpClient().send(r, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(200);

        page.navigate(url("/keputusan"));
        manualScreenshot("keputusan/daftar");

        page.navigate(url("/keputusan/" + id[1] + "/ubah"));
        manualScreenshot("keputusan/draf");

        page.navigate(url("/keputusan/" + id[0]));
        manualScreenshot("keputusan/detail");

        Pelaku.sebagai(wati, () -> {
            telaah.tambahPenelaah(id[1], "telaah", h.id("wk1"));
            telaah.tambahPenelaah(id[1], "telaah", h.id("kepala_lpm"));
            telaah.tambahPenelaah(id[1], "pertimbangan", h.id("ketua_senat"));
            telaah.kirim(id[1]);
            return null;
        });
        masuk("fajar@contoh.invalid");
        page.navigate(url("/keputusan/" + id[1]));
        manualScreenshot("keputusan/telaah");
        masuk("wati@contoh.invalid");

        page.navigate(url("/keputusan/eksternal"));
        manualScreenshot("keputusan/eksternal");

        Pelaku.sebagai(wati, () -> {
            perubahan.berlakukanLangsung(new Perubahan(null, "Plh Ketua", LocalDate.of(2027, 1, 11), "hari", "bukti_lain",
                "Surat tugas", "impor"), List.of(
                new ItemPerubahan.CatatKetidakhadiran(h.id("ketua"), h.id("rina"), LocalDate.of(2027, 1, 20)),
                new ItemPerubahan.Angkat(h.id("ketua"), h.id("budi"), "plh", LocalDate.of(2027, 1, 20))));
            UUID plh = pemegang.daftar().stream().filter(b -> b.pemegang().plh()).findFirst().orElseThrow().pemegang().id();
            pemegang.catatDokumen(plh, "001/ST-KET/KP/STMIK-TZK/2027", LocalDate.of(2027, 1, 10), "surat.pdf",
                "%PDF-1.4\n% surat contoh\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            pemegang.konfirmasiSurel(plh);
            pemegang.kirimSekarang();
            return null;
        });
        page.navigate(url("/keputusan/tawqi"));
        manualScreenshot("keputusan/tawqi");
        TawqiUji.kosongkan();
    }

    @Autowired
    id.ac.tazkia.tatakelola.naskah.LayananPemegang pemegang;

    @Test
    void kegiatan() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        try (InputStream in = getClass().getResourceAsStream("/kegiatan/jenis-kegiatan.yaml")) {
            jenisKegiatan.impor(in.readAllBytes());
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        TawqiUji.kosongkan();
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", "Sari Contoh", "sari@contoh.invalid", true);
        TawqiUji.posisi("lpm", "Kepala LPM", "Fajar Contoh", "fajar@contoh.invalid", true);
        akses.beriPeran(h.id("tono"), Peran.ADMIN_SISTEM, "Pengelola akses aplikasi");
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        kegiatan.beriPerekam(h.id("eko"), h.id("lpm"), "Membantu administrasi LPM selama akreditasi");
        // Signed in first: the account the sign-in creates is the one the data below is recorded by.
        masuk("dewi@contoh.invalid");
        PersetujuanUji uji = new PersetujuanUji(db, perubahan, persetujuan);
        UUID dewi = uji.akun(h.id("dewi"));
        byte[] pdf = "%PDF-1.4\n% contoh\n".getBytes(StandardCharsets.US_ASCII);
        UUID[] id = Pelaku.sebagai(dewi, () -> {
            UUID rtm = kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("lpm"), "rtm", "Rapat Tinjauan Manajemen 2027",
                LocalDate.of(2027, 1, 8), LocalDate.of(2027, 1, 8), "Ruang Rapat 1", "luring",
                "Tinjauan hasil AMI semester ganjil dan survei kepuasan.", h.id("fajar"),
                List.of(h.id("rina"), h.id("budi"), h.id("sari")),
                List.of(new LayananKegiatan.Dasar("undangan", "Undangan Ketua untuk RTM tahunan", null, null)),
                "Dicatat sesudah rapat", "dicatat", false));
            kegiatan.lampirkanBerkas(rtm, "undangan", new LayananKegiatan.Berkas("undangan-rtm.pdf", "application/pdf", pdf),
                true, new LayananKegiatan.Isi(LocalDate.of(2027, 1, 4), "003/S-LPM/PM/STMIK-TZK/2027", "Fajar Contoh",
                    "Undangan RTM 8 Januari 2027 kepada pimpinan"), null);
            kegiatan.lampirkanBerkas(rtm, "daftar_hadir", new LayananKegiatan.Berkas("daftar-hadir-rtm.pdf",
                "application/pdf", "%PDF-1.4\n% hadir\n".getBytes(StandardCharsets.US_ASCII)), true,
                new LayananKegiatan.Isi(LocalDate.of(2027, 1, 8), null, "Peserta rapat", "Dua belas peserta hadir"), null);
            kegiatan.lampirkanBerkas(rtm, "notulen", new LayananKegiatan.Berkas("notulen-rtm.pdf", "application/pdf",
                "%PDF-1.4\n% notulen\n".getBytes(StandardCharsets.US_ASCII)), false, null, null);
            kegiatan.catatTindakLanjut(rtm, "Survei kepuasan dosen semester genap", h.id("kepala_lpm"), LocalDate.of(2027, 2, 28));
            kegiatan.catatTindakLanjut(rtm, "Revisi SOP layanan akademik", h.id("wk1"), LocalDate.of(2027, 3, 31));
            java.util.Map<String, Object> isi = new java.util.LinkedHashMap<>();
            isi.put("tempat", "Kota Contoh");
            isi.put("uraian", "Pada hari ini telah dilaksanakan Rapat Tinjauan Manajemen yang membahas hasil audit mutu "
                + "internal semester ganjil, hasil survei kepuasan mahasiswa, dan tindak lanjut RTM sebelumnya.");
            UUID ba = naskahKegiatan.buatDraf(rtm, new LayananNaskahKegiatan.Draf("berita_acara", isi, "LPM", "PM",
                List.of(h.id("kepala_lpm"), h.id("kps_si"), h.id("ketua"))));
            naskahKegiatan.ajukan(ba);
            kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("lpm"), "ami", "Audit Mutu Internal Semester Genap",
                LocalDate.of(2027, 2, 15), LocalDate.of(2027, 2, 19), "Kampus", "luring", null, h.id("fajar"), List.of(),
                List.of(), null, "dicatat", false));
            kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("lpm"), "rapat", "Rapat koordinasi auditor",
                LocalDate.of(2027, 1, 13), LocalDate.of(2027, 1, 13), "Ruang LPM", "daring", null, h.id("fajar"), List.of(),
                List.of(), null, "dicatat", false));
            return new UUID[] {rtm, ba};
        });
        TawqiUji.tandatanganiOleh(TawqiUji.satuDokumen(), "kaprodi.si");

        page.navigate(url("/kegiatan"));
        manualScreenshot("kegiatan/daftar");
        page.navigate(url("/cari?teks=rapat"));
        manualScreenshot("beranda/cari");

        page.navigate(url("/kegiatan/baru"));
        manualScreenshot("kegiatan/baru");

        page.navigate(url("/kegiatan/" + id[0]));
        manualScreenshot("kegiatan/detail");

        page.navigate(url("/kegiatan/naskah/" + id[1]));
        manualScreenshot("kegiatan/naskah");

        page.navigate(url("/kegiatan/laporan?unit=" + h.id("lpm") + "&dari=2027-01-01&sampai=2027-01-31"));
        manualScreenshot("kegiatan/laporan");

        page.navigate(url("/akun/token?aksi=buat"));
        page.getByLabel("Nama token").fill("Claude di laptop");
        page.locator("#berakhir").fill("2027-02-10");
        klik("Buat token");
        page.reload();
        manualScreenshot("kegiatan/token");

        Page fajar = halamanLain();
        masuk(fajar, "fajar@contoh.invalid");
        fajar.navigate(url("/tindak-lanjut"));
        manualScreenshot(fajar, "kegiatan/tindak-lanjut");

        Page wati = halamanLain();
        masuk(wati, "wati@contoh.invalid");
        wati.navigate(url("/kegiatan/jenis"));
        manualScreenshot(wati, "kegiatan/jenis");

        Page tono = halamanLain();
        masuk(tono, "tono@contoh.invalid");
        tono.navigate(url("/akses/perekam"));
        manualScreenshot(tono, "kegiatan/perekam");
        TawqiUji.kosongkan();
    }

    @Test
    void prodi() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        try (InputStream in = getClass().getResourceAsStream("/kegiatan/jenis-kegiatan.yaml")) {
            jenisKegiatan.impor(in.readAllBytes());
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        // Signed in first: the account the sign-in creates is the one the data below is recorded by.
        masuk("wati@contoh.invalid");
        UUID wati = new PersetujuanUji(db, perubahan, persetujuan).akun(h.id("wati"));
        byte[] pdf = "%PDF-1.4\n% contoh\n".getBytes(StandardCharsets.US_ASCII);
        java.util.function.BiFunction<String, LocalDate[], UUID> sk = (nomor, tgl) -> keputusan.catatEksternal(
            new LayananKeputusan.Eksternal("Badan Akreditasi Contoh", nomor, tgl[0], tgl[0], tgl[0], tgl[1], "Keputusan " + nomor,
                null, List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf", pdf));
        UUID kb = Pelaku.sebagai(wati, () -> {
            prodi.tambahLembaga("lam_contoh", "LAM Informatika Contoh", LocalDate.of(2003, 1, 1));
            prodi.tambahLembaga("ban_contoh", "Badan Akreditasi Contoh", LocalDate.of(2003, 1, 1));
            UUID si = prodi.catatTerpasang(new LayananProdi.Terpasang("S1", "Sistem Informasi", "S.Kom.", "Ilmu Komputer",
                h.id("si"), sk.apply("002/IZIN/2023", new LocalDate[] {LocalDate.of(2023, 8, 1), null}), LocalDate.of(2023, 8, 1)));
            prodi.catatTerpasang(new LayananProdi.Terpasang("S1", "Teknik Informatika", "S.Kom.", "Ilmu Komputer",
                h.id("ti"), sk.apply("001/IZIN/2003", new LocalDate[] {LocalDate.of(2003, 6, 10), null}), LocalDate.of(2003, 6, 10)));
            prodi.tetapkanPenanggung(si, "lam_contoh", LocalDate.of(2023, 8, 1));
            LocalDate[] min = {LocalDate.of(2024, 7, 1), LocalDate.of(2029, 6, 30)};
            UUID minimum = prodi.catatAkreditasi(new LayananProdi.Akreditasi(h.id("si"), "lam_contoh", "090/AKMIN/2024",
                "Akreditasi Minimum", min[0], min[1], sk.apply("090/AKMIN/2024", min), null));
            LocalDate[] baik = {LocalDate.of(2026, 6, 26), LocalDate.of(2027, 12, 31)};
            prodi.catatAkreditasi(new LayananProdi.Akreditasi(h.id("si"), "lam_contoh", "296/AK/2026", "Baik", baik[0], baik[1],
                sk.apply("296/AK/2026", baik), minimum));
            LocalDate[] lama = {LocalDate.of(2024, 5, 15), LocalDate.of(2026, 5, 14)};
            UUID inst = prodi.catatAkreditasi(new LayananProdi.Akreditasi(h.id("stmik"), "ban_contoh", "1034/BAK/2024", "Baik",
                lama[0], lama[1], sk.apply("1034/BAK/2024", lama), null));
            LocalDate[] baru = {LocalDate.of(2026, 4, 14), LocalDate.of(2027, 4, 14)};
            prodi.catatAkreditasi(new LayananProdi.Akreditasi(h.id("stmik"), "ban_contoh", "184/BAK/2026", "Terakreditasi",
                baru[0], baru[1], sk.apply("184/BAK/2026", baru), inst));
            UUID usulan = prodi.usulkan(new LayananProdi.Usulan("S1", "Kecerdasan Buatan", "S.Kom.", "Ilmu Komputer",
                "Fakultas Teknologi", h.id("stmik"), h.id("fajar"), List.of(h.id("agus"), h.id("nina")), LocalDate.of(2026, 10, 1)));
            prodi.putuskanMengajukan(usulan, LocalDate.of(2026, 11, 10), "Pertimbangan Senat 10 November 2026");
            UUID aju = prodi.ajukan(usulan, "siaga", "90001", LocalDate.of(2026, 11, 20));
            UUID r = prodi.mintaRevisi(aju, LocalDate.of(2026, 12, 1), "Perbaiki rumusan capaian pembelajaran", LocalDate.of(2026, 12, 15));
            prodi.jawabRevisi(r, LocalDate.of(2026, 12, 10), "Capaian pembelajaran dirumuskan ulang");
            prodi.mintaRevisi(aju, LocalDate.of(2027, 1, 5), "Lengkapi surat pernyataan dosen", LocalDate.of(2027, 1, 20));
            return usulan;
        });

        page.navigate(url("/prodi"));
        manualScreenshot("prodi/daftar");

        page.navigate(url("/prodi/" + kb));
        manualScreenshot("prodi/detail");

        page.navigate(url("/prodi/baru"));
        manualScreenshot("prodi/baru");

        page.navigate(url("/akreditasi-institusi"));
        manualScreenshot("prodi/institusi");

        page.navigate(url("/prodi/laporan?dari=2027-01-01&sampai=2027-12-31"));
        manualScreenshot("prodi/laporan");
    }

    /** The holder approves their step through the service, as they would in their own browser. */
    private void setujuiSebagai(String ref, UUID id) {
        PersetujuanUji uji = new PersetujuanUji(db, perubahan, persetujuan);
        UUID akun = uji.akun(h.id(ref));
        Pengguna p = new Pengguna(akun, h.id(ref), ref, ref + "@contoh.invalid", Set.of(), Set.of());
        Pelaku.sebagai(akun, () -> {
            persetujuan.putuskan(id, "setuju", null, null, p);
            return null;
        });
    }

    @Test
    void kewajiban() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        for (String berkas : List.of("/kegiatan/jenis-kegiatan.yaml", "/kewajiban/jenis-kegiatan-kewajiban.yaml")) {
            try (InputStream in = getClass().getResourceAsStream(berkas)) {
                jenisKegiatan.impor(in.readAllBytes());
            }
        }
        perubahan.berlakukanLangsung(new Perubahan(null, "Kepala TI", LocalDate.of(2027, 1, 1), "hari", "sk", "SOTK", "impor"),
            List.of(new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        JamUji.pada(LocalDateTime.of(2027, 2, 1, 9, 0));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        // Signed in first: the account the sign-in creates is the one the data below is recorded by.
        masuk("wati@contoh.invalid");
        UUID wati = new PersetujuanUji(db, perubahan, persetujuan).akun(h.id("wati"));
        Pelaku.sebagai(wati, () -> {
            UUID arsip = kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("stmik"), "penyusunan_kalender",
                "Penyusunan kalender akademik 2026/2027", LocalDate.of(2026, 7, 20), LocalDate.of(2026, 7, 20), "Ruang Bagian Akademik",
                "luring", null, h.id("lina"), List.of(), List.of(), null, "arsip", false));
            kewajiban.catatKalenderArsip("2026/2027", List.of(
                new LayananKewajiban.Semester("ganjil", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 14),
                    LocalDate.of(2026, 11, 2), LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 31)),
                new LayananKewajiban.Semester("genap", LocalDate.of(2027, 2, 15), LocalDate.of(2027, 3, 1),
                    LocalDate.of(2027, 4, 19), LocalDate.of(2027, 6, 14), LocalDate.of(2027, 6, 30))), arsip,
                LocalDate.of(2026, 7, 25));
            try (InputStream in = getClass().getResourceAsStream("/kewajiban/kewajiban-contoh.yaml")) {
                return kewajiban.impor(in.readAllBytes());
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        pemeriksaKewajiban.periksa();

        page.navigate(url("/kewajiban"));
        manualScreenshot("kewajiban/daftar");

        page.navigate(url("/kewajiban/baru"));
        manualScreenshot("kewajiban/baru");

        page.navigate(url("/kewajiban/v/rps"));
        manualScreenshot("kewajiban/detail");

        page.navigate(url("/kewajiban/kalender?dari=2027-01-01&sampai=2027-06-30"));
        manualScreenshot("kewajiban/kalender");

        page.getByRole(com.microsoft.playwright.options.AriaRole.LINK,
            new com.microsoft.playwright.Page.GetByRoleOptions().setName("Pengumpulan RPS dan kontrak kuliah").setExact(true))
            .first().click();
        manualScreenshot("kewajiban/jatuh-tempo");

        page.navigate(url("/kewajiban/laporan?dari=2027-01-01&sampai=2027-06-30"));
        manualScreenshot("kewajiban/laporan");

        page.navigate(url("/kewajiban/libur"));
        manualScreenshot("kewajiban/libur");

        masuk("sari@contoh.invalid");
        page.navigate(url("/kewajiban/saya"));
        manualScreenshot("kewajiban/saya");

        masuk("fajar@contoh.invalid");
        manualScreenshot("beranda/bulan");
        page.navigate(url("/?tahun=2027"));
        manualScreenshot("beranda/tahun");
    }

    @Test
    void strategi() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        for (String berkas : List.of("/kegiatan/jenis-kegiatan.yaml", "/strategi/jenis-kegiatan-strategi.yaml")) {
            try (InputStream in = getClass().getResourceAsStream(berkas)) {
                jenisKegiatan.impor(in.readAllBytes());
            }
        }
        perubahan.berlakukanLangsung(new Perubahan(null, "Fungsi perencanaan dan kepala TI", LocalDate.of(2027, 1, 1), "hari", "sk",
            "SOTK", "impor"), List.of(
                new ItemPerubahan.TugaskanFungsi("perencanaan", h.id("stmik"), null, h.id("wk1"), null),
                new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        JamUji.pada(LocalDateTime.of(2027, 3, 1, 9, 0));
        // Signed in first: the account the sign-in creates is the one the chain below is entered by.
        masuk("budi@contoh.invalid");
        PersetujuanUji uji = new PersetujuanUji(db, perubahan, persetujuan);
        RantaiUji r = new RantaiUji(strategi, kueriStrategi, h, ref -> uji.akun(h.id(ref)))
            .muat("/strategi/rantai-contoh.yaml", LocalDate.of(2027, 1, 1));
        Pelaku.sebagai(uji.akun(h.id("budi")), () -> strategi.periksaKemiripan(r.versi.get("RENSTRA-2027")));

        page.navigate(url("/strategi"));
        manualScreenshot("strategi/daftar");

        page.navigate(url("/strategi/versi/" + r.versi.get("RENSTRA-2027")));
        manualScreenshot("strategi/versi");

        page.navigate(url("/strategi/versi/" + r.versi.get("RENSTRA-2027") + "?bagian=temuan"));
        manualScreenshot("strategi/versi-temuan");

        page.navigate(url("/strategi/temuan"));
        manualScreenshot("strategi/temuan");

        // The other pages show plans in force; their adoption by decree is described, not pictured.
        DataUji.pasangPelaku(db);
        db.sql("""
                update versi_rencana set status = 'berlaku', berlaku = daterange('2027-01-01', null), disetujui_oleh = ?,
                       disetujui_pada = '2027-01-01' where status = 'draf'""").param(h.id("rina")).update();
        Pelaku.sebagai(uji.akun(h.id("wati")), () -> strategi.laporCapaian(new LayananStrategi.IsianCapaian("IND-MOU", h.id("stmik"),
            "2027", new BigDecimal("1"), null, List.of("pernyataan:" + r.p("RENSTRA-2027", "S2")), null, null, false)));

        page.navigate(url("/strategi/pernyataan/" + r.p("RENSTRA-2027", "S1")));
        manualScreenshot("strategi/pernyataan");

        page.navigate(url("/strategi/vmts?unit=" + h.id("stmik") + "&tanggal=2027-03-01"));
        manualScreenshot("strategi/vmts");

        page.navigate(url("/strategi/indikator"));
        manualScreenshot("strategi/indikator");

        page.navigate(url("/strategi/indikator/IND-MOU"));
        manualScreenshot("strategi/indikator-detail");

        page.navigate(url("/strategi/capaian?periode=2027&tanggal=2027-03-01"));
        manualScreenshot("strategi/capaian");

        // Only who answers for the indicator, or an administrator, reports a value.
        Page wati = halamanLain();
        masuk(wati, "wati@contoh.invalid");
        wati.navigate(url("/strategi/indikator/IND-MOU?aksi=lapor"));
        manualScreenshot(wati, "strategi/indikator-lapor");
    }

    @Test
    void mutu() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        for (String berkas : List.of("/kegiatan/jenis-kegiatan.yaml", "/strategi/jenis-kegiatan-strategi.yaml",
            "/mutu/jenis-kegiatan-mutu.yaml")) {
            try (InputStream in = getClass().getResourceAsStream(berkas)) {
                jenisKegiatan.impor(in.readAllBytes());
            }
        }
        perubahan.berlakukanLangsung(new Perubahan(null, "Fungsi perencanaan dan kepala TI", LocalDate.of(2027, 1, 1), "hari", "sk",
            "SOTK", "impor"), List.of(
                new ItemPerubahan.TugaskanFungsi("perencanaan", h.id("stmik"), null, h.id("wk1"), null),
                new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        JamUji.pada(LocalDateTime.of(2027, 3, 1, 9, 0));
        // Each person signs in once first: the account the sign-in creates is the one the records below are entered by.
        for (String orang : List.of("wati", "rina", "dedi", "sari", "nina", "tono", "dewi", "fajar")) {
            masuk(orang + "@contoh.invalid");
        }
        PersetujuanUji uji = new PersetujuanUji(db, perubahan, persetujuan);
        RantaiUji r = new RantaiUji(strategi, kueriStrategi, h, ref -> uji.akun(h.id(ref)))
            .muat("/strategi/rantai-contoh.yaml", LocalDate.of(2027, 1, 1));
        UUID fajar = uji.akun(h.id("fajar"));
        UUID versi = Pelaku.sebagai(fajar, () -> {
            UUID v = strategi.buatRencana(new LayananStrategi.IsianRencana("standar", h.id("stmik"), "STANDAR-CONTOH",
                "Buku Standar Mutu Contoh", null, null, false));
            strategi.tambahStandar(v, "A.1", "Standar proses pembelajaran", 1, "sn_dikti");
            UUID a11 = strategi.tambahButirStandar(v, "A.1", "A.1.1", "Dosen tetap memiliki sertifikat kompetensi", 2,
                new LayananStrategi.Abcd("Dosen tetap", "memiliki sertifikat kompetensi", "sesuai bidang ajar", "45 persen"));
            strategi.kutipIndikator(v, a11, "IND-SERTIFIKASI", "iku");
            strategi.rujukStandar(a11, "regulasi", "Peraturan Contoh 1/2025 Pasal 3");
            strategi.tautkan(a11, "VMTS-STMIK", "T1", "Dosen bersertifikat membimbing lulusan siap kerja");
            strategi.tambahStandar(v, "B.1", "Standar kerja sama", 3, "melampaui");
            UUID b11 = strategi.tambahButirStandar(v, "B.1", "B.1.1", "Sekurang-kurangnya satu MoU industri baru setiap tahun", 4,
                new LayananStrategi.Abcd("Institusi", "menandatangani MoU industri baru", "setiap tahun", "sekurang-kurangnya satu"));
            strategi.kutipIndikator(v, b11, "IND-MOU", "iku");
            for (String unit : List.of("ti", "si")) {
                strategi.tetapkanTarget(v, new LayananStrategi.IsianTarget("IND-SERTIFIKASI", h.id(unit), "2027", new BigDecimal("45"), null));
            }
            return v;
        });
        page.navigate(url("/strategi/versi/" + versi));
        manualScreenshot("mutu/standar");

        // The pages below show the book and the chain in force; their adoption is described in the Strategy chapter.
        DataUji.pasangPelaku(db);
        db.sql("""
                update versi_rencana set status = 'berlaku', berlaku = daterange('2027-01-01', null), disetujui_oleh = ?,
                       disetujui_pada = '2027-01-01' where status = 'draf'""").param(h.id("rina")).update();
        for (String[] c : List.of(new String[] {"ti", "50"}, new String[] {"si", "30"})) {
            Pelaku.sebagai(uji.akun(h.id("wati")), () -> strategi.laporCapaian(new LayananStrategi.IsianCapaian("IND-SERTIFIKASI",
                h.id(c[0]), "2027", new BigDecimal(c[1]), null, List.of(), "rekap.pdf", "%PDF-1.4\n% rekap\n".getBytes(StandardCharsets.US_ASCII),
                false)));
        }

        byte[] pdf = "%PDF-1.4\n% mou\n".getBytes(StandardCharsets.US_ASCII);
        UUID ami = Pelaku.sebagai(fajar, () -> audit.buatAudit(new LayananAudit.IsianAudit("AMI-2027", "2026/2027",
            "Memeriksa ketercapaian standar pembelajaran dan kerja sama", "STANDAR-CONTOH", LocalDate.of(2026, 9, 1),
            LocalDate.of(2027, 8, 31), false)));
        UUID[] x = Pelaku.sebagai(fajar, () -> {
            UUID ti = audit.tambahAuditi(ami, new LayananAudit.IsianAuditi(h.id("ti"), LocalDate.of(2027, 4, 15), LocalDate.of(2027, 4, 15),
                List.of("A.1", "B.1"), "Ruang prodi TI", "luring"));
            UUID si = audit.tambahAuditi(ami, new LayananAudit.IsianAuditi(h.id("si"), LocalDate.of(2027, 4, 16), LocalDate.of(2027, 4, 16),
                List.of("A.1", "B.1"), "Ruang prodi SI", "luring"));
            audit.tetapkanAuditor(ti, h.id("nina"), "ketua");
            audit.tetapkanAuditor(ti, h.id("tono"), "anggota");
            audit.tetapkanAuditor(si, h.id("dewi"), "ketua");
            audit.tetapkanAuditor(si, h.id("nina"), "anggota");
            UUID k1 = audit.tambahButir(ami, new LayananAudit.IsianButir("K-01", "A.1.1", "Apakah dosen tetap mengikuti PkM yang tuntas?",
                "aplikasi", "kegiatan_lengkap", "{\"jenis\": [\"pkm\"]}", null));
            UUID k2 = audit.tambahButir(ami, new LayananAudit.IsianButir("K-02", "B.1.1", "Apakah ada MoU industri baru tahun ini?",
                "unggah", null, null, "MoU bertanda tangan dengan mitra"));
            audit.ajukan(ami);
            return new UUID[] {ti, si, k1, k2};
        });
        Pelaku.sebagai(uji.akun(h.id("rina")), () -> {
            audit.setujui(ami);
            return null;
        });
        Pelaku.sebagai(uji.akun(h.id("dedi")), () -> {
            audit.jawab(x[0], x[2], false, "Belum ada PkM pada semester ini", List.of(), null);
            audit.jawab(x[0], x[3], true, "MoU dengan mitra contoh", List.of(), new LayananAudit.Berkas("mou.pdf", pdf));
            return null;
        });
        page.navigate(url("/mutu/audit"));
        manualScreenshot("mutu/audit-daftar");

        JamUji.pada(LocalDateTime.of(2027, 4, 15, 13, 0));
        // The clock moved past the session's lifetime.
        masuk("fajar@contoh.invalid");
        UUID kts = Pelaku.sebagai(uji.akun(h.id("nina")), () -> {
            audit.nilai(x[0], x[2], "belum_mencapai");
            audit.nilai(x[0], x[3], "mencapai");
            UUID t = audit.catatTemuan(x[0], new LayananAudit.IsianTemuan("A.1.1", "kts_minor",
                "Tidak ada dosen tetap TI yang mengikuti PkM pada periode audit", "PkM tidak masuk rencana kerja prodi",
                "Butir sertifikasi tidak didukung kegiatan", "Masukkan PkM dosen ke Renop prodi", List.of()));
            audit.catatTemuan(x[0], new LayananAudit.IsianTemuan("B.1.1", "praktik_baik", "MoU dengan mitra industri disertai rencana magang",
                null, null, null, List.of()));
            return t;
        });
        page.navigate(url("/mutu/auditi/" + x[0]));
        manualScreenshot("mutu/auditi");
        Pelaku.sebagai(uji.akun(h.id("dedi")), () -> {
            kueriMutu.temuanAuditi(x[0]).forEach(t -> audit.terimaTemuan(t.id()));
            return null;
        });
        Pelaku.sebagai(uji.akun(h.id("nina")), () -> {
            audit.finalkanLaporan(x[0]);
            return null;
        });
        Pelaku.sebagai(uji.akun(h.id("dedi")), () -> audit.catatRtl(kts, "Masukkan dua PkM dosen tetap ke Renop TI semester genap",
            LocalDate.of(2027, 6, 30)));
        page.navigate(url("/mutu/audit/" + ami));
        manualScreenshot("mutu/audit");
        page.navigate(url("/mutu/temuan/" + kts));
        manualScreenshot("mutu/temuan");
        page.navigate(url("/mutu/temuan"));
        manualScreenshot("mutu/temuan-daftar");

        UUID monev = Pelaku.sebagai(fajar, () -> {
            UUID k = mutu.buatMonev(new LayananMutu.IsianKegiatan(h.id("lpm"), "Monev capaian standar 2027", LocalDate.of(2027, 4, 20),
                LocalDate.of(2027, 4, 20), "Ruang LPM", "luring", h.id("fajar"), List.of(), "dicatat", null), "2027");
            mutu.analisis(k, "IND-SERTIFIKASI", h.id("si"), "Dosen baru belum mengikuti uji kompetensi", "Daftarkan dosen SI ke uji kompetensi",
                h.id("kps_si"), LocalDate.of(2027, 9, 30));
            mutu.catatSurvei(new LayananMutu.IsianKegiatan(h.id("lpm"), "Survei kepuasan mahasiswa 2026/2027", LocalDate.of(2027, 4, 20),
                LocalDate.of(2027, 5, 4), "Daring", "daring", h.id("fajar"), List.of(), "dicatat", null),
                new LayananMutu.IsianSurvei("mahasiswa", "2026/2027", 47, 25));
            mutu.buatRtm(new LayananMutu.IsianKegiatan(h.id("stmik"), "Rapat Tinjauan Manajemen 2027", LocalDate.of(2027, 7, 20),
                LocalDate.of(2027, 7, 20), "Ruang rapat", "luring", h.id("fajar"), List.of(h.id("rina"), h.id("budi")), "dicatat", null),
                LocalDate.of(2026, 9, 1), LocalDate.of(2027, 7, 19));
            return k;
        });
        page.navigate(url("/mutu/monev?periode=2027"));
        manualScreenshot("mutu/monev");
        page.navigate(url("/mutu/survei"));
        manualScreenshot("mutu/survei");
        UUID rtm = db.sql("select kegiatan_id from rtm").query(UUID.class).single();
        page.navigate(url("/mutu/rtm/" + rtm));
        manualScreenshot("mutu/rtm");

        DataUji.pasangPelaku(db);
        UUID kalender = UUID.randomUUID();
        db.sql("insert into kalender_akademik (id, tahun_akademik, kegiatan_id, berlaku_sejak) values (?, '2026/2027', ?, '2026-06-01')")
            .params(kalender, monev).update();
        db.sql("""
                insert into tanggal_kalender (kalender_id, semester, acuan, tanggal) values
                    (?, 'ganjil', 'mulai_semester', '2026-09-01'), (?, 'genap', 'akhir_semester', '2027-08-31')""")
            .params(kalender, kalender).update();
        page.navigate(url("/mutu/siklus?tahun=2026/2027"));
        manualScreenshot("mutu/siklus");
        page.navigate(url("/ringkasan/2027"));
        manualScreenshot("ringkasan/tahun");
    }

    @Test
    void akreditasi() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        for (String berkas : List.of("/kegiatan/jenis-kegiatan.yaml", "/strategi/jenis-kegiatan-strategi.yaml")) {
            try (InputStream in = getClass().getResourceAsStream(berkas)) {
                jenisKegiatan.impor(in.readAllBytes());
            }
        }
        perubahan.berlakukanLangsung(new Perubahan(null, "Fungsi perencanaan dan kepala TI", LocalDate.of(2027, 1, 1), "hari", "sk",
            "SOTK", "impor"), List.of(
                new ItemPerubahan.TugaskanFungsi("perencanaan", h.id("stmik"), null, h.id("wk1"), null),
                new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        prodi.tambahLembaga("lam_contoh", "LAM Informatika Contoh", LocalDate.of(2003, 1, 1));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        JamUji.pada(LocalDateTime.of(2027, 3, 1, 9, 0));
        for (String orang : List.of("wati", "rina", "dedi", "sari", "fajar")) {
            masuk(orang + "@contoh.invalid");
        }
        PersetujuanUji uji = new PersetujuanUji(db, perubahan, persetujuan);
        new RantaiUji(strategi, kueriStrategi, h, ref -> uji.akun(h.id(ref))).muat("/strategi/rantai-contoh.yaml", LocalDate.of(2027, 1, 1));
        byte[] pdf = "%PDF-1.4\n% contoh\n".getBytes(StandardCharsets.US_ASCII);
        UUID[] catatan = Pelaku.sebagai(uji.akun(h.id("wati")), () -> {
            strategi.laporCapaian(new LayananStrategi.IsianCapaian("IND-SERTIFIKASI", h.id("ti"), "2027", new BigDecimal("50"), null,
                List.of(), "rekap.pdf", pdf, false));
            LocalDate t = LocalDate.of(2026, 10, 1);
            UUID sk = keputusan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Contoh", "41/YC/2026", t, t, t, null,
                "Kebijakan Mutu", null, List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf", pdf));
            UUID[] k = new UUID[3];
            k[0] = sk;
            int n = 1;
            for (String judul : List.of("Pelatihan literasi data warga desa", "Pendampingan situs UMKM")) {
                k[n] = kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("ti"), "pkm", judul, LocalDate.of(2027, 3, 1),
                    LocalDate.of(2027, 3, 1), "Balai desa", "luring", null, h.id("dedi"), List.of(), List.of(), null, "dicatat", false));
                kegiatan.lampirkanBerkas(k[n], "laporan", new LayananKegiatan.Berkas("laporan.pdf", "application/pdf", pdf), true,
                    new LayananKegiatan.Isi(LocalDate.of(2027, 3, 1), null, "Penyusun Contoh", "Laporan " + judul), null);
                n++;
            }
            return k;
        });
        UUID fajar = uji.akun(h.id("fajar"));
        byte[] naskah;
        try (InputStream in = getClass().getResourceAsStream("/akreditasi/instrumen-contoh.yaml")) {
            naskah = in.readAllBytes();
        }
        UUID[] x = Pelaku.sebagai(fajar, () -> {
            UUID i = instrumen.muat(naskah);
            instrumen.jawabDenganPernyataan(kueriAkreditasi.butir(i).getFirst().id(), "RENSTRA-2027", "S1");
            UUID g = akreditasi.bukaGelombang("CONTOH-2027-1", i, LocalDate.of(2026, 9, 1), LocalDate.of(2027, 8, 31), Map.of("2.a", "2027"));
            UUID ti = akreditasi.tambahPengajuan(g, h.id("ti"));
            akreditasi.tambahPengajuan(g, h.id("si"));
            return new UUID[] {i, g, ti};
        });
        Map<Integer, UUID> butir = new TreeMap<>();
        kueriAkreditasi.kesiapan(x[2]).forEach(i -> butir.put(i.butir().nomor(), i.id()));
        page.navigate(url("/akreditasi/instrumen/" + x[0]));
        manualScreenshot("akreditasi/instrumen");
        Pelaku.sebagai(uji.akun(h.id("dedi")), () -> {
            akreditasi.kutip(butir.get(4), "kegiatan:" + catatan[1]);
            return null;
        });
        page.navigate(url("/akreditasi/isian/" + butir.get(4)));
        manualScreenshot("akreditasi/isian");
        UUID lapangan = Pelaku.sebagai(uji.akun(h.id("wati")), () -> kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("lpm"), "pkm",
            "Asesmen lapangan TI", LocalDate.of(2027, 3, 20), LocalDate.of(2027, 3, 20), "Kampus", "luring", null, h.id("fajar"),
            List.of(), List.of(), null, "dicatat", false)));
        UUID paket = Pelaku.sebagai(fajar, () -> {
            akreditasi.kutip(butir.get(1), "keputusan:" + catatan[0]);
            akreditasi.terima(butir.get(1));
            akreditasi.catatAbsen(butir.get(2), "Audit eksternal pertama dijadwalkan tahun 2028");
            akreditasi.terima(butir.get(4));
            akreditasi.nilai(x[2], "1.a", 4, null);
            akreditasi.nilai(x[2], "2.b", 3, "Satu kegiatan tuntas per semester");
            akreditasi.catatTahap(x[2], "penyerahan", LocalDate.of(2027, 2, 15), null);
            akreditasi.catatTahap(x[2], "asesmen_lapangan", LocalDate.of(2027, 3, 20), lapangan);
            UUID t = akreditasi.catatTemuan(x[2], "asesmen_lapangan", "K2", "Sertifikat kompetensi dosen belum dilampirkan");
            akreditasi.tindakLanjuti(t, "Kumpulkan sertifikat kompetensi dosen tetap", h.id("kps_ti"), LocalDate.of(2027, 6, 30));
            paketAkreditasi.tetapkanZona("keputusan:" + catatan[0], "publik", null, true);
            paketAkreditasi.tetapkanZona("kegiatan:" + catatan[1], "terbatas", "Memuat daftar hadir warga", false);
            paketAkreditasi.ekspor(x[2]);
            akreditasi.kutip(butir.get(4), "kegiatan:" + catatan[2]);
            akreditasi.terima(butir.get(4));
            paketAkreditasi.tetapkanZona("kegiatan:" + catatan[2], "terbatas", "Memuat daftar hadir warga", false);
            return paketAkreditasi.ekspor(x[2]);
        });
        page.navigate(url("/akreditasi"));
        manualScreenshot("akreditasi/daftar");
        page.navigate(url("/akreditasi/gelombang/" + x[1] + "?bagian=butir"));
        manualScreenshot("akreditasi/gelombang");
        page.navigate(url("/akreditasi/pengajuan/" + x[2]));
        manualScreenshot("akreditasi/pengajuan");
        page.navigate(url("/akreditasi/paket/" + paket));
        manualScreenshot("akreditasi/paket");
    }

    @Test
    void integrasi() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        TawqiUji.kosongkan();
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Budi Contoh", "budi@contoh.invalid", true);
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        akses.beriPeran(h.id("wati"), Peran.ADMIN_SISTEM, "Administrator sistem");
        masuk("wati@contoh.invalid");
        UUID app = aplikasi.daftarkan(new LayananAplikasi.Isian("siakad", "SIAKAD Contoh", h.id("lina"),
            "http://localhost:1/callback", true, false));
        aplikasi.beriIzin(app, "S", "WK1", "AK");
        aplikasi.beriIzin(app, "SK", "KET", "AK");
        String kunci = aplikasi.buatKunci(app, "Produksi", LocalDate.of(2027, 12, 31));
        page.navigate(url("/akses/aplikasi/" + app + "?bagian=izin"));
        manualScreenshot("integrasi/aplikasi");

        UUID sk = null;
        for (Map<String, Object> badan : List.of(PermintaanUji.keterangan("SKT-0001"), PermintaanUji.surat("SP-0001"),
                PermintaanUji.kalender("KAL-2027"))) {
            HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(url("/api/v1/integrasi/naskah")))
                .header("Authorization", "Bearer " + kunci).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JsonMapper.builder().build().writeValueAsString(badan))).build(),
                HttpResponse.BodyHandlers.ofString());
            sk = UUID.fromString(JsonMapper.builder().build().readTree(r.body()).get("id").asString());
        }
        pemrosesIntegrasi.proses();
        page.navigate(url("/permintaan"));
        manualScreenshot("integrasi/permintaan");
        page.navigate(url("/permintaan/" + sk));
        manualScreenshot("integrasi/draf-keputusan");
        TawqiUji.kosongkan();
    }

    @Test
    void bahan() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        for (String berkas : List.of("/kegiatan/jenis-kegiatan.yaml", "/bahan/jenis-kegiatan-bahan.yaml")) {
            try (InputStream in = getClass().getResourceAsStream(berkas)) {
                jenisKegiatan.impor(in.readAllBytes());
            }
        }
        prodi.tambahLembaga("lam_contoh", "LAM Informatika Contoh", LocalDate.of(2003, 1, 1));
        strategi.tambahIndikator(new LayananStrategi.IsianIndikator("IND-SERTIFIKASI", "Persentase dosen bersertifikat kompetensi",
            "Dosen tetap bersertifikat kompetensi dibagi dosen tetap", "persen", null, "naik", "lapor", null, null, null, null, "tahun",
            h.id("kabag_sdm"), null, "jumlah", null, false), LocalDate.of(2027, 1, 1));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        kegiatan.beriPerekam(h.id("tono"), h.id("lab"), "Staf administrasi laboratorium");
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        for (String orang : List.of("wati", "joko", "tono", "eko", "fajar")) {
            masuk(orang + "@contoh.invalid");
        }
        PersetujuanUji uji = new PersetujuanUji(db, perubahan, persetujuan);
        UUID fajar = uji.akun(h.id("fajar"));
        UUID joko = uji.akun(h.id("joko"));
        UUID tono = uji.akun(h.id("tono"));
        byte[] naskah;
        try (InputStream in = getClass().getResourceAsStream("/akreditasi/instrumen-contoh.yaml")) {
            naskah = in.readAllBytes();
        }
        UUID pengajuan = Pelaku.sebagai(fajar, () -> akreditasi.tambahPengajuan(akreditasi.bukaGelombang("CONTOH-2027-1", instrumen.muat(naskah),
            LocalDate.of(2026, 9, 1), LocalDate.of(2027, 8, 31), Map.of("2.a", "2027")), h.id("ti")));
        String sk = "keputusan:" + Pelaku.sebagai(uji.akun(h.id("wati")), () -> keputusan.catatEksternal(new LayananKeputusan.Eksternal(
            "Yayasan Contoh", "41/YC/2026", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 1), null,
            "Penetapan Sarana Laboratorium", null, List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf",
            "%PDF-1.4\n% contoh\n".getBytes(StandardCharsets.US_ASCII))));
        Pelaku.sebagai(fajar, () -> {
            permintaanData.minta("akreditasi:" + pengajuan, h.id("lab"), "Laboratorium komputer", LocalDate.of(2027, 1, 20));
            permintaanData.minta("akreditasi:" + pengajuan, h.id("lab"), "Ruang server", LocalDate.of(2027, 1, 20));
            return null;
        });
        UUID topik = db.sql("select id from topik_rujukan where nama = 'Laboratorium komputer'").query(UUID.class).single();
        UUID pertama = Pelaku.sebagai(tono, () -> isiLab(topik, LocalDate.of(2027, 1, 8), "40"));
        Pelaku.sebagai(joko, () -> {
            lembar.terbitkan(pertama, sk);
            return null;
        });
        UUID b = Pelaku.sebagai(fajar, () -> {
            UUID x = bahan.buat("akreditasi:" + pengajuan, "tendik", null, List.of(), new LayananBahan.Kepala("Bahan wawancara tenaga kependidikan",
                "Asesmen lapangan Teknik Informatika", LocalDate.of(2027, 1, 11), LocalDate.of(2027, 1, 31)));
            UUID jadwal = bahan.tambahBagian(x, "Jadwal");
            bahan.tambahButir(x, jadwal, "teks", null, null, null, "Asesor menemui tenaga kependidikan pada hari kedua asesmen.");
            bahan.tambahButir(x, bahan.tambahBagian(x, "Sarana"), "lembar", "lembar:" + pertama, null, null, null);
            return x;
        });

        masuk("fajar@contoh.invalid");
        page.navigate(url("/bahan/" + b + "/ubah"));
        manualScreenshot("bahan/bahan-ubah");
        Pelaku.sebagai(fajar, () -> bahan.terbitkan(b));
        page.navigate(url("/bahan/keperluan/akreditasi/" + pengajuan));
        manualScreenshot("bahan/keperluan");

        Page eko = halamanLain();
        eko.setViewportSize(1280, 360);
        masuk(eko, "eko@contoh.invalid");
        eko.navigate(url("/bahan/" + b));
        manualScreenshot(eko, "bahan/bahan-baca");
        eko.navigate(url("/data-rujukan"));
        manualScreenshot(eko, "bahan/data-daftar");

        JamUji.pada(LocalDateTime.of(2027, 1, 18, 9, 0));
        UUID kedua = Pelaku.sebagai(tono, () -> lembar.mulaiVersi(topik, LocalDate.of(2027, 1, 18)));
        masuk("joko@contoh.invalid");
        page.navigate(url("/data-rujukan/lembar/" + kedua + "/ubah"));
        manualScreenshot("bahan/data-ubah");
        Pelaku.sebagai(tono, () -> {
            lembar.simpan(kedua, LocalDate.of(2027, 1, 18), barisLab("42"));
            return null;
        });
        page.navigate(url("/data-rujukan/lembar/" + kedua));
        manualScreenshot("bahan/data-lembar");
        Pelaku.sebagai(joko, () -> {
            lembar.terbitkan(kedua, sk);
            return null;
        });
        masuk("fajar@contoh.invalid");
        page.navigate(url("/bahan/" + b + "?tampilan=perubahan"));
        assertThat(page.getByText("Pembaca masih melihat data saat bahan ini terbit.")).isVisible();
        manualScreenshot("bahan/bahan-berubah");
    }

    @Test
    void surat() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        kegiatan.beriPerekam(h.id("tono"), h.id("ti"), "Staf administrasi program studi");
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        TawqiUji.kosongkan();
        TawqiUji.posisi("kaprodi.ti", "Koordinator TI", "Dedi Contoh", "dedi@contoh.invalid", true);
        masuk("tono@contoh.invalid");
        UUID tono = new PersetujuanUji(db, perubahan, persetujuan).akun(h.id("tono"));
        UUID id = Pelaku.sebagai(tono, () -> surat.buat(new LayananSurat.Draf(h.id("ti"), JenisSurat.MEMO, null, "TI", "AK",
            "Rapat peninjauan kurikulum", "Kota Contoh", List.of(
                new Blok.Paragraf("Rapat peninjauan kurikulum diadakan pada waktu berikut."),
                new Blok.Rincian(List.of(new Blok.Pasangan("Hari", "Senin, 18 Januari 2027"), new Blok.Pasangan("Pukul", "09.00"),
                    new Blok.Pasangan("Tempat", "Ruang rapat")))), null,
            List.of(new Tujuan("unit", h.id("ti"))), List.of(new Tujuan("orang", h.id("maya"))), null, false)));
        page.navigate(url("/surat/baru?dari=" + id));
        manualScreenshot("surat/formulir");
        page.navigate(url("/surat/" + id));
        manualScreenshot("surat/draf");
        Pelaku.sebagai(tono, () -> surat.ajukan(id));
        TawqiUji.Webhook w = TawqiUji.tandatangani(TawqiUji.satuDokumen());
        HttpRequest r = HttpRequest.newBuilder(URI.create(url("/tawqi/webhook"))).header("Content-Type", "application/json")
            .header("X-Tawqi-Signature", w.tanda()).header("X-Tawqi-Delivery", w.kiriman()).header("X-Tawqi-Event", "SIGNED")
            .POST(HttpRequest.BodyPublishers.ofString(w.isi())).build();
        org.assertj.core.api.Assertions.assertThat(HttpClient.newHttpClient().send(r, HttpResponse.BodyHandlers.discarding()).statusCode())
            .isEqualTo(200);
        page.navigate(url("/surat/" + id));
        assertThat(page.locator("main")).containsText("Ditandatangani");
        manualScreenshot("surat/ditandatangani");
        Page maya = halamanLain();
        maya.setViewportSize(1280, 480);
        masuk(maya, "maya@contoh.invalid");
        maya.navigate(url("/surat/masuk"));
        manualScreenshot(maya, "surat/masuk");
        TawqiUji.kosongkan();
    }

    private UUID isiLab(UUID topik, LocalDate tanggal, String komputer) {
        UUID l = lembar.mulaiVersi(topik, tanggal);
        lembar.simpan(l, tanggal, barisLab(komputer));
        return l;
    }

    private static List<KueriLembar.Baris> barisLab(String komputer) {
        return List.of(new KueriLembar.Baris("Jumlah komputer", komputer, "unit", null),
            new KueriLembar.Baris("Kapasitas ruang", "30", "orang", null),
            new KueriLembar.Baris("Jam layanan", "08.00 sampai 16.00", null, "Senin sampai Jumat"));
    }
}
