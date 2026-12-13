package id.ac.tazkia.tatakelola.bahan;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.akses.LayananToken;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The agent API of interview material over HTTP with personal tokens: an agent drafts, a person publishes. */
class ApiBahanTest extends DasarSusunan {

    static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    LayananToken token;

    String tokenUntuk(String ref) {
        return oleh(ref, () -> token.buat("Agen " + ref, t("2027-02-01")));
    }

    JsonNode kirim(String metode, String jalur, String rahasia, Object badan, int harap) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/bahan" + jalur))
                .header("Authorization", "Bearer " + rahasia).header("Content-Type", "application/json");
            b.method(metode, badan == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(badan)));
            HttpResponse<String> x = HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofString());
            assertThat(x.statusCode()).as(jalur + " " + x.body()).isEqualTo(harap);
            return JSON.readTree(x.body());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Test
    void agenMenyusunOrangMenerbitkan() {
        String fajar = tokenUntuk("fajar");
        String eko = tokenUntuk("eko");
        Pelaku.hapus();
        Map<String, Object> baru = Map.of("keperluan", akreditasiTi, "kelompok", "mahasiswa", "programId", ti, "judul", "Bahan wawancara",
            "kegiatan", "Asesmen lapangan", "mulai", "2027-01-25", "selesai", "2027-02-05");
        kirim("POST", "/draf", eko, baru, 403);
        String b = kirim("POST", "/draf", fajar, baru, 201).path("id").asString();
        assertThat(kirim("GET", "/" + b + "/draf", fajar, null, 200).path("halangan").asString()).contains("belum memiliki bagian");
        JsonNode d = kirim("PUT", "/" + b + "/draf", fajar, Map.of("bagian", List.of(Map.of("judul", "Umum", "butir",
            List.of(Map.of("jenis", "teks", "teks", "Asesor datang dua hari."))))), 200);
        assertThat(d.path("halangan").isNull()).isTrue();
        assertThat(d.path("bagian").get(0).path("butir")).hasSize(1);
        assertThat(kirim("PUT", "/" + b + "/draf", fajar, Map.of(), 422).path("aturan").asString()).isEqualTo("susunan_bahan_wajib");
        // A refused composition leaves the one before it.
        kirim("PUT", "/" + b + "/draf", fajar, Map.of("bagian", List.of(Map.of("judul", "Lain", "butir", List.of(Map.of("jenis", "teks"))))), 422);
        assertThat(kirim("GET", "/" + b + "/draf", fajar, null, 200).path("bagian").get(0).path("judul").asString()).isEqualTo("Umum");
        kirim("GET", "/" + b, fajar, null, 404);

        sebagai("fajar");
        bahan.terbitkan(UUID.fromString(b));
        assertThat(kirim("GET", "/" + b, fajar, null, 200).path("isi").path("bagian")).hasSize(1);
        kirim("GET", "/" + b, eko, null, 404);
        assertThat(kirim("GET", "/terbit", eko, null, 200)).isEmpty();
        assertThat(kirim("GET", "/" + b + "/draf", fajar, null, 404).path("aturan").asString()).isEqualTo("draf_bahan_tidak_ada");
    }

    @Test
    void panduanMemuatSemuaAlamat() throws IOException {
        String panduan = Files.readString(Path.of("docs/api/bahan.md"));
        Matcher m = Pattern.compile("@(Get|Post|Put)Mapping\\(\"([^\"]+)\"")
            .matcher(Files.readString(Path.of("src/main/java/id/ac/tazkia/tatakelola/bahan/ApiBahanController.java")));
        int n = 0;
        while (m.find()) {
            n++;
            assertThat(panduan).contains("`" + m.group(1).toUpperCase() + " " + m.group(2) + "`");
        }
        assertThat(n).isEqualTo(5);
    }
}
