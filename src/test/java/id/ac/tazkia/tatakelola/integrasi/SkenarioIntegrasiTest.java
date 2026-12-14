package id.ac.tazkia.tatakelola.integrasi;

import static id.ac.tazkia.tatakelola.integrasi.PermintaanUji.kalender;
import static id.ac.tazkia.tatakelola.integrasi.PermintaanUji.keterangan;
import static id.ac.tazkia.tatakelola.integrasi.PermintaanUji.peta;
import static id.ac.tazkia.tatakelola.integrasi.PermintaanUji.surat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.akses.LayananToken;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananKoreksi;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.register.KueriRegister;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Stream;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * The Integration scenarios TI-01 to TI-61 (docs/modules/11-integration/test-scenarios.md). The
 * application talks over HTTP with its key; Tawqi is the stand-in; events arrive at a receiver in
 * this test. Issuing and sending are run by the test, as the schedule would.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class SkenarioIntegrasiTest {

    @org.springframework.beans.factory.annotation.Autowired
    HakAkses hak;

    static final ObjectMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    int port;
    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah imporSejarah;
    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananAkses akses;
    @Autowired
    LayananToken token;
    @Autowired
    LayananAplikasi aplikasi;
    @Autowired
    LayananPermintaan permintaan;
    @Autowired
    LayananPeristiwa peristiwa;
    @Autowired
    KueriPermintaan kueri;
    @Autowired
    id.ac.tazkia.tatakelola.naskah.LayananPengajuan pengajuan;
    @Autowired
    PemrosesIntegrasi pemroses;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    LayananRegister register;
    @Autowired
    KueriRegister kueriRegister;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;
    @Autowired
    LayananKoreksi koreksi;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;
    UUID wati;
    PenerimaUji penerima;
    UUID siakad;
    String kunci;

    record Jawab(int status, JsonNode isi, byte[] mentah) {

        String teks(String medan) {
            JsonNode n = isi.get(medan);
            return n == null || n.isNull() ? null : n.asString();
        }
    }

    @BeforeEach
    void mulai() {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        wati = uji.akun(h.id("wati"));
        Pelaku.tetapkan(wati);
        TawqiUji.kosongkan();
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Dr. Budi Contoh, M.Kom.", "budi@contoh.invalid", true);
        penerima = new PenerimaUji();
        siakad = daftarkan("siakad", true);
        for (String[] i : new String[][] {{"S", "WK1"}, {"S", "SI"}, {"ST", "WK1"}, {"MEMO", "SI"}, {"SK", "KET"}}) {
            aplikasi.beriIzin(siakad, i[0], i[1], "AK");
        }
        kunci = aplikasi.buatKunci(siakad, "Produksi", LocalDate.of(2027, 6, 30));
    }

    @AfterEach
    void selesai() {
        penerima.close();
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
        InputStream in = SkenarioIntegrasiTest.class.getResourceAsStream(jalur);
        if (in == null) {
            throw new UncheckedIOException(new IOException("Tidak ada " + jalur));
        }
        return in;
    }

    UUID daftarkan(String kode, boolean bacaOrganisasi) {
        return aplikasi.daftarkan(new LayananAplikasi.Isian(kode, "Aplikasi " + kode, h.id("lina"), penerima.url(), bacaOrganisasi, false));
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    HttpResponse<byte[]> http(HttpRequest r) {
        try {
            return HttpClient.newHttpClient().send(r, HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    Jawab panggil(String rahasia, String metode, String jalur, Object badan) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + jalur));
        if (rahasia != null) {
            b.header("Authorization", "Bearer " + rahasia);
        }
        String teks = badan == null ? null : badan instanceof String s ? s : JSON.writeValueAsString(badan);
        HttpResponse<byte[]> r = http(b.header("Content-Type", "application/json").method(metode, teks == null
            ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(teks)).build());
        boolean json = r.headers().firstValue("Content-Type").orElse("").contains("json");
        return new Jawab(r.statusCode(), json ? JSON.readTree(r.body()) : null, r.body());
    }

    Jawab kirim(Object badan) {
        return panggil(kunci, "POST", "/api/v1/integrasi/naskah", badan);
    }

    Jawab baca(String jalur) {
        return panggil(kunci, "GET", "/api/v1/integrasi" + jalur, null);
    }

    UUID minta(Object badan) {
        Jawab j = kirim(badan);
        assertThat(j.status()).as(String.valueOf(j.isi())).isEqualTo(201);
        return UUID.fromString(j.teks("id"));
    }

    void ditolakHttp(int status, String aturan, String memuat, Object badan) {
        Jawab j = kirim(badan);
        assertThat(j.status()).as(String.valueOf(j.isi())).isEqualTo(status);
        assertThat(j.teks("aturan")).isEqualTo(aturan);
        assertThat(j.teks("pesan")).contains(memuat);
    }

    Jawab akhiri(UUID id, String aksi, String alasan) {
        return panggil(kunci, "POST", "/api/v1/integrasi/naskah/" + id + "/" + aksi, peta("alasan", alasan));
    }

    void proses() {
        Pelaku.hapus();
        pemroses.proses();
        Pelaku.tetapkan(wati);
    }

    void majukan(int menit) {
        JamUji.pada(LocalDateTime.ofInstant(JamUji.JAM.instant(), JamUji.JAM.getZone()).plusMinutes(menit));
    }

    String status(UUID id) {
        return permintaan.baris(id).status();
    }

    void webhook(TawqiUji.Webhook w) {
        assertThat(http(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tawqi/webhook"))
            .header("Content-Type", "application/json").header("X-Tawqi-Signature", w.tanda())
            .header("X-Tawqi-Delivery", w.kiriman()).header("X-Tawqi-Event", "SIGNED")
            .POST(HttpRequest.BodyPublishers.ofString(w.isi())).build()).statusCode()).isEqualTo(200);
    }

    UUID tertanda(Map<String, Object> badan) {
        UUID id = minta(badan);
        proses();
        webhook(TawqiUji.tandatangani(TawqiUji.dokumen().getLast()));
        assertThat(status(id)).isEqualTo("ditandatangani");
        return id;
    }

    static String teksPdf(byte[] pdf) {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(d);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    Pengguna pegawai(String ref) {
        return new Pengguna(uji.akun(h.id(ref)), h.id(ref), ref, ref + "@contoh.invalid", Set.of(), Set.of());
    }

    Pengguna admin() {
        return new Pengguna(wati, h.id("wati"), "Wati Contoh", "wati@contoh.invalid", Set.of(Peran.ADMIN_ORGANISASI),
            hak.izin(Set.of(Peran.ADMIN_ORGANISASI)));
    }

    // --- Applications and keys

    @Test
    void ti01AlamatCallback() {
        for (String url : List.of("ftp://contoh.invalid/x", "contoh.invalid/x", "http://a:b@contoh.invalid/x", "http://", "bukan alamat")) {
            ditolak("url_callback_tidak_sah", () -> aplikasi.daftarkan(
                new LayananAplikasi.Isian("lain", "Lain", h.id("lina"), url, false, false)));
        }
        ditolak("aplikasi_kode_sah", () -> daftarkan("Siakad Baru", false));
        ditolak("aplikasi_kode_unik", () -> daftarkan("siakad", false));
        ditolak("jenis_tidak_dilayani", () -> aplikasi.beriIzin(siakad, "BA", "WK1", "AK"));
        ditolak("penerbit_tidak_berwenang", () -> aplikasi.beriIzin(siakad, "SK", "WK1", "AK"));
    }

    @Test
    void ti02DuaKunci() {
        String baru = aplikasi.buatKunci(siakad, "Pengganti", LocalDate.of(2027, 12, 31));
        assertThat(panggil(kunci, "GET", "/api/v1/integrasi/kode", null).status()).isEqualTo(200);
        assertThat(panggil(baru, "GET", "/api/v1/integrasi/kode", null).status()).isEqualTo(200);
        UUID lama = aplikasi.kunci(siakad).stream().filter(k -> k.nama().equals("Produksi")).findFirst().orElseThrow().id();
        aplikasi.cabutKunci(siakad, lama);
        Jawab j = panggil(kunci, "GET", "/api/v1/integrasi/kode", null);
        assertThat(j.status()).isEqualTo(401);
        assertThat(j.teks("aturan")).isEqualTo("kunci_tidak_sah");
        assertThat(panggil(baru, "GET", "/api/v1/integrasi/kode", null).status()).isEqualTo(200);
        ditolak("kunci_tidak_aktif", () -> aplikasi.cabutKunci(siakad, lama));
    }

    @Test
    void ti03KunciBerakhirDanAplikasiNonaktif() {
        ditolak("kunci_berakhir_sah", () -> aplikasi.buatKunci(siakad, "Terlalu lama", LocalDate.of(2029, 1, 1)));
        UUID menunggu = minta(surat("r-1"));
        JamUji.pada(LocalDateTime.of(2027, 7, 1, 0, 1));
        assertThat(baca("/kode").status()).isEqualTo(401);
        JamUji.pada(LocalDateTime.of(2027, 6, 30, 23, 0));
        assertThat(baca("/kode").status()).isEqualTo(200);
        aplikasi.nonaktifkan(siakad, "Diganti aplikasi lain");
        assertThat(baca("/kode").status()).isEqualTo(401);
        assertThat(status(menunggu)).isEqualTo("ditarik");
        proses();
        assertThat(TawqiUji.dokumen()).isEmpty();
        ditolak("aplikasi_nonaktif", () -> aplikasi.buatKunci(siakad, "Baru", LocalDate.of(2027, 12, 31)));
    }

    @Test
    void ti04KunciDanTokenTidakBertukar() {
        String pribadi = Pelaku.sebagai(uji.akun(h.id("lina")), () -> token.buat("agen", LocalDate.of(2027, 2, 28)));
        assertThat(panggil(kunci, "GET", "/api/v1/prodi?tanggal=2027-01-11", null).status()).isEqualTo(401);
        assertThat(panggil(pribadi, "GET", "/api/v1/prodi?tanggal=2027-01-11", null).status()).isEqualTo(200);
        assertThat(panggil(pribadi, "GET", "/api/v1/integrasi/kode", null).status()).isEqualTo(401);
        assertThat(panggil(null, "GET", "/api/v1/integrasi/kode", null).status()).isEqualTo(401);
    }

    @Test
    void ti05JejakAplikasi() {
        UUID id = minta(keterangan("r-1"));
        Map<String, Object> j = db.sql("""
                select a.sistem, j.kapasitas, j.token, j.uraian from jejak j join akun a on a.id = j.akun_id
                where j.aksi = 'terima_permintaan' and j.objek_id = ?""").param(id).query().singleRow();
        assertThat(j).containsEntry("sistem", "app:siakad").containsEntry("kapasitas", "aplikasi").containsEntry("token", "Produksi");
        assertThat((String) j.get("uraian")).contains("petugas@contoh.invalid").doesNotContain("Putri");
    }

    // --- Requesting a document

    @Test
    void ti10Diterima() {
        Jawab j = kirim(keterangan("r-1"));
        assertThat(j.status()).isEqualTo(201);
        assertThat(j.teks("status")).isEqualTo("diterima");
        assertThat(j.teks("nomor")).isNull();
        assertThat(j.isi().get("berkas").asBoolean()).isFalse();
        assertThat(TawqiUji.dokumen()).isEmpty();
        assertThat(db.sql("select count(*) from nomor").query(Integer.class).single()).isZero();
    }

    @Test
    void ti11KirimUlangSama() {
        UUID id = minta(keterangan("r-1"));
        Map<String, Object> asal = keterangan("r-1");
        List<String> medan = new ArrayList<>(asal.keySet());
        Collections.reverse(medan);
        Map<String, Object> terbalik = new LinkedHashMap<>();
        medan.forEach(m -> terbalik.put(m, asal.get(m)));
        Jawab j = kirim(JSON.writerWithDefaultPrettyPrinter().writeValueAsString(terbalik));
        assertThat(j.status()).isEqualTo(200);
        assertThat(j.teks("id")).isEqualTo(id.toString());
        assertThat(db.sql("select count(*) from permintaan_naskah").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void ti12ReferensiSamaIsiBeda() {
        minta(keterangan("r-1"));
        Map<String, Object> lain = keterangan("r-1");
        lain.put("perihal", "Perihal lain");
        ditolakHttp(422, "referensi_isi_beda", "r-1", lain);
    }

    @Test
    void ti13BentukPermintaan() {
        Map<String, Object> asing = keterangan("r-1");
        asing.put("kop", "logo");
        ditolakHttp(400, "permintaan_tidak_sah", "kop", asing);
        Map<String, Object> blokAsing = keterangan("r-1");
        blokAsing.put("blok", List.of(peta("tipe", "gambar", "teks", "x")));
        ditolakHttp(400, "permintaan_tidak_sah", "blok", blokAsing);
        ditolakHttp(400, "permintaan_tidak_sah", "", "{bukan json");
        for (String m : List.of("referensi", "perihal", "tempat", "dimintaOleh", "tertutup", "tembusan", "lampiran", "judul", "blok")) {
            Map<String, Object> kurang = keterangan("r-1");
            kurang.remove(m);
            ditolakHttp(422, "isi_tidak_lengkap", m, kurang);
        }
        Map<String, Object> berjudul = surat("r-1");
        berjudul.put("judul", "Surat");
        ditolakHttp(422, "isi_tidak_sesuai", "judul", berjudul);
        Map<String, Object> tabel = surat("r-1");
        tabel.put("blok", List.of(peta("tipe", "tabel", "kolom", List.of(peta("judul", "A", "lebar", 1, "rata", "kiri")),
            "baris", List.of(List.of("1", "2")))));
        ditolakHttp(422, "isi_tidak_sesuai", "blok[0].baris[0]", tabel);
        Map<String, Object> nomorButir = surat("r-1");
        nomorButir.put("blok", List.of(peta("tipe", "daftar", "penomoran", "romawi", "butir", List.of("x"))));
        ditolakHttp(422, "isi_tidak_sesuai", "penomoran", nomorButir);
        assertThat(db.sql("select count(*) from permintaan_naskah").query(Integer.class).single()).isZero();
    }

    @Test
    void ti14Dan15IzinDanPenerbit() {
        Map<String, Object> p = surat("r-1");
        p.put("penerbit", "AAK");
        ditolakHttp(422, "izin_aplikasi_kurang", "S-AAK/AK", p);
        p.put("penerbit", "WK1");
        p.put("klas", "KM");
        ditolakHttp(422, "izin_aplikasi_kurang", "S-WK1/KM", p);
        Map<String, Object> tugas = keterangan("r-2");
        tugas.remove("subjenis");
        tugas.put("jenis", "ST");
        tugas.put("penerbit", "SI");
        ditolakHttp(422, "penerbit_tidak_berwenang", "ST", tugas);
        UUID izin = aplikasi.izin(siakad).stream().filter(i -> i.jenis().equals("S") && i.penerbit().equals("WK1")).findFirst()
            .orElseThrow().id();
        aplikasi.cabutIzin(siakad, izin);
        ditolakHttp(422, "izin_aplikasi_kurang", "S-WK1/AK", surat("r-3"));
    }

    @Test
    void ti16BentukDipilihAplikasiIni() {
        Map<String, Object> tugas = keterangan("r-st");
        tugas.remove("subjenis");
        tugas.put("jenis", "ST");
        tugas.put("judul", "Surat Tugas");
        Map<String, Object> memo = surat("r-memo");
        memo.remove("subjenis");
        memo.put("jenis", "MEMO");
        memo.put("penerbit", "SI");
        assertThat(permintaan.baris(minta(keterangan("r-ket"))).bentuk()).isEqualTo("keterangan");
        assertThat(permintaan.baris(minta(surat("r-s"))).bentuk()).isEqualTo("surat");
        assertThat(permintaan.baris(minta(tugas)).bentuk()).isEqualTo("keterangan");
        assertThat(permintaan.baris(minta(memo)).bentuk()).isEqualTo("memo");
        assertThat(permintaan.baris(minta(kalender("r-sk"))).bentuk()).isEqualTo("keputusan");
        Map<String, Object> memilih = keterangan("r-pilih");
        memilih.put("bentuk", "surat");
        ditolakHttp(400, "permintaan_tidak_sah", "bentuk", memilih);
        Map<String, Object> tanpaSubjenis = surat("r-tanpa");
        tanpaSubjenis.remove("subjenis");
        ditolakHttp(422, "isi_tidak_lengkap", "subjenis", tanpaSubjenis);
    }

    // --- Issuing

    @Test
    void ti20Terbit() {
        UUID id = minta(keterangan("r-1"));
        proses();
        LayananPermintaan.Baris p = permintaan.baris(id);
        assertThat(p.status()).isEqualTo("menunggu_tanda_tangan");
        assertThat(p.nomorTeks()).isEqualTo("001/S-WK1/AK/STMIK-TZK/2027");
        TawqiUji.Dokumen d = TawqiUji.satuDokumen();
        assertThat(d.kodeJabatan()).isEqualTo("wk1");
        assertThat(d.jenisDokumen()).isEqualTo("SURAT_TATA_KELOLA");
        assertThat(teksPdf(d.pdf)).contains("SURAT KETERANGAN AKTIF KULIAH", p.nomorTeks(), "Putri Contoh", "Budi Contoh",
            "11 Januari 2027").doesNotContain("DRAF");
        proses();
        assertThat(TawqiUji.dokumen()).hasSize(1);
    }

    @Test
    void ti21Ditandatangani() {
        UUID id = tertanda(keterangan("r-1"));
        Jawab j = baca("/naskah/" + id);
        assertThat(j.teks("status")).isEqualTo("ditandatangani");
        assertThat(j.teks("tanggal")).isEqualTo("2027-01-11");
        assertThat(j.isi().get("penandatangan").get("nama").asString()).isEqualTo("Dr. Budi Contoh, M.Kom.");
        Jawab f = baca("/naskah/" + id + "/berkas");
        assertThat(f.status()).isEqualTo(200);
        assertThat(new String(f.mentah(), StandardCharsets.ISO_8859_1)).startsWith("%PDF-").contains("% ditandatangani ");
        assertThat(register.nomor(permintaan.baris(id).nomorId()).status()).isEqualTo("ditetapkan");
        assertThat(akhiri(id, "tarik", "x").teks("aturan")).isEqualTo("permintaan_sudah_berakhir");
    }

    @Test
    void ti22DitolakPenandaTanganLaluDigantikan() {
        UUID id = minta(keterangan("r-1"));
        Map<String, Object> pengganti = keterangan("r-2");
        pengganti.put("menggantikan", id.toString());
        ditolakHttp(422, "permintaan_masih_berlaku", "diterima", pengganti);
        proses();
        webhook(TawqiUji.tolak(TawqiUji.satuDokumen(), "SIGNER_REJECTED", "Program studi salah"));
        Jawab j = baca("/naskah/" + id);
        assertThat(j.teks("status")).isEqualTo("ditolak");
        assertThat(j.teks("alasan")).isEqualTo("Program studi salah");
        assertThat(register.nomor(permintaan.baris(id).nomorId())).satisfies(n -> {
            assertThat(n.status()).isEqualTo("batal");
            assertThat(n.alasanBatal()).contains("Program studi salah");
        });
        assertThat(kirim(pengganti).teks("menggantikan")).isEqualTo(id.toString());
    }

    @Test
    void ti23PenandaBelumSiap() {
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Budi Contoh", "budi@contoh.invalid", false);
        UUID id = minta(keterangan("r-1"));
        proses();
        Jawab j = baca("/naskah/" + id);
        assertThat(j.teks("status")).isEqualTo("diterima");
        assertThat(j.teks("tertundaKarena")).contains("belum mengaktifkan");
        assertThat(kueri.perluTindakan()).extracting(KueriPermintaan.Ringkas::id).containsExactly(id);
        assertThat(tugasBeranda("wati", Peran.ADMIN_ORGANISASI)).singleElement().asString().startsWith("Naskah tertunda: ");
        assertThat(tugasBeranda("wati")).isEmpty();
        assertThat(db.sql("select count(*) from nomor").query(Integer.class).single()).isZero();
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Budi Contoh", "budi@contoh.invalid", true);
        majukan(4);
        proses();
        assertThat(status(id)).isEqualTo("diterima");
        majukan(1);
        proses();
        assertThat(status(id)).isEqualTo("menunggu_tanda_tangan");
        assertThat(baca("/naskah/" + id).teks("tertundaKarena")).isNull();
    }

    @Test
    void ti24PengirimanGagal() {
        TawqiUji.gagalkanAjukan(1);
        UUID id = minta(keterangan("r-1"));
        proses();
        String nomor = permintaan.baris(id).nomorTeks();
        assertThat(nomor).isNotNull();
        assertThat(permintaan.baris(id).tertundaKarena()).startsWith("Pengiriman ke Tawqi gagal");
        assertThat(TawqiUji.dokumen()).isEmpty();
        majukan(5);
        proses();
        assertThat(TawqiUji.dokumen()).hasSize(1);
        assertThat(permintaan.baris(id)).satisfies(p -> {
            assertThat(p.nomorTeks()).isEqualTo(nomor);
            assertThat(p.tertundaKarena()).isNull();
            assertThat(p.cobaLagiPada()).isNull();
        });
    }

    @Test
    void ti25PemegangBerganti() {
        UUID id = minta(keterangan("r-1"));
        proses();
        String nomor = permintaan.baris(id).nomorTeks();
        TawqiUji.Dokumen lama = TawqiUji.satuDokumen();
        perubahan.berlakukanLangsung(new Perubahan(null, "Wakil Ketua I baru", LocalDate.of(2027, 1, 15), "hari", "sk", "SK uji", "impor"),
            List.of(new ItemPerubahan.Akhiri(h.id("wk1"), h.id("budi")),
                new ItemPerubahan.Angkat(h.id("wk1"), h.id("eko"), "definitif", null)));
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Eko Contoh", "eko@contoh.invalid", true);
        JamUji.pada(LocalDateTime.of(2027, 1, 15, 9, 0));
        webhook(TawqiUji.tolak(lama, "HOLDER_ENDED", "Masa jabatan berakhir"));
        assertThat(TawqiUji.dokumen()).hasSize(2);
        assertThat(teksPdf(TawqiUji.dokumen().getLast().pdf)).contains("Eko Contoh", nomor).doesNotContain("Budi Contoh");
        webhook(TawqiUji.tandatangani(TawqiUji.dokumen().getLast()));
        Jawab j = baca("/naskah/" + id);
        assertThat(j.teks("nomor")).isEqualTo(nomor);
        assertThat(j.isi().get("penandatangan").get("nama").asString()).isEqualTo("Eko Contoh");
    }

    @Test
    void ti25aPenggantiBelumAda() {
        UUID id = minta(keterangan("r-1"));
        proses();
        String nomor = permintaan.baris(id).nomorTeks();
        TawqiUji.Dokumen lama = TawqiUji.satuDokumen();
        perubahan.berlakukanLangsung(new Perubahan(null, "Wakil Ketua I berhenti", LocalDate.of(2027, 1, 15), "hari", "sk", "SK uji", "impor"),
            List.of(new ItemPerubahan.Akhiri(h.id("wk1"), h.id("budi"))));
        JamUji.pada(LocalDateTime.of(2027, 1, 15, 9, 0));
        webhook(TawqiUji.tolak(lama, "HOLDER_ENDED", "Masa jabatan berakhir"));

        Jawab j = baca("/naskah/" + id);
        assertThat(j.teks("status")).isEqualTo("menunggu_tanda_tangan");
        assertThat(j.teks("tertundaKarena")).isNotBlank();
        assertThat(j.teks("nomor")).isEqualTo(nomor);
        assertThat(kueri.perluTindakan()).extracting(KueriPermintaan.Ringkas::id).containsExactly(id);
        assertThat(kueri.jumlahPerluTindakan()).isEqualTo(1);

        // Checked again with the same answer: nothing changed for the sender.
        JamUji.pada(LocalDateTime.of(2027, 1, 16, 9, 0));
        pengajuan.cobaSemua();
        assertThat(baca("/naskah/" + id).teks("berubahPada")).isEqualTo(j.teks("berubahPada"));

        perubahan.berlakukanLangsung(new Perubahan(null, "Wakil Ketua I baru", LocalDate.of(2027, 1, 16), "hari", "sk", "SK uji 2", "impor"),
            List.of(new ItemPerubahan.Angkat(h.id("wk1"), h.id("eko"), "definitif", null)));
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Eko Contoh", "eko@contoh.invalid", true);
        pengajuan.cobaSemua();
        Jawab k = baca("/naskah/" + id);
        assertThat(k.isi().get("tertundaKarena").isNull()).isTrue();
        assertThat(k.teks("nomor")).isEqualTo(nomor);
        assertThat(k.isi().get("penandatangan").get("nama").asString()).isEqualTo("Eko Contoh");
        assertThat(kueri.perluTindakan()).isEmpty();
        assertThat(TawqiUji.dokumen()).hasSize(2);
    }

    @Test
    void ti26Ditarik() {
        UUID a = minta(keterangan("r-1"));
        assertThat(akhiri(a, "tarik", " ").teks("aturan")).isEqualTo("alasan_wajib");
        assertThat(akhiri(a, "tarik", "Salah data").teks("status")).isEqualTo("ditarik");
        proses();
        assertThat(TawqiUji.dokumen()).isEmpty();

        TawqiUji.gagalkanAjukan(1);
        UUID b = minta(keterangan("r-2"));
        proses();
        assertThat(akhiri(b, "tarik", "Tidak jadi").teks("status")).isEqualTo("ditarik");
        assertThat(register.nomor(permintaan.baris(b).nomorId()).status()).isEqualTo("batal");
        majukan(10);
        proses();
        assertThat(TawqiUji.dokumen()).isEmpty();

        UUID c = minta(keterangan("r-3"));
        proses();
        Jawab j = akhiri(c, "tarik", "Terlambat");
        assertThat(j.status()).isEqualTo(422);
        assertThat(j.teks("aturan")).isEqualTo("naskah_menunggu_tidak_ditarik");
    }

    @Test
    void ti27Dicabut() {
        UUID id = minta(keterangan("r-1"));
        assertThat(akhiri(id, "cabut", "x").teks("aturan")).isEqualTo("naskah_belum_ditandatangani");
        proses();
        webhook(TawqiUji.tandatangani(TawqiUji.satuDokumen()));
        assertThat(akhiri(id, "cabut", "Mahasiswa cuti").teks("status")).isEqualTo("dicabut");
        assertThat(TawqiUji.satuDokumen().status).isEqualTo("REVOKED");
        // The number was used, so it stays set; the register says the document was revoked (TS-26).
        assertThat(register.nomor(permintaan.baris(id).nomorId())).satisfies(n -> {
            assertThat(n.status()).isEqualTo("ditetapkan");
            assertThat(n.dicabutPada()).isNotNull();
            assertThat(n.alasanCabut()).isEqualTo("Mahasiswa cuti");
        });
        assertThat(baca("/naskah/" + id + "/berkas").status()).isEqualTo(200);
    }

    @Test
    void ti28MarkupDicetakApaAdanya() {
        Map<String, Object> p = surat("r-1");
        p.put("blok", List.of(peta("tipe", "paragraf", "teks", "Harga *tebal* #panic(\"x\") $a$ _miring_\nbaris kedua")));
        minta(p);
        proses();
        assertThat(teksPdf(TawqiUji.satuDokumen().pdf)).contains("*tebal* #panic(", "$a$ _miring_", "baris kedua");
    }

    @Test
    void ti29SemuaBlokDanMemo() {
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", "Sari Contoh", "sari@contoh.invalid", true);
        Map<String, Object> p = surat("r-1");
        p.remove("subjenis");
        p.put("jenis", "MEMO");
        p.put("penerbit", "SI");
        p.put("tembusan", List.of("Arsip prodi"));
        p.put("blok", List.of(peta("tipe", "daftar", "penomoran", "angka", "butir", List.of("butir angka")),
            peta("tipe", "berlabel", "label", "Dasar", "penomoran", "huruf", "butir", List.of("butir huruf")),
            peta("tipe", "tengah", "teks", "MENGUMUMKAN", "tebal", true),
            peta("tipe", "tabel", "kolom", List.of(peta("judul", "Kelas", "lebar", 1, "rata", "tengah"),
                peta("judul", "Ruang", "lebar", 2, "rata", "kiri")), "baris", List.of(List.of("SI-1", "Lab"), List.of("SI-2", "")))));
        p.put("lampiran", List.of(peta("judul", "Jadwal", "blok", List.of(peta("tipe", "daftar", "penomoran", "tanpa",
            "butir", List.of("isi lampiran"))))));
        minta(p);
        proses();
        TawqiUji.Dokumen d = TawqiUji.satuDokumen();
        assertThat(d.jenisDokumen()).isEqualTo("MEMO_TATA_KELOLA");
        assertThat(teksPdf(d.pdf)).contains("MEMO", "Pimpinan PT Mitra Contoh", "Permohonan izin kunjungan", "butir angka",
            "Dasar", "butir huruf", "MENGUMUMKAN", "Kelas", "SI-1", "Arsip prodi", "Lampiran: Jadwal", "isi lampiran");
        assertThat(d.kotak().get("page").asInt()).isEqualTo(1);
    }

    @Test
    void ti29aNamaDanNipPenandatanganDariTawqi() {
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Budi Contoh, M.Kom.", "budi@contoh.invalid", true);
        Map<String, Object> p = surat("r-1");
        p.put("lampiran", List.of(peta("judul", "Daftar peserta", "blok",
            List.of(peta("tipe", "paragraf", "teks", "isi lampiran")))));
        UUID id = minta(p);
        minta(surat("r-2"));
        proses();
        assertThat(permintaan.baris(id).penandatanganNama()).isEqualTo("Budi Contoh, M.Kom.");
        List<String> teks = TawqiUji.dokumen().stream().map(d -> teksPdf(d.pdf)).toList();
        assertThat(teks).hasSize(2).allSatisfy(t -> assertThat(t).contains("Budi Contoh, M.Kom.", "NIP T-BUDI"));
        assertThat(teks.getFirst()).containsPattern("Lampiran\\s*:\\s*1 berkas");
        assertThat(teks.getLast()).doesNotContain("Lampiran");
    }

    @Test
    void ti29bTanpaNipDiTawqiMenunggu() {
        TawqiUji.tanpaNip = "budi@contoh.invalid";
        UUID id = minta(surat("r-1"));
        proses();
        assertThat(permintaan.baris(id)).satisfies(b -> {
            assertThat(b.status()).isEqualTo("diterima");
            assertThat(b.nomorTeks()).isNull();
            assertThat(b.tertundaKarena()).contains("tidak memberikan NIP");
        });
        assertThat(TawqiUji.dokumen()).isEmpty();
    }

    // --- Decrees

    @Test
    void ti30KeputusanMasukSebagaiDraf() {
        UUID id = minta(kalender("k-1"));
        LayananPermintaan.Baris p = permintaan.baris(id);
        assertThat(p.status()).isEqualTo("diperiksa");
        assertThat(tugasBeranda("wati", Peran.ADMIN_ORGANISASI)).singleElement().asString().startsWith("Periksa draf keputusan: ");
        assertThat(teksPdf(keputusan.pratinjau(p.keputusanId()))).contains("Kalender Akademik 2027/2028", "Statuta STMIK Contoh", "Wakil Ketua I");
        UUID lampiran = db.sql("select id from lampiran_keputusan where keputusan_id = ?").param(p.keputusanId()).query(UUID.class).single();
        assertThat(teksPdf(keputusan.berkasLampiran(p.keputusanId(), lampiran))).contains("Awal kuliah", "13 September 2027");
        assertThat(db.sql("select rujukan from pemberitahuan where orang_id = ?").param(h.id("wati")).query(String.class).list())
            .contains("permintaan:" + id);
        proses();
        assertThat(TawqiUji.dokumen()).isEmpty();
    }

    @Test
    void ti31KeputusanDitandatanganiLaluTi33Dicabut() {
        UUID id = minta(kalender("k-1"));
        UUID sk = permintaan.baris(id).keputusanId();
        keputusan.tambahPembaca(sk, new LayananKeputusan.Pembaca("semua_pegawai", null));
        assertThat(keputusan.ajukan(sk, "Uji tanpa telaah").terkirim()).isTrue();
        assertThat(teksPdf(TawqiUji.satuDokumen().pdf)).contains("Statuta STMIK Contoh", "Awal kuliah", "13 September 2027",
            "Lampiran Keputusan Ketua Institut Contoh Nomor 001/SK-KET/AK/STMIK-TZK/2027");
        assertThat(akhiri(id, "tarik", "Salah").teks("aturan")).isEqualTo("naskah_menunggu_tidak_ditarik");
        webhook(TawqiUji.tandatangani(TawqiUji.satuDokumen()));
        Jawab j = baca("/naskah/" + id);
        assertThat(j.teks("status")).isEqualTo("ditandatangani");
        assertThat(j.teks("nomor")).isEqualTo("001/SK-KET/AK/STMIK-TZK/2027");
        assertThat(baca("/naskah/" + id + "/berkas").status()).isEqualTo(200);
        assertThat(akhiri(id, "cabut", "Salah").teks("aturan")).isEqualTo("keputusan_dicabut_dengan_keputusan");

        UUID pencabut = keputusan.buatDraf(new LayananKeputusan.Draf("KET", "AK", "Pencabutan kalender", "Kota Contoh",
            LocalDate.of(2027, 1, 11), null));
        keputusan.simpanDiktum(pencabut, List.of("Mencabut kalender."));
        keputusan.tambahPembaca(pencabut, new LayananKeputusan.Pembaca("semua_pegawai", null));
        keputusan.tambahRelasi(pencabut, sk, "mencabut", null);
        keputusan.ajukan(pencabut, "Uji tanpa telaah");
        webhook(TawqiUji.tandatangani(TawqiUji.dokumen().getLast()));
        Jawab k = baca("/naskah/" + id);
        assertThat(k.teks("status")).isEqualTo("dicabut");
        assertThat(k.teks("alasan")).contains("002/SK-KET/AK/STMIK-TZK/2027");
        proses();
        assertThat(penerima.diterima()).extracting(x -> JSON.readTree(x.badan()).get("peristiwa").asString())
            .containsExactly("naskah.ditandatangani", "naskah.dicabut");
    }

    @Test
    void ti32KeputusanDitolakAdministrator() {
        UUID id = minta(kalender("k-1"));
        UUID sk = permintaan.baris(id).keputusanId();
        keputusan.tambahPembaca(sk, new LayananKeputusan.Pembaca("semua_pegawai", null));
        permintaan.tolak(id, "Tanggal libur belum lengkap");
        ditolak("permintaan_sudah_berakhir", () -> keputusan.ajukan(sk, "Uji tanpa telaah"));
        ditolak("permintaan_tidak_diperiksa", () -> permintaan.tolak(id, "lagi"));
        assertThat(baca("/naskah/" + id).teks("alasan")).isEqualTo("Tanggal libur belum lengkap");
        Map<String, Object> tertutup = kalender("k-2");
        tertutup.put("tertutup", true);
        ditolakHttp(422, "isi_tidak_sesuai", "tertutup", tertutup);
    }

    // --- Outcomes

    @Test
    void ti40PeristiwaBertandaTangan() throws Exception {
        UUID id = tertanda(keterangan("r-1"));
        proses();
        assertThat(penerima.diterima()).hasSize(1);
        PenerimaUji.Kiriman k = penerima.diterima().getFirst();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(aplikasi.rahasiaCallback(siakad).getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        assertThat(k.tanda()).isEqualTo("sha256=" + HexFormat.of().formatHex(
            mac.doFinal((k.waktu() + "." + k.badan()).getBytes(StandardCharsets.UTF_8))));
        JsonNode b = JSON.readTree(k.badan());
        assertThat(b.get("id").asString()).isEqualTo(k.id());
        assertThat(b.get("peristiwa").asString()).isEqualTo("naskah.ditandatangani");
        assertThat(b.get("naskah").get("id").asString()).isEqualTo(id.toString());
        assertThat(b.get("naskah").get("referensi").asString()).isEqualTo("r-1");
        assertThat(b.get("naskah").get("nomor").asString()).isEqualTo("001/S-WK1/AK/STMIK-TZK/2027");
        proses();
        assertThat(penerima.diterima()).hasSize(1);
    }

    @Test
    void ti41DikirimUlang() {
        tertanda(keterangan("r-1"));
        penerima.jawab(500);
        proses();
        penerima.jawab(200);
        proses();
        assertThat(penerima.diterima()).hasSize(1);
        majukan(1);
        proses();
        assertThat(penerima.diterima()).hasSize(2);
        assertThat(penerima.diterima().get(1).id()).isEqualTo(penerima.diterima().get(0).id());
        assertThat(penerima.diterima().get(1).badan()).isEqualTo(penerima.diterima().get(0).badan());
        assertThat(db.sql("select status from peristiwa_aplikasi").query(String.class).single()).isEqualTo("terkirim");
    }

    @Test
    void ti42GagalSesudahPercobaanTerakhir() {
        UUID id = tertanda(keterangan("r-1"));
        // An answer that sends the caller elsewhere is a failure too: the body is not carried along.
        penerima.jawab(302);
        for (int menit : new int[] {0, 1, 5, 30, 120, 720, 1440}) {
            majukan(menit);
            proses();
        }
        assertThat(penerima.diterima()).hasSize(7);
        KueriPermintaan.Peristiwa p = kueri.peristiwaGagal().getFirst();
        assertThat(p.percobaan()).isEqualTo(7);
        assertThat(p.galat()).contains("302");
        assertThat(kueri.jumlahPerluTindakan()).isEqualTo(1);
        assertThat(tugasBeranda("wati", Peran.ADMIN_ORGANISASI))
            .containsExactly("1 pemberitahuan gagal dikirim ke aplikasi lain | Menunggu tindakan");
        assertThat(db.sql("select teks from pemberitahuan where orang_id = ?").param(h.id("wati")).query(String.class).list())
            .anyMatch(t -> t.contains("gagal dikirim sesudah 7 percobaan"));
        penerima.jawab(204);
        majukan(5000);
        proses();
        assertThat(penerima.diterima()).hasSize(7);
        peristiwa.kirimUlang(p.id());
        proses();
        assertThat(penerima.diterima()).hasSize(8);
        assertThat(kueri.peristiwa(id)).extracting(KueriPermintaan.Peristiwa::status).containsExactly("terkirim");
        ditolak("peristiwa_tidak_gagal", () -> peristiwa.kirimUlang(p.id()));
    }

    @Test
    void ti43DaftarBerubah() {
        List<String> semua = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            semua.add(minta(surat("r-" + i)).toString());
        }
        List<String> terbaca = new ArrayList<>();
        String kursor = null;
        int halaman = 0;
        do {
            Jawab j = baca("/naskah?sejak=2027-01-11T02:00:00Z&batas=2" + (kursor == null ? "" : "&kursor=" + kursor));
            assertThat(j.status()).as(String.valueOf(j.isi())).isEqualTo(200);
            j.isi().get("naskah").forEach(n -> terbaca.add(n.get("id").asString()));
            kursor = j.teks("berikut");
            halaman++;
        } while (kursor != null);
        assertThat(halaman).isEqualTo(3);
        assertThat(terbaca).containsExactlyInAnyOrderElementsOf(semua);
        majukan(1);
        akhiri(UUID.fromString(semua.getFirst()), "tarik", "Uji");
        assertThat(baca("/naskah?sejak=2027-01-11T02:01:00Z&batas=10").isi().get("naskah")).hasSize(1);
        assertThat(baca("/naskah?batas=10").status()).isEqualTo(400);
        assertThat(baca("/naskah?sejak=2027-01-11T02:00:00Z&batas=0").teks("aturan")).isEqualTo("batas_tidak_sah");
        assertThat(baca("/naskah?sejak=2027-01-11T02:00:00Z&batas=2&kursor=xx").teks("aturan")).isEqualTo("kursor_tidak_sah");
    }

    @Test
    void ti44OrganisasiBerubah() {
        UUID lain = daftarkan("lain", false);
        perubahan.berlakukanLangsung(new Perubahan(null, "Wakil Ketua I baru", LocalDate.of(2027, 1, 15), "hari", "sk", "SK uji", "impor"),
            List.of(new ItemPerubahan.Akhiri(h.id("wk1"), h.id("budi")),
                new ItemPerubahan.Angkat(h.id("wk1"), h.id("eko"), "definitif", null)));
        koreksi.koreksi("orang", h.id("eko"), "nama", "Eko Contoh Baru", "Salah ketik");
        proses();
        assertThat(db.sql("select count(*) from peristiwa_aplikasi where aplikasi_id = ?").param(lain).query(Integer.class).single()).isZero();
        assertThat(penerima.diterima()).hasSize(2);
        JsonNode b = JSON.readTree(penerima.diterima().getFirst().badan());
        assertThat(b.get("peristiwa").asString()).isEqualTo("organisasi.berubah");
        assertThat(b.get("berlaku").asString()).isEqualTo("2027-01-15");
        assertThat(b.get("jenis")).hasSize(2);
        assertThat(JSON.readTree(penerima.diterima().get(1).badan()).get("jenis").get(0).asString()).isEqualTo("koreksi");
    }

    // --- Reading

    @Test
    void ti50DataOrganisasi() {
        Jawab unit = baca("/unit?tanggal=2027-01-11");
        assertThat(unit.status()).isEqualTo(200);
        assertThat(unit.isi().valueStream().map(u -> u.get("kode").asString())).contains("SI");
        Jawab jabatan = baca("/jabatan?tanggal=2027-01-11");
        JsonNode wk1 = jabatan.isi().valueStream().filter(x -> x.get("kode").asString().equals("WK1")).findFirst().orElseThrow();
        assertThat(wk1.get("pelaksana").get(0).get("email").asString()).isEqualTo("budi@contoh.invalid");
        assertThat(jabatan.isi().toString()).doesNotContain("ponsel", "nip", "nidn", "000-0000");
        assertThat(baca("/prodi?tanggal=2027-01-11").status()).isEqualTo(200);
        Jawab kode = baca("/kode");
        assertThat(kode.isi().get("izin")).hasSize(5);
        assertThat(kode.isi().get("penerbit").valueStream().map(x -> x.get("kode").asString())).contains("WK1", "KET");
        assertThat(baca("/openapi.json").isi().get("openapi").asString()).startsWith("3.1");
    }

    @Test
    void ti51TanpaIzinBacaAtauTanggal() {
        assertThat(baca("/unit").status()).isEqualTo(400);
        String kunciLain = aplikasi.buatKunci(daftarkan("lain", false), "Uji", LocalDate.of(2027, 6, 30));
        for (String jalur : List.of("unit", "jabatan", "prodi")) {
            Jawab j = panggil(kunciLain, "GET", "/api/v1/integrasi/" + jalur + "?tanggal=2027-01-11", null);
            assertThat(j.status()).isEqualTo(422);
            assertThat(j.teks("aturan")).isEqualTo("izin_aplikasi_kurang");
        }
    }

    @Test
    void ti52PermintaanAplikasiLain() {
        UUID id = tertanda(keterangan("r-1"));
        String kunciLain = aplikasi.buatKunci(daftarkan("lain", false), "Uji", LocalDate.of(2027, 6, 30));
        for (String[] x : new String[][] {{"GET", ""}, {"GET", "/berkas"}, {"POST", "/tarik"}, {"POST", "/cabut"}}) {
            assertThat(panggil(kunciLain, x[0], "/api/v1/integrasi/naskah/" + id + x[1],
                x[0].equals("POST") ? peta("alasan", "coba") : null).status()).as(x[1]).isEqualTo(404);
        }
        assertThat(status(id)).isEqualTo("ditandatangani");
    }

    /** The description names every endpoint the controller has, and no other (INT-12). */
    @Test
    void openapiMemuatSemuaEndpoint() {
        Set<String> tertulis = new java.util.TreeSet<>();
        baca("/openapi.json").isi().get("paths").propertyStream().forEach(p -> p.getValue().propertyNames()
            .forEach(m -> tertulis.add(m.toUpperCase() + " " + p.getKey())));
        Set<String> ada = new java.util.TreeSet<>();
        for (java.lang.reflect.Method m : ApiIntegrasiController.class.getDeclaredMethods()) {
            var g = m.getAnnotation(org.springframework.web.bind.annotation.GetMapping.class);
            var p = m.getAnnotation(org.springframework.web.bind.annotation.PostMapping.class);
            if (g != null) {
                ada.add("GET " + g.value()[0]);
            } else if (p != null) {
                ada.add("POST " + p.value()[0]);
            }
        }
        ada.remove("GET /openapi.json");
        assertThat(tertulis).isEqualTo(ada);
    }

    // --- Found by the first consumer (INT-50 to INT-58)

    Jawab pratinjau(Object badan) {
        return panggil(kunci, "POST", "/api/v1/integrasi/naskah/pratinjau", badan);
    }

    /** Everything a preview must leave as it was: rows of the tables a request writes, and files. */
    List<Long> jejakTulis() {
        return Stream.of("permintaan_naskah", "keputusan", "nomor", "jejak", "pengajuan_tawqi")
            .map(t -> db.sql("select count(*) from " + t).query(Long.class).single()).toList();
    }

    @Test
    void ti80Dan82Pratinjau() {
        TawqiUji.kosongkan();
        List<Long> sebelum = jejakTulis();
        Map<String, Object> memo = surat("r-memo");
        memo.put("jenis", "MEMO");
        memo.put("penerbit", "SI");
        memo.remove("subjenis");
        Map<Map<String, Object>, List<String>> isi = new LinkedHashMap<>();
        isi.put(keterangan("r-1"), List.of("SURAT KETERANGAN AKTIF KULIAH", "Putri Contoh", "NOMOR …"));
        isi.put(surat("r-2"), List.of("Permohonan izin kunjungan", "PT Mitra Contoh"));
        isi.put(memo, List.of("MEMO", "Kami memohon izin kunjungan mahasiswa."));
        isi.put(kalender("r-3"), List.of("KALENDER AKADEMIK 2027/2028", "Statuta STMIK Contoh", "Wakil Ketua I",
            "Awal kuliah", "DRAF Lampiran Keputusan Ketua Institut Contoh Nomor …"));
        isi.forEach((badan, teks) -> {
            Jawab j = pratinjau(badan);
            assertThat(j.status()).as(String.valueOf(j.isi())).isEqualTo(200);
            assertThat(teksPdf(j.mentah())).contains(teks).contains("NIP …");
            // The mark is turned, so its letters are read in pieces.
            assertThat(teksPdf(j.mentah()).replaceAll("\\s", "")).startsWith("DRAF");
        });
        assertThat(jejakTulis()).isEqualTo(sebelum);
        assertThat(kirim(surat("r-2")).status()).isEqualTo(201);
        assertThat(pratinjau(surat("r-2")).status()).isEqualTo(200);
    }

    @Test
    void ti80PratinjauTanpaPemegang() {
        db.sql("delete from ketidakhadiran where pemegang_jabatan_id in (select id from pemegang_jabatan where jabatan_id = ?)")
            .param(h.id("wk1")).update();
        db.sql("delete from pemegang_jabatan where jabatan_id = ?").param(h.id("wk1")).update();
        assertThat(pratinjau(keterangan("r-1")).status()).isEqualTo(200);
        UUID id = minta(keterangan("r-1"));
        proses();
        assertThat(permintaan.baris(id).tertundaKarena()).contains("Tidak ada yang menjalankan jabatan");
    }

    @Test
    void ti81PratinjauDitolakSepertiPermintaan() {
        Map<String, Object> asing = surat("r-1");
        asing.put("bentuk", "surat");
        Map<String, Object> tanpaIzin = surat("r-1");
        tanpaIzin.put("klas", "KP");
        Map<String, Object> terbalik = kalender("k-1");
        bagianKeputusan(terbalik).put("berlakuSampai", "2027-01-10");
        Map<String, Object> banyak = kalender("k-1");
        bagianKeputusan(banyak).put("diktum", Collections.nCopies(60, "Menetapkan."));
        Map<Map<String, Object>, String> salah = new LinkedHashMap<>();
        salah.put(asing, null);
        salah.put(tanpaIzin, "izin_aplikasi_kurang");
        salah.put(terbalik, "keputusan_masa_berlaku");
        salah.put(banyak, "diktum_terlalu_banyak");
        salah.forEach((badan, aturan) -> {
            Jawab p = pratinjau(badan);
            Jawab m = kirim(badan);
            assertThat(p.status()).isEqualTo(m.status()).isEqualTo(aturan == null ? 400 : 422);
            assertThat(p.teks("aturan")).isEqualTo(m.teks("aturan"));
            if (aturan != null) {
                assertThat(p.teks("aturan")).isEqualTo(aturan);
            }
        });
        assertThat(panggil("ak_salah", "POST", "/api/v1/integrasi/naskah/pratinjau", surat("r-1")).status()).isEqualTo(401);
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> bagianKeputusan(Map<String, Object> badan) {
        return (Map<String, Object>) badan.get("keputusan");
    }

    @Test
    void ti83Subjek() {
        Map<String, Object> p = keterangan("r-1");
        p.put("subjek", peta("nama", "Putri Contoh", "pengenal", "M-0001", "labelPengenal", "NIM"));
        minta(p);
        proses();
        JsonNode m = TawqiUji.dokumen().getLast().metadata;
        assertThat(m.get("title").asString()).isEqualTo("001/S-WK1/AK/STMIK-TZK/2027");
        assertThat(m.get("subject").get("name").asString()).isEqualTo("Putri Contoh");
        assertThat(m.get("subject").get("identifier").asString()).isEqualTo("M-0001");
        assertThat(m.get("subject").get("identifierLabel").asString()).isEqualTo("NIM");

        Map<String, Object> nama = surat("r-2");
        nama.put("subjek", peta("nama", "Putri Contoh"));
        minta(nama);
        minta(surat("r-3"));
        proses();
        assertThat(TawqiUji.dokumen()).extracting(d -> d.metadata.get("subject").toString()).containsExactly(
            m.get("subject").toString(), "{\"name\":\"Putri Contoh\"}", "{\"name\":\"003/S-WK1/AK/STMIK-TZK/2027\"}");

        Map<String, Object> tanpaLabel = surat("r-4");
        tanpaLabel.put("subjek", peta("nama", "Putri Contoh", "pengenal", "M-0001"));
        ditolakHttp(422, "isi_tidak_lengkap", "subjek.labelPengenal", tanpaLabel);
        Map<String, Object> panjang = surat("r-4");
        panjang.put("subjek", peta("nama", "x".repeat(256)));
        ditolakHttp(422, "isi_tidak_sesuai", "subjek.nama", panjang);
        Map<String, Object> sk = kalender("k-1");
        sk.put("subjek", peta("nama", "Putri Contoh"));
        ditolakHttp(422, "isi_tidak_sesuai", "subjek", sk);
    }

    @Test
    void ti84PerihalTerlaluPanjang() {
        Map<String, Object> p = surat("r-1");
        p.put("perihal", "x".repeat(401));
        ditolakHttp(422, "perihal_terlalu_panjang", "401", p);
        ditolak("perihal_terlalu_panjang", () -> keputusan.buatDraf(new LayananKeputusan.Draf("KET", "AK", "x".repeat(401),
            "Kota Contoh", LocalDate.of(2027, 1, 11), null)));
        p.put("perihal", "x".repeat(400));
        minta(p);
        proses();
        assertThat(TawqiUji.satuDokumen().metadata.get("title").asString()).endsWith("x".repeat(400)).hasSizeLessThanOrEqualTo(500);
    }

    /** The effective date and the date printed, as stored. */
    List<LocalDate> tanggalKeputusan(UUID sk) {
        return db.sql("select tanggal_berlaku, tanggal_ditetapkan from keputusan where id = ?").param(sk)
            .query((rs, i) -> java.util.Arrays.asList(rs.getObject(1, LocalDate.class), rs.getObject(2, LocalDate.class))).single();
    }

    @Test
    void ti85BerlakuSejakDitetapkan() {
        Map<String, Object> p = kalender("k-1");
        bagianKeputusan(p).remove("tanggalBerlaku");
        bagianKeputusan(p).put("berlakuSejakDitetapkan", true);
        assertThat(pratinjau(p).status()).isEqualTo(200);
        UUID id = minta(p);
        UUID sk = permintaan.baris(id).keputusanId();
        keputusan.tambahPembaca(sk, new LayananKeputusan.Pembaca("semua_pegawai", null));
        assertThat(tanggalKeputusan(sk)).containsExactly(null, null);

        JamUji.pada(LocalDateTime.of(2027, 1, 13, 9, 0));
        assertThat(keputusan.ajukan(sk, "Uji tanpa telaah").terkirim()).isTrue();
        assertThat(tanggalKeputusan(sk)).containsOnly(LocalDate.of(2027, 1, 13));
        webhook(TawqiUji.tolak(TawqiUji.dokumen().getLast(), "SIGNER_REJECTED", "Perbaiki jadwal"));
        assertThat(tanggalKeputusan(sk)).containsExactly(null, null);

        JamUji.pada(LocalDateTime.of(2027, 1, 14, 9, 0));
        keputusan.ajukan(sk, "Uji tanpa telaah");
        JamUji.pada(LocalDateTime.of(2027, 1, 18, 9, 0));
        webhook(TawqiUji.tandatangani(TawqiUji.dokumen().getLast()));
        assertThat(tanggalKeputusan(sk)).containsOnly(LocalDate.of(2027, 1, 14));
        assertThat(baca("/naskah/" + id).teks("tanggal")).isEqualTo("2027-01-14");
    }

    @Test
    void ti86SalahSatuTanggalBerlaku() {
        Map<String, Object> p = kalender("k-1");
        bagianKeputusan(p).put("berlakuSejakDitetapkan", true);
        ditolakHttp(422, "isi_tidak_sesuai", "keputusan.tanggalBerlaku", p);
        bagianKeputusan(p).remove("tanggalBerlaku");
        bagianKeputusan(p).put("berlakuSejakDitetapkan", false);
        ditolakHttp(422, "isi_tidak_lengkap", "keputusan.berlakuSejakDitetapkan", p);
        ditolak("tanggal_berlaku_ganda", () -> keputusan.buatDraf(new LayananKeputusan.Draf("KET", "AK", "Kalender",
            "Kota Contoh", LocalDate.of(2027, 1, 11), true, null)));
        ditolak("tanggal_berlaku_wajib", () -> keputusan.buatDraf(new LayananKeputusan.Draf("KET", "AK", "Kalender",
            "Kota Contoh", null, false, null)));
    }

    @Test
    void ti87Verifikasi() {
        UUID id = minta(surat("r-1"));
        proses();
        assertThat(baca("/naskah/" + id).isi().get("verifikasi").isNull()).isTrue();
        TawqiUji.Dokumen d = TawqiUji.satuDokumen();
        webhook(TawqiUji.tandatangani(d));
        String url = "https://verifikasi.contoh.invalid/d/" + d.kode;
        JsonNode v = baca("/naskah/" + id).isi().get("verifikasi");
        assertThat(v.get("kode").asString()).isEqualTo(d.kode);
        assertThat(v.get("url").asString()).isEqualTo(url);
        proses();
        assertThat(JSON.readTree(penerima.diterima().getFirst().badan()).get("naskah").get("verifikasi")).isEqualTo(v);
        akhiri(id, "cabut", "Salah data");
        assertThat(baca("/naskah/" + id).isi().get("verifikasi")).isEqualTo(v);

        UUID sk = minta(kalender("k-1"));
        UUID k = permintaan.baris(sk).keputusanId();
        keputusan.tambahPembaca(k, new LayananKeputusan.Pembaca("semua_pegawai", null));
        keputusan.ajukan(k, "Uji tanpa telaah");
        assertThat(baca("/naskah/" + sk).isi().get("verifikasi").isNull()).isTrue();
        webhook(TawqiUji.tandatangani(TawqiUji.dokumen().getLast()));
        assertThat(baca("/naskah/" + sk).isi().get("verifikasi").get("kode").asString()).isEqualTo(TawqiUji.dokumen().getLast().kode);
    }

    @Test
    void ti88SelTabelKosong() {
        Map<String, Object> p = surat("r-1");
        java.util.function.Function<String, List<Map<String, Object>>> tabel = sel -> List.of(peta("tipe", "tabel",
            "kolom", List.of(peta("judul", "Kegiatan", "lebar", 1, "rata", "kiri"), peta("judul", "Catatan", "lebar", 1, "rata", "kiri")),
            "baris", List.of(java.util.Arrays.asList("Kunjungan", sel))));
        p.put("blok", tabel.apply(null));
        ditolakHttp(422, "isi_tidak_sesuai", "sel", p);
        p.put("blok", tabel.apply(""));
        assertThat(teksPdf(pratinjau(p).mentah())).contains("Kunjungan", "Catatan");
        minta(p);
    }

    // --- Closed documents

    @Test
    void ti60Dan61Tertutup() {
        UUID id = tertanda(keterangan("r-1"));
        UUID nomor = permintaan.baris(id).nomorId();
        KueriRegister.Filter nama = new KueriRegister.Filter("Putri", null, null, null, null, null, null);
        KueriRegister.Filter teks = new KueriRegister.Filter("001/S-WK1", null, null, null, null, null, null);
        Pengguna joko = pegawai("joko");
        assertThat(kueriRegister.cari(nama, joko)).isEmpty();
        assertThat(kueriRegister.cari(teks, joko)).singleElement().satisfies(b -> {
            assertThat(b.perihal()).isNull();
            assertThat(b.terbaca()).isFalse();
            assertThat(b.tanggal()).isEqualTo("2027-01-11");
        });
        assertThat(register.nomor(nomor).terbacaOleh(joko)).isFalse();
        assertThat(permintaan.baris(id).terbacaOleh(joko)).isFalse();
        for (Pengguna p : List.of(admin(), pegawai("budi"))) {
            assertThat(kueriRegister.cari(nama, p)).singleElement().satisfies(b -> assertThat(b.perihal()).contains("Putri Contoh"));
            assertThat(register.nomor(nomor).terbacaOleh(p)).isTrue();
            assertThat(permintaan.baris(id).terbacaOleh(p)).isTrue();
        }
        assertThat(kueriRegister.aplikasiPengirim(nomor)).contains("Aplikasi siakad");
        assertThat(db.sql("select uraian from jejak").query(String.class).list()).noneMatch(u -> u.contains("Putri"));
    }
}
