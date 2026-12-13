package id.ac.tazkia.tatakelola.akreditasi;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.akses.LayananToken;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** The agent API of the Accreditation module, TA-70 to TA-73, over HTTP with personal tokens. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiAkreditasiTest extends DasarAkreditasi {

    static final JsonMapper JSON = JsonMapper.builder().build();

    record Jawab(int status, byte[] isi) {

        JsonNode json() {
            return JSON.readTree(isi);
        }

        UUID id() {
            return UUID.fromString(json().path("id").asString());
        }

        Jawab kode(int harap) {
            assertThat(status).as(new String(isi, StandardCharsets.UTF_8)).isEqualTo(harap);
            return this;
        }
    }

    @LocalServerPort
    int port;
    @Autowired
    LayananToken token;

    String tokenUntuk(String ref) {
        Pelaku.tetapkan(akun(ref));
        String t = token.buat("Agen " + ref, t("2027-04-01"));
        Pelaku.hapus();
        return t;
    }

    Jawab kirim(String metode, String jalur, String rahasia, Object badan) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/akreditasi" + jalur))
                .header("Authorization", "Bearer " + rahasia).header("Content-Type", "application/json");
            b.method(metode, badan == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(badan)));
            HttpResponse<byte[]> x = HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
            return new Jawab(x.statusCode(), x.body());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Test
    void ta70Ta71RiwayatPengajuan() throws IOException {
        UUID kebijakan = sk("31/YC/2026", "Kebijakan Mutu", null);
        UUID lembaga = keputusanLembaga("ti", "lam_contoh", "311/AK/2027");
        UUID asesmen = asesmen();
        String f = tokenUntuk("fajar");
        JsonNode naskah = YAMLMapper.builder().build().readTree(naskah());
        UUID i = kirim("POST", "/instrumen", f, naskah).kode(201).id();
        JsonNode d = kirim("GET", "/instrumen/" + i, f, null).kode(200).json();
        assertThat(d.path("butir")).hasSize(4);
        assertThat(kirim("GET", "/instrumen", f, null).kode(200).json()).hasSize(2);
        kirim("POST", "/butir/" + d.path("butir").get(0).path("id").asString() + "/pernyataan", f,
            Map.of("rencana", "RENSTRA-2027", "pernyataan", "S1")).kode(201);

        UUID g = kirim("POST", "/gelombang", f, Map.of("kode", "ARSIP-2026", "instrumen", i, "mulai", "2026-01-01", "sampai", "2026-12-31",
            "periodeFigur", Map.of("2.a", "2026"))).kode(201).id();
        UUID p = kirim("POST", "/gelombang/" + g + "/pengajuan", f, Map.of("unit", h.id("ti"))).kode(201).id();
        JsonNode gel = kirim("GET", "/gelombang/" + g, f, null).kode(200).json();
        assertThat(gel.path("butirInstitusi")).hasSize(2);
        assertThat(kirim("GET", "/gelombang", f, null).kode(200).json()).hasSize(2);

        String b1 = gel.path("butirInstitusi").get(0).path("id").asString();
        String b2 = gel.path("butirInstitusi").get(1).path("id").asString();
        assertThat(kirim("GET", "/isian/" + b1, f, null).kode(200).json().path("saran")).hasSize(1);
        kirim("POST", "/isian/" + b1 + "/bukti", f, Map.of("rujukan", "keputusan:" + kebijakan)).kode(201);
        kirim("POST", "/isian/" + b2 + "/bukti", f, Map.of("rujukan", "keputusan:" + kebijakan)).kode(201);
        kirim("POST", "/isian/" + b2 + "/lepas", f, Map.of("rujukan", "keputusan:" + kebijakan)).kode(200);
        kirim("POST", "/isian/" + b2 + "/absen", f, Map.of("alasan", "Belum pernah diaudit")).kode(200);
        kirim("PUT", "/pengajuan/" + p + "/tahap/asesmen_lapangan", f, Map.of("tanggal", "2027-03-20", "kegiatan", asesmen)).kode(200);
        UUID t = kirim("POST", "/pengajuan/" + p + "/temuan", f, Map.of("tahap", "asesmen_lapangan", "kriteria", "K1", "uraian",
            "Target belum ditetapkan")).kode(201).id();
        kirim("POST", "/temuan/" + t + "/tindak-lanjut", f, Map.of("tindakan", "Tetapkan target", "jabatan", h.id("kps_ti"), "tenggat",
            "2027-06-30")).kode(201);
        UUID paketPertama = kirim("POST", "/pengajuan/" + p + "/paket", f, null).kode(201).id();
        UUID paketKedua = kirim("POST", "/pengajuan/" + p + "/paket", f, null).kode(201).id();
        kirim("POST", "/pengajuan/" + p + "/keputusan", f, Map.of("akreditasi", lembaga)).kode(200);

        String eko = tokenUntuk("eko");
        JsonNode x = kirim("GET", "/pengajuan/" + p, eko, null).kode(200).json();
        assertThat(x.path("pengajuan").path("keputusan").asString()).contains("311/AK/2027");
        // Stage and decision are open; readiness, estimate, findings, and packages are not (TU-56).
        assertThat(x.path("tahap")).isNotEmpty();
        for (String tertutup : List.of("butir", "perkiraan", "temuan")) {
            assertThat(x.path(tertutup).isNull()).as(tertutup).isTrue();
        }
        kirim("GET", "/isian/" + isian(p, 1), eko, null).kode(404);
        kirim("GET", "/pengajuan/" + p + "/paket", eko, null).kode(404);
        kirim("GET", "/paket/" + paketPertama, eko, null).kode(404);
        kirim("GET", "/paket/" + paketKedua + "/selisih", eko, null).kode(404);
        kirim("GET", "/paket/" + paketPertama + "/berkas", eko, null).kode(403);

        String dedi = tokenUntuk("dedi");
        x = kirim("GET", "/pengajuan/" + p, dedi, null).kode(200).json();
        assertThat(x.path("butir").get(0).path("status").asString()).isEqualTo("ditinjau");
        assertThat(x.path("butir").get(0).path("bukti").get(0).path("rujukan").asString()).isEqualTo("keputusan:" + kebijakan);
        assertThat(x.path("butir").get(1).path("status").asString()).isEqualTo("absen");
        assertThat(x.path("perkiraan").path("total").isNull()).isTrue();
        assertThat(x.path("temuan").get(0).path("statusTindakLanjut").asString()).isEqualTo("terbuka");

        assertThat(kirim("GET", "/pengajuan/" + p + "/paket", dedi, null).kode(200).json()).hasSize(2);
        assertThat(kirim("GET", "/paket/" + paketPertama, dedi, null).kode(200).json().path("kriteria")).hasSize(2);
        assertThat(kirim("GET", "/paket/" + paketKedua + "/selisih", dedi, null).kode(200).json().path("ditambah")).isEmpty();
        assertThat(kirim("GET", "/paket/" + paketPertama + "/berkas", f, null).kode(200).isi()).startsWith('P', 'K');
    }

    @Test
    void ta72BukanPengelola() {
        UUID k = sk("32/YC/2026", "Keputusan", null);
        UUID i = isian(ti, 3);
        String eko = tokenUntuk("eko");
        assertThat(kirim("POST", "/isian/" + i + "/bukti", eko, Map.of("rujukan", "keputusan:" + k)).kode(403).json().path("aturan").asString())
            .isEqualTo("izin_kurang");
        kirim("GET", "/pengajuan/" + UUID.randomUUID(), eko, null).kode(404);
    }

    @Test
    void ta73PanduanLengkap() throws IOException {
        String panduan = Files.readString(Path.of("docs/api/akreditasi.md"));
        String kode = Files.readString(Path.of("src/main/java/id/ac/tazkia/tatakelola/akreditasi/ApiAkreditasiController.java"));
        Matcher m = Pattern.compile("@(Get|Post|Put)Mapping\\((?:value = )?\"([^\"]+)\"").matcher(kode);
        List<String> hilang = new ArrayList<>();
        int n = 0;
        while (m.find()) {
            n++;
            String jalur = m.group(1).toUpperCase() + " " + m.group(2);
            if (!panduan.contains("`" + jalur + "`")) {
                hilang.add(jalur);
            }
        }
        assertThat(n).isGreaterThan(20);
        assertThat(hilang).as("endpoint tanpa panduan di docs/api/akreditasi.md").isEmpty();
    }
}
