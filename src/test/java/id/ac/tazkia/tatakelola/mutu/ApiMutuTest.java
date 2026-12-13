package id.ac.tazkia.tatakelola.mutu;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.akses.LayananToken;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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

/** The agent API of the Quality module, TQ-110 to TQ-114 and QC-80, over HTTP with personal tokens. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class ApiMutuTest {

    static final ObjectMapper JSON = JsonMapper.builder().build();
    static final byte[] PDF = "%PDF-1.4\n% arsip\n".getBytes(StandardCharsets.US_ASCII);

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
    LayananToken token;
    @Autowired
    LayananJenisKegiatan jenis;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    KueriStrategi kueriStrategi;
    @Autowired
    KueriKegiatan kueriKegiatan;
    @Autowired
    KueriMutu kueri;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;
    final Map<String, String> tokens = new HashMap<>();

    record Jawab(int status, JsonNode isi) {
    }

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(SkenarioMutuTest.sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(SkenarioMutuTest.sumber("/register/register-contoh.yaml"));
        jenis.impor(SkenarioMutuTest.sumber("/kegiatan/jenis-kegiatan.yaml").readAllBytes());
        jenis.impor(SkenarioMutuTest.sumber("/mutu/jenis-kegiatan-mutu.yaml").readAllBytes());
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        perubahan.berlakukanLangsung(new Perubahan(null, "Kepala TI", LocalDate.parse("2024-01-01"), "hari", "sk", "SOTK", "impor"),
            List.of(new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        JamUji.pada(LocalDateTime.of(2027, 3, 1, 9, 0));
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
    }

    String tokenUntuk(String ref) {
        return tokens.computeIfAbsent(ref, r -> {
            Pelaku.tetapkan(uji.akun(h.id(r)));
            String t = token.buat("Agen " + r, LocalDate.of(2027, 4, 1));
            Pelaku.hapus();
            return t;
        });
    }

    Jawab kirim(String jalur, String rahasia, Object badan) {
        try {
            String alamat = jalur.startsWith("/api/") ? jalur : "/api/v1/mutu" + jalur;
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + alamat));
            b.header("Authorization", "Bearer " + rahasia);
            if (badan == null) {
                b.GET();
            } else {
                b.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(
                    badan instanceof String s ? s : JSON.writeValueAsString(badan)));
            }
            HttpResponse<String> x = HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofString());
            return new Jawab(x.statusCode(), x.body().isBlank() ? null : JSON.readTree(x.body()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    static Jawab ok(int status, Jawab j) {
        assertThat(j.status()).as(String.valueOf(j.isi())).isEqualTo(status);
        return j;
    }

    static UUID id(Jawab j) {
        return UUID.fromString(j.isi().path("id").asString());
    }

    static Map<String, Object> peta(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    UUID keputusanArsip(String nomor, String tentang, String tanggal) {
        Pelaku.tetapkan(uji.akun(h.id("wati")));
        UUID k = keputusan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Contoh", nomor, LocalDate.parse(tanggal),
            LocalDate.parse(tanggal), LocalDate.parse(tanggal), null, tentang, null,
            List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf", PDF));
        Pelaku.hapus();
        return k;
    }

    /** QC-80 through the API: the standards book in force with one standard and one statement. */
    UUID bukuStandar(String fajar) {
        UUID versi = id(ok(201, kirim("/api/v1/strategi/rencana", fajar, peta("jenis", "standar", "unitId", h.id("stmik"), "kode",
            "STANDAR-2024", "judul", "Standar Mutu 2024", "mulai", null, "sampai", null, "arsip", true))));
        ok(201, kirim("/standar/" + versi + "/standar", fajar, peta("kode", "B.1", "teks", "Standar kerja sama", "urutan", 1,
            "kelompok", "melampaui")));
        UUID butir = id(ok(201, kirim("/standar/" + versi + "/butir", fajar, peta("indukKode", "B.1", "kode", "B.1.1", "teks",
            "Sekurang-kurangnya satu MoU industri baru setiap tahun", "urutan", 2, "abcd", peta("audience", "Institusi", "behavior",
                "menandatangani MoU", "condition", "setiap tahun", "degree", "satu")))));
        ok(201, kirim("/pernyataan/" + butir + "/rujukan", fajar, peta("jenis", "akreditasi", "rujukan", "Instrumen contoh butir 7")));
        UUID yayasan = keputusanArsip("02/YBC/2024", "Persetujuan Standar Mutu 2024", "2024-02-20");
        UUID penetapan = keputusanArsip("03/YBC/2024", "Penetapan Standar Mutu 2024", "2024-03-01");
        ok(200, kirim("/standar/" + versi + "/yayasan", fajar, peta("keputusan", yayasan)));
        ok(200, kirim("/api/v1/strategi/versi/" + versi + "/arsip", fajar, peta("keputusan", penetapan)));
        return versi;
    }

    @Test
    void qc80Tq110AuditArsip() {
        String fajar = tokenUntuk("fajar");
        UUID versi = bukuStandar(fajar);
        JsonNode buku = ok(200, kirim("/standar/" + versi, fajar, null)).isi();
        assertThat(buku).hasSize(2);
        assertThat(buku.get(1).path("audience").asString()).isEqualTo("Institusi");
        assertThat(buku.get(1).path("rujukan").get(0).asString()).contains("Instrumen contoh");
        assertThat(kueriStrategi.versi(versi).status()).isEqualTo("berlaku");
        assertThat(kueri.persetujuanYayasan(versi)).isNotNull();

        UUID audit = id(ok(201, kirim("/audit", fajar, peta("kode", "AMI-2025", "tahunAkademik", "2024/2025", "tujuan",
            "Audit mutu internal 2025", "rencanaStandarKode", "STANDAR-2024", "tinjauanMulai", "2024-09-01", "tinjauanSampai",
            "2025-03-31", "arsip", true))));
        UUID auditi = id(ok(201, kirim("/audit/" + audit + "/auditi", fajar, peta("unitId", h.id("ti"), "mulai", "2025-04-15",
            "selesai", "2025-04-15", "standar", List.of("B.1"), "tempat", "Ruang rapat", "moda", "luring"))));
        ok(200, kirim("/auditi/" + auditi + "/auditor", fajar, peta("orang", h.id("nina"), "peran", "ketua")));
        ok(200, kirim("/audit/" + audit + "/arsip", fajar, "{}"));
        UUID temuan = id(ok(201, kirim("/auditi/" + auditi + "/temuan", fajar, peta("pernyataanKode", "B.1.1", "kategori", "kts_minor",
            "kondisi", "Belum ada MoU industri baru", "akarPenyebab", "Penjajakan tidak dijadwalkan", "akibat", "Kerja sama tetap",
            "rekomendasi", "Jadwalkan penjajakan", "bukti", List.of()))));
        ok(200, kirim("/auditi/" + auditi + "/final", fajar, peta("tanggal", "2025-04-30")));
        UUID rtl = id(ok(201, kirim("/temuan/" + temuan + "/rtl", fajar, peta("tindakan", "Jajaki mitra industri", "tenggat",
            "2025-06-19"))));

        KueriMutu.Temuan t = kueri.temuan(temuan);
        assertThat(t.statusKonfirmasi()).isEqualTo("diterima");
        assertThat(t.terbuka()).isTrue();
        assertThat(kueriKegiatan.tindakLanjutLewat(LocalDate.parse("2027-03-01"))).extracting(KueriKegiatan.TindakLanjut::id).contains(rtl);
        assertThat(kueri.auditi(auditi).laporanFinalPada()).isEqualTo(LocalDate.parse("2025-04-30"));

        String eko = tokenUntuk("eko");
        JsonNode a = ok(200, kirim("/audit/" + audit, eko, null)).isi();
        assertThat(a.path("audit").path("kode").asString()).isEqualTo("AMI-2025");
        assertThat(a.path("konsolidasi").path("perKategori").path("kts_minor").asInt()).isEqualTo(1);
        // Without a position: figures, not the report, its findings, or what is done about them (TU-50, TU-51).
        assertThat(ok(404, kirim("/auditi/" + auditi, eko, null)).isi().path("aturan").asString()).isEqualTo("auditi_tidak_ada");
        assertThat(ok(200, kirim("/temuan?audit=" + audit, eko, null)).isi()).isEmpty();
        JsonNode s = ok(200, kirim("/api/v1/status?rujukan=temuan:" + temuan, eko, null)).isi();
        assertThat(s.path("judul").asString()).isEqualTo("Temuan " + t.kode());
        assertThat(s.path("keadaan").isNull()).isTrue();
        String kunjungan = ok(200, kirim("/api/v1/kegiatan/" + kueri.auditi(auditi).kegiatanId(), eko, null)).isi().toString();
        assertThat(kunjungan).contains(rtl.toString()).doesNotContain("Jajaki mitra industri");

        String agus = tokenUntuk("agus");
        JsonNode x = ok(200, kirim("/auditi/" + auditi, agus, null)).isi();
        assertThat(x.path("temuan").get(0).path("kode").asString()).startsWith("2025-AMI-");
        assertThat(ok(200, kirim("/temuan?audit=" + audit, agus, null)).isi().get(0).path("tindakLanjutId").asString())
            .isEqualTo(rtl.toString());
        assertThat(ok(200, kirim("/audit", eko, null)).isi()).hasSize(1);
    }

    @Test
    void tq111BukanPengelola() {
        String eko = tokenUntuk("eko");
        JsonNode j = ok(403, kirim("/audit", eko, peta("kode", "AMI-2027", "tahunAkademik", "2026/2027", "tujuan", "Tujuan",
            "rencanaStandarKode", "STANDAR-2024", "tinjauanMulai", "2026-09-01", "tinjauanSampai", "2027-08-31", "arsip", false))).isi();
        assertThat(j.path("aturan").asString()).isEqualTo("izin_kurang");
        assertThat(ok(404, kirim("/audit/" + UUID.randomUUID(), eko, null)).isi().path("aturan").asString()).isEqualTo("audit_tidak_ada");
    }

    @Test
    void tq112RtmDanSurvei() {
        String fajar = tokenUntuk("fajar");
        Map<String, Object> kegiatan = peta("unitId", h.id("lpm"), "judul", "Survei kepuasan mahasiswa 2025", "mulai", "2025-05-10",
            "selesai", "2025-05-10", "tempat", "Daring", "moda", "daring", "penanggungJawab", h.id("fajar"), "peserta", List.of(),
            "asal", "arsip", "alasanTerlambat", null);
        Map<String, Object> survei = peta("kelompok", "mahasiswa", "periode", "2024/2025", "populasi", 40, "responden", 30);
        Map<String, Object> salah = new LinkedHashMap<>(survei);
        salah.put("jawaban", List.of(peta("responden", "Mahasiswa Contoh", "nilai", 4)));
        assertThat(ok(422, kirim("/survei", fajar, peta("kegiatan", kegiatan, "survei", salah))).isi().path("aturan").asString())
            .isEqualTo("survei_tanpa_jawaban");
        assertThat(ok(422, kirim("/survei", fajar, peta("kegiatan", kegiatan, "survei", survei, "responden", List.of()))).isi()
            .path("aturan").asString()).isEqualTo("survei_tanpa_jawaban");
        ok(201, kirim("/survei", fajar, peta("kegiatan", kegiatan, "survei", survei)));
        assertThat(kueri.daftarSurvei()).singleElement().satisfies(s -> assertThat(s.responden()).isEqualTo(30));

        Map<String, Object> rapat = peta("unitId", h.id("stmik"), "judul", "RTM 2025", "mulai", "2025-07-20", "selesai", "2025-07-20",
            "tempat", "Ruang rapat", "moda", "luring", "penanggungJawab", h.id("fajar"), "peserta", List.of(h.id("rina")), "asal", "arsip",
            "alasanTerlambat", null);
        UUID rtm = id(ok(201, kirim("/rtm", fajar, peta("kegiatan", rapat, "tinjauanMulai", "2024-09-01", "tinjauanSampai", "2025-07-19"))));
        ok(201, kirim("/rtm/" + rtm + "/putusan", fajar, peta("uraian", "Susun SOP penjajakan mitra", "jabatan", h.id("kabag_apk"),
            "tenggat", "2025-12-31", "menjawab", null)));
        ok(200, kirim("/rtm/" + rtm + "/bekukan", fajar, "{}"));
        String eko = tokenUntuk("eko");
        assertThat(ok(404, kirim("/rtm/" + rtm, eko, null)).isi().path("aturan").asString()).isEqualTo("rtm_tidak_ada");
        assertThat(ok(200, kirim("/rtm", eko, null)).isi()).isEmpty();
        String budi = tokenUntuk("budi");
        JsonNode r = ok(200, kirim("/rtm/" + rtm, budi, null)).isi();
        assertThat(r.path("masukan").path("dibekukanPada").isNull()).isFalse();
        assertThat(r.path("masukan").path("survei")).hasSize(1);
        assertThat(r.path("putusan").get(0).path("uraian").asString()).isEqualTo("Susun SOP penjajakan mitra");
        assertThat(ok(200, kirim("/rtm", budi, null)).isi()).hasSize(1);
        assertThat(ok(422, kirim("/rtm/" + rtm + "/bekukan", fajar, "{}")).isi().path("aturan").asString())
            .isEqualTo("rtm_sudah_dibekukan");
    }

    @Test
    void tq113DugaanDuplikat() {
        String fajar = tokenUntuk("fajar");
        UUID versi = id(ok(201, kirim("/api/v1/strategi/rencana", fajar, peta("jenis", "standar", "unitId", h.id("stmik"), "kode",
            "STANDAR-2027", "judul", "Standar Mutu 2027", "mulai", null, "sampai", null, "arsip", false))));
        ok(201, kirim("/standar/" + versi + "/standar", fajar, peta("kode", "B.1", "teks", "Standar kerja sama", "urutan", 1,
            "kelompok", "melampaui")));
        List<UUID> butir = new ArrayList<>();
        for (String kode : List.of("B.1.1", "B.1.2")) {
            butir.add(id(ok(201, kirim("/standar/" + versi + "/butir", fajar, peta("indukKode", "B.1", "kode", kode, "teks",
                "Satu MoU industri baru tiap tahun", "urutan", butir.size() + 2, "abcd", peta("audience", "Institusi", "behavior",
                    "menandatangani MoU", "condition", "tiap tahun", "degree", "satu"))))));
        }
        UUID d = id(ok(201, kirim("/api/v1/strategi/dugaan", fajar, peta("jenis", "duplikat", "subjek", List.of("pernyataan:" + butir.get(0),
            "pernyataan:" + butir.get(1)), "alasan", "Dua pernyataan meminta hal yang sama"))));
        assertThat(kueriStrategi.satuDugaan(d).status()).isEqualTo("terbuka");
    }

    @Test
    void tq114PanduanLengkap() throws IOException {
        String panduan = Files.readString(Path.of("docs/api/mutu.md"));
        String kode = Files.readString(Path.of("src/main/java/id/ac/tazkia/tatakelola/mutu/ApiMutuController.java"));
        Matcher m = Pattern.compile("@(Get|Post)Mapping\\(\"([^\"]+)\"").matcher(kode);
        List<String> hilang = new ArrayList<>();
        int n = 0;
        while (m.find()) {
            n++;
            String jalur = m.group(1).toUpperCase() + " " + m.group(2);
            if (!panduan.contains("`" + jalur)) {
                hilang.add(jalur);
            }
        }
        assertThat(n).isGreaterThan(20);
        assertThat(hilang).as("endpoint tanpa panduan di docs/api/mutu.md").isEmpty();
    }
}
