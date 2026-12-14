package id.ac.tazkia.tatakelola.keputusan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.bersama.AkunSistem;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.register.LayananAgenda;
import id.ac.tazkia.tatakelola.register.LayananRegister;
import id.ac.tazkia.tatakelola.register.Nomor;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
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
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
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
 * The Decrees scenarios TK-01 to TK-89 (docs/modules/04-decrees/test-scenarios.md), against the
 * services and the stand-in Tawqi, on the fabricated history and the sample code lists, with Wati
 * Contoh as the administrator of organization data and the clock at 11 January 2027 09:00 Jakarta.
 * Webhooks go over HTTP to the running application, through its own security chain.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class SkenarioKeputusanTest {

    @org.springframework.beans.factory.annotation.Autowired
    HakAkses hak;

    static final byte[] PDF = "%PDF-1.4\n% pindaian contoh\n".getBytes(StandardCharsets.US_ASCII);

    @LocalServerPort
    int port;
    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah imporSejarah;
    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananKeputusan layanan;
    @Autowired
    KueriKeputusan kueri;
    @Autowired
    LayananTelaah telaah;
    @Autowired
    ImporKeputusan impor;
    @Autowired
    LayananRegister register;
    @Autowired
    LayananAgenda agenda;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;
    @Autowired
    AkunSistem akunSistem;

    ImporSejarah.Hasil h;
    UUID wati;
    PersetujuanUji uji;

    @BeforeEach
    void mulai() {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        wati = uji.akun(h.id("wati"));
        Pelaku.tetapkan(wati);
        TawqiUji.kosongkan();
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Budi Contoh", "budi@contoh.invalid", true);
        TawqiUji.posisi("wk2", "Wakil Ketua II", "Sari Contoh", "sari@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", "Sari Contoh", "sari@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.ti", "Koordinator Program Studi TI", "Dedi Contoh", "dedi@contoh.invalid", true);
        TawqiUji.posisi("lpm", "Kepala LPM", "Fajar Contoh, M.Kom.", "fajar@contoh.invalid", true);
        TawqiUji.posisi("sekprodi.si", "Sekretaris Program Studi SI", "Lina Contoh, S.Kom.", "lina@contoh.invalid", true);
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
        TawqiUji.kosongkan();
    }

    @Autowired
    id.ac.tazkia.tatakelola.beranda.DaftarTugas beranda;

    /** What the person's home page lists (Module 12, TB-20 to TB-25). */
    List<String> tugasBeranda(String ref, Peran... peran) {
        // The example history has problems of its own (Module 16, TM-04); their line is not about this module.
        return beranda.untuk(uji.pengguna(h.id(ref), peran)).stream().filter(x -> !x.tautan().startsWith("/masalah"))
            .map(x -> x.judul() + " | " + x.sisa()).toList();
    }

    // --- Helpers

    static InputStream sumber(String jalur) {
        InputStream in = SkenarioKeputusanTest.class.getResourceAsStream(jalur);
        if (in == null) {
            throw new UncheckedIOException(new IOException("Tidak ada " + jalur));
        }
        return in;
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    /** A refusal by a database rule, read as the services read it. */
    static void ditolakDb(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(org.springframework.dao.DataAccessException.class,
            e -> assertThat(PerubahanDitolak.dari(e).getAturan()).isEqualTo(aturan));
    }

    static LocalDate t(String iso) {
        return LocalDate.parse(iso);
    }

    /** TK-01: a decree of the Ketua, all parts filled, readers all employees. */
    UUID draf(String tentang, String berlaku) {
        UUID id = layanan.buatDraf(new LayananKeputusan.Draf("KET", "KP", tentang, "Kota Contoh", t(berlaku), null));
        layanan.simpanBagian(id, "menimbang", bagian("bahwa laboratorium komputer memerlukan koordinator",
            "bahwa koordinator ditunjuk dengan keputusan Ketua", "bahwa berdasarkan pertimbangan tersebut perlu ditetapkan keputusan"));
        layanan.simpanBagian(id, "mengingat", bagian("Undang-Undang Nomor 12 Tahun 2012 tentang Pendidikan Tinggi",
            "Statuta STMIK Contoh"));
        layanan.simpanDiktum(id, List.of("Menunjuk Joko Contoh sebagai Koordinator Laboratorium Komputer.",
            "Koordinator bertanggung jawab kepada Wakil Ketua I.", "Keputusan ini berlaku sejak tanggal ditetapkan."));
        layanan.simpanBagian(id, "tembusan", bagian("Wakil Ketua I", "Kepala Bagian SDM", "Arsip"));
        layanan.tambahPembaca(id, new LayananKeputusan.Pembaca("semua_pegawai", null));
        return id;
    }

    UUID draf(String tentang) {
        return draf(tentang, "2027-01-11");
    }

    static List<LayananKeputusan.Bagian> bagian(String... teks) {
        return java.util.Arrays.stream(teks).map(x -> new LayananKeputusan.Bagian(x, null)).toList();
    }

    int kirim(TawqiUji.Webhook w) {
        return kirim(w.isi(), w.tanda(), w.kiriman());
    }

    int kirim(String isi, String tanda, String kiriman) {
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tawqi/webhook"))
                .header("Content-Type", "application/json").header("X-Tawqi-Signature", tanda)
                .header("X-Tawqi-Delivery", kiriman).header("X-Tawqi-Event", "SIGNED")
                .POST(HttpRequest.BodyPublishers.ofString(isi)).build();
            return HttpClient.newHttpClient().send(r, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    TawqiUji.Dokumen dokumenTawqi(UUID keputusan) {
        String ref = "tatakelola:keputusan:" + keputusan + ":";
        return TawqiUji.dokumen().stream().filter(d -> d.referensi.startsWith(ref))
            .reduce((a, b) -> b).orElseThrow();
    }

    /** Submits, signs in the stand-in Tawqi, and delivers the webhook. */
    UUID tetapkan(UUID id) {
        assertThat(layanan.ajukan(id, "Uji tanpa telaah").terkirim()).isTrue();
        assertThat(kirim(TawqiUji.tandatangani(dokumenTawqi(id)))).isEqualTo(200);
        assertThat(layanan.baris(id).status()).isEqualTo("ditetapkan");
        return id;
    }

    Nomor nomor(UUID keputusan) {
        return register.nomor(db.sql("select id from nomor where rujukan_dokumen = ? order by urut desc limit 1")
            .param("keputusan:" + keputusan).query(UUID.class).single());
    }

    Pengguna pengguna(String ref) {
        UUID orang = h.id(ref);
        return new Pengguna(uji.akun(orang), orang, ref, ref + "@contoh.invalid", Set.of(), Set.of());
    }

    Pengguna admin() {
        return new Pengguna(wati, h.id("wati"), "Wati Contoh", "wati@contoh.invalid", Set.of(Peran.ADMIN_ORGANISASI),
            hak.izin(Set.of(Peran.ADMIN_ORGANISASI)));
    }

    static String teksPdf(byte[] pdf) {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(d);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    UUID impor(String judul, String tanggal, ItemPerubahan... item) {
        return perubahan.berlakukanLangsung(new Perubahan(null, judul, t(tanggal), "hari", "bukti_lain", "Dokumen uji",
            "impor"), List.of(item));
    }

    /** A draft change set on the approval route, attached to the decree. */
    UUID bawaPerubahan(UUID keputusan, String judul, String tanggal, ItemPerubahan... item) {
        UUID p = perubahan.buatDraf(new Perubahan(null, judul, t(tanggal), "hari", "sk", "Keputusan yang sedang disusun",
            "persetujuan"));
        for (ItemPerubahan i : item) {
            perubahan.tambahItem(p, i);
        }
        layanan.tautkanPerubahan(keputusan, p);
        return p;
    }

    void putuskanSebagai(String ref, UUID perubahanId, String keputusan, String catatan, String rujukan) {
        Pengguna p = pengguna(ref);
        Pelaku.sebagai(p.akunId(), () -> {
            persetujuan.putuskan(perubahanId, keputusan, catatan, rujukan, p);
            return null;
        });
    }

    /** TK-20's route: the Wakil Ketua II proposes, the Ketua decides; the Ketua's signature on the decree is the decision. */
    void rutePerpustakaan() {
        impor("Rute pengangkatan Kepala Perpustakaan", "2027-01-01",
            new ItemPerubahan.TetapkanRute(List.of("angkat", "akhiri"), h.id("kabag_perpus"), h.id("wk2"), null, h.id("ketua")));
    }

    /** TK-20: a decree carrying the change of Kepala Perpustakaan, approved by Sari, waiting for Rina. */
    record Perpus(UUID keputusan, UUID perubahan) {
    }

    Perpus perpustakaan(String pembacaJenis, UUID pembaca) {
        rutePerpustakaan();
        UUID k = layanan.buatDraf(new LayananKeputusan.Draf("KET", "KP", "Pengangkatan Kepala Perpustakaan", "Kota Contoh",
            t("2027-01-15"), null));
        layanan.simpanDiktum(k, List.of("Mengangkat Nina Contoh sebagai Kepala Perpustakaan."));
        layanan.tambahPembaca(k, new LayananKeputusan.Pembaca(pembacaJenis, pembaca));
        UUID p = bawaPerubahan(k, "Pengangkatan Kepala Perpustakaan", "2027-01-15",
            new ItemPerubahan.Akhiri(h.id("kabag_perpus"), h.id("joko")),
            new ItemPerubahan.Angkat(h.id("kabag_perpus"), h.id("nina"), "definitif", t("2031-01-31")));
        persetujuan.ajukan(p);
        putuskanSebagai("sari", p, "setuju", null, null);
        return new Perpus(k, p);
    }

    List<UUID> pemegang(String jabatan, String tanggal) {
        return db.sql("select orang_id from pelaksana_jabatan(?, ?)").params(h.id(jabatan), t(tanggal))
            .query(UUID.class).list();
    }

    boolean berlaku(UUID keputusan, String tanggal) {
        return db.sql("select ? in (select keputusan_berlaku(?::date))").params(keputusan, t(tanggal))
            .query(Boolean.class).single();
    }

    // --- Drafting

    @Test
    void tk01DrafDanPratinjau() {
        UUID id = draf("Penunjukan Koordinator Laboratorium Komputer");
        LayananKeputusan.Baris k = layanan.baris(id);
        assertThat(k.status()).isEqualTo("draf");
        assertThat(k.nomorId()).isNull();
        assertThat(k.tanggalDitetapkan()).isNull();
        String teks = teksPdf(layanan.pratinjau(id));
        // The draft mark is drawn rotated; its letters come out one per line.
        assertThat(teks.replaceAll("\\s", "")).contains("DRAF");
        assertThat(teks).contains("Institut Contoh", "KESATU", "KEDUA", "KETIGA",
            "PENUNJUKAN KOORDINATOR LABORATORIUM KOMPUTER", "Rina Contoh, M.Kom.");
        assertThat(kueri.detail(id).diktum()).extracting(KueriKeputusan.DiktumTampil::label)
            .containsExactly("KESATU", "KEDUA", "KETIGA");
    }

    @Test
    void tk02UrutanDiktum() {
        UUID id = draf("Penunjukan Koordinator Laboratorium Komputer");
        layanan.simpanDiktum(id, List.of("Keputusan ini berlaku sejak tanggal ditetapkan.",
            "Menunjuk Joko Contoh sebagai Koordinator Laboratorium Komputer.",
            "Koordinator bertanggung jawab kepada Wakil Ketua I."));
        List<KueriKeputusan.DiktumTampil> d = kueri.detail(id).diktum();
        assertThat(d.getFirst().label()).isEqualTo("KESATU");
        assertThat(d.getFirst().teks()).startsWith("Keputusan ini berlaku");
        assertThat(d).extracting(KueriKeputusan.DiktumTampil::label).doesNotHaveDuplicates();
        ditolak("keputusan_bukan_draf", () -> {
            tetapkan(id);
            layanan.simpanDiktum(id, List.of("Diubah sesudah ditetapkan."));
        });
    }

    @Test
    void tk03TanpaPembacaDanSenatTanpaKodeTawqi() {
        UUID id = layanan.buatDraf(new LayananKeputusan.Draf("KET", "KP", "Tanpa pembaca", "Kota Contoh", t("2027-01-11"), null));
        layanan.simpanDiktum(id, List.of("Satu diktum."));
        ditolak("pembaca_wajib", () -> layanan.ajukan(id, "Uji tanpa telaah"));
        UUID senat = layanan.buatDraf(new LayananKeputusan.Draf("SEN", "AK", "Pertimbangan Senat", "Kota Contoh",
            t("2027-01-11"), null));
        layanan.simpanDiktum(senat, List.of("Satu diktum."));
        layanan.tambahPembaca(senat, new LayananKeputusan.Pembaca("semua_pegawai", null));
        ditolak("penerbit_tanpa_kode_tawqi", () -> layanan.ajukan(senat, "Uji tanpa telaah"));
        assertThat(db.sql("select count(*) from nomor").query(Integer.class).single()).isZero();
        ditolak("tanggal_berlaku_wajib", () -> layanan.buatDraf(
            new LayananKeputusan.Draf("KET", "KP", "Tanpa tanggal", "Kota Contoh", null, null)));
        ditolak("diktum_wajib", () -> {
            UUID x = layanan.buatDraf(new LayananKeputusan.Draf("KET", "KP", "Tanpa diktum", "Kota Contoh", t("2027-01-11"), null));
            layanan.tambahPembaca(x, new LayananKeputusan.Pembaca("semua_pegawai", null));
            layanan.ajukan(x, "Uji tanpa telaah");
        });
    }

    // --- Setting and signing

    @Test
    void tk10Ajukan() {
        UUID id = draf("Penunjukan Koordinator Laboratorium Komputer");
        LayananKeputusan.Kiriman k = layanan.ajukan(id, "Uji tanpa telaah");
        assertThat(k.terkirim()).isTrue();
        assertThat(k.nomor()).isEqualTo("001/SK-KET/KP/STMIK-TZK/2027");
        assertThat(tugasBeranda("rina")).containsExactly("Tanda tangani: Keputusan 001/SK-KET/KP/STMIK-TZK/2027 tentang Penunjukan"
            + " Koordinator Laboratorium Komputer | Menunggu tindakan");
        assertThat(tugasBeranda("budi")).isEmpty();
        LayananKeputusan.Baris b = layanan.baris(id);
        assertThat(b.status()).isEqualTo("menunggu_tanda_tangan");
        assertThat(b.tanggalDitetapkan()).isEqualTo(t("2027-01-11"));
        assertThat(b.penandatanganNama()).isEqualTo("Rina Contoh, M.Kom.");
        assertThat(b.penandatanganSebutan()).isEqualTo("Ketua");
        assertThat(nomor(id).status()).isEqualTo("dicadangkan");
        TawqiUji.Dokumen d = TawqiUji.satuDokumen();
        assertThat(d.kodeJabatan()).isEqualTo("ketua");
        assertThat(d.referensi).isEqualTo("tatakelola:keputusan:" + id + ":1");
        assertThat(d.metadata.get("workflow").asString()).isEqualTo("SINGLE");
        assertThat(teksPdf(d.pdf)).contains("001/SK-KET/KP/STMIK-TZK/2027", "NIP T-RINA");
        assertThat(teksPdf(d.pdf).replaceAll("\\s", "")).doesNotContain("DRAF");
        int halaman;
        try (PDDocument pdf = Loader.loadPDF(d.pdf)) {
            halaman = pdf.getNumberOfPages();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        var kotak = d.kotak();
        assertThat(kotak.get("page").asInt()).isBetween(1, halaman);
        assertThat(kotak.get("x").asDouble()).isGreaterThan(0);
        assertThat(kotak.get("y").asDouble()).isGreaterThan(0);
        assertThat(kotak.get("x").asDouble() + kotak.get("width").asDouble()).isLessThan(595.3);
        assertThat(kotak.get("y").asDouble() + kotak.get("height").asDouble()).isLessThan(841.9);
        ditolak("keputusan_tanpa_berkas", () -> layanan.berkas(id));
    }

    @Test
    void tk11Ditandatangani() {
        UUID id = tetapkan(draf("Penunjukan Koordinator Laboratorium Komputer"));
        TawqiUji.Dokumen d = TawqiUji.satuDokumen();
        assertThat(layanan.berkas(id)).isEqualTo(d.ditandatangani);
        Nomor n = nomor(id);
        assertThat(n.status()).isEqualTo("ditetapkan");
        assertThat(register.berkas(n.id())).isEqualTo(d.ditandatangani);
        assertThat(berlaku(id, "2027-01-11")).isTrue();
        ditolak("keputusan_bukan_draf", () -> layanan.simpanDiktum(id, List.of("Lain")));
        ditolak("keputusan_bukan_draf", () -> layanan.simpanBagian(id, "menimbang", List.of()));
    }

    @Test
    void tk12KirimanGandaDanTandaSalah() {
        UUID id = draf("Penunjukan Koordinator Laboratorium Komputer");
        layanan.ajukan(id, "Uji tanpa telaah");
        TawqiUji.Webhook w = TawqiUji.tandatangani(TawqiUji.satuDokumen());
        assertThat(kirim(w)).isEqualTo(200);
        assertThat(kirim(w)).isEqualTo(200);
        assertThat(db.sql("select count(*) from jejak where aksi = 'keputusan_ditetapkan'").query(Integer.class).single())
            .isEqualTo(1);

        UUID lain = draf("Keputusan kedua");
        layanan.ajukan(lain, "Uji tanpa telaah");
        TawqiUji.Webhook w2 = TawqiUji.tandatangani(dokumenTawqi(lain));
        assertThat(kirim(w2.isi(), "sha256=" + "0".repeat(64), "palsu-1")).isEqualTo(401);
        assertThat(kirim(w2.isi(), "tanpa-awalan", "palsu-2")).isEqualTo(401);
        assertThat(layanan.baris(lain).status()).isEqualTo("menunggu_tanda_tangan");
        assertThat(db.sql("select count(*) from kiriman_tawqi where id like 'palsu%'").query(Integer.class).single()).isZero();
    }

    @Test
    void tk13DitolakPenandatangan() {
        UUID id = draf("Penunjukan Koordinator Laboratorium Komputer");
        layanan.ajukan(id, "Uji tanpa telaah");
        UUID nomorPertama = layanan.baris(id).nomorId();
        assertThat(kirim(TawqiUji.tolak(TawqiUji.satuDokumen(), "SIGNER_REJECTED", "Tanggal salah"))).isEqualTo(200);
        Nomor n = register.nomor(nomorPertama);
        assertThat(n.status()).isEqualTo("batal");
        assertThat(n.alasanBatal()).contains("Tanggal salah");
        LayananKeputusan.Baris b = layanan.baris(id);
        assertThat(b.status()).isEqualTo("draf");
        assertThat(b.alasanKembali()).isEqualTo("Tanggal salah");
        assertThat(tugasBeranda("wati", Peran.ADMIN_ORGANISASI))
            .containsExactly("Perbaiki keputusan: Penunjukan Koordinator Laboratorium Komputer | Menunggu tindakan");
        assertThat(tugasBeranda("wati")).isEmpty();
        assertThat(tugasBeranda("rina")).isEmpty();
        assertThat(layanan.ajukan(id, "Uji tanpa telaah").nomor()).isEqualTo("002/SK-KET/KP/STMIK-TZK/2027");
        assertThat(dokumenTawqi(id).referensi).endsWith(":2");
    }

    @Test
    void tk14MasaJabatanBerakhir() {
        UUID id = draf("Penunjukan Koordinator Laboratorium Komputer");
        layanan.ajukan(id, "Uji tanpa telaah");
        String nomor = layanan.baris(id).nomorTeks();
        impor("Ketua berhenti; Plt Ketua", "2027-01-11",
            new ItemPerubahan.Akhiri(h.id("ketua"), h.id("rina")),
            new ItemPerubahan.Angkat(h.id("ketua"), h.id("budi"), "plt", null));
        TawqiUji.posisi("ketua", "Ketua", "Dr. Budi Contoh, M.Kom.", "budi@contoh.invalid", true);
        assertThat(kirim(TawqiUji.tolak(TawqiUji.satuDokumen(), "HOLDER_ENDED", "Pemegang jabatan berakhir"))).isEqualTo(200);
        LayananKeputusan.Baris b = layanan.baris(id);
        assertThat(b.status()).isEqualTo("menunggu_tanda_tangan");
        assertThat(b.nomorTeks()).isEqualTo(nomor);
        assertThat(b.penandatanganNama()).isEqualTo("Dr. Budi Contoh, M.Kom.");
        assertThat(b.penandatanganSebutan()).isEqualTo("Plt. Ketua");
        TawqiUji.Dokumen baru = dokumenTawqi(id);
        assertThat(baru.referensi).endsWith(":2");
        assertThat(teksPdf(baru.pdf)).contains(nomor, "Budi Contoh");
        assertThat(nomor(id).status()).isEqualTo("dicadangkan");
    }

    @Test
    void tk15TawqiTidakTersediaKirimUlangDanTarik() {
        UUID id = draf("Penunjukan Koordinator Laboratorium Komputer");
        TawqiUji.gagalkanAjukan(1);
        LayananKeputusan.Kiriman k = layanan.ajukan(id, "Uji tanpa telaah");
        assertThat(k.terkirim()).isFalse();
        assertThat(k.galat()).contains("503");
        assertThat(nomor(id).status()).isEqualTo("dicadangkan");
        assertThat(kueri.detail(id).pengajuan()).extracting(KueriKeputusan.Pengajuan::status).containsExactly("gagal_kirim");
        assertThat(tugasBeranda("wati", Peran.ADMIN_ORGANISASI)).containsExactly("Kirim ulang 001/SK-KET/KP/STMIK-TZK/2027 | Menunggu tindakan");
        assertThat(layanan.kirimUlang(id).terkirim()).isTrue();
        assertThat(TawqiUji.satuDokumen().referensi).endsWith(":1");
        ditolak("tidak_ada_kiriman_gagal", () -> layanan.kirimUlang(id));

        UUID lain = draf("Keputusan yang ditarik");
        TawqiUji.gagalkanAjukan(1);
        layanan.ajukan(lain, "Uji tanpa telaah");
        UUID nomorLain = layanan.baris(lain).nomorId();
        layanan.tarik(lain);
        assertThat(register.nomor(nomorLain).status()).isEqualTo("batal");
        assertThat(register.nomor(nomorLain).alasanBatal()).isEqualTo("pengiriman ke Tawqi gagal");
        assertThat(layanan.baris(lain).status()).isEqualTo("draf");
    }

    @Test
    void tk16PemeriksaanBerkala() {
        UUID id = draf("Penunjukan Koordinator Laboratorium Komputer");
        layanan.ajukan(id, "Uji tanpa telaah");
        TawqiUji.tandatangani(TawqiUji.satuDokumen());
        Pelaku.sebagai(akunSistem.tawqi(), () -> {
            layanan.periksaTertunda();
            return null;
        });
        assertThat(layanan.baris(id).status()).isEqualTo("menunggu_tanda_tangan");
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 31));
        Pelaku.sebagai(akunSistem.tawqi(), () -> {
            layanan.periksaTertunda();
            return null;
        });
        assertThat(layanan.baris(id).status()).isEqualTo("ditetapkan");
        assertThat(layanan.berkas(id)).isEqualTo(TawqiUji.satuDokumen().ditandatangani);
    }

    @Test
    void tk17TawqiBelumSiap() {
        UUID id = draf("Penunjukan Koordinator Laboratorium Komputer");
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", false);
        ditolak("tawqi_belum_aktivasi", () -> layanan.ajukan(id, "Uji tanpa telaah"));
        TawqiUji.posisi("ketua", "Ketua", null, null, false);
        ditolak("tawqi_tanpa_pemegang", () -> layanan.ajukan(id, "Uji tanpa telaah"));
        TawqiUji.posisi("ketua", "Ketua", "Budi Contoh", "budi@contoh.invalid", true);
        ditolak("tawqi_pemegang_beda", () -> layanan.ajukan(id, "Uji tanpa telaah"));
        assertThat(db.sql("select count(*) from nomor").query(Integer.class).single()).isZero();
        assertThat(layanan.baris(id).status()).isEqualTo("draf");
    }

    @Test
    void tk18PlhDanPlt() {
        JamUji.pada(LocalDateTime.of(2027, 1, 18, 8, 0));
        impor("Ketua bertugas ke luar kota; Plh Ketua", "2027-01-18",
            new ItemPerubahan.CatatKetidakhadiran(h.id("ketua"), h.id("rina"), t("2027-01-22")),
            new ItemPerubahan.Angkat(h.id("ketua"), h.id("budi"), "plh", t("2027-01-22")));
        JamUji.pada(LocalDateTime.of(2027, 1, 20, 9, 0));
        UUID id = draf("Keputusan saat Ketua tidak hadir", "2027-01-20");
        assertThatThrownBy(() -> layanan.ajukan(id, "Uji tanpa telaah")).isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
            assertThat(e.getAturan()).isEqualTo("plh_tidak_menandatangani_keputusan");
            assertThat(e.getMessage()).contains("Rina Contoh", "2027-01-22");
        });
        JamUji.pada(LocalDateTime.of(2027, 2, 1, 9, 0));
        impor("Ketua berhenti; Plt Ketua", "2027-02-01",
            new ItemPerubahan.Akhiri(h.id("ketua"), h.id("rina")),
            new ItemPerubahan.Angkat(h.id("ketua"), h.id("budi"), "plt", null));
        TawqiUji.posisi("ketua", "Ketua", "Dr. Budi Contoh, M.Kom.", "budi@contoh.invalid", true);
        layanan.ubahDraf(id, new LayananKeputusan.Draf("KET", "KP", "Keputusan oleh Plt Ketua", "Kota Contoh",
            t("2027-02-01"), null));
        assertThat(layanan.ajukan(id, "Uji tanpa telaah").terkirim()).isTrue();
        assertThat(layanan.baris(id).penandatanganNama()).isEqualTo("Dr. Budi Contoh, M.Kom.");
        assertThat(layanan.baris(id).penandatanganSebutan()).isEqualTo("Plt. Ketua");
    }

    // --- Decisions as data

    @Test
    void tk19LampiranSatuNaskah() throws IOException {
        UUID id = draf("Penunjukan Koordinator Laboratorium Komputer");
        PDRectangle mendatar = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
        layanan.tambahLampiran(id, "Jadwal", "jadwal.pdf", PdfUji.halaman(mendatar, 0, "jadwal satu", "jadwal dua"));
        for (int putar : new int[] {90, 180, 270}) {
            layanan.tambahLampiran(id, "Denah " + putar, "denah.pdf", PdfUji.halaman(PDRectangle.A4, putar, "denah " + putar));
        }
        ditolak("lampiran_terkunci", () -> layanan.tambahLampiran(id, "x", "kunci.pdf", PdfUji.terkunci()));
        ditolak("lampiran_formulir", () -> layanan.tambahLampiran(id, "x", "formulir.pdf", PdfUji.formulir()));
        ditolak("lampiran_tidak_terbaca", () -> layanan.tambahLampiran(id, "x", "rusak.pdf",
            "%PDF-1.4\n% rusak\n".getBytes(StandardCharsets.US_ASCII)));
        ditolak("berkas_bukan_pdf", () -> layanan.tambahLampiran(id, "x", "daftar.docx", new byte[] {'P', 'K', 3, 4}));
        assertThat(teksPdf(layanan.pratinjau(id))).contains("jadwal dua", "Lampiran 1 Keputusan");

        layanan.ajukan(id, "Uji tanpa telaah");
        TawqiUji.Dokumen d = TawqiUji.satuDokumen();
        periksaGabungan(d, "Rina Contoh, M.Kom.");
        impor("Ketua berhenti; Plt Ketua", "2027-01-11",
            new ItemPerubahan.Akhiri(h.id("ketua"), h.id("rina")),
            new ItemPerubahan.Angkat(h.id("ketua"), h.id("budi"), "plt", null));
        TawqiUji.posisi("ketua", "Ketua", "Dr. Budi Contoh, M.Kom.", "budi@contoh.invalid", true);
        kirim(TawqiUji.tolak(d, "HOLDER_ENDED", "Pemegang jabatan berakhir"));
        periksaGabungan(dokumenTawqi(id), "Dr. Budi Contoh, M.Kom.");
    }

    /** The decree first with its signature box, then five attachment pages, each naming the decree upright on top. */
    void periksaGabungan(TawqiUji.Dokumen d, String penanda) throws IOException {
        try (PDDocument pdf = Loader.loadPDF(d.pdf)) {
            int awal = pdf.getNumberOfPages() - 5;
            assertThat(d.kotak().get("page").asInt()).isBetween(1, awal);
            List<String> isi = List.of("jadwal satu", "jadwal dua", "denah 90", "denah 180", "denah 270");
            List<String> pita = List.of("Lampiran 1", "Lampiran 1", "Lampiran 2", "Lampiran 3", "Lampiran 4");
            PDFTextStripper teks = new PDFTextStripper();
            teks.setEndPage(awal);
            assertThat(teks.getText(pdf)).contains(penanda, "Denah 270").doesNotContain("jadwal satu");
            for (int i = 0; i < 5; i++) {
                teks.setStartPage(awal + i + 1);
                teks.setEndPage(awal + i + 1);
                // The test's own text lies sideways on a rotated page; its letters come out on several lines.
                assertThat(teks.getText(pdf).replaceAll("\\s", "")).contains(isi.get(i).replace(" ", ""));
                assertThat(teks.getText(pdf)).contains(pita.get(i) + " Keputusan Ketua Institut Contoh Nomor "
                    + "001/SK-KET/KP/STMIK-TZK/2027 tanggal 11 Januari 2027, halaman " + (i == 1 ? 2 : 1) + " dari " + (i < 2 ? 2 : 1));
            }
            // The landscape page keeps its width and grows by the strip only.
            assertThat(pdf.getPage(awal).getMediaBox().getWidth()).isEqualTo(PDRectangle.A4.getHeight());
            assertThat(pdf.getPage(awal).getMediaBox().getHeight()).isEqualTo(PDRectangle.A4.getWidth() + 20);
        }
    }

    /** Above Tawqi's limit the decree is refused and takes no number (DEC-18). */
    @Test
    void tk19TerlaluBesar() {
        UUID id = draf("Penunjukan Koordinator Laboratorium Komputer");
        byte[] acak = new byte[11 * 1024 * 1024];
        new java.util.Random(1).nextBytes(acak);
        layanan.tambahLampiran(id, "Besar 1", "besar.pdf", PdfUji.denganData(acak));
        acak[0]++;
        layanan.tambahLampiran(id, "Besar 2", "besar.pdf", PdfUji.denganData(acak));
        ditolak("naskah_terlalu_besar", () -> layanan.ajukan(id, "Uji tanpa telaah"));
        assertThat(layanan.baris(id).nomorId()).isNull();
        assertThat(db.sql("select count(*) from nomor where perihal like 'Penunjukan Koordinator%'").query(Integer.class)
            .single()).isZero();
        assertThat(TawqiUji.dokumen()).isEmpty();
    }

    @Test
    void tk20PerubahanBerlakuSetelahDitandatangani() {
        Perpus x = perpustakaan("semua_pegawai", null);
        assertThat(persetujuan.siapDitandatangani(x.perubahan())).isTrue();
        assertThat(persetujuan.tugas(pengguna("rina"))).isEmpty();
        ditolak("langkah_lewat_tanda_tangan", () -> putuskanSebagai("rina", x.perubahan(), "setuju", null, null));
        assertThat(pemegang("kabag_perpus", "2027-01-15")).containsExactly(h.id("joko"));
        tetapkan(x.keputusan());
        assertThat(perubahan.status(x.perubahan())).isEqualTo("diberlakukan");
        assertThat(pemegang("kabag_perpus", "2027-01-15")).containsExactly(h.id("nina"));
        assertThat(pemegang("kabag_perpus", "2027-01-14")).containsExactly(h.id("joko"));
        LayananPersetujuan.LangkahTercatat akhir = persetujuan.langkah(x.perubahan()).getLast();
        assertThat(akhir.keputusan()).isEqualTo("setuju");
        assertThat(akhir.rujukan()).isEqualTo(TawqiUji.satuDokumen().kode);
        assertThat(db.sql("select keputusan_id from perubahan where id = ?").param(x.perubahan()).query(UUID.class).single())
            .isEqualTo(x.keputusan());
        assertThat(perubahan.baca(x.perubahan()).jenisDasar()).isEqualTo("sk");
    }

    @Test
    void tk21PenandatanganMenolak() {
        Perpus x = perpustakaan("semua_pegawai", null);
        layanan.ajukan(x.keputusan(), "Uji tanpa telaah");
        kirim(TawqiUji.tolak(TawqiUji.satuDokumen(), "SIGNER_REJECTED", "Ejaan nama salah"));
        assertThat(perubahan.status(x.perubahan())).isEqualTo("draf");
        assertThat(persetujuan.langkah(x.perubahan()).getLast().catatan()).isEqualTo("Ejaan nama salah");
        assertThat(pemegang("kabag_perpus", "2027-01-15")).containsExactly(h.id("joko"));
        assertThat(layanan.baris(x.keputusan()).status()).isEqualTo("draf");
        persetujuan.ajukan(x.perubahan());
        assertThat(persetujuan.langkah(x.perubahan())).extracting(LayananPersetujuan.LangkahTercatat::putaran).contains(2);
    }

    @Test
    void tk22PutusanYayasanLaluTandaTangan() {
        UUID k = layanan.buatDraf(new LayananKeputusan.Draf("KET", "KP", "Pengangkatan Wakil Ketua I", "Kota Contoh",
            t("2027-02-01"), null));
        layanan.simpanDiktum(k, List.of("Mengangkat Agus Contoh sebagai Wakil Ketua I."));
        layanan.tambahPembaca(k, new LayananKeputusan.Pembaca("semua_pegawai", null));
        UUID p = bawaPerubahan(k, "Pengangkatan Wakil Ketua I", "2027-02-01",
            new ItemPerubahan.Akhiri(h.id("wk1"), h.id("budi")),
            new ItemPerubahan.Angkat(h.id("wk1"), h.id("agus"), "definitif", t("2031-01-31")));
        persetujuan.ajukan(p);
        ditolak("perubahan_belum_disetujui", () -> layanan.ajukan(k, "Uji tanpa telaah"));
        putuskanSebagai("rina", p, "setuju", null, null);
        putuskanSebagai("gita", p, "setuju", null, "Pertimbangan Senat uji");
        persetujuan.putuskan(p, "setuju", null, "Surat Yayasan uji", admin());
        assertThat(perubahan.status(p)).isEqualTo("disetujui");
        assertThat(pemegang("wk1", "2027-02-01")).containsExactly(h.id("budi"));
        tetapkan(k);
        assertThat(perubahan.status(p)).isEqualTo("diberlakukan");
        assertThat(pemegang("wk1", "2027-02-01")).containsExactly(h.id("agus"));
        assertThat(pemegang("wk1", "2027-01-31")).containsExactly(h.id("budi"));
    }

    @Test
    void tk23PerubahanMasihDalamRute() {
        rutePerpustakaan();
        UUID k = layanan.buatDraf(new LayananKeputusan.Draf("KET", "KP", "Pengangkatan Kepala Perpustakaan", "Kota Contoh",
            t("2027-01-15"), null));
        layanan.simpanDiktum(k, List.of("Mengangkat Nina Contoh."));
        layanan.tambahPembaca(k, new LayananKeputusan.Pembaca("semua_pegawai", null));
        UUID p = bawaPerubahan(k, "Pengangkatan Kepala Perpustakaan", "2027-01-15",
            new ItemPerubahan.Akhiri(h.id("kabag_perpus"), h.id("joko")));
        ditolak("perubahan_belum_disetujui", () -> layanan.ajukan(k, "Uji tanpa telaah"));
        persetujuan.ajukan(p);
        ditolak("perubahan_belum_disetujui", () -> layanan.ajukan(k, "Uji tanpa telaah"));
        ditolak("tanggal_berlaku_beda", () -> layanan.ubahDraf(k, new LayananKeputusan.Draf("KET", "KP",
            "Pengangkatan Kepala Perpustakaan", "Kota Contoh", t("2027-01-20"), null)));
    }

    @Test
    void tk24DokumenTerkendali() {
        UUID k = draf("Penetapan SOP Audit Mutu Internal");
        layanan.tambahDokumen(k, null, "SOP", "PM", "SOP Audit Mutu Internal");
        tetapkan(k);
        LayananAgenda.Dokumen d = agenda.dokumen().stream().filter(x -> x.judul().equals("SOP Audit Mutu Internal"))
            .findFirst().orElseThrow();
        assertThat(d.kode()).isEqualTo("SOP-PM-01");
        assertThat(d.rev()).isZero();
        assertThat(d.nomorTerakhir()).isEqualTo(layanan.baris(k).nomorTeks());
        UUID revisi = draf("Revisi SOP Audit Mutu Internal");
        layanan.tambahDokumen(revisi, d.id(), null, null, null);
        tetapkan(revisi);
        assertThat(agenda.riwayatRevisi(d.id())).extracting(LayananAgenda.Revisi::rev).containsExactly(0, 1);
    }

    // --- Amendment, revocation, validity

    @Test
    void tk30Pencabutan() {
        UUID a = tetapkan(draf("Keputusan A"));
        String dokumenA = dokumenTawqi(a).id;
        UUID b = draf("Pencabutan Keputusan A", "2027-02-01");
        layanan.tambahRelasi(b, a, "mencabut", null);
        tetapkan(b);
        assertThat(berlaku(a, "2027-01-31")).isTrue();
        assertThat(berlaku(a, "2027-02-01")).isFalse();
        assertThat(kueri.detail(a).masuk()).extracting(KueriKeputusan.Relasi::keputusanId, KueriKeputusan.Relasi::jenis)
            .containsExactly(org.assertj.core.groups.Tuple.tuple(b, "mencabut"));
        TawqiUji.Dokumen d = TawqiUji.dokumen().stream().filter(x -> x.id.equals(dokumenA)).findFirst().orElseThrow();
        assertThat(d.status).isEqualTo("REVOKED");
        assertThat(d.alasanCabut).contains(layanan.baris(b).nomorTeks());
    }

    @Test
    void tk31PerubahanDiktum() {
        UUID a = tetapkan(draf("Keputusan A"));
        UUID c = draf("Perubahan Keputusan A");
        layanan.tambahRelasi(c, a, "mengubah", 2);
        tetapkan(c);
        assertThat(berlaku(a, "2027-01-11")).isTrue();
        KueriKeputusan.DiktumTampil kedua = kueri.detail(a).diktum().get(1);
        assertThat(kedua.label()).isEqualTo("KEDUA");
        assertThat(kedua.disentuh()).extracting(KueriKeputusan.Relasi::keputusanId).containsExactly(c);
        assertThat(kueri.detail(a).diktum().get(0).disentuh()).isEmpty();
    }

    @Test
    void tk32DasarHukumTidakBerlaku() {
        UUID a = tetapkan(draf("Keputusan A"));
        UUID b = draf("Pencabutan Keputusan A");
        layanan.tambahRelasi(b, a, "mencabut", null);
        tetapkan(b);
        UUID c = tetapkan(draf("Keputusan C"));
        UUID x = draf("Keputusan yang mengutip");
        layanan.simpanBagian(x, "mengingat", List.of(new LayananKeputusan.Bagian("Keputusan A", a),
            new LayananKeputusan.Bagian("Keputusan C", c), new LayananKeputusan.Bagian("Statuta", null)));
        KueriKeputusan.Detail d = kueri.detail(x);
        assertThat(d.dasarTidakBerlaku()).extracting(KueriKeputusan.BagianTampil::merujuk).containsExactly(a);
        assertThat(d.bagian("mengingat")).filteredOn(m -> c.equals(m.merujuk()))
            .extracting(KueriKeputusan.BagianTampil::merujukBerlaku).containsExactly(true);
    }

    @Test
    void tk33PeringatanBerakhir() {
        UUID id = layanan.buatDraf(new LayananKeputusan.Draf("KET", "KP", "Panitia sementara", "Kota Contoh",
            t("2027-01-01"), t("2027-01-31")));
        layanan.simpanDiktum(id, List.of("Membentuk panitia sementara."));
        layanan.tambahPembaca(id, new LayananKeputusan.Pembaca("semua_pegawai", null));
        tetapkan(id);
        JamUji.pada(LocalDateTime.of(2027, 1, 16, 9, 0));
        assertThat(kueri.peringatan()).extracting(KueriKeputusan.Peringatan::keputusanId).doesNotContain(id);
        JamUji.pada(LocalDateTime.of(2027, 1, 17, 9, 0));
        assertThat(tugasBeranda("wati", Peran.ADMIN_ORGANISASI)).singleElement().asString().endsWith("14 hari lagi");
        assertThat(kueri.peringatan()).extracting(KueriKeputusan.Peringatan::keputusanId).contains(id);
        JamUji.pada(LocalDateTime.of(2027, 2, 1, 9, 0));
        assertThat(berlaku(id, "2027-02-01")).isFalse();
    }

    @Test
    void tk34FaktaTanpaKeputusanBerlaku() {
        Perpus x = perpustakaan("semua_pegawai", null);
        tetapkan(x.keputusan());
        UUID b = draf("Pencabutan pengangkatan Kepala Perpustakaan", "2027-01-20");
        layanan.tambahRelasi(b, x.keputusan(), "mencabut", null);
        tetapkan(b);
        JamUji.pada(LocalDateTime.of(2027, 1, 20, 9, 0));
        assertThat(kueri.dasarGugur()).extracting(KueriKeputusan.DasarGugur::jenis, KueriKeputusan.DasarGugur::keputusanId)
            .contains(org.assertj.core.groups.Tuple.tuple("pemegang_jabatan", x.keputusan()));
        assertThat(pemegang("kabag_perpus", "2027-01-20")).containsExactly(h.id("nina"));
    }

    @Test
    void tk35RelasiTidakSah() {
        UUID a = draf("Keputusan A");
        ditolak("relasi_bukan_diri", () -> layanan.tambahRelasi(a, a, "mengubah", null));
        UUID kemudian = layanan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Tazkia Cendekia",
            "020/SK/YTC/II/2027", t("2027-02-01"), t("2027-01-11"), t("2027-02-01"), null, "Keputusan bertanggal kemudian",
            null, List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf", PDF));
        ditolak("relasi_ke_keputusan_belum_ditetapkan", () -> layanan.tambahRelasi(a, kemudian, "mengubah", 1));
        UUID draf = draf("Draf lain");
        ditolak("relasi_ke_keputusan_belum_ditetapkan", () -> layanan.tambahRelasi(a, draf, "mencabut", null));
    }

    // --- Readers

    @Test
    void tk40Pembaca() {
        Perpus x = perpustakaan("jabatan", h.id("kps_si"));
        tetapkan(x.keputusan());
        UUID k = x.keputusan();
        assertThat(kueri.bolehBaca(pengguna("sari"), k)).as("Plt jabatan pembaca").isTrue();
        assertThat(kueri.bolehBaca(pengguna("joko"), k)).as("disebut dalam perubahan").isTrue();
        assertThat(kueri.bolehBaca(pengguna("nina"), k)).as("disebut dalam perubahan").isTrue();
        assertThat(kueri.bolehBaca(pengguna("rina"), k)).as("penanda tangan").isTrue();
        assertThat(kueri.bolehBaca(admin(), k)).isTrue();
        Pengguna eko = pengguna("eko");
        assertThat(kueri.bolehBaca(eko, k)).isFalse();
        assertThat(kueri.daftar(eko, null, false)).extracting(KueriKeputusan.Ringkasan::id).doesNotContain(k);
        assertThat(kueri.daftar(eko, "Perpustakaan", false)).isEmpty();
        assertThat(kueri.daftar(pengguna("sari"), "perpustakaan", false)).extracting(KueriKeputusan.Ringkasan::id)
            .containsExactly(k);
        assertThat(kueri.daftar(pengguna("sari"), "perpustakaan", true)).as("belum berlaku sampai 15 Januari").isEmpty();
        UUID drafLain = draf("Draf yang belum diajukan");
        assertThat(kueri.bolehBaca(eko, drafLain)).as("draf hanya untuk administrator").isFalse();
    }

    @Test
    void tk41PembacaUnit() {
        UUID k = layanan.buatDraf(new LayananKeputusan.Draf("KET", "AK", "Kurikulum Sistem Informasi", "Kota Contoh",
            t("2027-01-11"), null));
        layanan.simpanDiktum(k, List.of("Menetapkan kurikulum."));
        layanan.tambahPembaca(k, new LayananKeputusan.Pembaca("unit", h.id("si")));
        tetapkan(k);
        assertThat(kueri.bolehBaca(pengguna("sari"), k)).isTrue();
        assertThat(kueri.bolehBaca(pengguna("dedi"), k)).isFalse();
        JamUji.pada(LocalDateTime.of(2027, 3, 1, 8, 0));
        impor("Koordinator Program Studi SI definitif", "2027-03-01",
            new ItemPerubahan.Akhiri(h.id("kps_si"), h.id("sari")),
            new ItemPerubahan.Angkat(h.id("kps_si"), h.id("dedi"), "definitif", t("2031-02-28")));
        assertThat(kueri.bolehBaca(pengguna("dedi"), k)).isTrue();
        assertThat(kueri.bolehBaca(pengguna("sari"), k)).isFalse();
    }

    @Test
    void tk42PembacaDiperluas() {
        Perpus x = perpustakaan("jabatan", h.id("kps_si"));
        tetapkan(x.keputusan());
        UUID k = x.keputusan();
        Pengguna eko = pengguna("eko");
        assertThat(kueri.bolehBaca(eko, k)).isFalse();
        ditolak("alasan_pembaca_wajib", () -> layanan.perlebarPembaca(k,
            new LayananKeputusan.Pembaca("semua_pegawai", null), " "));
        layanan.perlebarPembaca(k, new LayananKeputusan.Pembaca("semua_pegawai", null), "Diumumkan pada rapat dosen");
        assertThat(kueri.bolehBaca(eko, k)).isTrue();
        KueriKeputusan.PembacaTampil baru = kueri.detail(k).pembaca().getLast();
        assertThat(baru.alasan()).isEqualTo("Diumumkan pada rapat dosen");
        assertThat(baru.oleh()).isEqualTo("Wati Contoh");
        ditolak("keputusan_bukan_draf", () -> layanan.hapusPembaca(k, baru.id()));
    }

    // --- External decrees and the archive

    @Test
    void tk50KeputusanYayasan() {
        UUID rudi = UUID.randomUUID();
        UUID sekretaris = UUID.randomUUID();
        UUID p = perubahan.buatDraf(new Perubahan(null, "Sekretaris Yayasan", t("2027-01-05"), "hari", "sk",
            "Keputusan Yayasan", "catat_saja"));
        perubahan.tambahItem(p, new ItemPerubahan.CatatOrang(rudi, "eksternal", "Rudi Contoh", "rudi@contoh.invalid",
            "000-0000-0000", null, null, null, "S.H."));
        perubahan.tambahItem(p, new ItemPerubahan.DirikanJabatan(sekretaris, h.id("ytc"), "SEKRETARIS-YTC",
            "Sekretaris Yayasan Tazkia Cendekia", h.id("ketua_ytc"), null, null));
        perubahan.tambahItem(p, new ItemPerubahan.Angkat(sekretaris, rudi, "definitif", t("2031-01-04")));
        ditolak("pembaca_wajib", () -> layanan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Tazkia Cendekia",
            "012/SK/YTC/I/2027", t("2027-01-05"), t("2027-01-11"), t("2027-01-05"), null, "Pengangkatan Sekretaris Yayasan",
            p, List.of(), "sk-ytc.pdf", PDF)));
        UUID k = layanan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Tazkia Cendekia", "012/SK/YTC/I/2027",
            t("2027-01-05"), t("2027-01-11"), t("2027-01-05"), null, "Pengangkatan Sekretaris Yayasan", p,
            List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk-ytc.pdf", PDF));
        LayananKeputusan.Baris b = layanan.baris(k);
        assertThat(b.status()).isEqualTo("dicatat");
        assertThat(b.agenda()).isEqualTo("M-2027-001");
        assertThat(layanan.berkas(k)).isEqualTo(PDF);
        assertThat(perubahan.status(p)).isEqualTo("diberlakukan");
        assertThat(db.sql("select keputusan_id from perubahan where id = ?").param(p).query(UUID.class).single()).isEqualTo(k);
        assertThat(db.sql("select orang_id from pelaksana_jabatan(?, ?)").params(sekretaris, t("2027-01-11"))
            .query(UUID.class).list()).containsExactly(rudi);
        ditolak("keputusan_bukan_terbitan", () -> layanan.ajukan(k, "Uji tanpa telaah"));
    }

    byte[] zip(String yaml, String... pindaian) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            z.putNextEntry(new ZipEntry("arsip/arsip.yaml"));
            z.write(yaml.getBytes(StandardCharsets.UTF_8));
            for (String p : pindaian) {
                z.putNextEntry(new ZipEntry("arsip/" + p));
                z.write(PDF);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    String yamlArsip() {
        try (InputStream in = sumber("/keputusan/arsip-keputusan.yaml")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void tk51ImporArsip() {
        imporRegister.impor(sumber("/keputusan/nomor-arsip.yaml"));
        ImporKeputusan.Hasil hasil = impor.impor(new ByteArrayInputStream(zip(yamlArsip(), "sk-003-2024.pdf",
            "sk-021-2024.pdf", "sk-007-2026.pdf")));
        assertThat(hasil.keputusan()).isEqualTo(3);
        assertThat(hasil.relasi()).isEqualTo(1);
        List<LayananKeputusan.Baris> semua = db.sql("select id from keputusan order by tanggal_ditetapkan").query(UUID.class)
            .list().stream().map(layanan::baris).toList();
        assertThat(semua).allSatisfy(b -> {
            assertThat(b.asal()).isEqualTo("arsip");
            assertThat(b.status()).isEqualTo("dicatat");
        });
        assertThat(db.sql("""
                select a.tanggal from keputusan k join nomor_arsip a on a.id = k.nomor_arsip_id
                where k.nomor_teks = '003/SK-KET/STMIK-TZK/II/2024'""").query(LocalDate.class).single())
            .isEqualTo(t("2024-02-05"));
        UUID pertama = semua.get(0).id();
        assertThat(berlaku(pertama, "2024-06-01")).isTrue();
        assertThat(berlaku(pertama, "2024-09-02")).isFalse();
        KueriKeputusan.Detail d2026 = kueri.detail(semua.get(2).id());
        assertThat(d2026.diktum()).extracting(KueriKeputusan.DiktumTampil::label).containsExactly("KESATU", "KEDUA");
        assertThat(d2026.bagian("menimbang")).hasSize(2);
    }

    @Test
    void tk52TautanKeArsip() {
        imporRegister.impor(sumber("/keputusan/nomor-arsip.yaml"));
        impor.impor(new ByteArrayInputStream(zip(yamlArsip(), "sk-003-2024.pdf", "sk-021-2024.pdf", "sk-007-2026.pdf")));
        UUID benar = perubahan.berlakukanLangsung(new Perubahan(null, "Kepala Laboratorium 2024", t("2024-02-05"), "hari",
            "sk", "SK Ketua Nomor 003/SK-KET/STMIK-TZK/II/2024", "impor"),
            List.of(new ItemPerubahan.UbahGelar(h.id("joko"), null, "S.Kom.")));
        UUID salah = perubahan.berlakukanLangsung(new Perubahan(null, "Kalender akademik 2024", t("2024-02-12"), "hari",
            "sk", "Disebut dalam SK 003/SK-KET/STMIK-TZK/II/2024 tanggal 12 Februari", "impor"),
            List.of(new ItemPerubahan.UbahGelar(h.id("eko"), null, "M.T.")));
        assertThat(impor.calon()).extracting(ImporKeputusan.Calon::perubahanId).contains(benar, salah);
        UUID k = impor.calon().getFirst().keputusanId();
        impor.tolak(salah, k);
        impor.konfirmasi(benar, k);
        assertThat(db.sql("select keputusan_id from perubahan where id = ?").param(benar).query(UUID.class).single())
            .isEqualTo(k);
        assertThat(db.sql("select keputusan_id from perubahan where id = ?").param(salah).query(UUID.class).optional())
            .isEmpty();
        assertThat(perubahan.baca(salah).keteranganDasar()).contains("12 Februari");
        assertThat(impor.calon()).isEmpty();
        ditolak("tautan_bukan_calon", () -> impor.konfirmasi(salah, k));
    }

    @Test
    void tk53PindaianTidakAda() {
        imporRegister.impor(sumber("/keputusan/nomor-arsip.yaml"));
        assertThatThrownBy(() -> impor.impor(new ByteArrayInputStream(zip(yamlArsip(), "sk-003-2024.pdf", "sk-021-2024.pdf"))))
            .isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
                assertThat(e.getAturan()).isEqualTo("arsip_pindaian_tidak_ada");
                assertThat(e.getMessage()).contains("sk-007-2026.pdf");
            });
        assertThat(db.sql("select count(*) from keputusan").query(Integer.class).single()).isZero();
        ditolak("arsip_nomor_tidak_cocok", () -> impor.impor(new ByteArrayInputStream(zip(
            yamlArsip().replace("007/SK-KET/STMIK-TZK/III/2026", "099/SK-KET/STMIK-TZK/III/2026"),
            "sk-003-2024.pdf", "sk-021-2024.pdf", "sk-007-2026.pdf"))));
        assertThat(db.sql("select count(*) from keputusan").query(Integer.class).single()).isZero();
        ditolak("arsip_satu_yaml", () -> impor.impor(new ByteArrayInputStream(zip(yamlArsip(), "lain.yaml"))));
    }

    // --- Reconciling and per person

    @Test
    void tk60Rekonsiliasi() {
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Eko Contoh", "eko@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", null, null, false);
        TawqiUji.posisi("kaprodi.ti", "Koordinator Program Studi TI", "Dedi Contoh", "dedi@contoh.invalid", false);
        TawqiUji.posisi("bendahara", "Bendahara", "Tono Contoh", "tono@contoh.invalid", true);
        List<KueriKeputusan.Selisih> s = kueri.rekonsiliasi();
        assertThat(s).extracting(KueriKeputusan.Selisih::kasus, KueriKeputusan.Selisih::kode).containsExactly(
            org.assertj.core.groups.Tuple.tuple("beda", "wk1"),
            org.assertj.core.groups.Tuple.tuple("belum_diangkat", "kaprodi.si"),
            org.assertj.core.groups.Tuple.tuple("belum_aktivasi", "kaprodi.ti"),
            org.assertj.core.groups.Tuple.tuple("kode_tidak_cocok", "bendahara"));
        assertThat(s.getFirst().diSini()).isEqualTo("Budi Contoh");
        assertThat(s.getFirst().diTawqi()).isEqualTo("Eko Contoh");
        TawqiUji.hapusPosisi("wk2");
        assertThat(kueri.rekonsiliasi()).extracting(KueriKeputusan.Selisih::kode).contains("wk2");
    }

    @Test
    void tk61PenugasanPerOrang() {
        Perpus x = perpustakaan("jabatan", h.id("kps_si"));
        tetapkan(x.keputusan());
        List<KueriKeputusan.Penugasan> olehWati = kueri.penugasan(admin(), h.id("nina"));
        assertThat(olehWati).singleElement().satisfies(p -> {
            assertThat(p.jenis()).isEqualTo("angkat");
            assertThat(p.nomor()).isEqualTo(layanan.baris(x.keputusan()).nomorTeks());
            assertThat(p.mulai()).isEqualTo(t("2027-01-15"));
            assertThat(p.sampai()).isEqualTo(t("2031-01-31"));
            assertThat(p.jabatan()).isEqualTo("Kepala Perpustakaan");
        });
        assertThat(kueri.penugasan(pengguna("eko"), h.id("nina"))).isEmpty();
        assertThat(kueri.penugasan(pengguna("nina"), h.id("joko"))).extracting(KueriKeputusan.Penugasan::jenis)
            .containsExactly("akhiri");
    }

    // --- Drafting by units and review

    /** A complete draft of the SI study program by Lina, with its reviewers. */
    UUID drafUnit(String tentang, String... penelaah) {
        return sebagai("lina", () -> {
            UUID id = layanan.buatDrafUnit(new LayananKeputusan.Draf("KET", "KP", tentang, "Kota Contoh", t("2027-01-11"), null),
                h.id("si"));
            layanan.simpanDiktum(id, List.of("Memberlakukan pedoman praktikum."));
            layanan.tambahPembaca(id, new LayananKeputusan.Pembaca("semua_pegawai", null));
            for (String j : penelaah) {
                telaah.tambahPenelaah(id, "telaah", h.id(j));
            }
            return id;
        });
    }

    <T> T sebagai(String ref, java.util.function.Supplier<T> kerja) {
        return Pelaku.sebagai(uji.akun(h.id(ref)), kerja);
    }

    void kirimTelaah(String ref, UUID id) {
        sebagai(ref, () -> {
            telaah.kirim(id);
            return null;
        });
    }

    /** Decides the step of the position in the latest round, whether or not it is open. */
    void telaahSebagai(String ref, UUID id, String jabatan, String hasil, String catatan, String rujukan) {
        UUID langkah = db.sql("select id from telaah_keputusan where keputusan_id = ? and jabatan_id = ? order by putaran desc limit 1")
            .params(id, h.id(jabatan)).query(UUID.class).single();
        sebagai(ref, () -> {
            telaah.putuskan(id, langkah, hasil, catatan, rujukan, pengguna(ref));
            return null;
        });
    }

    String status(UUID id) {
        return layanan.baris(id).status();
    }

    int pemberitahuan(String ref, UUID id) {
        return db.sql("select count(*) from pemberitahuan where orang_id = ? and rujukan = ?").params(h.id(ref), "keputusan:" + id)
            .query(Integer.class).single();
    }

    @Test
    void tk80UnitMenyusun() {
        UUID id = drafUnit("Pedoman Praktikum");
        assertThat(kueri.bolehSusun(pengguna("lina"), id)).isTrue();
        assertThat(kueri.detail(id).unitPenyusun()).isEqualTo("Sistem Informasi");
        assertThat(kueri.unitPenyusun(pengguna("lina"))).extracting(KueriKeputusan.Unit::id).contains(h.id("si")).doesNotContain(h.id("lpm"));
        assertThat(kueri.unitPenyusun(pengguna("eko"))).isEmpty();
        assertThat(kueri.bolehBaca(pengguna("eko"), id)).isFalse();
        assertThat(kueri.daftar(pengguna("eko"), null, false)).isEmpty();
        assertThat(kueri.daftar(pengguna("lina"), null, true)).extracting(KueriKeputusan.Ringkasan::id).containsExactly(id);
        // A draft of no unit is the administrator's alone.
        UUID milikAdmin = draf("Draf administrator");
        assertThat(kueri.bolehSusun(pengguna("lina"), milikAdmin)).isFalse();
        assertThat(kueri.bolehBaca(pengguna("lina"), milikAdmin)).isFalse();
    }

    @Test
    void tk81Sampai82TelaahLaluPertimbanganLaluTandaTangan() {
        UUID id = drafUnit("Pedoman Praktikum", "wk1", "kepala_lpm");
        sebagai("lina", () -> {
            telaah.tambahPenelaah(id, "pertimbangan", h.id("ketua_senat"));
            return null;
        });
        kirimTelaah("lina", id);
        assertThat(status(id)).isEqualTo("ditelaah");
        assertThat(tugasBeranda("budi")).containsExactly("Telaah keputusan: Pedoman Praktikum | Menunggu tindakan");
        assertThat(tugasBeranda("fajar")).containsExactly("Telaah keputusan: Pedoman Praktikum | Menunggu tindakan");
        assertThat(tugasBeranda("gita")).isEmpty();
        assertThat(pemberitahuan("budi", id)).isEqualTo(1);
        assertThat(pemberitahuan("gita", id)).isZero();
        ditolak("keputusan_bukan_draf", () -> layanan.simpanDiktum(id, List.of("Diubah selama ditelaah.")));
        ditolak("keputusan_bukan_draf", () -> layanan.tambahPembaca(id, new LayananKeputusan.Pembaca("orang", h.id("eko"))));
        ditolak("keputusan_bukan_draf", () -> telaah.tambahPenelaah(id, "telaah", h.id("wk2")));
        ditolak("telaah_belum_selesai", () -> layanan.ajukan(id, null));

        telaahSebagai("budi", id, "wk1", "setuju", null, null);
        assertThat(tugasBeranda("budi")).isEmpty();
        ditolak("telaah_tidak_menunggu", () -> telaahSebagai("gita", id, "ketua_senat", "setuju", null, "Notulen 1/2027"));
        telaahSebagai("fajar", id, "kepala_lpm", "setuju", "Sudah sesuai standar", null);
        assertThat(tugasBeranda("gita")).containsExactly("Catat pertimbangan keputusan: Pedoman Praktikum | Menunggu tindakan");
        assertThat(pemberitahuan("gita", id)).isEqualTo(1);
        ditolak("telaah_pertimbangan_berujukan", () -> telaahSebagai("gita", id, "ketua_senat", "setuju", null, " "));
        assertThat(status(id)).isEqualTo("ditelaah");
        telaahSebagai("gita", id, "ketua_senat", "setuju", null, "Notulen Senat 1/2027");
        assertThat(status(id)).isEqualTo("disetujui");
        assertThat(tugasBeranda("wati", Peran.ADMIN_ORGANISASI)).contains("Tetapkan keputusan: Pedoman Praktikum | Menunggu tindakan");
        assertThat(kueri.detail(id).telaah()).extracting(KueriKeputusan.Telaah::nama)
            .containsExactlyInAnyOrder("Budi Contoh", "Fajar Contoh", "Gita Contoh");

        ditolak("telaah_sudah_selesai", () -> layanan.ajukan(id, "Mendesak"));
        assertThat(layanan.ajukan(id, null).terkirim()).isTrue();
        assertThat(kirim(TawqiUji.tandatangani(dokumenTawqi(id)))).isEqualTo(200);
        assertThat(status(id)).isEqualTo("ditetapkan");
        assertThat(layanan.baris(id).alasanTanpaTelaah()).isNull();
    }

    @Test
    void tk83DikembalikanLaluPutaranBaru() {
        UUID id = drafUnit("Pedoman Praktikum", "wk1", "kepala_lpm");
        kirimTelaah("lina", id);
        telaahSebagai("budi", id, "wk1", "setuju", null, null);
        telaahSebagai("fajar", id, "kepala_lpm", "kembalikan", "Diktum belum menyebut masa berlaku", null);
        LayananKeputusan.Baris k = layanan.baris(id);
        assertThat(k.status()).isEqualTo("draf");
        assertThat(k.alasanKembali()).isEqualTo("Diktum belum menyebut masa berlaku");
        assertThat(k.dikembalikanOleh()).startsWith("Fajar Contoh, Kepala Lembaga Penjaminan Mutu");
        assertThat(tugasBeranda("lina")).containsExactly("Perbaiki keputusan: Pedoman Praktikum | Menunggu tindakan");
        assertThat(tugasBeranda("wati", Peran.ADMIN_ORGANISASI)).noneMatch(x -> x.contains("Pedoman Praktikum"));

        sebagai("lina", () -> {
            layanan.simpanDiktum(id, List.of("Memberlakukan pedoman praktikum sampai 31 Agustus 2028."));
            return null;
        });
        kirimTelaah("lina", id);
        assertThat(layanan.baris(id).alasanKembali()).isNull();
        telaahSebagai("fajar", id, "kepala_lpm", "setuju", null, null);
        assertThat(status(id)).isEqualTo("ditelaah");
        telaahSebagai("budi", id, "wk1", "setuju", null, null);
        assertThat(status(id)).isEqualTo("disetujui");
        assertThat(kueri.detail(id).telaah()).extracting(KueriKeputusan.Telaah::putaran).containsExactly(2, 2, 1, 1);
        assertThat(db.sql("select kapasitas || ':' || aksi from jejak where objek_id = ? and aksi like '%telaah' order by waktu, id")
            .param(id).query(String.class).list()).containsExactly("penyusun:kirim_telaah", "jabatan:setujui_telaah",
            "jabatan:kembalikan_telaah", "penyusun:kirim_telaah", "jabatan:setujui_telaah", "jabatan:setujui_telaah");
    }

    @Test
    void tk84PutusanTidakSah() {
        UUID id = drafUnit("Pedoman Praktikum", "wk1", "kepala_lpm");
        kirimTelaah("lina", id);
        ditolak("telaah_kembali_bercatatan", () -> telaahSebagai("budi", id, "wk1", "kembalikan", "", null));
        ditolak("telaah_hasil_sah", () -> telaahSebagai("budi", id, "wk1", "tolak", "x", null));
        ditolak("bukan_penelaah", () -> telaahSebagai("eko", id, "wk1", "setuju", null, null));
        ditolak("bukan_penelaah", () -> telaahSebagai("budi", id, "kepala_lpm", "setuju", null, null));
        telaahSebagai("budi", id, "wk1", "setuju", null, null);
        ditolak("telaah_tidak_menunggu", () -> telaahSebagai("budi", id, "wk1", "kembalikan", "Berubah pikiran", null));
    }

    @Test
    void tk85PenelaahTidakSah() {
        UUID tanpa = drafUnit("Tanpa penelaah");
        ditolak("penelaah_wajib", () -> kirimTelaah("lina", tanpa));
        UUID sendiri = drafUnit("Menelaah sendiri", "sekprodi_si");
        ditolak("penelaah_pengirim", () -> kirimTelaah("lina", sendiri));
        impor("Sekretaris LPM berhenti", "2027-01-10", new ItemPerubahan.Akhiri(h.id("sekretaris_lpm"), h.id("dewi")));
        UUID kosong = drafUnit("Jabatan kosong", "wk1", "sekretaris_lpm");
        ditolak("penelaah_tanpa_pejabat", () -> kirimTelaah("lina", kosong));
        assertThat(status(kosong)).isEqualTo("draf");
        assertThat(kueri.detail(kosong).telaah()).isEmpty();
        ditolak("penelaah_unik", () -> telaah.tambahPenelaah(kosong, "pertimbangan", h.id("wk1")));
        ditolak("penelaah_jabatan_wajib", () -> telaah.tambahPenelaah(kosong, "telaah", null));
        telaah.hapusPenelaah(kosong, kueri.detail(kosong).penelaah().stream()
            .filter(x -> x.jabatan().startsWith("Sekretaris")).findFirst().orElseThrow().id());
        kirimTelaah("lina", kosong);
        assertThat(status(kosong)).isEqualTo("ditelaah");

        // The sender takes over the reviewing position afterwards: still not their step to decide.
        impor("Lina menjabat Plh Wakil Ketua I", "2027-01-11",
            new ItemPerubahan.CatatKetidakhadiran(h.id("wk1"), h.id("budi"), t("2027-01-20")),
            new ItemPerubahan.Angkat(h.id("wk1"), h.id("lina"), "plh", t("2027-01-20")));
        ditolak("pengirim_tidak_menelaah", () -> telaahSebagai("lina", kosong, "wk1", "setuju", null, null));
        assertThat(tugasBeranda("lina")).noneMatch(x -> x.startsWith("Telaah"));
    }

    @Test
    void tk86TanpaTelaah() {
        UUID unit = drafUnit("Pedoman Praktikum", "wk1");
        ditolak("telaah_wajib", () -> layanan.ajukan(unit, "Mendesak"));
        UUID admin = draf("Penunjukan Koordinator");
        ditolak("alasan_tanpa_telaah_wajib", () -> layanan.ajukan(admin, " "));
        assertThat(nomorDialokasikan()).isZero();
        assertThat(layanan.ajukan(admin, "Penunjukan rutin").terkirim()).isTrue();
        assertThat(layanan.baris(admin).alasanTanpaTelaah()).isEqualTo("Penunjukan rutin");
        assertThat(db.sql("select uraian from jejak where aksi = 'ajukan_keputusan'").query(String.class).single())
            .endsWith("Tanpa telaah: Penunjukan rutin");
    }

    int nomorDialokasikan() {
        return db.sql("select count(*) from nomor where rujukan_dokumen like 'keputusan:%'").query(Integer.class).single();
    }

    @Test
    void tk87DibukaKembali() {
        UUID id = drafUnit("Pedoman Praktikum", "wk1");
        ditolak("keputusan_tidak_ditelaah", () -> telaah.buka(id, "Belum dikirim"));
        kirimTelaah("lina", id);
        ditolak("alasan_wajib", () -> telaah.buka(id, " "));
        sebagai("lina", () -> {
            telaah.buka(id, "Salah lampiran");
            return null;
        });
        assertThat(status(id)).isEqualTo("draf");
        assertThat(layanan.baris(id).dikembalikanOleh()).isEqualTo("Lina Contoh");
        assertThat(tugasBeranda("budi")).isEmpty();
        kirimTelaah("lina", id);
        telaahSebagai("budi", id, "wk1", "setuju", null, null);
        int sebelum = pemberitahuan("lina", id);
        telaah.buka(id, "Penerbitnya keliru");
        assertThat(layanan.baris(id).dikembalikanOleh()).isEqualTo("Wati Contoh");
        assertThat(pemberitahuan("lina", id)).isEqualTo(sebelum + 1);
        ditolak("telaah_wajib", () -> layanan.ajukan(id, null));
    }

    @Test
    void tk88DitolakPenandaTanganDitelaahLagi() {
        UUID id = drafUnit("Pedoman Praktikum", "wk1");
        kirimTelaah("lina", id);
        telaahSebagai("budi", id, "wk1", "setuju", null, null);
        layanan.ajukan(id, null);
        kirim(TawqiUji.tolak(dokumenTawqi(id), "SIGNER_REJECTED", "Tanggal salah"));
        assertThat(status(id)).isEqualTo("draf");
        assertThat(layanan.baris(id).dikembalikanOleh()).isEqualTo("penanda tangan");
        assertThat(tugasBeranda("lina")).containsExactly("Perbaiki keputusan: Pedoman Praktikum | Menunggu tindakan");
        ditolak("telaah_wajib", () -> layanan.ajukan(id, null));
        kirimTelaah("lina", id);
        telaahSebagai("budi", id, "wk1", "setuju", null, null);
        assertThat(layanan.ajukan(id, null).nomor()).startsWith("002/");
    }

    @Test
    void tk89PembacaSelamaTelaah() {
        UUID id = draf("Keputusan untuk semua pegawai");
        telaah.tambahPenelaah(id, "telaah", h.id("kepala_lpm"));
        telaah.kirim(id);
        assertThat(kueri.bolehBaca(pengguna("fajar"), id)).isTrue();
        assertThat(kueri.bolehSusun(pengguna("fajar"), id)).isFalse();
        assertThat(kueri.bolehBaca(pengguna("eko"), id)).isFalse();
        ditolak("keputusan_masih_draf", () -> layanan.perlebarPembaca(id, new LayananKeputusan.Pembaca("orang", h.id("eko")), "x"));
        telaahSebagai("fajar", id, "kepala_lpm", "setuju", null, null);
        assertThat(kueri.bolehBaca(pengguna("eko"), id)).isFalse();
        layanan.ajukan(id, null);
        assertThat(kueri.bolehBaca(pengguna("eko"), id)).isTrue();

        UUID terbatas = layanan.buatDraf(new LayananKeputusan.Draf("KET", "KP", "Terbatas", "Kota Contoh", t("2027-01-11"), null));
        layanan.simpanDiktum(terbatas, List.of("Satu diktum."));
        layanan.tambahPembaca(terbatas, new LayananKeputusan.Pembaca("orang", h.id("nina")));
        telaah.tambahPenelaah(terbatas, "telaah", h.id("kepala_lpm"));
        telaah.kirim(terbatas);
        telaahSebagai("fajar", terbatas, "kepala_lpm", "setuju", null, null);
        layanan.ajukan(terbatas, null);
        assertThat(kueri.bolehBaca(pengguna("fajar"), terbatas)).isTrue();
        assertThat(kueri.bolehBaca(pengguna("nina"), terbatas)).isTrue();
        assertThat(kueri.bolehBaca(pengguna("eko"), terbatas)).isFalse();
        // What a drafter may cite is what they may read.
        assertThat(kirim(TawqiUji.tandatangani(dokumenTawqi(terbatas)))).isEqualTo(200);
        assertThat(kueri.pilihan(pengguna("eko"))).isEmpty();
        assertThat(kueri.pilihan(admin())).extracting(KueriKeputusan.Ringkasan::id).containsExactly(terbatas);
    }

    // --- Audit

    @Test
    void tk70JejakAudit() {
        UUID a = tetapkan(draf("Keputusan A"));
        UUID ditolakSk = draf("Keputusan yang ditolak");
        layanan.ajukan(ditolakSk, "Uji tanpa telaah");
        TawqiUji.Webhook tolak = TawqiUji.tolak(dokumenTawqi(ditolakSk), "SIGNER_REJECTED", "Perlu diperbaiki");
        kirim(tolak);
        UUID b = draf("Pencabutan Keputusan A");
        layanan.tambahRelasi(b, a, "mencabut", null);
        tetapkan(b);
        layanan.perlebarPembaca(a, new LayananKeputusan.Pembaca("orang", h.id("eko")), "Untuk arsip pribadi");
        imporRegister.impor(sumber("/keputusan/nomor-arsip.yaml"));
        impor.impor(new ByteArrayInputStream(zip(yamlArsip(), "sk-003-2024.pdf", "sk-021-2024.pdf", "sk-007-2026.pdf")));

        record Baris(String aksi, String kapasitas, String pelaku, String uraian) {
        }
        List<Baris> jejak = db.sql("""
                select j.aksi, j.kapasitas, coalesce(o.nama, 'sistem:' || a.sistem) as pelaku, j.uraian
                from jejak j join akun a on a.id = j.akun_id left join orang o on o.id = a.orang_id
                order by j.waktu, j.id""").query(Baris.class).list();
        assertThat(jejak).extracting(Baris::aksi).contains("draf_keputusan", "ajukan_keputusan", "kirim_tawqi",
            "keputusan_ditetapkan", "keputusan_ditolak", "cabut_dokumen_tawqi", "perlebar_pembaca", "impor_keputusan");
        assertThat(jejak).filteredOn(x -> x.aksi().equals("draf_keputusan"))
            .allSatisfy(x -> assertThat(x.pelaku()).isEqualTo("Wati Contoh"));
        assertThat(jejak).filteredOn(x -> x.aksi().equals("keputusan_ditolak")).singleElement().satisfies(x -> {
            assertThat(x.pelaku()).isEqualTo("sistem:tawqi");
            assertThat(x.kapasitas()).isEqualTo("tawqi");
            assertThat(x.uraian()).contains("Perlu diperbaiki", "kiriman " + tolak.kiriman());
        });
        assertThat(jejak).filteredOn(x -> x.aksi().equals("perlebar_pembaca")).singleElement()
            .satisfies(x -> assertThat(x.uraian()).contains("Untuk arsip pribadi"));
    }
}
