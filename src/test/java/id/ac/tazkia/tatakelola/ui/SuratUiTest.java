package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import com.microsoft.playwright.options.SelectOption;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.naskah.Blok;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.surat.JenisSurat;
import id.ac.tazkia.tatakelola.surat.LayananSurat;
import id.ac.tazkia.tatakelola.surat.Tujuan;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** TS-30 and TS-31: the recorder of a study program writes a memo; its addressee reads it on a phone. */
class SuratUiTest extends SejarahUiTestBase {

    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananKegiatan kegiatan;
    @Autowired
    LayananSurat surat;

    @BeforeEach
    void siapkan() throws IOException {
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        kegiatan.beriPerekam(h.id("tono"), h.id("ti"), "Staf administrasi program studi");
        TawqiUji.kosongkan();
        TawqiUji.posisi("kaprodi.ti", "Koordinator TI", "Dedi Contoh", "dedi@contoh.invalid", true);
        Pelaku.hapus();
        page.onDialog(d -> d.accept());
    }

    @AfterEach
    void tawqi() {
        page.waitForLoadState();
        TawqiUji.kosongkan();
    }

    /** Waits for the PDF in the frame: a step that ends the preview would turn its request into a 404. */
    @Override
    void klik(String tombol) {
        page.waitForLoadState();
        super.klik(tombol);
    }

