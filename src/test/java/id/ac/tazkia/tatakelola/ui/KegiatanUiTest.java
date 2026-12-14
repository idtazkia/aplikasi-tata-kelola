package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Activity pages (docs/modules/05-activities/test-scenarios.md): registering, attaching and
 * marking final, the artefact checklist, an internal document with several signers through the
 * stand-in Tawqi, follow-ups, recorder grants and personal tokens. Dewi Contoh (Sekretaris LPM)
 * records; the clock stands at 11 January 2027 09:00 Jakarta.
 */
class KegiatanUiTest extends SejarahUiTestBase {

    static final byte[] PDF = "%PDF-1.4\n% notulen contoh\n".getBytes(StandardCharsets.US_ASCII);
    static final String DEWI = "dewi@contoh.invalid";

    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananJenisKegiatan jenis;

    @BeforeEach
    void kegiatan() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        try (InputStream in = getClass().getResourceAsStream("/kegiatan/jenis-kegiatan.yaml")) {
            jenis.impor(in.readAllBytes());
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        TawqiUji.kosongkan();
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", "Sari Contoh", "sari@contoh.invalid", true);
        TawqiUji.posisi("lpm", "Kepala LPM", "Fajar Contoh", "fajar@contoh.invalid", true);
    }

    @AfterEach
    void tawqi() {
        TawqiUji.kosongkan();
    }

    Locator status() {
        return page.getByRole(AriaRole.STATUS);
    }

    Locator penolakan() {
        return page.getByRole(AriaRole.ALERT);
    }

