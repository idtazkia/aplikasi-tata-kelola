package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Dialog;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.bersama.Label;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.mutu.KueriMutu;
import id.ac.tazkia.tatakelola.mutu.LayananMutu;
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
    @Autowired
    LayananMutu mutu;
    @Autowired
    Label label;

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

    /** What the signed-in person has to do on the record. */
    Locator giliran() {
        return page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Perlu dikerjakan"));
    }

    void status(String teks) {
        assertThat(page.getByRole(AriaRole.STATUS)).containsText(teks);
    }

    @Test
    void auditDariRencanaSampaiRtl() {
        masuk("fajar@contoh.invalid");
        page.navigate(url("/mutu/audit"));
        assertThat(page.locator("main form[method=post]")).hasCount(0);
        buka("Buat rencana audit");
        isian("Kode").fill("AMI-2027");
        isian("Tahun akademik").fill("2026/2027");
        isian("Tujuan").fill("Memeriksa standar kerja sama");
        isian("Buku standar").selectOption("STANDAR-CONTOH");
        isian("Dari").fill("2026-09-01");
        isian("Hingga").fill("2027-08-31");
        klik("Buat draf");
        status("Rencana audit AMI-2027 dibuat sebagai draf.");
        assertThat(page.locator("h1")).hasText("Audit AMI-2027");
        UUID audit = kueri.daftarAudit().getFirst().id();

        buka("Tambah unit yang diaudit");
        isian("Unit yang diaudit").selectOption(h.id("ti").toString());
        isian("Mulai").fill("2027-04-15");
        isian("Selesai").fill("2027-04-15");
        isian("Tempat").fill("Ruang prodi");
        page.getByLabel("B.1 Standar kerja sama").check();
        klik("Tambah");
        status("Unit ditambahkan.");
        assertThat(giliran()).containsText("Tetapkan ketua auditor untuk Teknik Informatika.");
        for (String[] a : List.of(new String[] {"nina", "ketua"}, new String[] {"tono", "anggota"})) {
            buka("Tetapkan auditor");
            isian("Pegawai").selectOption(h.id(a[0]).toString());
            isian("Peran").selectOption(a[1]);
            klik("Tetapkan");
            status("Auditor ditetapkan.");
        }
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Daftar periksa").setExact(false)).first().click();
        buka("Tambah butir periksa");
        isian("Kode butir").fill("K-01");
        isian("Standar atau pernyataan yang diperiksa").selectOption("B.1.1");
        isian("Pertanyaan").fill("Apakah ada MoU industri baru?");
        isian("Bukti yang diminta").selectOption("unggah");
        assertThat(isian("Jenis catatan")).isHidden();
        isian("File yang diminta").fill("MoU bertanda tangan");
        klik("Tambah");
        status("Butir K-01 ditambahkan.");
        assertThat(tabel("Butir periksa")).containsText("K-01");

        // An item answered from the application's own records: its parameter comes from the fields of the search.
        buka("Tambah butir periksa");
        isian("Kode butir").fill("K-02");
        isian("Standar atau pernyataan yang diperiksa").selectOption("B.1");
        isian("Pertanyaan").fill("Apakah survei kepuasan sudah lengkap?");
        isian("Jenis catatan").selectOption("kegiatan_lengkap");
        page.getByLabel("Survei Kepuasan").check();
        klik("Tambah");
        status("Butir K-02 ditambahkan.");
        assertThat(tabel("Butir periksa")).containsText("Survei Kepuasan");
        org.assertj.core.api.Assertions.assertThat(kueri.daftarButir(audit)).filteredOn(b -> b.kode().equals("K-02"))
            .singleElement().satisfies(b -> org.assertj.core.api.Assertions.assertThat(b.parameter()).contains("\"jenis\"", "\"survei_kepuasan\""));

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Unit yang diaudit").setExact(false)).first().click();
        assertThat(tabel("Unit yang diaudit")).containsText("Nina Contoh");
        klik("Ajukan ke Ketua");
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
        assertThat(giliran()).containsText("Jawab 2 butir");
        buka("Jawab K-01");
        page.getByLabel("Terpenuhi", new Page.GetByLabelOptions().setExact(true)).check();
        isian("Catatan").fill("MoU terlampir");
        isian("File PDF").setInputFiles(new FilePayload("mou.pdf", "application/pdf", PDF));
        klik("Simpan jawaban");
        status("Jawaban disimpan.");
        assertThat(tabel("Butir periksa unit")).containsText("mou.pdf");
        assertThat(giliran()).containsText("Jawab 1 butir");
        buka("Jawab K-02");
        page.getByLabel("Belum terpenuhi", new Page.GetByLabelOptions().setExact(true)).check();
        isian("Catatan").fill("Belum ada kegiatan");
        klik("Simpan jawaban");
        status("Jawaban disimpan.");

        JamUji.pada(LocalDateTime.of(2027, 4, 15, 10, 0));
        masuk("nina@contoh.invalid");
        page.navigate(url("/mutu/auditi/" + auditi));
        for (String butir : List.of("Nilai K-01", "Nilai K-02")) {
            buka(butir);
            page.getByLabel("Belum mencapai").check();
            klik("Simpan penilaian");
            status("Penilaian butir disimpan.");
        }
        buka("Catat temuan");
        isian("Standar atau pernyataan").selectOption("B.1.1");
        isian("Kategori").selectOption("kts_minor");
        isian("Kondisi yang ditemukan").fill("MoU yang diunggah dari tahun lalu");
        isian("Akar penyebab").fill("Tidak ada penanggung jawab penjajakan");
        isian("Akibat").fill("Kerja sama tidak bertambah");
        isian("Rekomendasi").fill("Tetapkan penanggung jawab");
        klik("Catat temuan");
        status("Temuan dicatat.");
        assertThat(tabel("Temuan unit")).containsText("KTS minor");
        assertThat(page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Finalkan laporan"))).hasCount(0);

        masuk("dedi@contoh.invalid");
        page.navigate(url("/mutu/auditi/" + auditi + "?bagian=temuan"));
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Terima")).click();
        status("Temuan diterima.");

        masuk("nina@contoh.invalid");
        page.navigate(url("/mutu/auditi/" + auditi));
        page.onceDialog(Dialog::accept);
        klik("Finalkan laporan");
        status("Laporan audit difinalkan.");

        masuk("dedi@contoh.invalid");
        UUID temuan = kueri.temuanAuditi(auditi).getFirst().id();
        page.navigate(url("/mutu/temuan/" + temuan));
        buka("Susun RTL");
        isian("Tindakan").fill("Tetapkan penanggung jawab penjajakan mitra");
        // Past the limit of its category: refused, and the form keeps what was typed.
        isian("Tenggat").fill("2027-12-31");
        klik("Simpan RTL");
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        assertThat(page.locator("h1")).hasText("Susun RTL");
        assertThat(isian("Tindakan")).hasValue("Tetapkan penanggung jawab penjajakan mitra");
        assertThat(isian("Tenggat")).hasValue("2027-12-31");
        isian("Tenggat").fill("2027-06-30");
        klik("Simpan RTL");
        status("RTL disimpan.");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Rencana tindak lanjut")))
            .containsText(label.statusTindakLanjut("terbuka"));

        page.navigate(url("/mutu/temuan"));
        assertThat(tabel("Temuan audit")).containsText(kueri.temuan(temuan).kode());
        isian("RTL").selectOption("selesai");
        klik("Tampilkan");
        assertThat(page.locator("main")).containsText("Tidak ada temuan yang cocok.");
        isian("RTL").selectOption("belum_selesai");
        klik("Tampilkan");
        assertThat(tabel("Temuan audit")).containsText(kueri.temuan(temuan).kode());
        page.navigate(url("/mutu/audit/" + audit + "?bagian=laporan"));
        assertThat(tabel("Temuan per kategori")).containsText("KTS minor");
        // TU-79: the count opens the findings it counts.
        page.navigate(url("/ringkasan/2027?bagian=audit"));
        tabel("Temuan audit").locator("a.hitungan[href*='kategori=kts_minor']").click();
        assertThat(isian("Kategori").locator("option:checked")).hasText("KTS minor");
        assertThat(tabel("Temuan audit").locator("tbody tr")).hasCount(1);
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
            "/cari?teks=MoU", "/ringkasan/2027", "/ringkasan/2027?bagian=audit")) {
            org.assertj.core.api.Assertions.assertThat(page.navigate(url(jalur)).status()).as(jalur).isEqualTo(200);
            assertThat(page.locator("main")).not().containsText(t.kondisi());
            assertThat(page.locator("main")).not().containsText(t.tindakLanjut());
            assertThat(page.locator("a[href*='/mutu/auditi/'], a[href*='/mutu/temuan/'], a[href*='/tindak-lanjut/'], a.hitungan")).hasCount(0);
        }
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Ringkasan kinerja")).first().click();
        assertThat(page.locator("h1")).hasText("Ringkasan kinerja 2027");
        page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Bagian ringkasan"))
            .getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("Audit mutu internal")).click();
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
        page.navigate(url("/mutu/temuan?bagian=batas"));
        assertThat(tabel("Batas hari RTL")).containsText("KTS mayor");
        page.navigate(url("/mutu/siklus"));
        isian("Tahun akademik").fill("2026/2027");
        isian("Tahun akademik").press("Enter");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("2026/2027");
    }

    @Test
    void daftarSurveiDuaHalaman() {
        Pelaku.sebagai(akun("fajar"), () -> {
            for (int i = 1; i <= 27; i++) {
                mutu.catatSurvei(new LayananMutu.IsianKegiatan(h.id("stmik"), "Survei contoh " + i, LocalDate.of(2027, 3, 1),
                    LocalDate.of(2027, 3, 2), "Daring", "daring", h.id("fajar"), List.of(), "dicatat", null),
                    new LayananMutu.IsianSurvei(i == 27 ? "alumni" : "dosen", "2026/2027", 20, 10));
            }
            return null;
        });
        masuk("fajar@contoh.invalid");
        page.navigate(url("/mutu/survei?kelompok=dosen"));
        assertThat(tabel("Survei kepuasan").locator("tbody tr")).hasCount(25);
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Berikutnya")).click();
        assertThat(tabel("Survei kepuasan").locator("tbody tr")).hasCount(1);
        assertThat(page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Halaman daftar"))).containsText("26–26 dari 26");
        assertThat(isian("Kelompok responden")).hasValue("dosen");
    }
}