    /** Follows a link of the page itself, e.g. the one that opens a procedure. */
    void buka(String tautan) {
        page.locator("main").getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName(tautan).setExact(true)).first().click();
    }

    void status(String teks) {
        assertThat(page.getByRole(AriaRole.STATUS)).containsText(teks);
    }

    void tanpaGulirMendatar(Page p) {
        p.setViewportSize(360, 800);
        org.assertj.core.api.Assertions.assertThat((Boolean) p.evaluate(
            "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth")).as(p.url()).isTrue();
    }

    Locator label(String nama) {
        return page.getByLabel(nama, new Page.GetByLabelOptions().setExact(true));
    }

    Locator bagian(int ke) {
        return page.locator("fieldset.isi-surat li").nth(ke);
    }

    void tulis(int ke, String jenis, String teks) {
        bagian(ke).getByLabel("Jenis bagian").selectOption(new SelectOption().setLabel(jenis));
        bagian(ke).getByLabel("Teks bagian").fill(teks);
    }

    void tujuan(String kelompok, String nama) {
        Locator g = page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName(kelompok).setExact(true));
        g.getByLabel("Pilih " + kelompok).selectOption(new SelectOption().setLabel(nama));
        g.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Tambahkan")).click();
        assertThat(g.locator("li")).containsText(new String[] {nama});
    }

    void mulaiMemo() {
        page.navigate(url("/surat"));
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Susun surat atau memo")).click();
        page.getByLabel("Jenis").selectOption("MEMO");
        page.getByLabel("Unit penyusun").selectOption(new SelectOption().setLabel("Teknik Informatika"));
        klik("Lanjut");
    }

    static byte[] pdf() throws IOException {
        try (PDDocument d = new PDDocument(); ByteArrayOutputStream keluar = new ByteArrayOutputStream()) {
            d.addPage(new PDPage());
            d.save(keluar);
            return keluar.toByteArray();
        }
    }

    void tandatangani() throws Exception {
        TawqiUji.Webhook w = TawqiUji.tandatangani(TawqiUji.satuDokumen());
        HttpRequest r = HttpRequest.newBuilder(URI.create(url("/tawqi/webhook"))).header("Content-Type", "application/json")
            .header("X-Tawqi-Signature", w.tanda()).header("X-Tawqi-Delivery", w.kiriman()).header("X-Tawqi-Event", "SIGNED")
            .POST(HttpRequest.BodyPublishers.ofString(w.isi())).build();
        org.assertj.core.api.Assertions.assertThat(HttpClient.newHttpClient().send(r, HttpResponse.BodyHandlers.discarding()).statusCode())
            .isEqualTo(200);
    }

    @Test
    void ditulisDiajukanDibaca() throws Exception {
        masuk("tono@contoh.invalid");
        mulaiMemo();
        label("Penanda tangan").selectOption("TI");
        page.getByLabel("Klasifikasi").selectOption("AK");
        label("Perihal").fill("Rapat kurikulum");
        page.getByLabel("Tempat penerbitan").fill("Kota Contoh");
        tujuan("Kepada pegawai", "Maya Contoh");
        tulis(0, "Paragraf", "Rapat dimulai tepat waktu, hadir 10 menit sebelumnya.");
        klik("Tambah bagian");
        tulis(1, "Rincian", "Hari: Senin\nPukul 09.00");
        klik("Tambah bagian");
        tulis(2, "Daftar", "Akan dihapus");
        bagian(2).getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Hapus")).click();
        assertThat(page.locator("fieldset.isi-surat li")).hasCount(2);
        bagian(1).getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Naik")).click();
        assertThat(bagian(0).getByLabel("Teks bagian")).hasValue("Hari: Senin\nPukul 09.00");

        // Refused: the order and what was typed are kept.
        klik("Simpan draf");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Bagian 1");
        assertThat(bagian(0).getByLabel("Jenis bagian")).hasValue("rincian");
        assertThat(bagian(1).getByLabel("Teks bagian")).hasValue("Rapat dimulai tepat waktu, hadir 10 menit sebelumnya.");
        assertThat(page.locator("fieldset.urutan").first()).containsText("Maya Contoh");
        bagian(0).getByLabel("Teks bagian").fill("Hari: Senin\nPukul: 09.00");
        klik("Simpan draf");
        status("Draf disimpan.");
        String alamat = page.url();

        buka("Tambah lampiran");
        page.getByLabel("Judul lampiran").fill("Daftar mata kuliah");
        page.getByLabel("File PDF").setInputFiles(new FilePayload("mk.pdf", "application/pdf", pdf()));
        klik("Tambah lampiran");
        status("Lampiran disimpan.");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Penerima hari ini"))).containsText("Maya Contoh");
        org.assertj.core.api.Assertions.assertThat(context.request().get(alamat + "/pratinjau").headers().get("content-type"))
            .isEqualTo("application/pdf");
        tanpaGulirMendatar(page);
        page.setViewportSize(1280, 800);

        klik("Ajukan untuk ditandatangani");
        status("Naskah bernomor 001/MEMO-TI/AK/STMIK-TZK/2027 dan dikirim ke penanda tangan.");
        assertThat(page.locator("main")).containsText("Menunggu tanda tangan");
        assertThat(page.locator("#formulir")).hasCount(0);

        Page eko = halamanLain();
        masuk(eko, "eko@contoh.invalid");
        org.assertj.core.api.Assertions.assertThat(eko.navigate(alamat).status()).isEqualTo(404);
        org.assertj.core.api.Assertions.assertThat(eko.navigate(url("/surat/baru")).status()).isEqualTo(403);
        galatHalaman.removeIf(x -> x.contains("status of 40"));

        tandatangani();
        Page maya = halamanLain();
        masuk(maya, "maya@contoh.invalid");
        tanpaGulirMendatar(maya);
        maya.navigate(url("/pemberitahuan"));
        maya.getByText("Memo 001/MEMO-TI/AK/STMIK-TZK/2027 perihal Rapat kurikulum").first().click();
        assertThat(maya.locator("h1")).hasText("Rapat kurikulum");
        assertThat(maya.locator("main")).containsText("Dedi Contoh");
        assertThat(maya.locator(".tindakan a, .tindakan button")).hasCount(0);
        org.assertj.core.api.Assertions.assertThat(maya.context().request().get(alamat + "?aksi=cabut").status()).isEqualTo(403);
        tanpaGulirMendatar(maya);
        org.assertj.core.api.Assertions.assertThat(maya.context().request().get(alamat + "/berkas").status()).isEqualTo(200);
        org.assertj.core.api.Assertions.assertThat(maya.context().request().get(alamat + "/pratinjau").status()).isEqualTo(403);
        maya.navigate(url("/surat/masuk"));
        maya.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Rapat kurikulum")).click();
        assertThat(maya.locator("h1")).hasText("Rapat kurikulum");

        // The register keeps number and subject open; its file is for readers only.
        eko.navigate(url("/register?teks=Rapat+kurikulum"));
        eko.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("001/MEMO-TI/AK/STMIK-TZK/2027")).click();
        assertThat(eko.locator("main")).containsText("Rapat kurikulum");
        assertThat(eko.locator("dl a")).hasCount(0);
        org.assertj.core.api.Assertions.assertThat(eko.context().request().get(eko.url() + "/berkas").status()).isEqualTo(404);

        // Revoked with a reason, then copied.
        page.navigate(alamat);
        buka("Cabut naskah");
        page.getByLabel("Alasan pencabutan").fill(" ");
        klik("Cabut naskah");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Alasan pencabutan wajib diisi.");
        page.getByLabel("Alasan pencabutan").fill("Rapat diundur");
        klik("Cabut naskah");
        status("Naskah dicabut dan penerimanya diberi tahu.");
        eko.reload();
        assertThat(eko.locator("main")).containsText("Dicabut");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Susun ulang sebagai naskah baru")).click();
        assertThat(label("Perihal")).hasValue("Rapat kurikulum");
        klik("Simpan draf");
        status("Draf disimpan.");
        klik("Hapus draf");
        status("Draf dihapus.");
        page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Keadaan naskah")).getByText("Dicabut").click();
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Daftar surat dan memo")).locator("tbody tr")).hasCount(1);
    }

    /** The signer's account is not active: the letter waits, is withdrawn, and an attachment is removed. */
    @Test
    void menungguLaluDitarik() throws Exception {
        TawqiUji.hapusPosisi("kaprodi.ti");
        masuk("tono@contoh.invalid");
        mulaiMemo();
        label("Penanda tangan").selectOption("TI");
        page.getByLabel("Klasifikasi").selectOption("AK");
        label("Perihal").fill("Rapat anggaran");
        page.getByLabel("Tempat penerbitan").fill("Kota Contoh");
        tujuan("Kepada pegawai", "Seluruh pegawai");
        tulis(0, "Tabel", "Pos | Jumlah\nATK | 10");
        klik("Simpan draf");
        status("Draf disimpan.");
        klik("Ajukan untuk ditandatangani");
        status("belum bernomor");
        assertThat(page.locator("main")).containsText("Belum dikirim ke penanda tangan");
        klik("Tarik menjadi draf");
        status("kembali menjadi draf");
        buka("Ubah draf");
        assertThat(bagian(0).getByLabel("Teks bagian")).hasValue("Pos | Jumlah\nATK | 10");
        buka("Batal");
        buka("Tambah lampiran");
        page.getByLabel("Judul lampiran").fill("Rincian");
        page.getByLabel("File PDF").setInputFiles(new FilePayload("rincian.pdf", "application/pdf", pdf()));
        klik("Tambah lampiran");
        String lampiran = page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Rincian").setExact(true)).getAttribute("href");
        org.assertj.core.api.Assertions.assertThat(context.request().get(url(lampiran)).status()).isEqualTo(200);
        klik("Hapus lampiran Rincian");
        status("Lampiran dihapus.");
        buka("Ubah draf");
        label("Perihal").fill("Rapat anggaran 2028");
        klik("Simpan draf");
        status("Draf disimpan.");
        assertThat(page.locator("h1")).hasText("Rapat anggaran 2028");
    }

    /** Drafts and submitted letters stand in tabs of their own, page after page, and the filter stays. */
    @Test
    void daftarPerKeadaanDanPerHalaman() {
        masuk("tono@contoh.invalid");
        java.util.UUID tono = db.sql("select id from akun where orang_id = ?").param(h.id("tono")).query(java.util.UUID.class).single();
        Pelaku.sebagai(tono, () -> {
            for (int i = 1; i <= 27; i++) {
                surat.buat(new LayananSurat.Draf(h.id("ti"), JenisSurat.MEMO, null, "TI", "AK", "Rapat contoh " + i, "Kota Contoh",
                    java.util.List.of(new Blok.Paragraf("Rapat dimulai tepat waktu.")), null,
                    java.util.List.of(new Tujuan("orang", h.id("maya"))), java.util.List.of(), null, false));
            }
            return null;
        });
        page.navigate(url("/surat"));
        assertThat(page.locator("main")).containsText("Belum ada naskah di sini.");
        Locator tab = page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Keadaan naskah"));
        assertThat(tab.getByText("Draf")).containsText("27");
        tab.getByText("Draf").click();
        Locator baris = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Daftar surat dan memo")).locator("tbody tr");
        assertThat(baris).hasCount(25);
        assertThat(baris.first()).containsText("Rapat contoh 27");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Berikutnya")).click();
        assertThat(baris).hasCount(2);
        page.getByLabel("Perihal atau nomor").fill("contoh 1");
        klik("Tampilkan");
        assertThat(baris).hasCount(11);
        tab.getByText("Menunggu tanda tangan").click();
        assertThat(page.locator("main")).containsText("Belum ada naskah di sini.");
    }
}
