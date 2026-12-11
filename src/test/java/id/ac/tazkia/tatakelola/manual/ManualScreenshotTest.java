package id.ac.tazkia.tatakelola.manual;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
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
import java.util.UUID;
import id.ac.tazkia.tatakelola.ui.PlaywrightTestBase;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import id.ac.tazkia.tatakelola.strategi.RantaiUji;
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

        page.navigate(url("/organisasi/unit/" + h.id("lab") + "?tanggal=" + TANGGAL));
        manualScreenshot("struktur/unit");

        page.navigate(url("/organisasi/orang/" + h.id("rina")));
        manualScreenshot("struktur/orang");

        page.navigate(url("/organisasi/fakta-tanpa-sk?tanggal=" + TANGGAL));
        manualScreenshot("struktur/fakta-tanpa-sk");
    }

    @Test
    void adminSistem() {
        akses.beriPeran(h.id("tono"), Peran.ADMIN_SISTEM, "Pengelola akses aplikasi");
        masuk("tono@contoh.invalid");
        page.navigate(url("/akses"));
        manualScreenshot("admin-sistem/daftar-akses");

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Wati Contoh")).click();
        page.getByLabel("Peran", new Page.GetByLabelOptions().setExact(true)).selectOption(Peran.ADMIN_ORGANISASI);
        page.getByLabel("Alasan", new Page.GetByLabelOptions().setExact(true)).fill("Pengelola data organisasi");
        klik("Beri peran");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("Peran diberikan");
        manualScreenshot("admin-sistem/akses-orang");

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
        klik("Buat draf");

        page.getByLabel("Tambah butir").selectOption(new SelectOption().setLabel("Ganti nama unit"));
        klik("Lanjut");
        page.getByLabel("Unit").selectOption(new SelectOption().setLabel("Bagian Sumber Daya Manusia [SDM]"));
        page.getByLabel("Kode baru").fill("SDM");
        page.getByLabel("Nama baru").fill("Bagian Kepegawaian");
        klik("Tambahkan");
        assertThat(page.getByLabel("Rute persetujuan")).isVisible();
        manualScreenshot("perubahan/draf");

        page.onceDialog(d -> d.accept());
        klik("Ajukan");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("diajukan");
        manualScreenshot("perubahan/diajukan");

        UUID id = UUID.fromString(page.url().replaceAll(".*/perubahan/([0-9a-f-]+).*", "$1"));
        setujuiSebagai("rina", id);
        page.reload();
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

        page.getByLabel("Tugas persetujuan").getByText("Bagian SDM menjadi Bagian Kepegawaian").click();
        assertThat(page.getByLabel("Keputusan")).isVisible();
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
                "Penetapan kurikulum Program Studi Sistem Informasi 2024", "keputusan/2027/sk-kurikulum-si", null));
            register.lampirkan(id, "sk-kurikulum-si.pdf", "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII));
            register.alokasi(new LayananRegister.Permintaan("SK", "KET", "KP", null, LocalDate.of(2027, 1, 10),
                "Pengangkatan dosen tetap Program Studi Teknik Informatika", null, null));
            register.alokasi(new LayananRegister.Permintaan("S", "SI", "AK", "undangan", LocalDate.of(2027, 1, 10),
                "Undangan rapat dosen awal semester", null, null));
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

        page.navigate(url("/register?teks=&cari=1"));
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
            keputusan.ajukan(lab);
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

        page.navigate(url("/keputusan/eksternal"));
        manualScreenshot("keputusan/eksternal");

        page.navigate(url("/keputusan/tawqi"));
        manualScreenshot("keputusan/tawqi");
        TawqiUji.kosongkan();
    }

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

        page.navigate(url("/kegiatan/baru"));
        manualScreenshot("kegiatan/baru");

        page.navigate(url("/kegiatan/" + id[0]));
        manualScreenshot("kegiatan/detail");

        page.navigate(url("/kegiatan/naskah/" + id[1]));
        manualScreenshot("kegiatan/naskah");

        page.navigate(url("/kegiatan/laporan?unit=" + h.id("lpm") + "&dari=2027-01-01&sampai=2027-01-31"));
        manualScreenshot("kegiatan/laporan");

        page.navigate(url("/akun/token"));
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
        Pengguna p = new Pengguna(akun, h.id(ref), ref, ref + "@contoh.invalid", Set.of());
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
    }
}
