package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.mutu.KueriMutu;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.register.ImporRegister;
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

/**
 * Quality pages: an audit planned, approved, answered, assessed, and followed up through the
 * browser; the monitoring, survey, RTM, and cycle pages open (docs/modules/09-quality/test-scenarios.md).
 */
class MutuUiTest extends SejarahUiTestBase {

    static final byte[] PDF = "%PDF-1.4\n% mou contoh\n".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananJenisKegiatan jenis;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananStrategi strategi;
    @Autowired
    KueriMutu kueri;

    @BeforeEach
    void mutu() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        for (String berkas : List.of("/kegiatan/jenis-kegiatan.yaml", "/mutu/jenis-kegiatan-mutu.yaml")) {
            try (InputStream in = getClass().getResourceAsStream(berkas)) {
                jenis.impor(in.readAllBytes());
            }
        }
        perubahan.berlakukanLangsung(new Perubahan(null, "Kepala TI", LocalDate.of(2024, 1, 1), "hari", "sk", "SOTK", "impor"),
            List.of(new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        JamUji.pada(LocalDateTime.of(2027, 3, 1, 9, 0));
        Pelaku.tetapkan(akun("fajar"));
        UUID versi = strategi.buatRencana(new LayananStrategi.IsianRencana("standar", h.id("stmik"), "STANDAR-CONTOH",
            "Buku Standar Mutu Contoh", null, null, false));
        strategi.tambahStandar(versi, "B.1", "Standar kerja sama", 1, "melampaui");
        strategi.tambahButirStandar(versi, "B.1", "B.1.1", "Sekurang-kurangnya satu MoU industri baru setiap tahun", 2,
            new LayananStrategi.Abcd("Institusi", "menandatangani MoU industri baru", "setiap tahun", "satu"));
        Pelaku.hapus();
    }

    @AfterEach
    void lepas() {
        Pelaku.hapus();
    }

    /** The person's account as the browser sign-in creates it: the email is the Google subject in these tests. */
    UUID akun(String ref) {
        UUID orang = h.id(ref);
        return db.sql("select id from akun where orang_id = ?").param(orang).query(UUID.class).optional().orElseGet(() -> {
            String email = db.sql("select email from orang where id = ?").param(orang).query(String.class).single();
            UUID id = Uuid7.baru();
            db.sql("insert into akun (id, subjek, orang_id, instalasi, dibuat_pada) values (?, ?, ?, false, now())")
                .params(id, email, orang).update();
            return id;
        });
    }

    Locator formulir(String ringkasan) {
        page.locator("summary", new Page.LocatorOptions().setHasText(ringkasan)).first().click();
        return page.locator("details[open] form").last();
    }

    void tekan(Locator di, String tombol) {
        di.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(tombol).setExact(true)).click();
    }

    void status(String teks) {
        assertThat(page.getByRole(AriaRole.STATUS)).containsText(teks);
    }