    /** Opens a tab or a procedure of the page shown. */
    void buka(String tautan) {
        page.locator("main").getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName(tautan)).first().click();
    }

    void lampirkan(String jenis, String nama) {
        buka("Lampirkan file");
        page.locator("#jenisArtefak").selectOption(jenis);
        page.locator("#berkas").setInputFiles(new FilePayload(nama, "application/pdf", PDF));
        klik("Lampirkan file");
        assertThat(status()).hasText("File dilampirkan.");
    }

    /** TG-10 through the register page; returns the activity's page path. */
    String daftarkanRtm() {
        page.navigate(url("/kegiatan/baru"));
        page.locator("#unitId").selectOption(new com.microsoft.playwright.options.SelectOption().setLabel("Lembaga Penjaminan Mutu"));
        page.locator("#jenis").selectOption("rtm");
        page.locator("#judul").fill("Rapat Tinjauan Manajemen 2027");
        page.locator("#mulai").fill("2027-01-20");
        page.locator("#selesai").fill("2027-01-20");
        page.getByLabel("Tempat", new Page.GetByLabelOptions().setExact(true)).fill("Ruang Rapat");
        page.locator("#moda").selectOption("luring");
        page.locator("#penanggungJawab").selectOption(new com.microsoft.playwright.options.SelectOption().setLabel("Fajar Contoh"));
        page.locator("#peserta").getByLabel("Rina Contoh").check();
        page.locator("#peserta").getByLabel("Budi Contoh").check();
        page.locator("#dasarJenis").selectOption("undangan");
        page.getByLabel("Keterangan dasar").fill("Undangan Ketua");
        klik("Daftarkan kegiatan");
        assertThat(status()).hasText("Kegiatan didaftarkan.");
        return page.url();
    }

    /** TU-78: several people are ticked in a list that can be searched; the names chosen stay in view. */
    @Test
    void pesertaDicentangDariDaftar() {
        masuk(DEWI);
        page.navigate(url("/kegiatan/baru"));
        Locator peserta = page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("Peserta"));
        assertThat(peserta.locator(".terpilih")).hasText("Belum ada yang dipilih.");
        peserta.getByLabel("Budi Contoh").check();
        Locator cari = peserta.getByLabel("Cari pada Peserta");
        cari.fill("rina");
        assertThat(peserta.getByLabel("Budi Contoh")).isHidden();
        cari.press("Enter");
        assertThat(page).hasURL(url("/kegiatan/baru"));
        peserta.getByLabel("Rina Contoh").check();
        assertThat(peserta.locator(".terpilih")).containsText("2 dipilih: ");
        assertThat(peserta.locator(".terpilih")).containsText("Budi Contoh");
        cari.fill("tidak ada nama ini");
        assertThat(peserta).containsText("Tidak ada yang cocok.");

        // Refused, without a title: both are still ticked.
        klik("Daftarkan kegiatan");
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        assertThat(peserta.getByLabel("Budi Contoh")).isChecked();
        assertThat(peserta.getByLabel("Rina Contoh")).isChecked();
        assertThat(peserta.locator(".terpilih")).containsText("2 dipilih: ");
    }

    @Test
    void daftarkanLampirkanTandaiFinal() {
        masuk(DEWI);
        daftarkanRtm();
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1)))
            .hasText("Rapat Tinjauan Manajemen 2027");
        Locator artefak = page.locator("section", new Page.LocatorOptions().setHas(page.locator("#judul-artefak")));
        assertThat(artefak.locator("tbody tr")).hasCount(4);
        Locator notulen = artefak.locator("tbody tr", new Locator.LocatorOptions().setHasText("Notulen"));
        assertThat(notulen.locator("td.kurang")).hasText("Belum ada");

        // A draft upload, then marked final with its content (TG-20, TG-21).
        lampirkan("notulen", "notulen-rtm.pdf");
        assertThat(notulen.locator("td.kurang")).hasText("Belum final");
        Locator bukti = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Bukti").setExact(true));
        buka("Bukti");
        assertThat(bukti).containsText("notulen-rtm.pdf");
        assertThat(bukti).containsText("Draf");

        // Refused, the form comes back with what was typed (UI-44).
        buka("Tandai final");
        page.getByLabel("Tanggal pada dokumen").fill("2027-01-20");
        page.getByLabel("Penanda tangan").fill("Fajar Contoh");
        page.getByLabel("Ringkasan isi").fill("  ");
        klik("Tandai final");
        assertThat(penolakan()).containsText("Isi tanggal dan ringkasan dokumen");
        assertThat(page.locator("h1")).hasText("Tandai final");
        assertThat(page.getByLabel("Tanggal pada dokumen")).hasValue("2027-01-20");
        assertThat(page.getByLabel("Penanda tangan")).hasValue("Fajar Contoh");

        page.getByLabel("Ringkasan isi").fill("Tinjauan hasil AMI dan survei kepuasan");
        klik("Tandai final");
        assertThat(status()).hasText("Bukti ditandai final.");
        assertThat(notulen.locator("td.terpenuhi")).hasText("Final");
        buka("Bukti");
        assertThat(bukti).containsText("Final");

        // The file is served to the recorder.
        String tautan = bukti.getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("notulen-rtm.pdf")).getAttribute("href");
        assertThat(page.request().get(url(tautan))).isOK();
    }

    @Test
    void bukanPerekamDitolakDanBuktiTersembunyi() {
        masuk(DEWI);
        String alamat = daftarkanRtm();
        lampirkan("notulen", "notulen.pdf");
        String tautan = page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("notulen.pdf")).getAttribute("href");

        Page eko = halamanLain();
        masuk(eko, "eko@contoh.invalid");
        eko.navigate(alamat);
        assertThat(eko.locator("main")).not().containsText("notulen.pdf");
        assertThat(eko.locator("main .tindakan")).hasCount(0);
        eko.navigate(alamat + "?bagian=bukti");
        assertThat(eko.getByText("Bukti kegiatan ini hanya dapat dibaca")).isVisible();
        assertThat(eko.locator("main")).not().containsText("notulen.pdf");
        org.assertj.core.api.Assertions.assertThat(eko.navigate(alamat + "?aksi=lampirkan").status()).isEqualTo(403);
        org.assertj.core.api.Assertions.assertThat(eko.navigate(url(tautan)).status()).isEqualTo(404);
        // Refused on opening, not on saving (UI-13).
        eko.navigate(url("/kegiatan/baru"));
        assertThat(eko.locator("main")).containsText("Izin yang diperlukan: Daftarkan kegiatan.");
        galatHalaman.removeIf(g -> g.contains("status of 403"));
    }

    /** TU-24, TU-43, TU-40, TU-42: forms refused on opening, own activities, and the search field. */
    @Test
    void formulirDitolakKegiatanSayaDanPencarian() throws IOException {
        masuk(DEWI);
        String alamat = daftarkanRtm();

        // Dedi records for another unit: the permission is there, the record refuses.
        masuk("dedi@contoh.invalid");
        for (String formulir : List.of("/ubah", "/naskah/baru?jenisArtefak=notulen")) {
            page.navigate(alamat + formulir);
            assertThat(page).hasURL(alamat);
            assertThat(penolakan()).containsText("Tidak berhak mencatat kegiatan unit Lembaga Penjaminan Mutu.");
        }
        page.navigate(url("/kegiatan"));
        Locator daftar = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Daftar kegiatan"));
        assertThat(daftar).containsText("Rapat Tinjauan Manajemen 2027");
        buka("Kegiatan unit");
        assertThat(daftar).hasCount(0);

        // Eko records for no unit and took no part: the list starts empty, and the switch shows all.
        masuk("eko@contoh.invalid");
        page.navigate(url("/kegiatan"));
        assertThat(page.getByText("Tidak ada kegiatan yang cocok. Tab ini memuat kegiatan dengan nama sendiri sebagai penanggung jawab atau peserta.")).isVisible();
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Semua kegiatan")).click();
        assertThat(daftar).containsText("Rapat Tinjauan Manajemen 2027");

        Locator cari = page.getByRole(AriaRole.SEARCHBOX);
        cari.fill("tinjauan MANAJEMEN");
        klik("Telusuri");
        Locator kegiatan = page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Kegiatan"));
        kegiatan.getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("Rapat Tinjauan Manajemen 2027")).click();
        assertThat(page).hasURL(alamat);
        cari.fill("fajar");
        klik("Telusuri");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Orang"))).containsText("Kepala Lembaga Penjaminan Mutu");
        for (String harfiah : List.of("%%", "__", "a'b", "\\\\")) {
            cari.fill(harfiah);
            klik("Telusuri");
            assertThat(page.locator("main")).containsText("Tidak ada yang memuat \"" + harfiah + "\"");
        }
        // A number of the archive opens the register's search on it.
        try (InputStream in = getClass().getResourceAsStream("/register/arsip-contoh.yaml")) {
            imporRegister.impor(in);
        }
        cari.fill("wisuda");
        klik("Telusuri");
        page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Nomor naskah")).getByRole(AriaRole.LINK).first().click();
        assertThat(page.locator("h1")).hasText("Register naskah");
        assertThat(page.locator("main")).containsText(java.util.regex.Pattern.compile("wisuda", java.util.regex.Pattern.CASE_INSENSITIVE));
    }

    /** TG-68: the text of an internal document has the readers of evidence, draft included. */
    @Test
    void pratinjauNaskahHanyaUntukPembacaBukti() {
        masuk(DEWI);
        daftarkanRtm();
        buka("Naskah");
        buka("Susun berita acara");
        page.locator("#penerbit").selectOption("LPM");
        page.locator("#klas").selectOption("PM");
        page.getByLabel("Tempat penerbitan").fill("Kota Contoh");
        page.getByLabel("Uraian").fill("Rapat tinjauan manajemen membahas hasil AMI.");
        page.locator("#penanda0").selectOption(new com.microsoft.playwright.options.SelectOption().setLabel("Ketua [KETUA]"));
        klik("Simpan draf");
        assertThat(status()).hasText("Draf naskah disimpan.");
        String halaman = page.url();
        assertThat(page.getByText("Pratinjau PDF")).isVisible();
        org.assertj.core.api.Assertions.assertThat(page.request().get(halaman + "/pratinjau").status()).isEqualTo(200);

        Page eko = halamanLain();
        masuk(eko, "eko@contoh.invalid");
        org.assertj.core.api.Assertions.assertThat(eko.navigate(halaman).status()).isEqualTo(200);
        assertThat(eko.getByText("Pratinjau PDF")).hasCount(0);
        org.assertj.core.api.Assertions.assertThat(eko.request().get(halaman + "/pratinjau").status()).isEqualTo(404);
        org.assertj.core.api.Assertions.assertThat(eko.request().get(halaman + "/berkas").status()).isEqualTo(404);
    }

    @Test
    void naskahDenganTigaPenandaTangan() {
        masuk(DEWI);
        daftarkanRtm();
        buka("Naskah");
        buka("Susun berita acara");
        page.locator("#penerbit").selectOption("LPM");
        page.locator("#klas").selectOption("PM");
        page.getByLabel("Tempat penerbitan").fill("Kota Contoh");
        page.getByLabel("Uraian").fill("Rapat tinjauan manajemen membahas hasil AMI.");
        page.locator("#penanda0").selectOption(new com.microsoft.playwright.options.SelectOption()
            .setLabel("Kepala Lembaga Penjaminan Mutu [KEPALA-LPM]"));
        page.locator("#penanda1").selectOption(new com.microsoft.playwright.options.SelectOption()
            .setLabel("Koordinator Program Studi Sistem Informasi [KPS-SI]"));
        page.locator("#penanda2").selectOption(new com.microsoft.playwright.options.SelectOption().setLabel("Ketua [KETUA]"));
        klik("Simpan draf");
        assertThat(status()).hasText("Draf naskah disimpan.");

        page.onceDialog(com.microsoft.playwright.Dialog::accept);
        klik("Ajukan untuk ditandatangani");
        assertThat(status()).hasText("Naskah 001/BA-LPM/PM/STMIK-TZK/2027 dikirim ke Tawqi untuk ditandatangani.");
        TawqiUji.Dokumen d = TawqiUji.satuDokumen();
        TawqiUji.tandatanganiOleh(d, "kaprodi.si");
        page.reload();
        Locator progres = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Penanda tangan"));
        assertThat(progres.locator("tbody tr")).hasCount(3);
        assertThat(progres.locator("tbody tr").nth(1)).containsText("Sudah menandatangani");
        assertThat(progres.locator("tbody tr").nth(0)).containsText("Belum menandatangani");

        TawqiUji.tandatanganiOleh(d, "ketua");
        org.assertj.core.api.Assertions.assertThat(kirim(TawqiUji.tandatanganiOleh(d, "lpm"))).isEqualTo(200);
        page.reload();
        assertThat(page.locator(".status.ditandatangani")).hasText("Ditandatangani");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Rapat Tinjauan Manajemen 2027")).click();
        buka("Bukti");
        Locator bukti = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Bukti").setExact(true));
        assertThat(bukti).containsText("001/BA-LPM/PM/STMIK-TZK/2027");
        assertThat(bukti).containsText("Final");
    }

    int kirim(TawqiUji.Webhook w) {
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create(url("/tawqi/webhook")))
                .header("Content-Type", "application/json").header("X-Tawqi-Signature", w.tanda())
                .header("X-Tawqi-Delivery", w.kiriman()).POST(HttpRequest.BodyPublishers.ofString(w.isi())).build();
            return HttpClient.newHttpClient().send(r, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Test
    void tindakLanjutDitutupPemilik() {
        masuk(DEWI);
        String alamat = daftarkanRtm();
        UUID kegiatan = UUID.fromString(alamat.substring(alamat.lastIndexOf('/') + 1));
        buka("Tindak lanjut");
        buka("Catat tindak lanjut");
        page.getByLabel("Uraian", new Page.GetByLabelOptions().setExact(true)).fill("Survei kepuasan dosen");
        page.locator("#jabatan").selectOption(new com.microsoft.playwright.options.SelectOption()
            .setLabel("Kepala Lembaga Penjaminan Mutu [KEPALA-LPM]"));
        page.getByLabel("Tenggat").fill("2027-02-28");
        klik("Catat tindak lanjut");
        assertThat(status()).hasText("Tindak lanjut dicatat.");

        Page fajar = halamanLain();
        masuk(fajar, "fajar@contoh.invalid");
        fajar.navigate(url("/tindak-lanjut"));
        fajar.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Survei kepuasan dosen")).click();
        fajar.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Selesaikan tindak lanjut")).click();
        fajar.locator("#jenisRujukan").selectOption("kegiatan");
        fajar.locator("#rujukanKegiatan").selectOption("kegiatan:" + kegiatan);
        fajar.getByLabel("Catatan penyelesaian").fill(" ");
        fajar.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Selesaikan tindak lanjut")).click();
        assertThat(fajar.getByRole(AriaRole.ALERT)).containsText("Catatan penyelesaian wajib diisi.");
        assertThat(fajar.locator("#rujukanKegiatan")).hasValue("kegiatan:" + kegiatan);
        fajar.getByLabel("Catatan penyelesaian").fill("Survei dijalankan");
        fajar.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Selesaikan tindak lanjut")).click();
        assertThat(fajar.getByRole(AriaRole.STATUS)).hasText("Tindak lanjut diselesaikan.");
        assertThat(fajar.locator(".status.selesai")).hasText("Selesai");
        assertThat(fajar.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Rapat Tinjauan Manajemen 2027"))).hasCount(3);
        fajar.navigate(url("/tindak-lanjut"));
        assertThat(fajar.getByText("Tidak ada tindak lanjut yang belum selesai.")).isVisible();
        fajar.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Selesai1")).click();
        assertThat(fajar.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Tindak lanjut"))).containsText("Survei kepuasan dosen");
    }

    @Test
    void perekamDanToken() {
        masukSebagaiPemasang();
        page.navigate(url("/akses/perekam?aksi=beri"));
        page.locator("#orang").selectOption(new com.microsoft.playwright.options.SelectOption().setLabel("Tono Contoh"));
        page.locator("#unit").selectOption(new com.microsoft.playwright.options.SelectOption().setLabel("Lembaga Penjaminan Mutu [LPM]"));
        page.getByLabel("Alasan", new Page.GetByLabelOptions().setExact(true)).fill("Staf administrasi LPM");
        klik("Beri hak perekam");
        assertThat(status()).hasText("Hak perekam diberikan.");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Perekam"))).containsText("Tono Contoh");

        Page tono = halamanLain();
        masuk(tono, "tono@contoh.invalid");
        tono.navigate(url("/akun/token?aksi=buat"));
        tono.getByLabel("Nama token").fill("Claude di laptop");
        tono.locator("#berakhir").fill("2027-02-10");
        tono.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Buat token")).click();
        assertThat(tono.locator(".peringatan code")).containsText("tk_");
        tono.reload();
        assertThat(tono.locator(".peringatan code")).hasCount(0);
        assertThat(tono.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Token"))).containsText("Aktif");
        tono.onceDialog(d -> d.accept());
        tono.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Cabut")).click();
        assertThat(tono.getByRole(AriaRole.STATUS)).hasText("Token dicabut.");
    }

    @Test
    void jenisKegiatanAdmin() {
        masukSebagaiAdmin();
        page.navigate(url("/kegiatan/jenis"));
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Jenis kegiatan"))).containsText("Rapat Tinjauan Manajemen");
        page.getByLabel("Nama atau kode").fill("tinjauan");
        klik("Tampilkan");
        buka("Rapat Tinjauan Manajemen");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Bukti yang diminta"))).containsText("Notulen");

        page.navigate(url("/kegiatan/jenis?bagian=bukti"));
        Locator bukti = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Jenis bukti"));
        bukti.locator("tr", new Locator.LocatorOptions().setHasText("rekaman")).getByRole(AriaRole.LINK).click();
        page.getByLabel("Tidak berlaku mulai").fill("2027-01-10");
        klik("Tutup jenis bukti");
        assertThat(status()).hasText("Jenis ditutup.");
        assertThat(bukti).not().containsText("rekaman");
        page.getByLabel("Yang sudah ditutup").check();
        klik("Tampilkan");
        assertThat(bukti).containsText("rekaman");

        Page dewi = halamanLain();
        masuk(dewi, DEWI);
        org.assertj.core.api.Assertions.assertThat(dewi.navigate(url("/kegiatan/jenis")).status()).isEqualTo(403);
    }

    /** UI-42: 25 rows on a page, and the filters stay when the page or the tab changes. */
    @Test
    void daftarBerhalaman() {
        masuk(DEWI);
        daftarkanRtm();
        db.sql("""
            insert into kegiatan (id, unit_id, jenis, judul, mulai, selesai, tempat, moda, penanggung_jawab, didaftarkan_tanggal,
                                  asal, rekonstruksi, dibuat_oleh)
            select gen_random_uuid(), unit_id, 'rapat', 'Rapat rutin ' || g, date '2027-02-01' + g, date '2027-02-01' + g, tempat,
                   moda, penanggung_jawab, didaftarkan_tanggal, asal, false, dibuat_oleh
            from kegiatan cross join generate_series(1, 30) g""").update();
        page.navigate(url("/kegiatan?jenis=rapat"));
        Locator baris = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Daftar kegiatan")).locator("tbody tr");
        assertThat(baris).hasCount(25);
        assertThat(baris.first()).containsText("Rapat rutin 30");
        buka("Berikutnya");
        assertThat(baris).hasCount(5);
        assertThat(page.locator(".halaman")).containsText("26–30 dari 30");
        buka("Kegiatan saya");
        assertThat(page.getByText("Tidak ada kegiatan yang cocok.")).isVisible();
        assertThat(page.locator("#jenis")).hasValue("rapat");
        buka("Semua kegiatan");
        assertThat(baris).hasCount(25);
    }
}
