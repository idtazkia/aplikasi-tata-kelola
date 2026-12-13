package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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

    @BeforeEach
    void register() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 10, 9, 0));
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
        assertThat(page.getByText("Penandatangan: Rina Contoh, Ketua")).isVisible();
        // The preview allocates nothing: the next preview still shows 001.
        klik("Pratinjau");
        assertThat(page.getByText("001/SK-KET/AK/STMIK-TZK/2027")).isVisible();

        klik("Alokasikan");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1)))
            .hasText("001/SK-KET/AK/STMIK-TZK/2027");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Nomor 001/SK-KET/AK/STMIK-TZK/2027 dialokasikan.");
        assertThat(page.locator("dl.data")).containsText("Dicadangkan");

        page.getByLabel("Berkas PDF").setInputFiles(new FilePayload("teks.pdf", "application/pdf",
            "bukan pdf".getBytes(StandardCharsets.UTF_8)));
        klik("Simpan dan tetapkan");
        assertThat(page.getByRole(AriaRole.ALERT)).hasText("Berkas harus PDF. Rincian: Berkas teks.pdf bukan PDF.");

        page.getByLabel("Berkas PDF").setInputFiles(new FilePayload("sk-kurikulum.pdf", "application/pdf", PDF));
        klik("Simpan dan tetapkan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Berkas tersimpan; nomor ditetapkan.");
        assertThat(page.locator("dl.data")).containsText("Ditetapkan");
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("sk-kurikulum.pdf"))).isVisible();
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Batalkan nomor"))).hasCount(0);
    }

    /** TR-14: the limit of the test settings is 3 MB; a scan of 2 MB is an ordinary one. */
    @Test
    void ukuranUnggahan() {
        masukSebagaiAdmin();
        isiAlokasi("SK", "KET", "AK", "Keputusan dengan pindaian besar");
        klik("Alokasikan");
        String alamat = page.url();

        page.getByLabel("Berkas PDF").setInputFiles(new FilePayload("pindaian.pdf", "application/pdf", pindaian(4)));
        klik("Simpan dan tetapkan");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1))).hasText("Berkas terlalu besar");
        assertThat(page.locator("main")).containsText("Ukuran paling besar yang diterima adalah 3 MB.");
        // The browser reports the refusal itself on its console; nothing else may be there.
        org.assertj.core.api.Assertions.assertThat(galatHalaman).singleElement().asString().contains("413");
        galatHalaman.clear();

        page.navigate(alamat);
        assertThat(page.locator("dl.data")).containsText("Dicadangkan");
        page.getByLabel("Berkas PDF").setInputFiles(new FilePayload("pindaian.pdf", "application/pdf", pindaian(2)));
        klik("Simpan dan tetapkan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Berkas tersimpan; nomor ditetapkan.");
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
            .hasText("Penerbit ini tidak berwenang menerbitkan jenis naskah tersebut. "
                + "Rincian: Naskah SK hanya diterbitkan oleh KET, SEN, bukan WK1.");

        isiAlokasi("SK", "KET", "AK", "Keputusan bertanggal besok");
        page.getByLabel("Tanggal penandatanganan").fill("2027-01-11");
        klik("Alokasikan");
        assertThat(page.getByRole(AriaRole.ALERT))
            .containsText("Nomor diberikan pada hari penandatanganan, tidak untuk tanggal yang belum tiba.");
    }

    @Test
    void batalkanNomor() {
        masukSebagaiAdmin();
        isiAlokasi("SK", "KET", "KP", "Pengangkatan dosen tetap");
        klik("Alokasikan");
        klik("Batalkan");
        assertThat(page.getByRole(AriaRole.ALERT)).hasText("Isi alasan pembatalan.");
        page.getByLabel("Alasan pembatalan").fill("SK tidak jadi ditandatangani");
        klik("Batalkan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Nomor dibatalkan.");
        assertThat(page.locator("dl.data")).containsText("SK tidak jadi ditandatangani");
        assertThat(page.getByLabel("Berkas PDF")).hasCount(0);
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
        pegawai.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Cari")).click();
        assertThat(pegawai.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Hasil pencarian")))
            .containsText("Rina Contoh, Ketua");
        pegawai.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("001/SK-KET/AK/STMIK-TZK/2027")).click();
        assertThat(pegawai.locator("dl.data")).containsText("Penetapan kurikulum");
        assertThat(pegawai.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Batalkan nomor"))).hasCount(0);

        pegawai.navigate(url("/register/alokasi"));
        assertThat(pegawai.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Alokasikan Nomor"))).hasCount(0);
    }
}
