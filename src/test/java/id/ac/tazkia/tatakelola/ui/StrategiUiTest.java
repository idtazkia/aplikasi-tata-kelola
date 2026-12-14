package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import id.ac.tazkia.tatakelola.strategi.RantaiUji;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Strategy pages: a draft with its findings, the trace of a statement, the attainment report, and
 * a unit Renop sent to the head of the parent unit (docs/modules/08-strategy/test-scenarios.md).
 */
class StrategiUiTest extends SejarahUiTestBase {

    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananJenisKegiatan jenis;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananStrategi layanan;
    @Autowired
    KueriStrategi kueri;

    RantaiUji r;

    @BeforeEach
    void strategi() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        for (String berkas : List.of("/kegiatan/jenis-kegiatan.yaml", "/strategi/jenis-kegiatan-strategi.yaml")) {
            try (InputStream in = getClass().getResourceAsStream(berkas)) {
                jenis.impor(in.readAllBytes());
            }
        }
        perubahan.berlakukanLangsung(new Perubahan(null, "Fungsi perencanaan dan kepala TI", LocalDate.of(2027, 1, 1), "hari", "sk",
            "SOTK", "impor"), List.of(
                new ItemPerubahan.TugaskanFungsi("perencanaan", h.id("stmik"), null, h.id("wk1"), null),
                new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        JamUji.pada(LocalDateTime.of(2027, 3, 1, 9, 0));
        r = new RantaiUji(layanan, kueri, h, this::akun).muat("/strategi/rantai-contoh.yaml", LocalDate.of(2027, 1, 1));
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

    @Test
    void drafDanTemuannya() {
        masuk("budi@contoh.invalid");
        page.navigate(url("/strategi"));
        page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Rencana"))
            .getByRole(AriaRole.LINK, new com.microsoft.playwright.Locator.GetByRoleOptions().setName("RENSTRA-2027")).click();
        assertThat(page.locator("h1")).containsText("RENSTRA-2027");
        page.navigate(url("/strategi/temuan"));
        page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Temuan per rencana"))
            .getByRole(AriaRole.LINK, new com.microsoft.playwright.Locator.GetByRoleOptions().setName("RENSTRA-2027 versi 1")).click();
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Temuan pernyataan"))).containsText("S2");
        var indikator = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Temuan indikator"));
        assertThat(indikator).containsText("IND-AKREDITASI");
        assertThat(indikator).containsText("IND-PKM");

        klik("Periksa kemiripan");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("dugaan baru dicatat");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Temuan")))
            .containsText("Pemeriksaan kemiripan");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Dugaan"))).containsText("Duplikat");

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Nilai").setExact(true)).first().click();
        page.getByLabel("Catatan penilaian").fill("Dua indikator yang berbeda");
        klik("Tolak dugaan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Dugaan ditolak.");
        assertThat(page.locator("nav.tab [aria-current]")).containsText("Temuan");

        page.navigate(url("/strategi/temuan?kelompok=dugaan"));
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Dugaan"))).containsText("IND-MOU");
    }

    /** TU-79: every count of the overview opens a list of that many findings. */
    @Test
    void jumlahTemuanMembukaDaftarnya() {
        masuk("budi@contoh.invalid");
        page.navigate(url("/strategi/temuan"));
        var hitungan = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Temuan per rencana")).locator("a.hitungan");
        java.util.Map<String, Integer> jumlah = new java.util.LinkedHashMap<>();
        for (var a : hitungan.all()) {
            jumlah.put(a.getAttribute("href"), Integer.valueOf(a.innerText()));
        }
        org.assertj.core.api.Assertions.assertThat(jumlah.keySet()).anyMatch(h -> h.contains("jenis=menghalangi"))
            .anyMatch(h -> h.contains("jenis=tanpa_induk"));
        jumlah.forEach((alamat, n) -> {
            page.navigate(url(alamat));
            assertThat(page.getByLabel("Jenis temuan").locator("option:checked")).containsText("(" + n + ")");
            assertThat(page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Halaman daftar"))).containsText("dari " + n);
            assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Rincian temuan")).locator("tbody tr"))
                .hasCount(Math.min(n, 25));
        });
        page.getByLabel("Jenis temuan").selectOption("");
        klik("Tampilkan");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Temuan pernyataan"))).isVisible();
    }

    @Test
    void jejakPernyataan() {
        // The downward trace follows plans in force; their adoption is the subject of other tests.
        DataUji.pasangPelaku(db);
        db.sql("""
                update versi_rencana set status = 'berlaku', berlaku = daterange('2027-01-01', null), disetujui_oleh = ?,
                       disetujui_pada = '2027-01-01' where status = 'draf'""").param(h.id("rina")).update();
        masuk("eko@contoh.invalid");
        page.navigate(url("/strategi/pernyataan/" + r.p("RENSTRA-2027", "S1")));
        assertThat(page.locator("h1")).hasText("RENSTRA-2027 S1");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Diturunkan dari"))).containsText("T1");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Dijabarkan oleh"))).containsText("P1.1");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Dijabarkan oleh"))).containsText("B-TI1");
    }

