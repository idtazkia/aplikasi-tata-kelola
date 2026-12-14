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
        UUID versi = strategi.buatRencana(new LayananStrategi.IsianRencana("standar", h.id("stmik"), "STANDAR-CONTOH",
            "Buku Standar Mutu Contoh", null, null, false));
        strategi.tambahStandar(versi, "A.1", "Standar kebijakan mutu", 1, "melampaui");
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
        page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Bagian")).getByText(nama).click();
    }

    Locator giliran() {
        return page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Perlu dikerjakan"));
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
        buka("Muat instrumen");
        isian("File instrumen (YAML)").setInputFiles(new FilePayload("instrumen.yaml", "application/yaml", instrumen()));
        klik("Muat instrumen");
        status("Instrumen dimuat.");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("INSTRUMEN-CONTOH")).click();
        assertThat(tabel("Indikator instrumen")).containsText("Skor 4: mulai 45");
        bagian("Butir bukti");
        assertThat(tabel("Butir bukti").locator("tbody tr")).hasCount(4);
        assertThat(isian("Pemetaan")).containsText("Belum dipetakan (4)");
        buka("Petakan butir 1");
        isian("Buku standar atau rencana").selectOption("STANDAR-CONTOH");
        isian("Pernyataan").selectOption("A.1");
        klik("Petakan");
        status("Butir dipetakan.");
        assertThat(tabel("Butir bukti")).containsText("STANDAR-CONTOH A.1");
        isian("Pemetaan").selectOption("belum");
        klik("Tampilkan");
        assertThat(tabel("Butir bukti").locator("tbody tr")).hasCount(3);

        page.navigate(url("/akreditasi"));
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Buka gelombang")).click();
        isian("Instrumen").selectOption(kueri.daftarInstrumen().getFirst().id().toString());
        klik("Lanjut");
        isian("Kode gelombang").fill("CONTOH-2027-1");
        isian("Dari").fill("2026-09-01");
        isian("Hingga").fill("2027-08-31");
        // A period of the wrong kind is refused, and the form keeps what was typed.
        page.getByLabel("2.a").fill("semester ganjil");
        klik("Buka gelombang");
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        assertThat(isian("Kode gelombang")).hasValue("CONTOH-2027-1");
        assertThat(isian("Dari")).hasValue("2026-09-01");
        page.getByLabel("2.a").fill("2027");
        klik("Buka gelombang");
        status("Gelombang dibuka.");
        buka("Tambah pengajuan");
        isian("Unit yang diakreditasi").selectOption(h.id("ti").toString());
        klik("Tambah");
        status("Pengajuan ditambahkan.");
        UUID p = kueri.daftarPengajuan(kueri.daftarGelombang().getFirst().id()).getFirst().id();

        // The institution item: the search suggests the decree.
        page.navigate(url("/akreditasi/isian/" + isian(p, 1)));
        tabel("Catatan yang cocok").getByRole(AriaRole.BUTTON).first().click();
        status("Bukti dikutip.");
        klik("Terima bukti");
        status("Bukti diterima.");

        // TI's head cites a decree from the list.
        masuk("dedi@contoh.invalid");
        page.navigate(url("/akreditasi/isian/" + isian(p, 1)));
        assertThat(page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Terima bukti"))).hasCount(0);
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Kutip bukti"))).hasCount(0);
        page.navigate(url("/akreditasi/pengajuan/" + p));
        assertThat(giliran()).containsText("Kutip bukti untuk 2 butir");
        page.navigate(url("/akreditasi/isian/" + isian(p, 3)));
        buka("Kutip bukti");
        isian("Jenis catatan").selectOption("keputusan");
        isian("Keputusan").selectOption("keputusan:" + sk);
        klik("Kutip bukti");
        status("Bukti dikutip.");
        assertThat(tabel("Bukti butir")).containsText("Kebijakan Mutu");
        // Another record is cited by the address of its page.
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Hapus kutipan")).click();
        status("Kutipan dihapus.");
        buka("Kutip bukti");
        isian("Jenis catatan").selectOption("lain");
        isian("Alamat halaman catatan").fill(url("/keputusan/" + sk));
        klik("Kutip bukti");
        status("Bukti dikutip.");

        masuk("fajar@contoh.invalid");
        page.navigate(url("/akreditasi/isian/" + isian(p, 3)));
        buka("Kembalikan bukti");
        isian("Catatan pengembalian").fill("Lampirkan sertifikat, bukan kebijakan");
        klik("Kembalikan bukti");
        status("Bukti dikembalikan.");
        page.navigate(url("/akreditasi/isian/" + isian(p, 2)));
        buka("Catat absen struktural");
        isian("Alasan").fill("Audit eksternal belum pernah berjalan");
        klik("Catat absen struktural");
        status("Absen struktural dicatat.");

        page.navigate(url("/akreditasi/pengajuan/" + p + "?kriteria=K1"));
        assertThat(tabel("Butir bukti")).containsText("Diterima");
        assertThat(tabel("Butir bukti")).containsText("Audit eksternal belum pernah berjalan");
        assertThat(tabel("Butir bukti")).not().containsText("Dikembalikan");
        page.navigate(url("/akreditasi"));
        tabel("Pengajuan akreditasi").locator("a.hitungan[href*='" + p + "?status=dikembalikan']").click();
        assertThat(tabel("Butir bukti").locator("tbody tr")).hasCount(1);
        assertThat(giliran()).containsText("Isi skor 2 indikator");
        bagian("Perkiraan skor");
        buka("Isi skor 2.b");
        isian("Skor").fill("3");
        klik("Simpan skor");
        status("Skor indikator 2.b dicatat.");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Perkiraan skor"))).containsText("Total belum dapat dihitung");

        bagian("Paket");
        klik("Buat paket");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Kebijakan Mutu");
        bagian("Paket");
        tabel("Zona dokumen").getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("Tetapkan zona")).first().click();
        isian("Zona").selectOption("publik");
        page.getByLabel("Dokumen ini tidak memuat").check();
        klik("Tetapkan zona");
        status("Zona ditetapkan.");
        bagian("Tahap");
        buka("Catat tahap");
        isian("Tahap").selectOption("asesmen_lapangan");
        isian("Tanggal").fill("2027-03-20");
        klik("Catat tahap");
        status("Tahap dicatat.");
        bagian("Temuan asesor");
        buka("Catat temuan");
        isian("Tahap asesmen").selectOption("asesmen_lapangan");
        isian("Kriteria").selectOption("K2");
        isian("Uraian").fill("Target belum ditetapkan");
        klik("Catat temuan");
        status("Temuan dicatat.");
        bagian("Paket");
        klik("Buat paket");
        status("Paket dibuat.");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Paket 1")).click();
        assertThat(tabel("Isi K1")).containsText("publik/keputusan-" + sk + ".pdf");
        Download d = page.waitForDownload(() -> page.getByText("Unduh paket").click());
        org.assertj.core.api.Assertions.assertThat(d.suggestedFilename()).isEqualTo("paket-akreditasi-1.zip");

        masuk("eko@contoh.invalid");
        page.navigate(url("/akreditasi"));
        assertThat(page.getByRole(AriaRole.TABLE)).containsText("Teknik Informatika");
        page.navigate(url("/akreditasi/pengajuan/" + p));
        assertThat(page.getByText("Buat paket")).hasCount(0);
        assertThat(page.locator("main")).containsText("Kesiapan bukti, perkiraan skor, dan temuan asesor hanya tampil");
        assertThat(page.locator("main")).not().containsText("Target belum ditetapkan");
        assertThat(page.getByText("Paket 1")).hasCount(0);
    }
}
