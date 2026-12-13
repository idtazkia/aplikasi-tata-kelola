package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Download;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.akreditasi.KueriAkreditasi;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.prodi.LayananProdi;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** TA-74: an accreditation round from the instrument to its package, through the browser. */
class AkreditasiUiTest extends SejarahUiTestBase {

    static final byte[] PDF = "%PDF-1.4\n% keputusan contoh\n".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananStrategi strategi;
    @Autowired
    LayananProdi prodi;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    KueriAkreditasi kueri;

    UUID sk;

    @BeforeEach
    void siapkan() {
        perubahan.berlakukanLangsung(new Perubahan(null, "Kepala TI", LocalDate.of(2024, 1, 1), "hari", "sk", "SOTK", "impor"),
            List.of(new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        JamUji.pada(LocalDateTime.of(2027, 3, 1, 9, 0));
        prodi.tambahLembaga("lam_contoh", "LAM Informatika Contoh", LocalDate.of(2003, 1, 1));
        strategi.tambahIndikator(new LayananStrategi.IsianIndikator("IND-SERTIFIKASI", "Persentase dosen bersertifikat kompetensi",
            "Dosen tetap bersertifikat kompetensi dibagi dosen tetap", "persen", null, "naik", "lapor", null, null, null, null, "tahun",
            h.id("kabag_sdm"), null, "jumlah", null, false), LocalDate.of(2027, 1, 1));
        LocalDate t = LocalDate.of(2026, 10, 1);
        sk = keputusan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Contoh", "41/YC/2026", t, t, t, null, "Kebijakan Mutu", null,
            List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf", PDF));
        Pelaku.hapus();
    }

    @AfterEach
    void lepas() {
        Pelaku.hapus();
    }

    void status(String teks) {
        assertThat(page.getByRole(AriaRole.STATUS)).containsText(teks);
    }

    Locator formulir(String ringkasan) {
        page.locator("summary", new Page.LocatorOptions().setHasText(ringkasan)).first().click();
        return page.locator("details[open] form").last();
    }

    void tekan(Locator di, String tombol) {
        di.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(tombol).setExact(true)).click();
    }

    byte[] instrumen() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/akreditasi/instrumen-contoh.yaml")) {
            return in.readAllBytes();
        }
    }

    UUID isian(UUID pengajuan, int nomor) {
        return kueri.kesiapan(pengajuan).stream().filter(i -> i.butir().nomor() == nomor).findFirst().orElseThrow().id();
    }

    @Test
    void ta74DariInstrumenSampaiPaket() throws IOException {
        masuk("fajar@contoh.invalid");
        page.navigate(url("/akreditasi/instrumen"));
        page.getByLabel("Berkas instrumen (YAML)").setInputFiles(new FilePayload("instrumen.yaml", "application/yaml", instrumen()));
        klik("Muat instrumen");
        status("Instrumen dimuat.");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("INSTRUMEN-CONTOH")).click();
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Indikator instrumen"))).containsText("Skor 4: mulai 45");
        assertThat(page.locator("main")).containsText("butir 1, 2, 3, 4");

        page.navigate(url("/akreditasi"));
        tekan(formulir("Buka gelombang"), "Lanjut");
        page.getByLabel("Kode gelombang").fill("CONTOH-2027-1");
        page.getByLabel("Tinjauan mulai").fill("2026-09-01");
        page.getByLabel("Tinjauan sampai").fill("2027-08-31");
        page.getByLabel("Periode angka 2.a").fill("2027");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Buka gelombang")).click();
        status("Gelombang dibuka.");
        page.getByLabel("Unit yang diakreditasi").selectOption(h.id("ti").toString());
        klik("Tambah pengajuan");
        status("Pengajuan ditambahkan.");
        UUID p = kueri.daftarPengajuan(kueri.daftarGelombang().getFirst().id()).getFirst().id();

        // The institution item: the search suggests the decree.
        page.navigate(url("/akreditasi/isian/" + isian(p, 1)));
        page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Kutip bukti"))
            .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Kutip")).first().click();
        status("Bukti dikutip.");
        klik("Terima bukti");
        status("Bukti diterima.");

        // TI's head cites by pasting the address of the record's page.
        masuk("dedi@contoh.invalid");
        page.navigate(url("/akreditasi/isian/" + isian(p, 1)));
        assertThat(page.getByText("Terima bukti")).hasCount(0);
        assertThat(page.getByLabel("Alamat halaman catatan, atau rujukannya")).hasCount(0);
        page.navigate(url("/akreditasi/isian/" + isian(p, 3)));
        page.getByLabel("Alamat halaman catatan, atau rujukannya").fill(url("/keputusan/" + sk));
        klik("Kutip");
        status("Bukti dikutip.");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Bukti butir"))).containsText("Kebijakan Mutu");

        masuk("fajar@contoh.invalid");
        page.navigate(url("/akreditasi/isian/" + isian(p, 3)));
        page.getByLabel("Catatan pengembalian").fill("Lampirkan sertifikat, bukan kebijakan");
        klik("Kembalikan");
        status("Bukti dikembalikan.");
        page.navigate(url("/akreditasi/isian/" + isian(p, 2)));
        page.getByLabel("Alasan absen struktural").fill("Audit eksternal belum pernah berjalan");
        klik("Catat absen struktural");
        status("Absen struktural dicatat.");

        page.navigate(url("/akreditasi/pengajuan/" + p));
        Locator k1 = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Butir K1"));
        assertThat(k1).containsText("Diterima");
        assertThat(k1).containsText("Audit eksternal belum pernah berjalan");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Butir K2"))).containsText("Dikembalikan");
        page.getByLabel("Skor 2.b").fill("3");
        page.getByRole(AriaRole.ROW, new Page.GetByRoleOptions().setName("2.b")).getByRole(AriaRole.BUTTON).click();
        status("Skor indikator 2.b dicatat.");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Perkiraan skor"))).containsText("Total belum dapat dihitung");

        klik("Buat paket");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Kebijakan Mutu");
        Locator z = formulir("Tetapkan zona");
        z.getByLabel("Zona").selectOption("publik");
        z.getByLabel("Dokumen ini tidak memuat").check();
        tekan(z, "Simpan zona");
        status("Zona ditetapkan.");
        Locator tahap = formulir("Catat tahap");
        tahap.getByLabel("Tahap").selectOption("asesmen_lapangan");
        tahap.getByLabel("Tanggal").fill("2027-03-20");
        tekan(tahap, "Simpan tahap");
        status("Tahap dicatat.");
        Locator temuan = formulir("Catat temuan");
        temuan.getByLabel("Tahap").selectOption("asesmen_lapangan");
        temuan.getByLabel("Uraian").fill("Target belum ditetapkan");
        tekan(temuan, "Simpan temuan");
        status("Temuan dicatat.");
        klik("Buat paket");
        status("Paket dibuat.");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Paket 1")).click();
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Isi K1"))).containsText("publik/keputusan-" + sk + ".pdf");
        Download d = page.waitForDownload(() -> page.getByText("Unduh paket").click());
        org.assertj.core.api.Assertions.assertThat(d.suggestedFilename()).isEqualTo("paket-akreditasi-1.zip");

        masuk("eko@contoh.invalid");
        page.navigate(url("/akreditasi"));
        assertThat(page.getByRole(AriaRole.TABLE)).containsText("Teknik Informatika");
        page.navigate(url("/akreditasi/pengajuan/" + p));
        assertThat(page.getByText("Buat paket")).hasCount(0);
        assertThat(page.locator("main")).containsText("Kesiapan bukti, perkiraan skor, dan temuan asesor dibaca");
        assertThat(page.locator("main")).not().containsText("Target belum ditetapkan");
        assertThat(page.getByText("Paket 1")).hasCount(0);
    }
}
