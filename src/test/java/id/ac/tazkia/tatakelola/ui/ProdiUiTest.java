package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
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

    /** Opens a procedure from the record or list that links to it. */
    void buka(String tautan) {
        page.locator("main").getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName(tautan).setExact(true)).first().click();
        assertThat(page.locator("main form[method=post]")).hasCount(1);
    }

    Locator isian(String label) {
        return page.getByLabel(label, new Page.GetByLabelOptions().setExact(true));
    }

    Locator tabel(String nama) {
        return page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName(nama).setExact(true));
    }

    void bagian(String nama) {
        page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Bagian program studi")).getByText(nama).click();
    }

    Locator giliran() {
        return page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Perlu dikerjakan"));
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
        bagian("Lembaga akreditasi");
        buka("Tambah lembaga");
        isian("Kode").fill("ban_contoh");
        isian("Nama").fill("Badan Akreditasi Contoh");
        isian("Digunakan mulai").fill("2003-01-01");
        klik("Tambah lembaga");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Lembaga akreditasi Badan Akreditasi Contoh dicatat.");
        assertThat(tabel("Lembaga akreditasi")).containsText("Badan Akreditasi Contoh");

        page.navigate(url("/prodi"));
        buka("Catat usulan");
        isian("Nama program studi").fill("Kecerdasan Buatan");
        isian("Jenjang").selectOption("S1");
        isian("Gelar lulusan").fill("S.Kom.");
        isian("Rumpun ilmu").fill("Ilmu Komputer");
        isian("Unit pengelola usulan").selectOption(new SelectOption().setLabel("STMIK Tazkia"));
        isian("Penanggung jawab").selectOption(new SelectOption().setLabel("Fajar Contoh"));
        // A proposal that starts after today is refused, and the form keeps what was typed.
        isian("Tanggal usulan dimulai").fill("2027-01-12");
        klik("Catat usulan");
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        assertThat(isian("Nama program studi")).hasValue("Kecerdasan Buatan");
        assertThat(isian("Jenjang")).hasValue("S1");
        isian("Tanggal usulan dimulai").fill("2027-01-11");
        klik("Catat usulan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Usulan program studi dicatat.");
        assertThat(tabel("Riwayat tahap")).containsText("Usulan");
        assertThat(giliran()).containsText("Catat keputusan mengajukan");

        buka("Catat pengajuan ke kementerian");
        isian("Nomor pengajuan di portal").fill("90001");
        isian("Tanggal pengajuan").fill("2027-01-11");
        klik("Catat pengajuan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Pengajuan dicatat.");
        assertThat(tabel("Pengajuan")).containsText("90001");
        buka("Catat permintaan revisi");
        isian("Permintaan").fill("Lengkapi pernyataan dosen");
        isian("Tanggal diterima").fill("2027-01-11");
        isian("Tenggat").fill("2027-01-20");
        klik("Catat permintaan");
        assertThat(tabel("Permintaan revisi")).containsText("Belum dijawab");
        buka("Catat jawaban revisi, tenggat 20 Januari 2027");
        isian("Tanggal dijawab").fill("2027-01-11");
        isian("Jawaban").fill("Pernyataan dilampirkan");
        klik("Catat jawaban");
        assertThat(tabel("Permintaan revisi")).containsText("Pernyataan dilampirkan");
        assertThat(giliran()).not().containsText("Catat jawaban");
        bagian("Riwayat");
        assertThat(tabel("Riwayat tahap")).containsText("SIAGA 90001");

        page.navigate(url("/prodi?tahap=diajukan"));
        assertThat(tabel("Program studi").locator("tbody tr")).hasCount(1);
        assertThat(tabel("Program studi")).containsText("Kecerdasan Buatan");
        page.navigate(url("/prodi/laporan?dari=2027-01-01&sampai=2027-12-31"));
        assertThat(tabel("Akreditasi berakhir")).containsText("Sistem Informasi");
    }

    /** The record of an operating program: its parts, its accreditor, and its code. */
    @Test
    void rincianProdiBeroperasi() {
        masukSebagaiAdmin();
        siTerpasang();
        page.navigate(url("/prodi"));
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Sistem Informasi")).click();
        assertThat(giliran()).containsText("Isi kode PDDikti");
        buka("Isi kode PDDikti");
        isian("Kode PDDikti").fill("57201");
        klik("Simpan kode");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Kode PDDikti dicatat.");
        assertThat(giliran()).hasCount(0);
        bagian("Akreditasi");
        assertThat(tabel("Riwayat akreditasi")).containsText("296/AK/2026");
        buka("Ubah lembaga");
        isian("Lembaga akreditasi").selectOption("lam_contoh");
        isian("Berlaku mulai").fill("2023-08-01");
        klik("Simpan lembaga");
        assertThat(tabel("Lembaga akreditasi")).containsText("Sejak 1 Agustus 2023");
    }

    @Test
    void akreditasiInstitusi() {
        masukSebagaiAdmin();
        page.navigate(url("/akreditasi-institusi"));
        assertThat(page.getByText("Belum ada keputusan akreditasi.")).isVisible();
    }
}
