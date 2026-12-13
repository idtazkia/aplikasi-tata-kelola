package id.ac.tazkia.tatakelola.kegiatan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.naskah.LayananPengajuan;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.register.LayananAgenda;
import id.ac.tazkia.tatakelola.register.LayananRegister;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The Activities scenarios TG-01 to TG-72 (docs/modules/05-activities/test-scenarios.md), against
 * the services and the stand-in Tawqi, on the fabricated history, the sample code lists and the
 * ACT-12 lists, with the clock at 11 January 2027 09:00 Jakarta. Webhooks go over HTTP to the
 * running application.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class SkenarioKegiatanTest {

    static final byte[] PDF = "%PDF-1.4\n% notulen contoh\n".getBytes(StandardCharsets.US_ASCII);
    static final byte[] PDF2 = "%PDF-1.4\n% notulen perbaikan\n".getBytes(StandardCharsets.US_ASCII);
    static final byte[] JPG = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01};

    @LocalServerPort
    int port;
    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah imporSejarah;
    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;
    @Autowired
    LayananAkses akses;
    @Autowired
    LayananKegiatan layanan;
    @Autowired
    LayananJenisKegiatan jenis;
    @Autowired
    LayananNaskahKegiatan naskah;
    @Autowired
    KueriKegiatan kueri;
    @Autowired
    PemeriksaKegiatan pemeriksa;
    @Autowired
    KueriOrganisasi organisasi;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    LayananRegister register;
    @Autowired
    LayananAgenda agenda;
    @Autowired
    LayananPengajuan pengajuan;
    @Autowired
    id.ac.tazkia.tatakelola.organisasi.DampakPerubahan dampak;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        jenis.impor(sumber("/kegiatan/jenis-kegiatan.yaml").readAllBytes());
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        TawqiUji.kosongkan();
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Budi Contoh", "budi@contoh.invalid", true);
        TawqiUji.posisi("wk2", "Wakil Ketua II", "Sari Contoh", "sari@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", "Sari Contoh", "sari@contoh.invalid", true);
        TawqiUji.posisi("lpm", "Kepala LPM", "Fajar Contoh", "fajar@contoh.invalid", true);
        TawqiUji.posisi("sekprodi.si", "Sekretaris Program Studi SI", "Lina Contoh", "lina@contoh.invalid", true);
        sebagai("dewi");
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
        TawqiUji.kosongkan();
    }

    // --- Helpers

    static InputStream sumber(String jalur) {
        InputStream in = SkenarioKegiatanTest.class.getResourceAsStream(jalur);
        if (in == null) {
            throw new UncheckedIOException(new IOException("Tidak ada " + jalur));
        }
        return in;
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    static LocalDate t(String iso) {
        return LocalDate.parse(iso);
    }

    UUID akun(String ref) {
        return uji.akun(h.id(ref));
    }

    UUID sebagai(String ref) {
        UUID a = akun(ref);
        Pelaku.tetapkan(a);
        return a;
    }

    void pada(String tanggal) {
        JamUji.pada(LocalDate.parse(tanggal).atTime(9, 0));
    }

    UUID impor(String judul, String tanggal, ItemPerubahan... item) {
        UUID pelaku = Pelaku.wajib();
        try {
            DataUji.pasangPelaku(db);
            return perubahan.berlakukanLangsung(new Perubahan(null, judul, t(tanggal), "hari", "bukti_lain", "Dokumen uji",
                "impor"), List.of(item));
        } finally {
            Pelaku.tetapkan(pelaku);
        }
    }

    LayananKegiatan.Daftar daftar(String unit, String jenisKegiatan, String judul, String mulai, String alasan) {
        return new LayananKegiatan.Daftar(h.id(unit), jenisKegiatan, judul, t(mulai), t(mulai), "Ruang Rapat", "luring", null,
            h.id("fajar"), List.of(), List.of(), alasan, "dicatat", false);
    }

    /** TG-10: the RTM of LPM, 20 Jan 2027. */
    UUID rtm() {
        return layanan.daftarkan(new LayananKegiatan.Daftar(h.id("lpm"), "rtm", "Rapat Tinjauan Manajemen 2027",
            t("2027-01-20"), t("2027-01-20"), "Ruang Rapat", "luring", null, h.id("fajar"),
            List.of(h.id("rina"), h.id("budi"), h.id("sari")),
            List.of(new LayananKegiatan.Dasar("undangan", "Undangan Ketua", null, null)), null, "dicatat", false));
    }

    static LayananKegiatan.Berkas pdf(String nama, byte[] isi) {
        return new LayananKegiatan.Berkas(nama, "application/pdf", isi);
    }

    static LayananKegiatan.Isi isi(String tanggal, String ringkasan) {
        return new LayananKegiatan.Isi(t(tanggal), null, "Fajar Contoh", ringkasan);
    }

    UUID finalDok(UUID kegiatan, String artefak, String nama) {
        return layanan.lampirkanBerkas(kegiatan, artefak, pdf(nama, (nama + "%PDF").getBytes(StandardCharsets.US_ASCII)),
            true, isi("2027-01-22", "Isi " + nama), null);
    }

    List<String> terpenuhi(UUID kegiatan) {
        return kueri.detail(kegiatan).artefak().stream().filter(KueriKegiatan.Artefak::terpenuhi)
            .map(KueriKegiatan.Artefak::jenisArtefak).toList();
    }

    String kelengkapan(UUID kegiatan) {
        return kueri.ringkas(kegiatan).orElseThrow().kelengkapan();
    }

    List<String> pemberitahuan(String ref) {
        return db.sql("select teks from pemberitahuan where orang_id = ? order by waktu").param(h.id(ref))
            .query(String.class).list();
    }

    List<String> rujukanPemberitahuan(String ref) {
        return db.sql("select rujukan from pemberitahuan where orang_id = ? and rujukan is not null").param(h.id(ref))
            .query(String.class).list();
    }

    LayananNaskahKegiatan.Draf baDraf(String... penanda) {
        Map<String, Object> isi = new LinkedHashMap<>();
        isi.put("tempat", "Kota Contoh");
        isi.put("uraian", "Rapat tinjauan manajemen membahas hasil AMI dan survei kepuasan.");
        return new LayananNaskahKegiatan.Draf("berita_acara", isi, "LPM", "PM",
            java.util.Arrays.stream(penanda).map(h::id).toList());
    }

    int kirim(TawqiUji.Webhook w) {
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tawqi/webhook"))
                .header("Content-Type", "application/json").header("X-Tawqi-Signature", w.tanda())
                .header("X-Tawqi-Delivery", w.kiriman()).header("X-Tawqi-Event", "SIGNED")
                .POST(HttpRequest.BodyPublishers.ofString(w.isi())).build();
            return HttpClient.newHttpClient().send(r, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    TawqiUji.Dokumen dokumenTawqi(UUID naskahId) {
        String ref = "tatakelola:naskah:" + naskahId + ":";
        return TawqiUji.dokumen().stream().filter(d -> d.referensi.startsWith(ref)).reduce((a, b) -> b).orElseThrow();
    }

    static String teksPdf(byte[] pdf) {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(d).replaceAll("\\s+", " ");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // --- Head of a unit (ORG-07d)

    @Test
    void tg01KepalaUnit() {
        LocalDate t = t("2027-01-11");
        assertThat(organisasi.kepalaUnit(h.id("lpm"), t)).contains(h.id("kepala_lpm"));
        assertThat(organisasi.kepalaUnit(h.id("si"), t)).contains(h.id("kps_si"));
        assertThat(organisasi.kepalaUnit(h.id("perpus"), t)).isEmpty();
    }

    @Test
    void tg02KepalaUnitDitolak() {
        assertThatThrownBy(() -> impor("Kepala LPM ganda", "2027-02-01",
            new ItemPerubahan.TetapkanKepalaUnit(h.id("lpm"), h.id("sekretaris_lpm"))))
            .isInstanceOfSatisfying(PerubahanDitolak.class,
                e -> assertThat(e.getAturan()).isEqualTo("kepala_unit_tunggal"));
        assertThatThrownBy(() -> impor("Kepala SI dari unit lain", "2027-02-01",
            new ItemPerubahan.AkhiriKepalaUnit(h.id("si")),
            new ItemPerubahan.TetapkanKepalaUnit(h.id("si"), h.id("kabag_lab"))))
            .isInstanceOfSatisfying(PerubahanDitolak.class,
                e -> assertThat(e.getAturan()).isEqualTo("kepala_unit_jabatan_lain"));
    }

    // --- Recording rights (R2)

    @Test
    void tg03BeriPerekam() {
        DataUji.pasangPelaku(db);
        UUID id = layanan.beriPerekam(h.id("tono"), h.id("lpm"), "Staf administrasi LPM");
        assertThat(kueri.perekam(false, null).isi()).singleElement().satisfies(r -> {
            assertThat(r.id()).isEqualTo(id);
            assertThat(r.orang()).isEqualTo("Tono Contoh");
            assertThat(r.diberikanPada()).isNotNull();
        });
        ditolak("perekam_alasan_wajib", () -> layanan.beriPerekam(h.id("tono"), h.id("si"), " "));
        sebagai("dewi");
        ditolak("bukan_admin_sistem", () -> layanan.beriPerekam(h.id("eko"), h.id("lpm"), "Coba"));
    }

    @Test
    void tg04HakPerekam() {
        DataUji.pasangPelaku(db);
        layanan.beriPerekam(h.id("tono"), h.id("lpm"), "Staf administrasi LPM");
        sebagai("tono");
        assertThat(layanan.daftarkan(daftar("lpm", "rapat", "Rapat LPM", "2027-01-15", null))).isNotNull();
        ditolak("bukan_perekam_unit", () -> layanan.daftarkan(daftar("si", "rapat", "Rapat SI", "2027-01-15", null)));
        sebagai("dewi");
        assertThat(layanan.daftarkan(daftar("lpm", "rapat", "Rapat LPM 2", "2027-01-15", null))).isNotNull();
        sebagai("eko");
        ditolak("bukan_perekam_unit", () -> layanan.daftarkan(daftar("lpm", "rapat", "Rapat LPM 3", "2027-01-15", null)));
    }

    @Test
    void tg05JabatanUnitAtas() {
        sebagai("budi");
        assertThat(layanan.daftarkan(daftar("si", "rapat", "Rapat prodi", "2027-01-15", null))).isNotNull();
    }

    @Test
    void tg06CabutPerekam() {
        DataUji.pasangPelaku(db);
        UUID hak = layanan.beriPerekam(h.id("tono"), h.id("lpm"), "Staf administrasi LPM");
        sebagai("tono");
        UUID k = layanan.daftarkan(daftar("lpm", "rapat", "Rapat LPM", "2027-01-15", null));
        DataUji.pasangPelaku(db);
        layanan.cabutPerekam(hak, "Pindah tugas");
        sebagai("tono");
        ditolak("bukan_perekam_unit", () -> layanan.lampirkanBerkas(k, "notulen", pdf("n.pdf", PDF), false, null, null));
        assertThat(kueri.perekam(false, null).isi()).isEmpty();
        assertThat(kueri.perekam(true, null).isi()).singleElement().satisfies(r -> {
            assertThat(r.dicabutPada()).isNotNull();
            assertThat(r.alasanCabut()).isEqualTo("Pindah tugas");
        });
    }

    // --- The activity (ACT-01 to ACT-05)

    @Test
    void tg10Daftarkan() {
        UUID k = rtm();
        KueriKegiatan.Detail d = kueri.detail(k);
        assertThat(d.ringkas().status()).isEqualTo("direncanakan");
        assertThat(d.artefak()).extracting(KueriKegiatan.Artefak::jenisArtefak)
            .containsExactlyInAnyOrder("undangan", "daftar_hadir", "notulen", "berita_acara");
        assertThat(d.artefak()).allMatch(a -> a.wajib() && !a.terpenuhi());
        assertThat(d.peserta()).containsExactlyInAnyOrder("Rina Contoh", "Budi Contoh", "Sari Contoh");
        assertThat(d.dasar()).singleElement().satisfies(x -> assertThat(x.keterangan()).isEqualTo("Undangan Ketua"));
        assertThat(kueri.laporan(h.id("lpm"), t("2027-01-01"), t("2027-01-31")).tanpaTindakLanjut()).isEmpty();
    }

    @Test
    void tg11Terlambat() {
        ditolak("kegiatan_terlambat_beralasan",
            () -> layanan.daftarkan(daftar("lpm", "benchmarking", "Kunjungan banding", "2027-01-08", null)));
        UUID k = layanan.daftarkan(daftar("lpm", "benchmarking", "Kunjungan banding", "2027-01-08",
            "Baru tercatat sesudah kunjungan"));
        assertThat(kueri.laporan(h.id("lpm"), t("2027-01-01"), t("2027-01-31")).terlambatDidaftarkan())
            .extracting(KueriKegiatan.Ringkas::id).containsExactly(k);
    }

    @Test
    void tg12TanpaDasar() {
        UUID k = layanan.daftarkan(daftar("lpm", "rapat", "Rapat koordinasi", "2027-01-15", null));
        assertThat(kueri.laporan(h.id("lpm"), t("2027-01-01"), t("2027-01-31")).tanpaDasar())
            .extracting(KueriKegiatan.Ringkas::id).containsExactly(k);
    }

    @Test
    void tg13UbahSaatDirencanakan() {
        UUID k = rtm();
        KueriKegiatan.Detail d = kueri.detail(k);
        layanan.ubah(k, new LayananKegiatan.Daftar(h.id("lpm"), "rtm", d.ringkas().judul(), t("2027-01-22"), t("2027-01-22"),
            d.tempat(), d.moda(), null, h.id("fajar"), d.pesertaId(),
            List.of(new LayananKegiatan.Dasar("undangan", "Undangan Ketua", null, null)), null, "dicatat", false));
        assertThat(kueri.detail(k).ringkas().mulai()).isEqualTo(t("2027-01-22"));
        assertThat(kueri.detail(k).koreksi()).isEmpty();
    }

    @Test
    void tg14Koreksi() {
        UUID k = rtm();
        pada("2027-01-23");
        KueriKegiatan.Detail d = kueri.detail(k);
        ditolak("kegiatan_sudah_mulai", () -> layanan.ubah(k, new LayananKegiatan.Daftar(h.id("si"), "rtm", d.ringkas().judul(),
            d.ringkas().mulai(), d.ringkas().selesai(), d.tempat(), d.moda(), null, h.id("fajar"), d.pesertaId(), List.of(),
            null, "dicatat", false)));
        sebagai("wati");
        layanan.koreksi(k, "unit_id", h.id("si").toString(), "Salah unit penyelenggara");
        assertThat(kueri.detail(k).ringkas().unitId()).isEqualTo(h.id("si"));
        assertThat(kueri.detail(k).koreksi()).singleElement().satisfies(x -> {
            assertThat(x.lama()).isEqualTo(h.id("lpm").toString());
            assertThat(x.baru()).isEqualTo(h.id("si").toString());
            assertThat(x.alasan()).isEqualTo("Salah unit penyelenggara");
            assertThat(x.oleh()).isEqualTo("Wati Contoh");
        });
        ditolak("koreksi_alasan_wajib", () -> layanan.koreksi(k, "mulai", "2027-01-21", ""));
    }

    @Test
    void tg15SusunanArtefakBerubah() {
        UUID lama = rtm();
        sebagai("wati");
        jenis.ubahArtefakJenis("rtm", "berita_acara", null, t("2027-02-01"));
        pada("2027-01-31");
        sebagai("dewi");
        UUID baru = layanan.daftarkan(daftar("lpm", "rtm", "RTM Februari", "2027-02-02", null));
        assertThat(kueri.detail(baru).artefak()).hasSize(3);
        assertThat(kueri.detail(lama).artefak()).hasSize(4);
    }

    @Test
    void tg16Batal() {
        UUID k = rtm();
        UUID b = layanan.lampirkanBerkas(k, "undangan", pdf("u.pdf", PDF), true, isi("2027-01-15", "Undangan"), null);
        ditolak("batal_alasan_wajib", () -> layanan.batalkan(k, " "));
        layanan.batalkan(k, "Ditunda ke semester depan");
        assertThat(kueri.ringkas(k).orElseThrow().status()).isEqualTo("batal");
        assertThat(kueri.bukti(b)).isPresent();
        pada("2027-03-01");
        assertThat(kueri.terlambat(t("2027-03-01"))).isEmpty();
        assertThat(kueri.laporan(h.id("lpm"), t("2027-01-01"), t("2027-01-31")).terlambat()).isEmpty();
    }

    @Test
    void tg17StatusDihitung() {
        UUID k = rtm();
        pada("2027-01-19");
        assertThat(kueri.ringkas(k).orElseThrow().status()).isEqualTo("direncanakan");
        pada("2027-01-20");
        assertThat(kueri.ringkas(k).orElseThrow().status()).isEqualTo("terlaksana");
    }

    @Test
    void tg18KodeTidakDipakaiUlang() {
        sebagai("wati");
        jenis.tutup("jenis_artefak", "rekaman", t("2027-01-31"));
        assertThat(kueri.jenisArtefak(t("2027-02-01"))).extracting(KueriKegiatan.Pilihan::kode).doesNotContain("rekaman");
        assertThat(kueri.jenisArtefak(t("2027-01-30"))).extracting(KueriKegiatan.Pilihan::kode).contains("rekaman");
        ditolak("kode_pernah_dipakai", () -> jenis.tambahJenisArtefak(new LayananJenisKegiatan.JenisArtefak(
            "rekaman", "Rekaman Video", "rekaman", null, null, null, false, t("2027-02-01"))));
        sebagai("dewi");
        ditolak("bukan_admin_organisasi", () -> jenis.tutup("jenis_artefak", "foto", t("2027-02-01")));
    }

    // --- Evidence (ACT-20 to ACT-23, ACT-82)

    @Test
    void tg20LampirkanDraf() {
        UUID k = rtm();
        UUID b = layanan.lampirkanBerkas(k, "notulen", pdf("notulen-rtm.pdf", PDF), false, null, null);
        KueriKegiatan.Bukti x = kueri.bukti(b).orElseThrow();
        assertThat(x.keadaan()).isEqualTo("draf");
        assertThat(x.namaAsli()).isEqualTo("notulen-rtm.pdf");
        assertThat(x.ukuran()).isEqualTo(PDF.length);
        assertThat(x.berkasSha256()).hasSize(64);
        assertThat(x.dibuatOleh()).isEqualTo("Dewi Contoh");
        assertThat(terpenuhi(k)).doesNotContain("notulen");
    }

    @Test
    void tg21TandaiFinal() {
        UUID k = rtm();
        UUID b = layanan.lampirkanBerkas(k, "notulen", pdf("notulen-rtm.pdf", PDF), false, null, null);
        ditolak("bukti_isi_wajib", () -> layanan.tandaiFinal(b, new LayananKegiatan.Isi(null, null, null, null)));
        ditolak("bukti_isi_wajib", () -> layanan.lampirkanBerkas(k, "notulen", pdf("lain.pdf", PDF), true, null, null));
        layanan.tandaiFinal(b, new LayananKegiatan.Isi(t("2027-01-22"), null, "Fajar Contoh",
            "Tinjauan hasil AMI dan survei kepuasan"));
        assertThat(kueri.bukti(b).orElseThrow().keadaan()).isEqualTo("final");
        assertThat(terpenuhi(k)).contains("notulen");
    }

    @Test
    void tg22Menggantikan() {
        UUID k = rtm();
        UUID lama = layanan.lampirkanBerkas(k, "notulen", pdf("notulen.pdf", PDF), true, isi("2027-01-22", "Notulen"), null);
        UUID baru = layanan.lampirkanBerkas(k, "notulen", pdf("notulen-perbaikan.pdf", PDF2), true,
            isi("2027-01-23", "Notulen perbaikan"), lama);
        assertThat(kueri.bukti(lama).orElseThrow().keadaan()).isEqualTo("digantikan");
        assertThat(kueri.bukti(baru).orElseThrow().keadaan()).isEqualTo("final");
        assertThat(terpenuhi(k)).contains("notulen");
        ditolak("bukti_bukan_draf", () -> layanan.tandaiFinal(lama, isi("2027-01-24", "Diubah")));
        // Evidence replaces evidence of the same activity only: a foreign key on the activity.
        UUID lain = rtm();
        ditolak("bukti_ganti_kegiatan_lain", () -> layanan.lampirkanBerkas(lain, "notulen", pdf("lain.pdf", PDF), true,
            isi("2027-01-24", "Lain"), baru));
        // TG-23: a superseded evidence is not superseded twice.
        ditolak("bukti_menggantikan_unik", () -> layanan.lampirkanBerkas(k, "notulen", pdf("lain.pdf", PDF), true,
            isi("2027-01-24", "Lain"), lama));
    }

    @Test
    void tg24Foto() {
        UUID k = layanan.daftarkan(daftar("lpm", "benchmarking", "Kunjungan banding", "2027-01-15", null));
        UUID b = layanan.lampirkanBerkas(k, "foto", new LayananKegiatan.Berkas("foto.jpg", "image/jpeg", JPG), false, null, null);
        assertThat(kueri.bukti(b).orElseThrow().keadaan()).isEqualTo("final");
    }

    @Test
    void tg25JenisBerkasDitolak() {
        UUID k = rtm();
        assertThatThrownBy(() -> layanan.lampirkanBerkas(k, "notulen",
            new LayananKegiatan.Berkas("x.exe", "application/x-msdownload", PDF), false, null, null))
            .isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
                assertThat(e.getAturan()).isEqualTo("berkas_jenis_ditolak");
                assertThat(e.getMessage()).contains("application/pdf");
            });
    }

    @Test
    void tg26BerkasSamaDuaKegiatan() {
        UUID a = rtm();
        UUID b = layanan.daftarkan(daftar("lpm", "rapat", "Rapat bersama", "2027-01-20", null));
        UUID x = layanan.lampirkanBerkas(a, "notulen", pdf("bersama.pdf", PDF), false, null, null);
        UUID y = layanan.lampirkanBerkas(b, "notulen", pdf("bersama.pdf", PDF), false, null, null);
        assertThat(x).isNotEqualTo(y);
        assertThat(kueri.bukti(x).orElseThrow().berkasSha256()).isEqualTo(kueri.bukti(y).orElseThrow().berkasSha256());
    }

    /** A decree set and signed through Module 4, issued by the Ketua. */
    UUID keputusanDitetapkan(String tentang) {
        UUID pelaku = Pelaku.wajib();
        sebagai("wati");
        UUID id = keputusan.buatDraf(new LayananKeputusan.Draf("KET", "KP", tentang, "Kota Contoh", t("2027-01-11"), null));
        keputusan.simpanBagian(id, "menimbang", List.of(new LayananKeputusan.Bagian("bahwa perlu ditetapkan", null)));
        keputusan.simpanBagian(id, "mengingat", List.of(new LayananKeputusan.Bagian("Statuta STMIK Contoh", null)));
        keputusan.simpanDiktum(id, List.of("Menetapkan " + tentang + "."));
        keputusan.tambahPembaca(id, new LayananKeputusan.Pembaca("semua_pegawai", null));
        assertThat(keputusan.ajukan(id, "Uji tanpa telaah").terkirim()).isTrue();
        String ref = "tatakelola:keputusan:" + id + ":";
        TawqiUji.Dokumen d = TawqiUji.dokumen().stream().filter(x -> x.referensi.startsWith(ref)).findFirst().orElseThrow();
        assertThat(kirim(TawqiUji.tandatangani(d))).isEqualTo(200);
        Pelaku.tetapkan(pelaku);
        return id;
    }

    @Test
    void tg27Tg28BuktiKeputusan() {
        UUID k = layanan.daftarkan(daftar("lpm", "ami", "AMI 2027", "2027-01-15", null));
        UUID sk = keputusanDitetapkan("Tim Auditor Mutu Internal");
        UUID b = layanan.lampirkanRujukan(k, "surat_tugas", "keputusan", sk, null);
        assertThat(kueri.bukti(b).orElseThrow().keadaan()).isEqualTo("final");
        assertThat(kueri.bukti(b).orElseThrow().rujukanJudul()).contains("001/SK-KET/KP/STMIK-TZK/2027");
        sebagai("wati");
        UUID draf = keputusan.buatDraf(new LayananKeputusan.Draf("KET", "KP", "Draf lain", "Kota Contoh", t("2027-01-11"), null));
        sebagai("dewi");
        UUID b2 = layanan.lampirkanRujukan(k, "laporan", "keputusan", draf, null);
        assertThat(kueri.bukti(b2).orElseThrow().keadaan()).isEqualTo("draf");

        // TG-28: a later decree revokes it; the evidence follows without being touched.
        sebagai("wati");
        UUID pencabut = keputusan.buatDraf(new LayananKeputusan.Draf("KET", "KP", "Pencabutan Tim Auditor", "Kota Contoh",
            t("2027-01-11"), null));
        keputusan.simpanBagian(pencabut, "menimbang", List.of(new LayananKeputusan.Bagian("bahwa perlu dicabut", null)));
        keputusan.simpanBagian(pencabut, "mengingat", List.of(new LayananKeputusan.Bagian("Statuta STMIK Contoh", null)));
        keputusan.simpanDiktum(pencabut, List.of("Mencabut keputusan tentang Tim Auditor Mutu Internal."));
        keputusan.tambahPembaca(pencabut, new LayananKeputusan.Pembaca("semua_pegawai", null));
        keputusan.tambahRelasi(pencabut, sk, "mencabut", null);
        assertThat(keputusan.ajukan(pencabut, "Uji tanpa telaah").terkirim()).isTrue();
        String ref = "tatakelola:keputusan:" + pencabut + ":";
        assertThat(kirim(TawqiUji.tandatangani(TawqiUji.dokumen().stream().filter(x -> x.referensi.startsWith(ref))
            .findFirst().orElseThrow()))).isEqualTo(200);
        sebagai("dewi");
        assertThat(kueri.bukti(b).orElseThrow().keadaan()).isEqualTo("tidak_berlaku");
    }

    @Test
    void tg29BuktiAgenda() {
        sebagai("wati");
        agenda.catatMasuk(new LayananAgenda.Masuk("045/LAM/I/2027", "LAM INFOKOM", t("2027-01-05"), t("2027-01-06"),
            "Jadwal asesmen lapangan", null));
        UUID masuk = db.sql("select id from naskah_masuk where perihal = 'Jadwal asesmen lapangan'").query(UUID.class).single();
        sebagai("dewi");
        UUID k = layanan.daftarkan(daftar("lpm", "asesmen_lapangan", "Asesmen lapangan", "2027-01-15", null));
        UUID b = layanan.lampirkanRujukan(k, "surat_masuk", "agenda", masuk, null);
        KueriKegiatan.Bukti x = kueri.bukti(b).orElseThrow();
        assertThat(x.keadaan()).isEqualTo("final");
        assertThat(x.berkasSha256()).isNull();
        assertThat(x.rujukanJudul()).contains("LAM INFOKOM").contains("Jadwal asesmen lapangan");
    }

    // --- Completeness and deadlines (ACT-30, ACT-31)

    /** TG-30: TG-10 held 22 Jan with three of four required artefacts final. */
    UUID rtmTigaArtefak() {
        UUID k = rtm();
        KueriKegiatan.Detail d = kueri.detail(k);
        layanan.ubah(k, new LayananKegiatan.Daftar(h.id("lpm"), "rtm", d.ringkas().judul(), t("2027-01-22"), t("2027-01-22"),
            d.tempat(), d.moda(), null, h.id("fajar"), d.pesertaId(),
            List.of(new LayananKegiatan.Dasar("undangan", "Undangan Ketua", null, null)), null, "dicatat", false));
        finalDok(k, "undangan", "undangan.pdf");
        finalDok(k, "daftar_hadir", "daftar-hadir.pdf");
        finalDok(k, "notulen", "notulen.pdf");
        return k;
    }

    @Test
    void tg30Tg31Tg34Terlambat() {
        UUID k = rtmTigaArtefak();
        pada("2027-01-29");
        pemeriksa.periksa();
        assertThat(kelengkapan(k)).isEqualTo("belum_lengkap");
        assertThat(pemberitahuan("fajar")).isEmpty();

        pada("2027-01-30");
        pemeriksa.periksa();
        pemeriksa.periksa();
        assertThat(kelengkapan(k)).isEqualTo("terlambat");
        assertThat(pemberitahuan("fajar")).hasSize(1);
        assertThat(rujukanPemberitahuan("fajar")).containsExactly("kegiatan:" + k);
        assertThat(kueri.terlambat(t("2027-01-30"))).extracting(KueriKegiatan.Ringkas::id).containsExactly(k);
        assertThat(kueri.laporan(h.id("lpm"), t("2027-01-01"), t("2027-01-31")).terlambat())
            .extracting(KueriKegiatan.Ringkas::id).containsExactly(k);

        // TG-34
        pada("2027-01-31");
        finalDok(k, "berita_acara", "berita-acara.pdf");
        assertThat(kelengkapan(k)).isEqualTo("lengkap");
        assertThat(kueri.terlambat(t("2027-01-31"))).isEmpty();
    }

    @Test
    void tg32PlhDiberiTahu() {
        UUID k = rtmTigaArtefak();
        impor("Plh Kepala LPM", "2027-01-30",
            new ItemPerubahan.CatatKetidakhadiran(h.id("kepala_lpm"), h.id("fajar"), t("2027-02-03")),
            new ItemPerubahan.Angkat(h.id("kepala_lpm"), h.id("dewi"), "plh", t("2027-02-03")));
        pada("2027-01-30");
        pemeriksa.periksa();
        assertThat(rujukanPemberitahuan("dewi")).containsExactly("kegiatan:" + k);
    }

    @Test
    void tg33UnitTanpaKepala() {
        sebagai("joko");
        UUID k = layanan.daftarkan(daftar("perpus", "rapat", "Rapat perpustakaan", "2027-01-12", null));
        pada("2027-01-20");
        pemeriksa.periksa();
        assertThat(pemberitahuan("joko")).isEmpty();
        assertThat(pemberitahuan("wati")).singleElement().asString().contains("Perpustakaan").contains("tidak memiliki kepala");
        assertThat(rujukanPemberitahuan("wati")).containsExactly("kegiatan:" + k);
    }

    // --- Internal documents (ACT-70 to ACT-76)

    @Test
    void tg40Pratinjau() {
        UUID k = rtm();
        UUID n = naskah.buatDraf(k, baDraf("kepala_lpm", "kps_si", "ketua"));
        String teks = teksPdf(naskah.pratinjau(n));
        assertThat(teks).contains("BERITA ACARA").contains("Fajar Contoh").contains("Sari Contoh").contains("Rina Contoh")
            .contains("Plt.");
    }

    /** TG-41: submitted with three signers. */
    UUID ajukanBa(UUID k) {
        UUID n = naskah.buatDraf(k, baDraf("kepala_lpm", "kps_si", "ketua"));
        LayananNaskahKegiatan.Kiriman x = naskah.ajukan(n);
        assertThat(x.terkirim()).as(x.galat()).isTrue();
        return n;
    }

    @Test
    void tg41Tg42Tg43TandaTanganBanyak() {
        UUID k = rtm();
        UUID n = ajukanBa(k);
        LayananNaskahKegiatan.Baris b = naskah.baris(n);
        assertThat(b.nomorTeks()).isEqualTo("001/BA-LPM/PM/STMIK-TZK/2027");
        assertThat(b.status()).isEqualTo("menunggu_tanda_tangan");
        TawqiUji.Dokumen d = dokumenTawqi(n);
        assertThat(d.alur()).isEqualTo("ANY_ORDER");
        assertThat(d.jenisDokumen()).isEqualTo("BA_TATA_KELOLA");
        assertThat(d.kodePenanda()).containsExactly("lpm", "kaprodi.si", "ketua");
        for (String kode : d.kodePenanda()) {
            assertThat(d.kotak(kode).get("page").asInt()).isPositive();
        }

        // TG-42: Sari signs first; no webhook yet.
        assertThat(TawqiUji.tandatanganiOleh(d, "kaprodi.si")).isNull();
        assertThat(naskah.progres(n)).extracting(LayananNaskahKegiatan.Progres::kode, LayananNaskahKegiatan.Progres::status)
            .containsExactly(org.assertj.core.groups.Tuple.tuple("lpm", "PENDING"),
                org.assertj.core.groups.Tuple.tuple("kaprodi.si", "SIGNED"),
                org.assertj.core.groups.Tuple.tuple("ketua", "PENDING"));
        assertThat(naskah.progres(n).get(1).waktu()).isNotNull();

        // TG-43
        assertThat(TawqiUji.tandatanganiOleh(d, "ketua")).isNull();
        assertThat(kirim(TawqiUji.tandatanganiOleh(d, "lpm"))).isEqualTo(200);
        assertThat(naskah.baris(n).status()).isEqualTo("ditandatangani");
        assertThat(db.sql("select status from nomor where id = ?").param(b.nomorId()).query(String.class).single())
            .isEqualTo("ditetapkan");
        assertThat(kueri.detail(k).bukti()).singleElement().satisfies(x -> {
            assertThat(x.sumber()).isEqualTo("naskah");
            assertThat(x.keadaan()).isEqualTo("final");
            assertThat(x.isiNomor()).isEqualTo("001/BA-LPM/PM/STMIK-TZK/2027");
        });
        assertThat(terpenuhi(k)).contains("berita_acara");
    }

    /** TI-84 for activity documents: refused before a number is given. */
    @Test
    void judulTerlaluPanjangUntukTawqi() {
        UUID k = rtm();
        db.sql("update kegiatan set judul = ? where id = ?").params("x".repeat(401), k).update();
        UUID n = naskah.buatDraf(k, baDraf("kepala_lpm", "kps_si", "ketua"));
        ditolak("perihal_terlalu_panjang", () -> naskah.ajukan(n));
        assertThat(naskah.baris(n).nomorId()).isNull();
    }

    @Test
    void tg44Ditolak() {
        UUID k = rtm();
        UUID n = ajukanBa(k);
        UUID nomor = naskah.baris(n).nomorId();
        TawqiUji.Dokumen d = dokumenTawqi(n);
        TawqiUji.tandatanganiOleh(d, "kaprodi.si");
        assertThat(kirim(TawqiUji.tolakOleh(d, "lpm", "SIGNER_REJECTED", "Peserta kurang"))).isEqualTo(200);
        assertThat(naskah.baris(n).status()).isEqualTo("draf");
        assertThat(naskah.baris(n).nomorId()).isNull();
        assertThat(db.sql("select status || ':' || alasan_batal from nomor where id = ?").param(nomor).query(String.class)
            .single()).isEqualTo("batal:Ditolak penanda tangan: Peserta kurang");
        assertThat(kueri.detail(k).bukti()).isEmpty();
        // Submitted again, every signer is asked anew.
        assertThat(naskah.ajukan(n).terkirim()).isTrue();
        assertThat(dokumenTawqi(n).statusPenanda.values()).containsOnly("PENDING");
    }

    @Test
    void tg45PemegangBerakhir() {
        UUID k = rtm();
        UUID n = ajukanBa(k);
        String nomor = naskah.baris(n).nomorTeks();
        TawqiUji.Dokumen d = dokumenTawqi(n);
        impor("Kaprodi SI definitif", "2027-01-15",
            new ItemPerubahan.Akhiri(h.id("kps_si"), h.id("sari")),
            new ItemPerubahan.Angkat(h.id("kps_si"), h.id("eko"), "definitif", null));
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", "Eko Contoh", "eko@contoh.invalid", true);
        pada("2027-01-15");
        assertThat(kirim(TawqiUji.tolakOleh(d, "kaprodi.si", "HOLDER_ENDED", "Masa jabatan berakhir"))).isEqualTo(200);
        TawqiUji.Dokumen baru = dokumenTawqi(n);
        assertThat(baru.referensi).isNotEqualTo(d.referensi);
        assertThat(baru.statusPenanda.values()).containsOnly("PENDING");
        assertThat(naskah.baris(n).nomorTeks()).isEqualTo(nomor);
        assertThat(naskah.baris(n).status()).isEqualTo("menunggu_tanda_tangan");
        assertThat(teksPdf(baru.pdf)).contains("Eko Contoh").doesNotContain("Sari Contoh");
    }

    /**
     * TG-45b: the holding ends in Tawqi before anyone is appointed (the usual order: Tawqi's admin ends
     * the old holding, then appoints). The outcome is accepted; the document waits with its number,
     * the submitter is told, and the reason it has not gone again is kept. Once the successor holds
     * the position here and in Tawqi, the scheduled check sends it again.
     */
    @Test
    void tg45bMenungguPenandaBaru() {
        UUID k = rtm();
        UUID n = ajukanBa(k);
        String nomor = naskah.baris(n).nomorTeks();
        TawqiUji.Dokumen d = dokumenTawqi(n);
        TawqiUji.hapusPosisi("kaprodi.si");
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", null, null, false);
        assertThat(kirim(TawqiUji.tolakOleh(d, "kaprodi.si", "HOLDER_ENDED", "Masa Plt berakhir"))).isEqualTo(200);
        assertThat(dokumenTawqi(n).referensi).isEqualTo(d.referensi);
        assertThat(naskah.baris(n).status()).isEqualTo("menunggu_tanda_tangan");
        assertThat(naskah.baris(n).nomorTeks()).isEqualTo(nomor);
        assertThat(naskah.tertunda(n)).hasValueSatisfying(x -> {
            assertThat(x.alasan()).isEqualTo("Masa Plt berakhir");
            assertThat(x.tertundaKarena()).isNotBlank();
        });
        assertThat(rujukanPemberitahuan("dewi")).contains("naskah:" + n);

        // The successor is appointed here and in Tawqi; the scheduled check sends it again.
        impor("Kaprodi SI definitif", "2027-01-15",
            new ItemPerubahan.Akhiri(h.id("kps_si"), h.id("sari")),
            new ItemPerubahan.Angkat(h.id("kps_si"), h.id("eko"), "definitif", null));
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", "Eko Contoh", "eko@contoh.invalid", true);
        pada("2027-01-15");
        pengajuan.cobaSemua();
        TawqiUji.Dokumen baru = dokumenTawqi(n);
        assertThat(baru.referensi).isNotEqualTo(d.referensi);
        assertThat(naskah.tertunda(n)).isEmpty();
        assertThat(naskah.baris(n).nomorTeks()).isEqualTo(nomor);
        assertThat(teksPdf(baru.pdf)).contains("Eko Contoh");
    }

    /** Before the change set is enacted, its page lists the documents that ending the holding sends again. */
    @Test
    void tg45cDampakPerubahan() {
        UUID k = rtm();
        UUID n = ajukanBa(k);
        assertThat(dampak.dampak(List.of(new ItemPerubahan.Akhiri(h.id("kps_si"), h.id("sari")))))
            .singleElement().asString().contains("001/BA-LPM/PM/STMIK-TZK/2027").contains("nomor yang sama");
        assertThat(dampak.dampak(List.of(new ItemPerubahan.Akhiri(h.id("wk1"), h.id("budi"))))).isEmpty();
        assertThat(naskah.baris(n).status()).isEqualTo("menunggu_tanda_tangan");
    }

    @Test
    void tg46PlhSuratTugas() {
        impor("Plh Ketua", "2027-01-11",
            new ItemPerubahan.CatatKetidakhadiran(h.id("ketua"), h.id("rina"), t("2027-01-20")),
            new ItemPerubahan.Angkat(h.id("ketua"), h.id("budi"), "plh", t("2027-01-20")));
        UUID k = layanan.daftarkan(daftar("lpm", "ami", "AMI 2027", "2027-01-15", null));
        Map<String, Object> st = new LinkedHashMap<>();
        st.put("tempat", "Kota Contoh");
        st.put("petugas", List.of(h.id("dewi").toString()));
        st.put("tugas", "Melaksanakan audit mutu internal");
        st.put("waktu", "15 Januari 2027");
        UUID n = naskah.buatDraf(k, new LayananNaskahKegiatan.Draf("surat_tugas", st, "KET", "PM", List.of(h.id("ketua"))));
        // The Plh is not in Tawqi yet: refused, and the absent Ketua is not asked instead.
        ditolak("tawqi_tanpa_pemegang", () -> naskah.ajukan(n));
        TawqiUji.plh("ketua", "Budi Contoh, M.Kom.", "budi@contoh.invalid", false);
        ditolak("tawqi_belum_aktivasi", () -> naskah.ajukan(n));
        assertThat(db.sql("select count(*) from nomor").query(Integer.class).single()).isZero();
        assertThat(TawqiUji.dokumen()).isEmpty();

        TawqiUji.plh("ketua", "Budi Contoh, M.Kom.", "budi@contoh.invalid", true);
        assertThat(naskah.ajukan(n).terkirim()).isTrue();
        Map<String, Object> u = new LinkedHashMap<>();
        u.put("tempat", "Kota Contoh");
        u.put("kepada", List.of("Auditor mutu internal"));
        u.put("waktu", "15 Januari 2027");
        u.put("acara", "Pembukaan AMI");
        UUID n2 = naskah.buatDraf(k, new LayananNaskahKegiatan.Draf("undangan", u, "LPM", "PM",
            List.of(h.id("ketua"), h.id("kepala_lpm"))));
        assertThat(naskah.ajukan(n2).terkirim()).isTrue();
        assertThat(TawqiUji.dokumen()).hasSize(2).allSatisfy(d -> {
            assertThat(d.metadata.get("signers").get(0).get("acting").asBoolean()).isTrue();
            assertThat(teksPdf(d.pdf)).contains("Plh. Ketua", "Budi Contoh, M.Kom.", "NIP T-BUDI").doesNotContain("Rina Contoh");
        });
        assertThat(TawqiUji.dokumen().getLast().metadata.get("signers").get(1).get("acting").asBoolean()).isFalse();
    }

    @Test
    void tg47PenandaTanpaKodeTawqi() {
        UUID k = rtm();
        UUID n = naskah.buatDraf(k, baDraf("sekretaris_lpm"));
        assertThatThrownBy(() -> naskah.ajukan(n)).isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
            assertThat(e.getAturan()).isEqualTo("penerbit_tanpa_kode_tawqi");
            assertThat(e.getMessage()).contains("Sekretaris Lembaga Penjaminan Mutu");
        });
        assertThat(naskah.baris(n).nomorId()).isNull();
    }

    @Test
    void tg48NotulenTanpaNomor() {
        UUID k = rtm();
        Map<String, Object> isi = new LinkedHashMap<>();
        isi.put("tempat", "Kota Contoh");
        isi.put("pimpinan", h.id("fajar").toString());
        isi.put("pembahasan", "Hasil AMI dan survei kepuasan.");
        isi.put("keputusan", List.of("Survei kepuasan dosen dilaksanakan Februari."));
        UUID n = naskah.buatDraf(k, new LayananNaskahKegiatan.Draf("notulen", isi, null, null,
            List.of(h.id("kepala_lpm"), h.id("ketua"))));
        assertThat(naskah.ajukan(n).nomor()).isNull();
        assertThat(kirim(TawqiUji.tandatangani(dokumenTawqi(n)))).isEqualTo(200);
        assertThat(naskah.baris(n).status()).isEqualTo("ditandatangani");
        assertThat(naskah.baris(n).nomorTeks()).isNull();
        assertThat(terpenuhi(k)).contains("notulen");
    }

    @Test
    void tg49Cabut() {
        UUID k = rtm();
        UUID n = ajukanBa(k);
        assertThat(kirim(TawqiUji.tandatangani(dokumenTawqi(n)))).isEqualTo(200);
        naskah.cabut(n, "Salah nama petugas");
        assertThat(db.sql("select alasan_cabut from nomor where id = ?").param(naskah.baris(n).nomorId()).query(String.class).single())
            .isEqualTo("Salah nama petugas");
        assertThat(dokumenTawqi(n).status).isEqualTo("REVOKED");
        assertThat(dokumenTawqi(n).alasanCabut).isEqualTo("Salah nama petugas");
        assertThat(naskah.baris(n).status()).isEqualTo("dicabut");
        assertThat(kueri.detail(k).bukti()).singleElement().satisfies(x -> assertThat(x.keadaan()).isEqualTo("dicabut"));
        assertThat(terpenuhi(k)).doesNotContain("berita_acara");
    }

    @Test
    void tg50TidakDitarik() {
        UUID k = rtm();
        UUID n = ajukanBa(k);
        ditolak("naskah_menunggu_tidak_ditarik", () -> naskah.tarik(n));
    }

    @Test
    void tg51NaskahUntukPemerintah() {
        UUID k = layanan.daftarkan(daftar("lpm", "asesmen_lapangan", "Asesmen lapangan", "2027-01-15", null));
        UUID b = layanan.lampirkanBerkas(k, "berita_acara", pdf("ba-asesor.pdf", PDF), true,
            new LayananKegiatan.Isi(t("2027-01-15"), "12/BA/LAM/I/2027", "Asesor LAM; Fajar Contoh", "Asesmen lapangan prodi SI"),
            null);
        assertThat(kueri.bukti(b).orElseThrow().keadaan()).isEqualTo("final");
        assertThat(TawqiUji.dokumen()).isEmpty();
        assertThat(db.sql("select count(*) from nomor").query(Integer.class).single()).isZero();
    }

    // --- Follow-ups (ACT-40 to ACT-43)

    /** A controlled document put into force by a set number, as the reference of a closed follow-up. */
    String dokumenTerkendali() {
        UUID pelaku = Pelaku.wajib();
        sebagai("wati");
        UUID nomor = register.alokasi(new LayananRegister.Permintaan("SK", "KET", "KP", null, t("2027-01-11"),
            "Pengesahan SOP layanan akademik", null, null, false));
        register.lampirkan(nomor, "sk-sop.pdf", PDF);
        agenda.dokumenBaru("SOP", "KP", "Layanan Akademik", nomor);
        UUID id = db.sql("select id from dokumen_terkendali where judul = 'Layanan Akademik'").query(UUID.class).single();
        Pelaku.tetapkan(pelaku);
        return "dokumen:" + id;
    }

    @Test
    void tg55Tg56Tg59Tg60TindakLanjut() {
        UUID k = rtm();
        pada("2027-01-21");
        UUID a = layanan.catatTindakLanjut(k, "Revisi SOP layanan akademik", h.id("wk1"), t("2027-03-31"));
        UUID b = layanan.catatTindakLanjut(k, "Survei kepuasan dosen", h.id("kepala_lpm"), t("2027-02-28"));
        assertThat(kueri.detail(k).tindakLanjut()).hasSize(2);
        assertThat(kueri.tindakLanjutMilik(akun("budi"), false, null).isi()).extracting(KueriKegiatan.TindakLanjut::id).containsExactly(a);
        assertThat(kueri.tindakLanjutMilik(akun("fajar"), false, null).isi()).extracting(KueriKegiatan.TindakLanjut::id).containsExactly(b);
        assertThat(kueri.laporan(h.id("lpm"), t("2027-01-01"), t("2027-01-31")).tanpaTindakLanjut()).isEmpty();

        String dok = dokumenTerkendali();
        sebagai("budi");
        ditolak("tindak_lanjut_rujukan_wajib", () -> layanan.tutupTindakLanjut(a, "SOP direvisi", " "));   // TG-60
        layanan.tutupTindakLanjut(a, "SOP direvisi", dok);
        KueriKegiatan.TindakLanjut x = kueri.tindakLanjut(a);
        assertThat(x.status()).isEqualTo("selesai");
        assertThat(x.ditutupDengan()).isEqualTo(dok);
        assertThat(x.catatanTutup()).isEqualTo("SOP direvisi");
        sebagai("eko");
        ditolak("bukan_pemilik_tindak_lanjut", () -> layanan.tutupTindakLanjut(b, "Selesai", dok));

        // TG-59
        sebagai("budi");
        ditolak("tindak_lanjut_alasan_buka", () -> layanan.bukaTindakLanjut(a, ""));
        layanan.bukaTindakLanjut(a, "SOP belum disahkan");
        assertThat(kueri.riwayatTindakLanjut(a)).extracting(KueriKegiatan.Riwayat::aksi).containsExactly("tutup", "buka");
        assertThat(kueri.tindakLanjut(a).status()).isEqualTo("terbuka");
    }

    @Test
    void tg57PemilikBerganti() {
        UUID k = rtm();
        UUID a = layanan.catatTindakLanjut(k, "Revisi SOP layanan akademik", h.id("wk1"), t("2027-03-31"));
        impor("Wakil Ketua I baru", "2027-03-01",
            new ItemPerubahan.Akhiri(h.id("wk1"), h.id("budi")),
            new ItemPerubahan.Angkat(h.id("wk1"), h.id("eko"), "definitif", null));
        pada("2027-03-01");
        assertThat(kueri.tindakLanjutMilik(akun("eko"), false, null).isi()).extracting(KueriKegiatan.TindakLanjut::id).containsExactly(a);
        sebagai("budi");
        ditolak("bukan_pemilik_tindak_lanjut", () -> layanan.tutupTindakLanjut(a, "Selesai", "kegiatan:" + k));
        sebagai("eko");
        layanan.tutupTindakLanjut(a, "Selesai", "kegiatan:" + k);
        assertThat(kueri.tindakLanjut(a).status()).isEqualTo("selesai");
    }

    @Test
    void tg58LewatTenggat() {
        UUID k = rtm();
        UUID b = layanan.catatTindakLanjut(k, "Survei kepuasan dosen", h.id("kepala_lpm"), t("2027-02-28"));
        pada("2027-03-01");
        pemeriksa.periksa();
        pemeriksa.periksa();
        assertThat(rujukanPemberitahuan("fajar")).containsOnlyOnce("tindak_lanjut:" + b);
        assertThat(kueri.laporan(h.id("lpm"), t("2027-01-01"), t("2027-01-31")).lewatTenggat())
            .extracting(KueriKegiatan.TindakLanjut::id).containsExactly(b);
    }

    // --- Readers (ACT-51, R3)

    @Test
    void tg65Tg66Tg67Pembaca() {
        UUID k = rtm();
        LocalDate t = t("2027-01-11");
        assertThat(kueri.bolehBacaBukti(k, akun("eko"), t)).isFalse();
        assertThat(kueri.bolehBacaBukti(k, akun("budi"), t)).isTrue();
        assertThat(kueri.bolehBacaBukti(k, akun("fajar"), t)).isTrue();
        sebagai("joko");
        UUID lab = layanan.daftarkan(daftar("lab", "rapat", "Rapat laboratorium", "2027-01-15", null));
        assertThat(kueri.bolehBacaBukti(lab, akun("joko"), t)).isTrue();
        sebagai("budi");
        UUID si = layanan.daftarkan(daftar("si", "rapat", "Rapat prodi", "2027-01-15", null));
        assertThat(kueri.bolehBacaBukti(si, akun("lina"), t)).isTrue();
        assertThat(kueri.bolehBacaBukti(lab, akun("lina"), t)).isFalse();
        // Joko is an official of the LPM, which carries quality assurance for the institution (ORG-09e).
        assertThat(kueri.bolehBacaBukti(si, akun("joko"), t)).isTrue();
    }

    // --- Reports and references (ACT-50, ACT-53)

    @Test
    void tg71Cari() {
        UUID k = rtmTigaArtefak();
        KueriKegiatan.Kriteria c = new KueriKegiatan.Kriteria("rtm", h.id("lpm"), false, t("2027-01-01"), t("2027-12-31"),
            "lengkap", null, null);
        assertThat(kueri.cari(c)).isEmpty();
        finalDok(k, "berita_acara", "berita-acara.pdf");
        assertThat(kueri.cari(c)).extracting(KueriKegiatan.Ringkas::id).containsExactly(k);
    }

    @Test
    void tg72Rujukan() {
        UUID k = rtm();
        UUID b = layanan.lampirkanBerkas(k, "notulen", pdf("n.pdf", PDF), false, null, null);
        UUID tl = layanan.catatTindakLanjut(k, "Survei kepuasan dosen", h.id("kepala_lpm"), t("2027-02-28"));
        assertThat(kueri.status("kegiatan:" + k).judul()).isEqualTo("Rapat Tinjauan Manajemen 2027");
        assertThat(kueri.status("kegiatan:" + k).keadaan()).isEqualTo("belum_lengkap");
        assertThat(kueri.status("bukti:" + b).keadaan()).isEqualTo("draf");
        assertThat(kueri.status("tindak_lanjut:" + tl).keadaan()).isEqualTo("terbuka");
        UUID sk = keputusanDitetapkan("Tim Auditor Mutu Internal");
        assertThat(kueri.status("keputusan:" + sk).keadaan()).isEqualTo("berlaku");
        assertThatThrownBy(() -> kueri.status("kegiatan:" + UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> kueri.status("entah:" + UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
    }
}
