package id.ac.tazkia.tatakelola.strategi;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.akses.LayananToken;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.IOException;
import java.io.InputStream;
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
import tools.jackson.dataformat.yaml.YAMLMapper;

/** The agent API of the Strategy module, TS-34 and TS-90 to TS-92, over HTTP with personal tokens. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class ApiStrategiTest {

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
    LayananStrategi layanan;
    @Autowired
    KueriStrategi kueri;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;

    record Jawab(int status, JsonNode isi) {
    }

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(SkenarioStrategiTest.sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(SkenarioStrategiTest.sumber("/register/register-contoh.yaml"));
        jenis.impor(SkenarioStrategiTest.sumber("/kegiatan/jenis-kegiatan.yaml").readAllBytes());
        jenis.impor(SkenarioStrategiTest.sumber("/strategi/jenis-kegiatan-strategi.yaml").readAllBytes());
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        perubahan.berlakukanLangsung(new Perubahan(null, "Fungsi perencanaan dan kepala TI", LocalDate.parse("2027-01-01"), "hari",
            "sk", "SOTK", "impor"), List.of(
                new ItemPerubahan.TugaskanFungsi("perencanaan", h.id("stmik"), null, h.id("wk1"), null),
                new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        JamUji.pada(LocalDateTime.of(2027, 3, 1, 9, 0));
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
    }

    final Map<String, String> tokens = new java.util.HashMap<>();

    String tokenUntuk(String ref) {
        return tokens.computeIfAbsent(ref, this::tokenBaru);
    }

    String tokenBaru(String ref) {
        Pelaku.tetapkan(uji.akun(h.id(ref)));
        String t = token.buat("Agen " + ref, LocalDate.of(2027, 4, 1));
        Pelaku.hapus();
        return t;
    }

    Jawab kirim(String jalur, String rahasia, Object badan) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/strategi" + jalur));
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

    Jawab ok(int status, Jawab j) {
        assertThat(j.status()).as(String.valueOf(j.isi())).isEqualTo(status);
        return j;
    }

    RantaiUji rantai() {
        return new RantaiUji(layanan, kueri, h, ref -> uji.akun(h.id(ref))).muat("/strategi/rantai-contoh.yaml",
            LocalDate.parse("2027-01-01"));
    }

    @Test
    void ts90MembacaVersi() {
        RantaiUji r = rantai();
        String eko = tokenUntuk("eko");
        JsonNode v = ok(200, kirim("/versi/" + r.versi.get("RENSTRA-2027"), eko, null)).isi();
        assertThat(v.path("versi").path("rencanaKode").asString()).isEqualTo("RENSTRA-2027");
        assertThat(v.path("pernyataan")).hasSize(5);
        assertThat(v.path("turunan")).hasSize(5);
        assertThat(v.path("turunan").get(0).path("kontribusi").asString()).isNotBlank();
        assertThat(v.path("indikator")).hasSize(3);
        assertThat(v.path("target")).hasSize(9);
        assertThat(v.path("temuan").toString()).contains("tanpa_induk");

        assertThat(ok(200, kirim("/rencana", eko, null)).isi()).hasSize(6);
        assertThat(ok(200, kirim("/rencana/" + r.rencana.get("RENSTRA-2027") + "/versi", eko, null)).isi()).hasSize(1);
        assertThat(ok(200, kirim("/temuan?versi=" + r.versi.get("RENSTRA-2027"), eko, null)).isi()).isNotEmpty();
        assertThat(ok(200, kirim("/pernyataan/" + r.p("RENSTRA-2027", "S1") + "/jejak", eko, null)).isi()
            .path("atas").toString()).contains("T1");
        assertThat(ok(200, kirim("/indikator?tanggal=2027-03-01", eko, null)).isi()).hasSize(7);
        assertThat(ok(200, kirim("/capaian?indikator=IND-PKM&unit=" + h.id("stmik") + "&periode=2027", eko, null)).isi()
            .path("asal").asString()).isEqualTo("hitung");
        assertThat(ok(200, kirim("/capaian/laporan?periode=2027&tanggal=2027-03-01", eko, null)).isi()).isEmpty();
        assertThat(ok(200, kirim("/dugaan", eko, null)).isi()).isEmpty();

        assertThat(ok(404, kirim("/versi/" + UUID.randomUUID(), eko, null)).isi().path("aturan").asString()).isEqualTo("tidak_ada");
        assertThat(ok(400, kirim("/temuan?versi=bukan-uuid", eko, null)).isi().path("aturan").asString())
            .isEqualTo("permintaan_tidak_sah");
    }

    @Test
    void ts34AgenMengajukanDugaan() {
        RantaiUji r = rantai();
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("jenis", "kontradiksi");
        d.put("subjek", List.of("pernyataan:" + r.p("RENSTRA-2027", "S1"), "pernyataan:" + r.p("VMTS-STMIK", "T1")));
        d.put("alasan", "S1 bertentangan dengan T1");
        UUID id = UUID.fromString(ok(201, kirim("/dugaan", tokenUntuk("fajar"), d)).isi().path("id").asString());
        KueriStrategi.Dugaan x = kueri.satuDugaan(id);
        assertThat(x.sumber()).isEqualTo("agen");
        assertThat(x.alasan()).isEqualTo("S1 bertentangan dengan T1");
        assertThat(x.status()).isEqualTo("terbuka");
        assertThat(ok(403, kirim("/dugaan", tokenUntuk("eko"), d)).isi().path("aturan").asString()).isEqualTo("izin_kurang");
        d.put("subjek", List.of("pernyataan:" + UUID.randomUUID()));
        assertThat(ok(422, kirim("/dugaan", tokenUntuk("fajar"), d)).isi().path("aturan").asString()).isEqualTo("dugaan_subjek_sah");
    }

    /** TS-91: the chain of the starting point entered through the API, with arsip. */
    @Test
    void ts91RantaiMelaluiApi() throws IOException {
        JsonNode akar;
        try (InputStream in = ApiStrategiTest.class.getResourceAsStream("/strategi/rantai-contoh.yaml")) {
            akar = YAMLMapper.builder().build().readTree(in);
        }
        String budi = tokenUntuk("budi");
        String dedi = tokenUntuk("dedi");
        for (JsonNode i : akar.path("indikator")) {
            Map<String, Object> isian = new LinkedHashMap<>();
            isian.put("kode", i.path("kode").asString());
            isian.put("nama", i.path("nama").asString());
            isian.put("definisi", i.path("definisi").asString());
            isian.put("satuan", i.path("satuan").asString());
            isian.put("skalaKode", teks(i, "skala"));
            isian.put("arah", i.path("arah").asString());
            isian.put("metode", i.path("metode").asString());
            isian.put("pengukur", teks(i, "pengukur"));
            isian.put("parameter", teks(i, "parameter"));
            isian.put("sumberLuar", teks(i, "sumber_luar"));
            isian.put("rujukanLuar", teks(i, "rujukan_luar"));
            isian.put("jenisPeriode", i.path("jenis_periode").asString());
            isian.put("jabatanId", h.id(i.path("jabatan").asString()));
            isian.put("fungsi", null);
            isian.put("agregasi", i.path("agregasi").asString());
            isian.put("bobotIndikator", teks(i, "bobot_indikator"));
            isian.put("arsip", true);
            ok(201, kirim("/indikator", budi, Map.of("mulai", "2027-01-01", "isian", isian)));
        }
        Map<String, UUID> pernyataan = new LinkedHashMap<>();
        for (JsonNode r : akar.path("rencana")) {
            String t = r.path("oleh").asString().equals("dedi") ? dedi : budi;
            String kode = r.path("kode").asString();
            Map<String, Object> rencana = new LinkedHashMap<>();
            rencana.put("jenis", r.path("jenis").asString());
            rencana.put("unitId", h.id(r.path("unit").asString()));
            rencana.put("kode", kode);
            rencana.put("judul", r.path("judul").asString());
            rencana.put("mulai", r.has("mulai") ? r.path("mulai").asInt() : null);
            rencana.put("sampai", r.has("sampai") ? r.path("sampai").asInt() : null);
            rencana.put("arsip", true);
            String versi = ok(201, kirim("/rencana", t, rencana)).isi().path("id").asString();
            int urutan = 1;
            for (JsonNode s : r.path("pernyataan")) {
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("jenis", s.path("jenis").asString());
                p.put("kode", s.path("kode").asString());
                p.put("teks", s.path("teks").asString());
                p.put("urutan", urutan++);
                p.put("jabatanId", s.has("jabatan") ? h.id(s.path("jabatan").asString()) : null);
                p.put("mulai", teks(s, "mulai"));
                p.put("selesai", teks(s, "selesai"));
                pernyataan.put(kode + "/" + s.path("kode").asString(),
                    UUID.fromString(ok(201, kirim("/versi/" + versi + "/pernyataan", t, p)).isi().path("id").asString()));
            }
            for (JsonNode s : r.path("pernyataan")) {
                for (JsonNode d : s.path("dari")) {
                    ok(201, kirim("/pernyataan/" + pernyataan.get(kode + "/" + s.path("kode").asString()) + "/turunan", t,
                        Map.of("atasRencana", d.path("rencana").asString(), "atasKode", d.path("kode").asString(),
                            "kontribusi", d.path("kontribusi").asString())));
                }
            }
            for (JsonNode x : r.path("indikator")) {
                ok(201, kirim("/versi/" + versi + "/indikator", t, Map.of("pernyataan",
                    pernyataan.get(kode + "/" + x.path("pernyataan").asString()), "indikator", x.path("kode").asString(),
                    "klasifikasi", x.path("klasifikasi").asString())));
            }
            for (JsonNode x : r.path("target")) {
                Map<String, Object> g = new LinkedHashMap<>();
                g.put("indikatorKode", x.path("indikator").asString());
                g.put("unitId", h.id(x.path("unit").asString()));
                g.put("periode", x.path("periode").asString());
                g.put("nilai", x.has("nilai") ? x.path("nilai").asInt() : null);
                g.put("peringkat", teks(x, "peringkat"));
                ok(201, kirim("/versi/" + versi + "/target", t, g));
            }
        }
        assertThat(kueri.rencana()).hasSize(6).allSatisfy(x -> assertThat(kueri.versi(x.versiDrafId()).arsip()).isTrue());
        UUID renstra = kueri.rencanaKode("RENSTRA-2027").orElseThrow().versiDrafId();
        assertThat(kueri.pernyataan(renstra)).hasSize(5);
        assertThat(kueri.turunan(renstra)).hasSize(5);
        assertThat(kueri.target(renstra)).hasSize(9);

        // The current documents adopted by the decree that adopted them.
        Pelaku.tetapkan(uji.akun(h.id("wati")));
        UUID k = keputusan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Contoh", "07/YBC/2027", LocalDate.parse("2027-01-05"),
            LocalDate.parse("2027-01-05"), LocalDate.parse("2027-01-05"), null, "Rencana Strategis", null,
            List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf", PDF));
        Pelaku.hapus();
        ok(200, kirim("/versi/" + renstra + "/arsip", budi, Map.of("keputusan", k)));
        assertThat(kueri.versi(renstra).status()).isEqualTo("berlaku");

        Map<String, Object> c = new LinkedHashMap<>();
        c.put("indikator", "IND-MOU");
        c.put("unit", h.id("stmik"));
        c.put("periode", "2027");
        c.put("nilai", 1);
        c.put("peringkat", null);
        c.put("bukti", List.of("pernyataan:" + pernyataan.get("RENSTRA-2027/S2")));
        assertThat(ok(422, kirim("/capaian", tokenUntuk("wati"), c)).isi().path("aturan").asString())
            .isEqualTo("capaian_baseline_wajib");
        c.put("baseline", false);
        ok(201, kirim("/capaian", tokenUntuk("wati"), c));
        assertThat(ok(400, kirim("/rencana", budi, "{bukan json")).isi().path("aturan").asString()).isEqualTo("permintaan_tidak_sah");
    }

    static String teks(JsonNode n, String medan) {
        return n.has(medan) ? n.path(medan).asString() : null;
    }

    /** TS-92: every endpoint of ApiStrategiController is in the agent guide. */
    @Test
    void ts92PanduanLengkap() throws IOException {
        String panduan = Files.readString(Path.of("docs/api/strategi.md"));
        String kode = Files.readString(Path.of("src/main/java/id/ac/tazkia/tatakelola/strategi/ApiStrategiController.java"));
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
        assertThat(n).isEqualTo(18);
        assertThat(hilang).as("endpoint tanpa panduan di docs/api/strategi.md").isEmpty();
    }
}
