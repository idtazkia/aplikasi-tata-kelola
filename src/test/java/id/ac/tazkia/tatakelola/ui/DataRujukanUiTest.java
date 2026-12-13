package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.akreditasi.LayananAkreditasi;
import id.ac.tazkia.tatakelola.akreditasi.LayananInstrumen;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.prodi.LayananProdi;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** TB-70: data asked for an accreditation round, filled by the laboratory's recorder, published by the signed memo. */
class DataRujukanUiTest extends SejarahUiTestBase {

    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananJenisKegiatan jenis;
    @Autowired
    LayananKegiatan kegiatan;
    @Autowired
    LayananProdi prodi;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    LayananStrategi strategi;
    @Autowired
    LayananInstrumen instrumen;
    @Autowired
    LayananAkreditasi akreditasi;

    UUID pengajuan;

    @BeforeEach
    void siapkan() throws IOException {
        JamUji.pada(LocalDateTime.of(2027, 1, 10, 9, 0));
        imporRegister.impor(new ByteArrayInputStream(baca("/register/register-contoh.yaml")));
        jenis.impor(baca("/kegiatan/jenis-kegiatan.yaml"));
        jenis.impor(baca("/bahan/jenis-kegiatan-bahan.yaml"));
        kegiatan.beriPerekam(h.id("tono"), h.id("lab"), "Staf administrasi laboratorium");
        db.sql("update jabatan set kode_tawqi = 'kabag.lab' where id = ?").param(h.id("kabag_lab")).update();
        TawqiUji.kosongkan();
        TawqiUji.posisi("kabag.lab", "Kepala Laboratorium Komputer", "Joko Contoh", "joko@contoh.invalid", true);
        prodi.tambahLembaga("lam_contoh", "LAM Informatika Contoh", LocalDate.of(2003, 1, 1));
        strategi.tambahIndikator(new LayananStrategi.IsianIndikator("IND-SERTIFIKASI", "Persentase dosen bersertifikat kompetensi",
            "Dosen tetap bersertifikat kompetensi dibagi dosen tetap", "persen", null, "naik", "lapor", null, null, null, null, "tahun",
            h.id("kabag_sdm"), null, "jumlah", null, false), LocalDate.of(2027, 1, 1));
        UUID i = instrumen.muat(baca("/akreditasi/instrumen-contoh.yaml"));
        UUID g = akreditasi.bukaGelombang("CONTOH-2027-1", i, LocalDate.of(2026, 9, 1), LocalDate.of(2027, 8, 31), Map.of("2.a", "2027"));
        pengajuan = akreditasi.tambahPengajuan(g, h.id("ti"));
        Pelaku.hapus();
    }

    @AfterEach
    void tawqi() {
        TawqiUji.kosongkan();
    }

