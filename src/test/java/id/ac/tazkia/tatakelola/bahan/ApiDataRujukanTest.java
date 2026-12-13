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

/** The agent API of reference data over HTTP with personal tokens: an agent drafts, a person publishes. */
class ApiDataRujukanTest extends DasarBahan {

    static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    LayananToken token;

    String tokenUntuk(String ref) {
        return oleh(ref, () -> token.buat("Agen " + ref, t("2027-02-01")));
    }

    JsonNode kirim(String metode, String jalur, String rahasia, Object badan, int harap) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/data-rujukan" + jalur))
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
        String tono = tokenUntuk("tono");
        String eko = tokenUntuk("eko");
        Pelaku.hapus();
        String topik = kirim("POST", "/unit/" + h.id("lab") + "/topik", tono, Map.of("nama", TOPIK), 201).path("id").asString();
        assertThat(kirim("GET", "/unit/" + h.id("lab") + "/topik", tono, null, 200).get(0).path("versiTerakhir").isNull()).isTrue();
        String l = kirim("POST", "/topik/" + topik + "/lembar", tono, Map.of("perTanggal", "2027-01-08"), 201).path("id").asString();
        JsonNode isi = kirim("PUT", "/lembar/" + l, tono, Map.of("perTanggal", "2027-01-08", "baris",
            List.of(Map.of("label", "Jumlah komputer", "nilai", "40", "satuan", "unit"))), 200);
        assertThat(isi.path("lembar").path("status").asString()).isEqualTo("draf");
        assertThat(isi.path("baris").get(0).path("nilai").asString()).isEqualTo("40");
        assertThat(kirim("PUT", "/lembar/" + l, tono, Map.of("perTanggal", "2027-01-08"), 422).path("aturan").asString()).isEqualTo("lembar_kosong");

        kirim("POST", "/topik/" + topik + "/lembar", eko, Map.of("perTanggal", "2027-01-08"), 403);
        assertThat(kirim("GET", "/lembar/" + l, eko, null, 404).path("aturan").asString()).isEqualTo("lembar_tidak_ada");
        assertThat(kirim("GET", "", eko, null, 200)).isEmpty();

        UUID n = UUID.fromString(kirim("POST", "/lembar/" + l + "/memo", tono, Map.of("tempat", "Kota Contoh", "klas", "SP"), 201).path("id").asString());
        sebagai("tono");
        tandatangani(n);
        assertThat(kirim("GET", "?cari=komputer", eko, null, 200).get(0).path("status").asString()).isEqualTo("terbit");
        assertThat(kirim("GET", "/lembar/" + l, eko, null, 200).path("baris")).hasSize(1);
    }

    @Test
    void panduanMemuatSemuaAlamat() throws IOException {
        String panduan = Files.readString(Path.of("docs/api/data-rujukan.md"));
        Matcher m = Pattern.compile("@(Get|Post|Put)Mapping\\(\"([^\"]+)\"")
            .matcher(Files.readString(Path.of("src/main/java/id/ac/tazkia/tatakelola/bahan/ApiDataRujukanController.java")));
        int n = 0;
        while (m.find()) {
            n++;
            assertThat(panduan).contains("`" + m.group(1).toUpperCase() + " " + m.group(2) + "`");
        }
        assertThat(n).isEqualTo(6);
    }
}
