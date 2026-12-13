package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.prodi.LayananProdi;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Study program pages: the list with stage and accreditation, a proposal through the page with its
 * timeline, and the institution's accreditation (docs/modules/06-study-programs/test-scenarios.md).
 */
class ProdiUiTest extends SejarahUiTestBase {

    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananJenisKegiatan jenis;
    @Autowired
    LayananProdi layanan;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;

    @BeforeEach
    void prodi() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        try (InputStream in = getClass().getResourceAsStream("/kegiatan/jenis-kegiatan.yaml")) {
            jenis.impor(in.readAllBytes());
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
    }

    UUID sk(String nomor, LocalDate berlaku, LocalDate sampai) {
        return keputusan.catatEksternal(new LayananKeputusan.Eksternal("Kementerian Contoh", nomor, berlaku, berlaku, berlaku,
            sampai, "Keputusan " + nomor, null, List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf",
            "%PDF-1.4\n% uji\n".getBytes(StandardCharsets.US_ASCII)));
    }

    void siTerpasang() {
        UUID wati = new PersetujuanUji(db, perubahan, persetujuan).akun(h.id("wati"));
        Pelaku.sebagai(wati, () -> {
            layanan.tambahLembaga("lam_contoh", "LAM Informatika Contoh", LocalDate.of(2003, 1, 1));
            UUID si = layanan.catatTerpasang(new LayananProdi.Terpasang("S1", "Sistem Informasi", "S.Kom.", "Ilmu Komputer",
                h.id("si"), sk("002/IZIN/2023", LocalDate.of(2023, 8, 1), null), LocalDate.of(2023, 8, 1)));
            layanan.catatAkreditasi(new LayananProdi.Akreditasi(h.id("si"), "lam_contoh", "296/AK/2026", "Baik",
                LocalDate.of(2026, 6, 26), LocalDate.of(2027, 12, 31), sk("296/AK/2026", LocalDate.of(2026, 6, 26),
                LocalDate.of(2027, 12, 31)), null));
            return si;
        });
    }

    @Test
    void daftarDanUsulan() {
        masukSebagaiAdmin();
        siTerpasang();
        page.navigate(url("/prodi"));
        var tabel = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Program studi"));
        assertThat(tabel).containsText("Sistem Informasi");
        assertThat(tabel).containsText("Beroperasi");
        assertThat(tabel).containsText("Baik");

        // TP-53
        page.getByLabel("Kode", new Page.GetByLabelOptions().setExact(true)).fill("ban_contoh");
        page.getByLabel("Nama", new Page.GetByLabelOptions().setExact(true)).fill("Badan Akreditasi Contoh");
        page.getByLabel("Digunakan mulai").fill("2003-01-01");
        klik("Tambah lembaga");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Lembaga akreditasi Badan Akreditasi Contoh dicatat.");
        assertThat(page.getByRole(AriaRole.LISTITEM).filter(new com.microsoft.playwright.Locator.FilterOptions()
            .setHasText("Badan Akreditasi Contoh"))).isVisible();

        page.navigate(url("/prodi/baru"));
        page.getByLabel("Nama program studi").fill("Kecerdasan Buatan");
        page.getByLabel("Gelar lulusan").fill("S.Kom.");
        page.getByLabel("Rumpun ilmu").fill("Ilmu Komputer");
        page.locator("#unitInduk").selectOption(new SelectOption().setLabel("STMIK Tazkia"));
        page.locator("#penanggungJawab").selectOption(new SelectOption().setLabel("Fajar Contoh"));
        page.getByLabel("Usulan dimulai").fill("2027-01-11");
        klik("Catat usulan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Usulan program studi dicatat.");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Riwayat tahap"))).containsText("Usulan");

        page.locator("summary", new Page.LocatorOptions().setHasText("Keputusan mengajukan dan pengajuan")).click();
        page.getByLabel("Id di portal").fill("90001");
        page.locator("#tanggalAju").fill("2027-01-11");
        klik("Catat pengajuan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Pengajuan dicatat.");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Riwayat tahap"))).containsText("SIAGA 90001");
    }

    @Test
    void akreditasiInstitusi() {
        masukSebagaiAdmin();
        page.navigate(url("/akreditasi-institusi"));
        assertThat(page.getByText("Belum ada keputusan akreditasi.")).isVisible();
    }
}
