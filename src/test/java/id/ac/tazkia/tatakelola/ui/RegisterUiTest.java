package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.register.LayananRegister;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Register pages (docs/modules/03-register/test-scenarios.md): allocation with its preview,
 * refusals in words, attaching a file, cancelling, and searching as an employee. The clock stands at
 * 10 January 2027 09:00 Jakarta.
 */
class RegisterUiTest extends SejarahUiTestBase {

    static final byte[] PDF = "%PDF-1.4\n% contoh berkas bertanda tangan\n".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananRegister layanan;

    @BeforeEach
    void register() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 10, 9, 0));
    }

    /** Follows a link of the page itself, e.g. the one that opens a procedure. */
    void buka(String tautan) {
        page.locator("main").getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName(tautan).setExact(true)).first().click();
    }

    void isiAlokasi(String jenis, String penerbit, String klas, String perihal) {
        page.navigate(url("/register/alokasi"));
        page.getByLabel("Jenis naskah").selectOption(jenis);
        page.getByLabel("Penerbit").selectOption(penerbit);
        page.getByLabel("Klasifikasi").selectOption(klas);
        page.getByLabel("Perihal").fill(perihal);
    }

    @Test
    void alokasiDenganPratinjauLaluLampirkanBerkas() {
        masukSebagaiAdmin();
        isiAlokasi("SK", "KET", "AK", "Penetapan kurikulum Program Studi Sistem Informasi 2024");
        klik("Pratinjau");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Pratinjau nomor")))
            .containsText("001/SK-KET/AK/STMIK-TZK/2027");
        assertThat(page.getByText("Penanda tangan: Rina Contoh, Ketua")).isVisible();
        // The preview allocates nothing: the next preview still shows 001.
        klik("Pratinjau");
        assertThat(page.getByText("001/SK-KET/AK/STMIK-TZK/2027")).isVisible();

        klik("Alokasikan");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1)))
            .hasText("001/SK-KET/AK/STMIK-TZK/2027");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Nomor 001/SK-KET/AK/STMIK-TZK/2027 dialokasikan.");
        assertThat(page.locator("dl.data")).containsText("Dicadangkan");

        buka("Lampirkan file");
        page.getByLabel("File PDF").setInputFiles(new FilePayload("teks.pdf", "application/pdf",
            "bukan pdf".getBytes(StandardCharsets.UTF_8)));
        klik("Simpan dan tetapkan");
        assertThat(page.getByRole(AriaRole.ALERT)).hasText("File teks.pdf bukan PDF.");

        page.getByLabel("File PDF").setInputFiles(new FilePayload("sk-kurikulum.pdf", "application/pdf", PDF));
        klik("Simpan dan tetapkan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("File disimpan dan nomor ditetapkan.");
        assertThat(page.locator("dl.data")).containsText("Ditetapkan");
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("sk-kurikulum.pdf"))).isVisible();
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Batalkan nomor"))).hasCount(0);
        org.assertj.core.api.Assertions.assertThat(page.request().get(page.url() + "?aksi=batal").status()).isEqualTo(403);
    }

    /** TR-14: the limit of the test settings is 3 MB; a scan of 2 MB is an ordinary one. */
    @Test
    void ukuranUnggahan() {
        masukSebagaiAdmin();
        isiAlokasi("SK", "KET", "AK", "Keputusan dengan pindaian besar");
        klik("Alokasikan");
        String alamat = page.url();

        buka("Lampirkan file");
        page.getByLabel("File PDF").setInputFiles(new FilePayload("pindaian.pdf", "application/pdf", pindaian(4)));
        klik("Simpan dan tetapkan");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1))).hasText("File terlalu besar");
        assertThat(page.locator("main")).containsText("Ukuran terbesar yang diterima adalah 3 MB.");
        // The browser reports the refusal itself on its console; nothing else may be there.
        org.assertj.core.api.Assertions.assertThat(galatHalaman).singleElement().asString().contains("413");
        galatHalaman.clear();

        page.navigate(alamat);
        assertThat(page.locator("dl.data")).containsText("Dicadangkan");
        buka("Lampirkan file");
        page.getByLabel("File PDF").setInputFiles(new FilePayload("pindaian.pdf", "application/pdf", pindaian(2)));
        klik("Simpan dan tetapkan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("File disimpan dan nomor ditetapkan.");
    }

    private static byte[] pindaian(int megabyte) {
        return Arrays.copyOf(PDF, megabyte * 1024 * 1024);
    }

    @Test
    void penolakanDalamKataKata() {
        masukSebagaiAdmin();
        isiAlokasi("SK", "WK1", "AK", "SK Wakil Ketua");
        klik("Alokasikan");
        assertThat(page.getByRole(AriaRole.ALERT))
            .hasText("Naskah SK hanya diterbitkan oleh KET, SEN, bukan WK1.");

        isiAlokasi("SK", "KET", "AK", "Keputusan bertanggal besok");
        page.getByLabel("Tanggal penandatanganan").fill("2027-01-11");
        klik("Alokasikan");
        assertThat(page.getByRole(AriaRole.ALERT))
            .containsText("Tanggal 11 Januari 2027 belum tiba; nomor diberikan pada hari penandatanganan.");
    }

    @Test
    void batalkanNomor() {
        masukSebagaiAdmin();
        isiAlokasi("SK", "KET", "KP", "Pengangkatan dosen tetap");
        klik("Alokasikan");
        buka("Batalkan nomor");
        page.getByLabel("Alasan pembatalan").fill(" ");
        klik("Batalkan nomor");
        assertThat(page.getByRole(AriaRole.ALERT)).hasText("Isi alasan pembatalan.");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1))).hasText("Batalkan nomor");
        page.getByLabel("Alasan pembatalan").fill("SK tidak jadi ditandatangani");
        klik("Batalkan nomor");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Nomor dibatalkan.");
        assertThat(page.locator("dl.data")).containsText("SK tidak jadi ditandatangani");
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Lampirkan file"))).hasCount(0);
    }

    @Test
    void pegawaiMencariTanpaMenuAdmin() {
        masukSebagaiAdmin();
        isiAlokasi("SK", "KET", "AK", "Penetapan kurikulum Program Studi Sistem Informasi 2024");
        klik("Alokasikan");

        Page pegawai = halamanLain();
        masuk(pegawai, "budi@contoh.invalid");
        pegawai.navigate(url("/register"));
        assertThat(pegawai.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Alokasikan nomor"))).hasCount(0);
        pegawai.getByLabel("Nomor atau perihal").fill("kurikulum");
        pegawai.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Tampilkan")).click();
        assertThat(pegawai.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Hasil pencarian")))
            .containsText("Rina Contoh, Ketua");
        pegawai.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("001/SK-KET/AK/STMIK-TZK/2027")).click();
        assertThat(pegawai.locator("dl.data")).containsText("Penetapan kurikulum");
        assertThat(pegawai.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Batalkan nomor"))).hasCount(0);

        pegawai.navigate(url("/register/alokasi"));
        assertThat(pegawai.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Alokasikan nomor"))).hasCount(0);
    }

    /** The latest numbers without a search, page after page; the archive in its own tab. */
    @Test
    void daftarPerHalamanDanArsip() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/keputusan/nomor-arsip.yaml")) {
            imporRegister.impor(in);
        }
        id.ac.tazkia.tatakelola.DataUji.pasangPelaku(db);
        for (int i = 1; i <= 26; i++) {
            layanan.alokasi(new LayananRegister.Permintaan("ST", "KET", "AK", null, LocalDate.of(2027, 1, 10), "Tugas contoh " + i, null, null, false));
        }
        masukSebagaiAdmin();
        page.navigate(url("/register"));
        Locator baris = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Hasil pencarian")).locator("tbody tr");
        assertThat(baris).hasCount(25);
        assertThat(baris.first()).containsText("026/ST-KET");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Berikutnya")).click();
        assertThat(baris.last()).containsText("001/ST-KET");
        page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Kelompok nomor")).getByText("Arsip").click();
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Arsip nomor lama"))).isVisible();
        assertThat(page.locator("main")).not().containsText("Tugas contoh");
    }

    @Test
    void agendaDanDokumenTerkendali() {
        id.ac.tazkia.tatakelola.DataUji.pasangPelaku(db);
        layanan.alokasi(new LayananRegister.Permintaan("SK", "KET", "AK", null, LocalDate.of(2027, 1, 10), "Pemberlakuan SOP", null, null, false));
        masukSebagaiAdmin();
        page.navigate(url("/register/masuk"));
        buka("Catat naskah masuk");
        page.getByLabel("Pengirim").fill("Lembaga Contoh");
        page.getByLabel("Perihal").fill("Undangan");
        page.getByLabel("Tanggal diterima").fill("2027-01-11");
        klik("Catat");
        // Refused: what was typed is kept.
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        assertThat(page.getByLabel("Pengirim")).hasValue("Lembaga Contoh");
        page.getByLabel("Tanggal diterima").fill("2027-01-10");
        klik("Catat");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Naskah masuk dicatat dengan nomor agenda M-2027-001.");

        page.navigate(url("/register/dokumen"));
        buka("Catat dokumen baru");
        page.getByLabel("Judul").fill("SOP Praktikum");
        page.getByLabel("Jenis dokumen").selectOption("SOP");
        page.getByLabel("Klasifikasi").selectOption("AK");
        page.getByLabel("Keputusan yang memberlakukan").selectOption("001/SK-KET/AK/STMIK-TZK/2027");
        klik("Catat");
        Locator tabel = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Daftar dokumen terkendali"));
        assertThat(tabel).containsText("SOP-AK-01");
        buka("Catat revisi");
        page.getByLabel("Keputusan yang memberlakukan").selectOption("001/SK-KET/AK/STMIK-TZK/2027");
        klik("Catat revisi");
        assertThat(tabel).containsText("01");

        Page pegawai = halamanLain();
        masuk(pegawai, "budi@contoh.invalid");
        pegawai.navigate(url("/register/dokumen"));
        assertThat(pegawai.locator("main")).containsText("SOP Praktikum");
        assertThat(pegawai.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Catat dokumen baru"))).hasCount(0);
        org.assertj.core.api.Assertions.assertThat(pegawai.request().get(url("/register/dokumen?aksi=tambah")).status()).isEqualTo(403);
    }

    @Test
    void kodePerDaftar() {
        masukSebagaiAdmin();
        page.navigate(url("/register/kode?daftar=klasifikasi"));
        buka("Tambah kode");
        page.getByLabel("Kode").fill("ZZ");
        page.getByLabel("Nama").fill("Kode contoh");
        page.getByLabel("Berlaku mulai").fill("2027-01-10");
        klik("Tambah kode");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Kode ditambahkan.");
        Locator baris = page.getByRole(AriaRole.ROW).filter(new Locator.FilterOptions().setHasText("Kode contoh"));
        baris.getByRole(AriaRole.LINK).click();
        page.getByLabel("Hari terakhir berlaku").fill("2027-01-31");
        klik("Akhiri kode");
        assertThat(baris).containsText("31 Januari 2027");
        assertThat(baris.getByRole(AriaRole.LINK)).hasCount(0);
        page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Daftar kode")).getByText("Izin penerbit").click();
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Izin penerbit"))).containsText("SK");
    }
}
