package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Decree pages (docs/modules/04-decrees/test-scenarios.md): drafting with its preview, setting and
 * signing through the stand-in Tawqi, refusals in words, a signer's rejection, a Tawqi outage with
 * resend and withdrawal, readers, external decrees, and the Tawqi reconciliation page. The clock
 * stands at 11 January 2027 09:00 Jakarta.
 */
class KeputusanUiTest extends SejarahUiTestBase {

    static final byte[] PDF = "%PDF-1.4\n% pindaian contoh\n".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananPerubahan perubahan;

    @BeforeEach
    void keputusan() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        TawqiUji.kosongkan();
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Budi Contoh", "budi@contoh.invalid", true);
        TawqiUji.posisi("wk2", "Wakil Ketua II", "Sari Contoh", "sari@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", "Sari Contoh", "sari@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.ti", "Koordinator Program Studi TI", "Dedi Contoh", "dedi@contoh.invalid", true);
    }

    @AfterEach
    void tawqi() {
        TawqiUji.kosongkan();
    }

    Locator status() {
        return page.getByRole(AriaRole.STATUS);
    }

    /** Drafts a decree of the Ketua through the pages and returns to its edit page. */
    void susunDraf(String tentang) {
        page.navigate(url("/keputusan/baru"));
        isiKepala(tentang);
        klik("Buat draf");
        assertThat(status()).hasText("Draf keputusan dibuat.");
        page.locator("#teks-menimbang").fill("bahwa laboratorium komputer memerlukan koordinator");
        klik("Simpan menimbang");
        assertThat(status()).hasText("Bagian menimbang disimpan.");
        page.locator("#teksDiktum").fill("""
            Menunjuk Joko Contoh sebagai Koordinator Laboratorium Komputer.
            Keputusan ini berlaku sejak tanggal ditetapkan.""");
        klik("Simpan diktum");
        assertThat(status()).hasText("Diktum disimpan.");
    }

    void isiKepala(String tentang) {
        page.getByLabel("Penerbit").selectOption("KET");
        page.getByLabel("Klasifikasi").selectOption("KP");
        page.getByLabel("Tentang").fill(tentang);
        page.getByLabel("Tempat penetapan").fill("Kota Contoh");
        page.getByLabel("Mulai berlaku").fill("2027-01-11");
    }

    void tetapkanTanpaTelaah() {
        page.getByLabel("Alasan tanpa telaah").fill("Penunjukan rutin");
        klik("Tetapkan dan kirim ke Tawqi");
    }

    void tambahPembacaDraf(String pilihan) {
        page.locator("#pembacaDraf").selectOption(pilihan);
        klik("Tambah pembaca");
        assertThat(status()).hasText("Pembaca ditambahkan.");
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

    Locator tabelPengajuan() {
        return page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Pengajuan ke Tawqi"));
    }

    @Test
    void susunPratinjauTetapkanLaluDitandatangani() {
        masukSebagaiAdmin();
        susunDraf("Penunjukan Koordinator Laboratorium Komputer");
        tambahPembacaDraf("semua_pegawai");

        APIResponse pratinjau = page.request().get(page.url().replace("/ubah", "/pratinjau"));
        org.assertj.core.api.Assertions.assertThat(pratinjau.status()).isEqualTo(200);
        org.assertj.core.api.Assertions.assertThat(pratinjau.headers().get("content-type")).startsWith("application/pdf");

        tetapkanTanpaTelaah();
        assertThat(status()).hasText("Keputusan 001/SK-KET/KP/STMIK-TZK/2027 dikirim ke Tawqi untuk ditandatangani.");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1)))
            .hasText("001/SK-KET/KP/STMIK-TZK/2027");
        assertThat(page.locator("dl.data")).containsText("Menunggu tanda tangan");
        assertThat(page.locator("dl.data")).containsText("Rina Contoh, M.Kom., Ketua");
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Ubah draf"))).hasCount(0);

        org.assertj.core.api.Assertions.assertThat(kirim(TawqiUji.tandatangani(TawqiUji.satuDokumen()))).isEqualTo(200);
        page.reload();
        assertThat(page.locator("dl.data")).containsText("Ditetapkan");
        assertThat(page.locator("dl.data")).containsText("Berlaku hari ini");
        Locator berkas = page.locator("dl.data a[href$='/berkas']");
        assertThat(berkas).hasCount(1);
        APIResponse unduh = page.request().get(berkas.getAttribute("href").startsWith("http")
            ? berkas.getAttribute("href") : url(berkas.getAttribute("href")));
        org.assertj.core.api.Assertions.assertThat(unduh.body()).isEqualTo(TawqiUji.satuDokumen().ditandatangani);

        page.navigate(url("/keputusan"));
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Daftar keputusan")))
            .containsText("Penunjukan Koordinator Laboratorium Komputer");
    }

    /** TI-72: no effective date while it is a draft, then the date it was set. */
    @Test
    void berlakuSejakTanggalDitetapkan() {
        masukSebagaiAdmin();
        page.navigate(url("/keputusan/baru"));
        isiKepala("Penetapan jadwal praktikum");
        page.getByLabel("Berlaku sejak tanggal ditetapkan").check();
        klik("Buat draf");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("tidak memakai tanggal mulai berlaku");
        page.getByLabel("Mulai berlaku").fill("");
        klik("Buat draf");
        assertThat(status()).hasText("Draf keputusan dibuat.");
        assertThat(page.getByLabel("Berlaku sejak tanggal ditetapkan")).isChecked();
        page.locator("#teksDiktum").fill("Menetapkan jadwal praktikum.");
        klik("Simpan diktum");
        tambahPembacaDraf("semua_pegawai");
        String ubah = page.url();
        page.navigate(ubah.replace("/ubah", ""));
        assertThat(page.locator("dl.data").first()).containsText("Sejak tanggal ditetapkan");
        page.navigate(ubah);
        tetapkanTanpaTelaah();
        assertThat(page.locator("dl.data").first()).containsText("11 Januari 2027");
        assertThat(page.locator("dl.data").first()).not().containsText("Sejak tanggal ditetapkan");
    }

    @Test
    void penolakanDalamKataKata() {
        masukSebagaiAdmin();
        susunDraf("Keputusan tanpa pembaca");
        tetapkanTanpaTelaah();
        assertThat(page.getByRole(AriaRole.ALERT)).hasText("Pilih siapa yang dapat membaca keputusan ini.");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1)))
            .hasText("Draf: Keputusan tanpa pembaca");

        tambahPembacaDraf("semua_pegawai");
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", false);
        tetapkanTanpaTelaah();
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Tawqi");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1)))
            .hasText("Draf: Keputusan tanpa pembaca");

        page.navigate(url("/keputusan/baru"));
        page.getByLabel("Penerbit").selectOption("KET");
        page.getByLabel("Klasifikasi").selectOption("KP");
        page.getByLabel("Tentang").fill("Tanpa tanggal berlaku");
        klik("Buat draf");
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Susun keputusan"))).isVisible();
    }

    /** TK-80 to TK-83 and TK-89 on the pages: the unit drafts, the reviewer returns, then approves. */
    @Test
    void unitMenyusunDanPejabatMenelaah() {
        akses.beriPeran(h.id("wati"), id.ac.tazkia.tatakelola.bersama.Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        masuk("lina@contoh.invalid");
        page.navigate(url("/keputusan"));
        page.locator("main").getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("Susun keputusan")).click();
        isiKepala("Pedoman Praktikum");
        klik("Buat draf");
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        page.getByLabel("Unit penyusun").selectOption(new com.microsoft.playwright.options.SelectOption().setLabel("Sistem Informasi"));
        klik("Buat draf");
        assertThat(status()).hasText("Draf keputusan dibuat.");
        String draf = page.url();
        String halaman = draf.replace("/ubah", "");
        assertThat(page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Tetapkan dan kirim ke Tawqi"))).hasCount(0);
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Perubahan data organisasi yang dibawa"))).hasCount(0);
        page.locator("#teksDiktum").fill("Memberlakukan pedoman praktikum.");
        klik("Simpan diktum");
        tambahPembacaDraf("semua_pegawai");
        klik("Kirim untuk ditelaah");
        assertThat(page.getByRole(AriaRole.ALERT)).hasText("Pilih penelaah keputusan ini.");
        page.getByLabel("Jabatan penelaah").selectOption(new com.microsoft.playwright.options.SelectOption().setLabel("Kepala Lembaga Penjaminan Mutu"));
        klik("Tambah penelaah");
        assertThat(status()).hasText("Penelaah ditambahkan.");
        klik("Kirim untuk ditelaah");
        assertThat(status()).hasText("Keputusan dikirim untuk ditelaah.");
        assertThat(page.locator("dl.data")).containsText("Ditelaah");
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Ubah draf"))).hasCount(0);
        org.assertj.core.api.Assertions.assertThat(page.request().post(halaman + "/ajukan").status()).isEqualTo(403);

        masuk("eko@contoh.invalid");
        // Eko drafts for no unit: refused before the record is looked at, which says nothing about it.
        org.assertj.core.api.Assertions.assertThat(page.request().get(halaman + "/ubah").status()).isEqualTo(403);
        // TU-41: the search keeps quiet about it too; the reviewer finds it.
        page.navigate(url("/cari?teks=Praktikum"));
        assertThat(page.locator("main")).containsText("Tidak ada yang memuat");
        assertThat(page.locator("main")).not().containsText("Pedoman Praktikum");
        for (String jalur : List.of("", "/pratinjau")) {
            org.assertj.core.api.Assertions.assertThat(page.request().get(halaman + jalur).status()).as(jalur).isEqualTo(404);
        }

        masuk("fajar@contoh.invalid");
        page.navigate(url("/cari?teks=praktikum"));
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Keputusan"))).containsText("Pedoman Praktikum");
        page.navigate(url("/"));
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Telaah keputusan: Pedoman Praktikum")).click();
        org.assertj.core.api.Assertions.assertThat(page.request().get(halaman + "/pratinjau").status()).isEqualTo(200);
        org.assertj.core.api.Assertions.assertThat(page.request().get(draf).status()).isEqualTo(403);
        klik("Kembalikan");
        assertThat(page.getByRole(AriaRole.ALERT)).hasText("Isi catatan tentang apa yang harus diperbaiki.");
        page.getByLabel("Catatan (wajib bila dikembalikan)").fill("Sebutkan masa berlakunya");
        klik("Kembalikan");
        assertThat(status()).hasText("Hasil telaah dicatat.");
        assertThat(page.locator("dl.data")).containsText("Sebutkan masa berlakunya");

        masuk("lina@contoh.invalid");
        page.navigate(draf);
        assertThat(page.getByRole(AriaRole.ALERT).first()).containsText("Dikembalikan Fajar Contoh");
        klik("Kirim untuk ditelaah");

        masuk("fajar@contoh.invalid");
        page.navigate(halaman);
        diLayarSempit(page);
        klik("Setujui");
        page.setViewportSize(1280, 720);
        assertThat(page.locator("dl.data")).containsText("Selesai ditelaah");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Telaah").setExact(true))).containsText("Disetujui");

        masuk(ADMIN);
        page.navigate(halaman);
        klik("Tetapkan dan kirim ke Tawqi");
        assertThat(status()).hasText("Keputusan 001/SK-KET/KP/STMIK-TZK/2027 dikirim ke Tawqi untuk ditandatangani.");
        org.assertj.core.api.Assertions.assertThat(page.request().get(halaman + "/pratinjau").status()).isEqualTo(404);
    }

    @Test
    void penandaTanganMenolak() {
        masukSebagaiAdmin();
        susunDraf("Keputusan yang dikembalikan");
        tambahPembacaDraf("semua_pegawai");
        tetapkanTanpaTelaah();
        assertThat(status()).containsText("dikirim ke Tawqi");
        kirim(TawqiUji.tolak(TawqiUji.satuDokumen(), "SIGNER_REJECTED", "Tanggal salah"));

        page.reload();
        assertThat(page.locator("dl.data")).containsText("Draf");
        assertThat(tabelPengajuan()).containsText("Tanggal salah");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Ubah draf")).click();
        assertThat(page.getByRole(AriaRole.ALERT).first()).hasText("Dikembalikan penanda tangan: Tanggal salah");
        tetapkanTanpaTelaah();
        assertThat(status()).hasText("Keputusan 002/SK-KET/KP/STMIK-TZK/2027 dikirim ke Tawqi untuk ditandatangani.");
    }

    @Test
    void tawqiTidakTersediaKirimUlangLaluTarik() {
        masukSebagaiAdmin();
        susunDraf("Keputusan saat Tawqi tidak tersedia");
        tambahPembacaDraf("semua_pegawai");
        TawqiUji.gagalkanAjukan(1);
        tetapkanTanpaTelaah();
        assertThat(page.getByRole(AriaRole.ALERT)).containsText(
            "Nomor 001/SK-KET/KP/STMIK-TZK/2027 dicadangkan, tetapi pengiriman ke Tawqi gagal");
        assertThat(tabelPengajuan()).containsText("Gagal dikirim");
        klik("Kirim ulang");
        assertThat(status()).hasText("Keputusan 001/SK-KET/KP/STMIK-TZK/2027 dikirim ke Tawqi untuk ditandatangani.");

        susunDraf("Keputusan yang ditarik");
        tambahPembacaDraf("semua_pegawai");
        TawqiUji.gagalkanAjukan(1);
        tetapkanTanpaTelaah();
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("002/SK-KET/KP/STMIK-TZK/2027");
        klik("Tarik dan batalkan nomor");
        assertThat(status()).hasText("Pengajuan ditarik; nomornya dibatalkan dan keputusan kembali menjadi draf.");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1)))
            .hasText("Draf: Keputusan yang ditarik");
    }

    @Test
    void pembacaTerbatasDanDiperluas() {
        masukSebagaiAdmin();
        susunDraf("Keputusan terbatas");
        page.locator("#pembacaDraf").selectOption("jabatan:" + h.id("wk1"));
        klik("Tambah pembaca");
        assertThat(status()).hasText("Pembaca ditambahkan.");
        tetapkanTanpaTelaah();
        kirim(TawqiUji.tandatangani(TawqiUji.satuDokumen()));
        String alamat = page.url();

        Page budi = halamanLain();
        masuk(budi, "budi@contoh.invalid");
        budi.navigate(alamat);
        assertThat(budi.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1)))
            .hasText("001/SK-KET/KP/STMIK-TZK/2027");
        assertThat(budi.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Tambah pembaca"))).hasCount(0);

        Page eko = halamanLain();
        masuk(eko, "eko@contoh.invalid");
        org.assertj.core.api.Assertions.assertThat(eko.navigate(alamat).status()).isEqualTo(404);
        eko.navigate(url("/keputusan"));
        assertThat(eko.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Daftar keputusan")))
            .not().containsText("Keputusan terbatas");

        page.reload();
        page.locator("#lebarPembaca").selectOption("orang:" + h.id("eko"));
        klik("Tambah pembaca");
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        page.locator("#lebarPembaca").selectOption("orang:" + h.id("eko"));
        page.getByLabel("Alasan").fill("Diminta untuk arsip");
        klik("Tambah pembaca");
        assertThat(status()).hasText("Pembaca ditambahkan.");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Pembaca")))
            .containsText("Diminta untuk arsip");
        org.assertj.core.api.Assertions.assertThat(eko.navigate(alamat).status()).isEqualTo(200);
    }

    @Test
    void catatKeputusanPihakLuar() {
        masukSebagaiAdmin();
        page.navigate(url("/keputusan/eksternal"));
        page.getByLabel("Penerbit").fill("Yayasan Tazkia Cendekia");
        page.getByLabel("Nomor, sebagaimana tercetak").fill("012/SK/YTC/I/2027");
        page.getByLabel("Tentang").fill("Penetapan Rencana Strategis Yayasan");
        page.getByLabel("Tanggal penetapan").fill("2027-01-05");
        page.getByLabel("Tanggal diterima").fill("2027-01-11");
        page.getByLabel("Mulai berlaku").fill("2027-01-05");
        page.locator("#pembacaEksternal").selectOption("semua_pegawai");
        page.getByLabel("Pindaian PDF").setInputFiles(new FilePayload("sk-ytc.pdf", "application/pdf", PDF));
        klik("Catat");
        assertThat(status()).hasText("Keputusan dicatat dengan nomor agenda M-2027-001.");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1))).hasText("012/SK/YTC/I/2027");
        assertThat(page.locator("dl.data")).containsText("Dicatat");

        page.navigate(url("/keputusan/eksternal"));
        page.getByLabel("Penerbit").fill("Yayasan Tazkia Cendekia");
        page.getByLabel("Nomor, sebagaimana tercetak").fill("013/SK/YTC/I/2027");
        page.getByLabel("Tentang").fill("Tanpa pembaca");
        page.getByLabel("Tanggal penetapan").fill("2027-01-05");
        page.getByLabel("Tanggal diterima").fill("2027-01-11");
        page.getByLabel("Mulai berlaku").fill("2027-01-05");
        page.getByLabel("Pindaian PDF").setInputFiles(new FilePayload("sk-ytc.pdf", "application/pdf", PDF));
        klik("Catat");
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        assertThat(page.getByLabel("Tentang")).hasValue("Tanpa pembaca");
    }

    @Test
    void pemeriksaanTawqi() {
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Eko Contoh", "eko@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.ti", "Koordinator Program Studi TI", "Dedi Contoh", "dedi@contoh.invalid", false);
        masukSebagaiAdmin();
        page.navigate(url("/keputusan/tawqi"));
        Locator tabel = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Selisih dengan Tawqi"));
        assertThat(tabel).containsText("wk1");
        assertThat(tabel).containsText("Eko Contoh");
        assertThat(tabel).containsText("kaprodi.ti");

        Page budi = halamanLain();
        masuk(budi, "budi@contoh.invalid");
        budi.navigate(url("/keputusan/tawqi"));
        assertThat(budi.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Pemeriksaan Tawqi"))).hasCount(0);
    }

    /** TP-16: a Plh's letter, the confirmed email, the run; an emergency change made in Tawqi. */
    @Test
    void kirimPemegangKeTawqi() {
        masukSebagaiAdmin();
        perubahanLangsung("Plh Ketua", new ItemPerubahan.CatatKetidakhadiran(h.id("ketua"), h.id("rina"), LocalDate.of(2027, 1, 20)),
            new ItemPerubahan.Angkat(h.id("ketua"), h.id("budi"), "plh", LocalDate.of(2027, 1, 20)));
        page.navigate(url("/keputusan/tawqi"));
        Locator baris = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Pemegang jabatan penanda tangan"))
            .getByRole(AriaRole.ROW).filter(new Locator.FilterOptions().setHasText("Plh. Ketua"));
        assertThat(baris).containsText("Belum lengkap");
        assertThat(baris).containsText("dokumen pengangkatan belum ada");
        baris.getByText("Catat surat pengangkatan").click();
        baris.getByLabel("Nomor surat").fill("001/ST/UJI/2027");
        baris.getByLabel("Tanggal surat").fill("2027-01-10");
        baris.getByLabel("Berkas surat (PDF)").setInputFiles(new FilePayload("surat.pdf", "application/pdf", PDF));
        baris.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Simpan surat")).click();
        assertThat(status()).hasText("Surat pengangkatan dicatat.");
        assertThat(baris).containsText("surel budi@contoh.invalid pada dokumen belum dikonfirmasi");
        APIResponse surat = page.request().get(page.url() + "/pemegang/"
            + baris.getByRole(AriaRole.LINK).getAttribute("href").replaceAll(".*/pemegang/", ""));
        org.assertj.core.api.Assertions.assertThat(surat.body()).isEqualTo(PDF);
        baris.getByRole(AriaRole.CHECKBOX).check();
        baris.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Konfirmasi surel")).click();
        assertThat(baris).containsText("Siap dikirim");
        TawqiUji.gagalkanAdmin(503);
        klik("Kirim ke Tawqi sekarang");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Pengiriman berhenti");
        TawqiUji.gagalkanAdmin(0);
        klik("Kirim ke Tawqi sekarang");
        assertThat(status()).hasText("1 perubahan pemegang jabatan dikirim ke Tawqi.");
        assertThat(baris).containsText("Terkirim");

        baris.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Kirim ulang")).click();
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("masih tercatat di Tawqi");
        TawqiUji.akhiriDarurat(TawqiUji.pemegang().getFirst(), "Ponsel hilang");
        page.navigate(url("/keputusan/tawqi"));
        Locator darurat = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Perubahan darurat di Tawqi"));
        assertThat(darurat).containsText("Mengakhiri");
        assertThat(darurat).containsText("Ponsel hilang");
        baris.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Kirim ulang")).click();
        assertThat(status()).hasText("1 perubahan pemegang jabatan dikirim ke Tawqi.");

        Page eko = halamanLain();
        masuk(eko, "eko@contoh.invalid");
        org.assertj.core.api.Assertions.assertThat(eko.navigate(url("/keputusan/tawqi")).status()).isEqualTo(403);
    }

    void perubahanLangsung(String judul, ItemPerubahan... item) {
        id.ac.tazkia.tatakelola.DataUji.pasangPelaku(db);
        perubahan.berlakukanLangsung(new Perubahan(null, judul, LocalDate.of(2027, 1, 11), "hari", "bukti_lain",
            "Dokumen uji", "impor"), List.of(item));
    }

    Locator bagian(String judul) {
        return page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName(judul).setExact(true));
    }

    @Test
    void lampiranDanRelasiPadaDraf() {
        masukSebagaiAdmin();
        susunDraf("Keputusan yang dicabut");
        tambahPembacaDraf("semua_pegawai");
        tetapkanTanpaTelaah();
        kirim(TawqiUji.tandatangani(TawqiUji.satuDokumen()));

        susunDraf("Pencabutan keputusan");
        page.getByLabel("Judul lampiran").fill("Daftar koordinator");
        page.getByLabel("Berkas PDF").setInputFiles(new FilePayload("lampiran.pdf", "application/pdf",
            id.ac.tazkia.tatakelola.keputusan.PdfUji.halaman(org.apache.pdfbox.pdmodel.common.PDRectangle.A4, 0, "daftar")));
        klik("Tambah lampiran");
        assertThat(status()).hasText("Lampiran ditambahkan.");
        assertThat(bagian("Lampiran")).containsText("Daftar koordinator");
        bagian("Lampiran").getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Hapus")).click();
        assertThat(status()).hasText("Lampiran dihapus.");
        assertThat(bagian("Lampiran")).not().containsText("Daftar koordinator");

        page.getByLabel("Keputusan", new Page.GetByLabelOptions().setExact(true))
            .selectOption(new com.microsoft.playwright.options.SelectOption()
                .setLabel("001/SK-KET/KP/STMIK-TZK/2027 — Keputusan yang dicabut"));
        page.getByLabel("Jenis", new Page.GetByLabelOptions().setExact(true)).selectOption("mencabut");
        klik("Tambah relasi");
        assertThat(status()).hasText("Relasi ditambahkan.");
        assertThat(bagian("Mengubah atau mencabut")).containsText("001/SK-KET/KP/STMIK-TZK/2027");
        bagian("Mengubah atau mencabut").getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Hapus")).click();
        assertThat(status()).hasText("Relasi dihapus.");
    }

    byte[] arsip(String... pindaian) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out);
             InputStream yaml = getClass().getResourceAsStream("/keputusan/arsip-keputusan.yaml")) {
            z.putNextEntry(new ZipEntry("arsip.yaml"));
            z.write(yaml.readAllBytes());
            for (String p : pindaian) {
                z.putNextEntry(new ZipEntry(p));
                z.write(PDF);
            }
        }
        return out.toByteArray();
    }

    @Test
    void imporArsipLaluTautkanPerubahan() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/keputusan/nomor-arsip.yaml")) {
            imporRegister.impor(in);
        }
        perubahan.berlakukanLangsung(new Perubahan(null, "Gelar Joko 2024", LocalDate.of(2024, 2, 5), "hari", "sk",
            "SK Ketua Nomor 003/SK-KET/STMIK-TZK/II/2024", "impor"),
            List.of(new ItemPerubahan.UbahGelar(h.id("joko"), null, "S.Kom.")));
        perubahan.berlakukanLangsung(new Perubahan(null, "Gelar Eko 2024", LocalDate.of(2024, 2, 12), "hari", "sk",
            "Disebut dalam SK 003/SK-KET/STMIK-TZK/II/2024", "impor"),
            List.of(new ItemPerubahan.UbahGelar(h.id("eko"), null, "M.T.")));
        masukSebagaiAdmin();

        page.navigate(url("/keputusan/impor"));
        page.getByLabel("Arsip zip").setInputFiles(new FilePayload("arsip.zip", "application/zip",
            arsip("sk-003-2024.pdf", "sk-021-2024.pdf")));
        klik("Impor");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("sk-007-2026.pdf");

        page.getByLabel("Arsip zip").setInputFiles(new FilePayload("arsip.zip", "application/zip",
            arsip("sk-003-2024.pdf", "sk-021-2024.pdf", "sk-007-2026.pdf")));
        klik("Impor");
        assertThat(status()).containsText("Diimpor:");

        page.navigate(url("/keputusan/tautan"));
        Locator eko = page.getByRole(AriaRole.ROW).filter(new Locator.FilterOptions().setHasText("Gelar Eko 2024"));
        eko.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Bukan ini")).click();
        assertThat(status()).hasText("Calon tautan ditolak.");
        Locator joko = page.getByRole(AriaRole.ROW).filter(new Locator.FilterOptions().setHasText("Gelar Joko 2024"));
        joko.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Konfirmasi")).click();
        assertThat(status()).hasText("Tautan dikonfirmasi.");
        assertThat(page.getByRole(AriaRole.ROW).filter(new Locator.FilterOptions().setHasText("Gelar"))).hasCount(0);

        page.navigate(url("/keputusan"));
        page.getByLabel("Cari tentang, nomor, atau penerbit").fill("003/SK-KET");
        klik("Cari");
        Locator daftar = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Daftar keputusan"));
        // Revoked in September 2024 by 021: shown only with the decrees no longer in force.
        assertThat(daftar).not().containsText("003/SK-KET/STMIK-TZK/II/2024");
        page.getByLabel("Termasuk yang tidak berlaku").check();
        klik("Cari");
        assertThat(daftar).containsText("003/SK-KET/STMIK-TZK/II/2024");
        assertThat(daftar).containsText("(tidak berlaku)");
    }
}