    @Test
    void laporanCapaian() {
        masuk("budi@contoh.invalid");
        page.navigate(url("/strategi/capaian"));
        page.getByLabel("Periode (tahun, tahun akademik, atau semester)").fill("2027");
        page.getByLabel("Rencana yang berlaku pada").fill("2027-03-01");
        klik("Tampilkan");
        assertThat(page.locator("h1")).hasText("Laporan capaian 2027");
        assertThat(page.getByText("Tidak ada target untuk periode ini pada rencana yang berlaku.")).isVisible();
    }

    @Test
    void renopUnitDisetujuiKepalaInduk() {
        masuk("dedi@contoh.invalid");
        page.navigate(url("/strategi/versi/" + r.versi.get("RENOP-TI-2027")));
        klik("Ajukan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Rencana operasional diajukan ke kepala unit induk.");

        masuk("rina@contoh.invalid");
        page.navigate(url("/strategi/versi/" + r.versi.get("RENOP-TI-2027")));
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Kembalikan")).click();
        page.getByLabel("Catatan pengembalian").fill("B-TI2 perlu mitra");
        klik("Kembalikan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Rencana operasional dikembalikan.");
        assertThat(page.locator("dl")).containsText("B-TI2 perlu mitra");

        masuk("dedi@contoh.invalid");
        page.navigate(url("/strategi/versi/" + r.versi.get("RENOP-TI-2027")));
        klik("Ajukan");
        masuk("rina@contoh.invalid");
        page.navigate(url("/strategi/versi/" + r.versi.get("RENOP-TI-2027")));
        diLayarSempit(page);
        klik("Setujui");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Rencana operasional disetujui dan berlaku.");
        assertThat(page.locator("dl")).containsText("Rina Contoh");
    }

    @Test
    void menyusunDraf() {
        masuk("budi@contoh.invalid");
        String versi = "/strategi/versi/" + r.versi.get("RENSTRA-2027");
        page.navigate(url(versi));
        tautan("Tambah pernyataan");
        page.getByLabel("Jenis").selectOption("program");
        page.getByLabel("Kode").fill("P9.9");
        page.getByLabel("Teks").fill("Program contoh");
        page.getByLabel("Nomor urut").fill("99");
        klik("Tambah");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Pernyataan P9.9 ditambahkan.");
        var baris = page.locator("tr", new Page.LocatorOptions().setHasText("P9.9"));
        baris.getByRole(AriaRole.LINK, new com.microsoft.playwright.Locator.GetByRoleOptions().setName("Ubah")).click();
        page.getByLabel("Teks").fill("Program contoh yang diperbaiki");
        klik("Simpan");
        assertThat(baris).containsText("Program contoh yang diperbaiki");
        baris.getByRole(AriaRole.LINK, new com.microsoft.playwright.Locator.GetByRoleOptions().setName("Tambah turunan")).click();
        page.getByLabel("Rencana di atasnya").selectOption("RENSTRA-2027");
        page.getByLabel("Kode pernyataan di atasnya").fill("S1");
        page.getByLabel("Kontribusi").fill("Menjabarkan S1");
        klik("Tautkan");
        assertThat(baris).containsText("RENSTRA-2027 S1: Menjabarkan S1");

        page.locator("nav.tab").getByText("Indikator dan target").click();
        tautan("Tetapkan target");
        page.getByLabel("Indikator").selectOption("IND-MOU");
        page.getByLabel("Periode").fill("2031");
        page.getByLabel("Nilai").fill("7");
        klik("Tetapkan");
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Target"))).containsText("2031");
        org.assertj.core.api.Assertions.assertThat(page.navigate(url(versi + "?bagian=lain")).status()).isEqualTo(404);
        galatHalaman.clear();
    }

    @Test
    void melaporkanDanMengoreksiCapaian() {
        DataUji.pasangPelaku(db);
        masukSebagaiAdmin();
        page.navigate(url("/strategi/indikator/IND-MOU"));
        tautan("Laporkan capaian");
        page.getByLabel("Unit").selectOption(h.id("stmik").toString());
        page.getByLabel("Periode").fill("2026");
        page.getByLabel("Nilai (jumlah)").fill("4");
        page.getByLabel("File bukti").setInputFiles(new com.microsoft.playwright.options.FilePayload("bukti.pdf", "application/pdf",
            "%PDF-1.4 contoh".getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
        klik("Laporkan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Capaian 2026 dilaporkan.");
        tautan("Koreksi");
        assertThat(page.locator("dl")).containsText("4");
        page.getByLabel("Nilai (jumlah)").fill("5");
        page.getByLabel("Alasan koreksi").fill("Salah hitung");
        klik("Simpan koreksi");
        var riwayat = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Riwayat capaian"));
        assertThat(riwayat).containsText("Alasan koreksi: Salah hitung");
        assertThat(riwayat).containsText("Sudah dikoreksi");
    }

    void tautan(String nama) {
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(nama).setExact(true)).first().click();
    }
}
