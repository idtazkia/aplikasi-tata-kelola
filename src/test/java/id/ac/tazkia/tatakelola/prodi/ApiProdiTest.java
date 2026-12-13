package id.ac.tazkia.tatakelola.prodi;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.akses.LayananToken;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import java.io.IOException;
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

/** The archive through the agent API, TP-50 to TP-52, over HTTP with personal tokens. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class ApiProdiTest {

    static final ObjectMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    int port;
    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah imporSejarah;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;
    @Autowired
    LayananAkses akses;
    @Autowired
    LayananToken token;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    LayananProdi layanan;
    @Autowired
    KueriProdi kueri;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;

    record Jawab(int status, JsonNode isi) {
    }

    @BeforeEach
    void mulai() {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(SkenarioProdiTest.sumber("/organisasi/sejarah-contoh.yaml"));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        Pelaku.tetapkan(uji.akun(h.id("wati")));
        layanan.tambahLembaga("lam_contoh", "LAM Informatika Contoh", LocalDate.of(2003, 1, 1));
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
    }

    String tokenUntuk(String ref) {
        Pelaku.tetapkan(uji.akun(h.id(ref)));
        return token.buat("Agen " + ref, LocalDate.of(2027, 2, 10));
    }

    UUID sk(String nomor, String berlaku, String sampai) {
        Pelaku.tetapkan(uji.akun(h.id("wati")));
        LocalDate b = LocalDate.parse(berlaku);
        return keputusan.catatEksternal(new LayananKeputusan.Eksternal("Kementerian Contoh", nomor, b, b, b,
            sampai == null ? null : LocalDate.parse(sampai), "Keputusan " + nomor, null,
            List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf",
            "%PDF-1.4\n% uji\n".getBytes(StandardCharsets.US_ASCII)));
    }

    Jawab kirim(String jalur, String rahasia, Object badan) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + jalur))
                .header("Authorization", "Bearer " + rahasia);
            if (badan == null) {
                b.GET();
            } else {
                b.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(badan)));
            }
            HttpResponse<String> x = HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofString());
            return new Jawab(x.statusCode(), x.body().isBlank() ? null : JSON.readTree(x.body()));
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    Map<String, Object> si(UUID izin) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("jenjang", "S1");
        m.put("nama", "Sistem Informasi");
        m.put("gelar", "S.Kom.");
        m.put("rumpun", "Ilmu Komputer");
        m.put("unitId", h.id("si"));
        m.put("keputusanIzin", izin);
        m.put("mulai", "2023-08-01");
        return m;
    }

    @Test
    void tp50Tp51Arsip() {
        UUID izin = sk("002/IZIN/2023", "2023-08-01", null);
        UUID ak = sk("296/AK/2026", "2026-06-26", "2027-12-31");
        String wati = tokenUntuk("wati");
        Jawab p = kirim("/prodi/terpasang", wati, si(izin));
        assertThat(p.status()).as(String.valueOf(p.isi())).isEqualTo(201);
        UUID id = UUID.fromString(p.isi().get("id").asString());
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("unitId", h.id("si"));
        a.put("lembaga", "lam_contoh");
        a.put("nomor", "296/AK/2026");
        a.put("peringkat", "Baik");
        a.put("mulai", "2026-06-26");
        a.put("sampai", "2027-12-31");
        a.put("keputusanId", ak);
        a.put("menggantikan", null);
        assertThat(kirim("/akreditasi", wati, a).status()).isEqualTo(201);
        Jawab detail = kirim("/prodi/" + id, wati, null);
        assertThat(detail.isi().get("tahap").get(0).get("tahap").asString()).isEqualTo("beroperasi");
        assertThat(detail.isi().get("akreditasi").get(0).get("peringkat").asString()).isEqualTo("Baik");
        assertThat(db.sql("select count(*) from jejak where token = 'Agen wati'").query(Integer.class).single()).isGreaterThanOrEqualTo(2);

        // TP-51
        String dewi = tokenUntuk("dewi");
        Jawab x = kirim("/prodi/terpasang", dewi, si(izin));
        assertThat(x.status()).isEqualTo(403);
        assertThat(x.isi().get("aturan").asString()).isEqualTo("izin_kurang");
    }

    /** TP-53: the administrator adds an accreditor; others may not, and a code is used once. */
    @Test
    void tp53LembagaAkreditasi() {
        Map<String, Object> ban = Map.of("kode", "ban_contoh", "nama", "Badan Akreditasi Contoh", "mulai", "2003-01-01");
        assertThat(kirim("/lembaga-akreditasi", tokenUntuk("dewi"), ban).status()).isEqualTo(403);
        String wati = tokenUntuk("wati");
        assertThat(kirim("/lembaga-akreditasi", wati, ban).status()).isEqualTo(204);
        assertThat(kirim("/lembaga-akreditasi", wati, null).isi().toString()).contains("ban_contoh", "lam_contoh");
        assertThat(kirim("/lembaga-akreditasi", wati, ban).isi().get("aturan").asString()).isEqualTo("lembaga_akreditasi_pkey");
        assertThat(kirim("/lembaga-akreditasi", wati, Map.of("kode", "x", "nama", "X")).isi().get("aturan").asString())
            .isEqualTo("lembaga_wajib");
    }

    /** TP-52: every endpoint of ApiProdiController is in the agent guide. */
    @Test
    void tp52PanduanLengkap() throws IOException {
        String panduan = Files.readString(Path.of("docs/api/prodi.md"));
        String kode = Files.readString(Path.of("src/main/java/id/ac/tazkia/tatakelola/prodi/ApiProdiController.java"));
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
        assertThat(n).isGreaterThan(10);
        assertThat(hilang).as("endpoint tanpa panduan di docs/api/prodi.md").isEmpty();
    }
}