    @Test
    void auditDariRencanaSampaiRtl() {
        masuk("fajar@contoh.invalid");
        page.navigate(url("/mutu/audit"));
        page.getByLabel("Kode", new Page.GetByLabelOptions().setExact(true)).fill("AMI-2027");
        page.getByLabel("Tahun akademik (2026/2027)").fill("2026/2027");
        page.getByLabel("Tujuan").fill("Memeriksa standar kerja sama");
        page.getByLabel("Buku standar").selectOption("STANDAR-CONTOH");
        page.getByLabel("Periode yang diaudit, dari").fill("2026-09-01");
        page.getByLabel("sampai").fill("2027-08-31");
        klik("Buat draf");
        status("Rencana audit AMI-2027 dibuat.");
        assertThat(page.locator("h1")).hasText("Audit AMI-2027");
        UUID audit = kueri.daftarAudit().getFirst().id();

        Locator f = formulir("Tambah unit yang diaudit");
        f.getByLabel("Unit").selectOption(h.id("ti").toString());
        f.getByLabel("Mulai").fill("2027-04-15");
        f.getByLabel("Selesai").fill("2027-04-15");
        f.getByLabel("Kode standar yang diaudit (pisahkan dengan koma)").fill("B.1");
        f.getByLabel("Tempat").fill("Ruang prodi");
        tekan(f, "Tambah");
        status("Unit yang diaudit ditambahkan.");
        for (String[] a : List.of(new String[] {"nina", "ketua"}, new String[] {"tono", "anggota"})) {
            Locator t = formulir("Tetapkan auditor");
            t.getByLabel("Pegawai").selectOption(h.id(a[0]).toString());
            t.getByLabel("Peran").selectOption(a[1]);
            tekan(t, "Tetapkan");
            status("Auditor ditetapkan.");
        }
        Locator b = formulir("Tambah butir periksa");
        b.getByLabel("Kode", new Locator.GetByLabelOptions().setExact(true)).fill("K-01");
        b.getByLabel("Kode standar atau pernyataan").fill("B.1.1");
        b.getByLabel("Pertanyaan").fill("Apakah ada MoU industri baru?");
        b.getByLabel("Jenis bukti").selectOption("unggah");
        b.getByLabel("Uraian bukti (berkas unggahan)").fill("MoU bertanda tangan");
        tekan(b, "Tambah");
        status("Butir");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Butir periksa"))).containsText("K-01");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Unit yang diaudit")))
            .containsText("Nina Contoh");
        klik("Ajukan kepada Ketua");
        status("Rencana audit diajukan kepada Ketua.");

        masuk("rina@contoh.invalid");
        page.navigate(url("/mutu/audit/" + audit));
        diLayarSempit(page);
        klik("Setujui");
        page.setViewportSize(1280, 720);
        status("Rencana audit disetujui.");
        UUID auditi = kueri.daftarAuditi(audit).getFirst().id();

        masuk("dedi@contoh.invalid");
        page.navigate(url("/mutu/auditi/" + auditi));
        Locator j = formulir("Jawab");
        j.getByLabel("Catatan").fill("MoU terlampir");
        j.getByLabel("Berkas PDF").setInputFiles(new FilePayload("mou.pdf", "application/pdf", PDF));
        tekan(j, "Simpan jawaban");
        status("Jawaban disimpan.");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Butir periksa unit"))).containsText("mou.pdf");

        JamUji.pada(LocalDateTime.of(2027, 4, 15, 10, 0));
        masuk("nina@contoh.invalid");
        page.navigate(url("/mutu/auditi/" + auditi));
        page.getByLabel("Hasil", new Page.GetByLabelOptions().setExact(true)).selectOption("belum_mencapai");
        klik("Simpan hasil");
        status("Hasil butir disimpan.");
        Locator t = formulir("Catat temuan");
        t.getByLabel("Kode standar atau pernyataan (kriteria)").fill("B.1.1");
        t.getByLabel("Kategori").selectOption("kts_minor");
        t.getByLabel("Kondisi").fill("MoU yang diunggah dari tahun lalu");
        t.getByLabel("Akar penyebab (KTS)").fill("Tidak ada penanggung jawab penjajakan");
        t.getByLabel("Akibat (KTS)").fill("Kerja sama tidak bertambah");
        t.getByLabel("Rekomendasi (KTS dan observasi)").fill("Tetapkan penanggung jawab");
        tekan(t, "Catat");
        status("Temuan dicatat.");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Temuan unit"))).containsText("KTS minor");

        masuk("dedi@contoh.invalid");
        page.navigate(url("/mutu/auditi/" + auditi));
        klik("Terima");
        status("Temuan diterima.");

        masuk("nina@contoh.invalid");
        page.navigate(url("/mutu/auditi/" + auditi));
        klik("Finalkan laporan");
        status("Laporan audit final.");

        masuk("dedi@contoh.invalid");
        UUID temuan = kueri.temuanAuditi(auditi).getFirst().id();
        page.navigate(url("/mutu/temuan/" + temuan));
        page.getByLabel("Tindakan").fill("Tetapkan penanggung jawab penjajakan mitra");
        page.getByLabel("Tenggat").fill("2027-06-30");
        klik("Catat RTL");
        status("RTL dicatat.");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Rencana tindak lanjut")))
            .containsText("Terbuka");

        page.navigate(url("/mutu/temuan"));
        assertThat(page.locator("main")).containsText(kueri.temuan(temuan).kode());
        page.navigate(url("/mutu/audit/" + audit));
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Temuan per kategori"))).containsText("KTS minor");
        tertutupBagiYangLain(audit, auditi, temuan);
    }

    /** TU-50, TU-51, TU-60, TU-61: an employee without a position reads the figures, nowhere the text. */
    private void tertutupBagiYangLain(UUID audit, UUID auditi, UUID temuan) {
        KueriMutu.Temuan t = kueri.temuan(temuan);
        masuk("eko@contoh.invalid");
        for (String jalur : List.of("/mutu/auditi/" + auditi, "/mutu/temuan/" + temuan, "/tindak-lanjut/" + t.tindakLanjutId())) {
            org.assertj.core.api.Assertions.assertThat(page.request().get(url(jalur)).status()).as(jalur).isEqualTo(404);
        }
        for (String jalur : List.of("/mutu/temuan", "/mutu/audit/" + audit, "/kegiatan/" + kueri.auditi(auditi).kegiatanId(),
            "/cari?teks=MoU", "/ringkasan/2027")) {
            org.assertj.core.api.Assertions.assertThat(page.navigate(url(jalur)).status()).as(jalur).isEqualTo(200);
            assertThat(page.locator("main")).not().containsText(t.kondisi());
            assertThat(page.locator("main")).not().containsText(t.tindakLanjut());
            assertThat(page.locator("a[href*='/mutu/auditi/'], a[href*='/mutu/temuan/'], a[href*='/tindak-lanjut/']")).hasCount(0);
        }
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Ringkasan kinerja")).first().click();
        assertThat(page.locator("h1")).hasText("Ringkasan kinerja 2027");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Temuan audit"))).containsText("0 dari 1");
        page.setViewportSize(360, 800);
        org.assertj.core.api.Assertions.assertThat((Boolean) page.evaluate(
            "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth")).as("tanpa gulir mendatar").isTrue();
        org.assertj.core.api.Assertions.assertThat(page.request().get(url("/ringkasan/abc")).status()).isEqualTo(404);
    }

    @Test
    void halamanSiklusTerbuka() {
        masuk("fajar@contoh.invalid");
        for (String jalur : List.of("/mutu/monev", "/mutu/survei", "/mutu/rtm", "/mutu/temuan", "/mutu/siklus")) {
            page.navigate(url(jalur));
            assertThat(page.locator("h1")).isVisible();
        }
        page.navigate(url("/mutu/temuan"));
        assertThat(page.locator("main")).containsText("KTS mayor");
        page.navigate(url("/mutu/siklus"));
        page.getByLabel("Tahun akademik (2026/2027)").fill("2026/2027");
        page.getByLabel("Tahun akademik (2026/2027)").press("Enter");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("2026/2027");
    }
}