    byte[] baca(String jalur) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(jalur)) {
            return in.readAllBytes();
        }
    }

    void status(String teks) {
        assertThat(page.getByRole(AriaRole.STATUS)).containsText(teks);
    }

    Locator tabel(String nama) {
        return page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName(nama));
    }

    void tautan(String nama) {
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(nama).setExact(true)).click();
    }

    /** Nothing beside the screen on a phone (TB-71). */
    void tanpaGulirMendatar() {
        page.setViewportSize(360, 800);
        org.assertj.core.api.Assertions.assertThat((Boolean) page.evaluate(
            "() => document.documentElement.scrollWidth <= document.documentElement.clientWidth")).as(page.url()).isTrue();
        page.setViewportSize(1280, 800);
    }

    @Test
    void dimintaDiisiDitandatangani() throws Exception {
        masuk("fajar@contoh.invalid");
        page.navigate(url("/akreditasi/pengajuan/" + pengajuan));
        page.locator("main").getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("Data rujukan").setExact(true)).click();
        String keperluan = page.url();
        tautan("Minta data");
        page.locator("#unitId").selectOption(new SelectOption().setLabel("Laboratorium Komputer"));
        page.locator("#topik").fill("Laboratorium komputer");
        page.getByLabel("Tenggat").fill("2027-01-20");
        klik("Minta data");
        status("Data diminta.");
        assertThat(tabel("Permintaan data")).containsText("Belum ada");
        tanpaGulirMendatar();

        // From the to-do list to a filled draft.
        masuk("tono@contoh.invalid");
        page.navigate(url("/"));
        page.getByText("Isi data Laboratorium komputer").first().click();
        assertThat(page.locator("main")).containsText("paling lambat 20 Januari 2027");
        tautan("Susun versi baru");
        page.getByLabel("Data per tanggal").fill("2027-01-08");
        klik("Susun versi baru");
        page.getByLabel("Uraian baris 1").fill("Jumlah komputer, termasuk laptop");
        page.getByLabel("Nilai baris 1").fill("40");
        page.getByLabel("Satuan baris 1").fill("unit");
        page.getByLabel("Nilai baris 2").fill("30");
        klik("Simpan data");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Baris 2 berisi nilai tanpa uraian.");
        // What was typed is still there.
        assertThat(page.getByLabel("Uraian baris 1")).hasValue("Jumlah komputer, termasuk laptop");
        tanpaGulirMendatar();
        page.getByLabel("Uraian baris 2").fill("Kapasitas ruang");
        klik("Simpan data");
        status("Data disimpan.");
        assertThat(tabel("Isi data")).containsText("40 unit");
        String lembar = page.url();
        tanpaGulirMendatar();
        tautan("Susun memo");
        page.getByLabel("Tempat penerbitan").fill("Kota Contoh");
        page.getByLabel("Klasifikasi").selectOption("SP");
        klik("Susun memo");
        status("Memo disusun.");
        assertThat(page.locator("main")).containsText("Isi memo ini diambil dari data rujukan");
        assertThat(page.locator("#penanda0")).hasCount(0);
        page.onceDialog(com.microsoft.playwright.Dialog::accept);
        klik("Ajukan untuk ditandatangani");
        status("dikirim ke Tawqi untuk ditandatangani");

        Page eko = halamanLain();
        masuk(eko, "eko@contoh.invalid");
        org.assertj.core.api.Assertions.assertThat(eko.navigate(lembar).status()).isEqualTo(404);
        galatHalaman.removeIf(x -> x.contains("status of 404"));

        TawqiUji.Webhook w = TawqiUji.tandatanganiOleh(TawqiUji.satuDokumen(), "kabag.lab");
        HttpRequest r = HttpRequest.newBuilder(URI.create(url("/tawqi/webhook"))).header("Content-Type", "application/json")
            .header("X-Tawqi-Signature", w.tanda()).header("X-Tawqi-Delivery", w.kiriman()).header("X-Tawqi-Event", "SIGNED")
            .POST(HttpRequest.BodyPublishers.ofString(w.isi())).build();
        org.assertj.core.api.Assertions.assertThat(HttpClient.newHttpClient().send(r, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(200);

        eko.navigate(url("/data-rujukan?cari=laptop"));
        eko.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Laboratorium komputer").setExact(true)).click();
        assertThat(eko.locator("main")).containsText("001/MEMO-LAB/SP/STMIK-TZK/2027");
        assertThat(eko.locator("main")).containsText("8 Januari 2027");
        // The memo is evidence of the activity, which Eko may not open: its number, without a link.
        assertThat(eko.locator("dl a")).hasCount(0);
        assertThat(eko.locator("main .tindakan")).hasCount(0);

        masuk("fajar@contoh.invalid");
        page.navigate(keperluan);
        assertThat(tabel("Permintaan data")).containsText("Terbit");
    }

    @Test
    void kepalaMenerbitkanDariKeputusan() {
        JamUji.pada(LocalDateTime.of(2027, 1, 10, 9, 0));
        Pelaku.sebagai(db.sql("select id from akun where instalasi").query(UUID.class).single(), () -> keputusan.catatEksternal(
            new LayananKeputusan.Eksternal("Yayasan Contoh", "41/YC/2026", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 1), null, "Penetapan Sarana Laboratorium", null,
                List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf", "%PDF-1.4\n% contoh\n".getBytes())));
        masuk("joko@contoh.invalid");
        page.navigate(url("/data-rujukan/unit"));
        tautan("Tambah topik");
        page.locator("#unitId").selectOption(new SelectOption().setLabel("Laboratorium Komputer"));
        page.getByLabel("Nama topik").fill("Ruang server");
        klik("Tambah topik");
        status("Topik ditambahkan.");
        tautan("Susun versi baru");
        klik("Susun versi baru");
        page.getByLabel("Uraian baris 1").fill("Jumlah server");
        page.getByLabel("Nilai baris 1").fill("2");
        klik("Simpan data");
        tautan("Terbitkan dari dokumen");
        page.getByLabel("Jenis sumber").selectOption("keputusan");
        // Only what the service accepts is offered; this unit has no final evidence.
        assertThat(page.locator("#bukti option")).hasCount(1);
        page.locator("#keputusan").selectOption(new SelectOption().setLabel("41/YC/2026 tentang Penetapan Sarana Laboratorium"));
        klik("Terbitkan dari dokumen");
        status("Data diterbitkan.");
        assertThat(page.locator("dl")).containsText("41/YC/2026");
        page.navigate(url("/data-rujukan/unit"));
        assertThat(tabel("Topik data rujukan")).containsText("Terbit");
        tanpaGulirMendatar();
    }

    /** Quality assurance composes staff material; an employee reads it from the home page (TB-70, TB-35). */
    @Test
    void bahanDisusunTerbitDibaca() {
        masuk("fajar@contoh.invalid");
        page.navigate(url("/bahan/keperluan/akreditasi/" + pengajuan));
        tautan("Susun bahan");
        page.getByLabel("Kelompok pembaca").selectOption("tendik");
        page.getByLabel("Judul").fill("Bahan wawancara tendik");
        page.getByLabel("Kegiatan", new Page.GetByLabelOptions().setExact(true)).fill("Asesmen lapangan");
        page.getByLabel("Hari pertama").fill("2027-01-10");
        page.getByLabel("Hari terakhir").fill("2027-01-05");
        klik("Susun bahan");
        // Refused: what was typed is still there, also the field the choice opened (UI-44).
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Hari terakhir tidak boleh sebelum hari pertama.");
        assertThat(page.getByLabel("Judul")).hasValue("Bahan wawancara tendik");
        assertThat(page.locator("#unitBahan")).isVisible();
        page.getByLabel("Hari terakhir").fill("2027-01-31");
        klik("Susun bahan");
        assertThat(page.locator("main")).containsText("Bahan ini belum memiliki bagian.");
        tautan("Tambah bagian");
        page.getByLabel("Judul bagian").fill("Jadwal");
        klik("Tambah bagian");
        tautan("Tambah isi Jadwal");
        page.getByLabel("Jenis isi").selectOption("teks");
        page.getByLabel("Teks", new Page.GetByLabelOptions().setExact(true)).fill("Asesor menemui tenaga kependidikan pada hari kedua.");
        klik("Tambah isi");
        status("Isi ditambahkan.");
        tanpaGulirMendatar();
        tautan("Pratinjau dan terbitkan");
        assertThat(page.locator(".pratinjau")).containsText("pada hari kedua");
        klik("Terbitkan bahan");
        status("Bahan diterbitkan.");
        String bahan = page.url();
        tanpaGulirMendatar();

        masuk("eko@contoh.invalid");
        page.navigate(url("/"));
        tautan("Bahan wawancara tendik");
        assertThat(page).hasURL(bahan);
        assertThat(page.locator("main")).containsText("Asesor menemui tenaga kependidikan pada hari kedua.");
        assertThat(page.locator("main .tindakan")).hasCount(0);
        assertThat(page.locator("nav.tab")).hasCount(0);
        tanpaGulirMendatar();

        masuk("fajar@contoh.invalid");
        page.navigate(bahan);
        tautan("Tarik bahan");
        page.getByLabel("Alasan").fill("Jadwal berubah");
        klik("Tarik bahan");
        assertThat(page.locator("main")).containsText("Bahan ini ditarik. Alasan: Jadwal berubah");
        masuk("eko@contoh.invalid");
        org.assertj.core.api.Assertions.assertThat(page.request().get(bahan).status()).isEqualTo(404);
    }

    /** UI-42: 25 rows on a page, and the filter stays when the page changes. */
    @Test
    void daftarBerhalaman() {
        db.sql("""
            insert into topik_rujukan (id, unit_id, nama, dibuat_oleh)
            select gen_random_uuid(), ?, 'Topik ' || lpad(g::text, 2, '0'), (select id from akun where instalasi)
            from generate_series(1, 30) g""").param(h.id("lab")).update();
        masuk("tono@contoh.invalid");
        page.navigate(url("/data-rujukan/unit"));
        tautan("Topik30");
        Locator baris = tabel("Topik data rujukan").locator("tbody tr");
        assertThat(baris).hasCount(25);
        tautan("Berikutnya");
        assertThat(baris).hasCount(5);
        assertThat(baris.last()).containsText("Topik 30");
    }
}
