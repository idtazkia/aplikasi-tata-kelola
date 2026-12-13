package id.ac.tazkia.tatakelola.bahan;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.integrasi.LayananAplikasi;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Interview material read by another application (test-scenarios.md, TB-50 to TB-56). Sending an
 * event is Module 11's and tested there; here the events written are read from the outbox.
 */
class SkenarioBahanAplikasiTest extends DasarSusunan {

    @Autowired
    LayananAplikasi aplikasi;
    @Autowired
    ObjectMapper json;

    private UUID siakad;
    private String kunci;
    private String kunciLain;

    @BeforeEach
    void daftarkan() {
        siakad = daftar("siakad", true);
        kunci = kunci(siakad);
        kunciLain = kunci(daftar("lain", false));
        db.sql("delete from peristiwa_aplikasi").update();
    }

    private UUID daftar(String kode, boolean bacaBahan) {
        return oleh("wati", () -> aplikasi.daftarkan(new LayananAplikasi.Isian(kode, "Aplikasi " + kode, h.id("lina"),
            "http://localhost:1/callback", false, bacaBahan)));
    }

    private String kunci(UUID a) {
        return oleh("wati", () -> aplikasi.buatKunci(a, "Uji", t("2027-06-30")));
    }

    private JsonNode baca(String kunci, String jalur, int status) {
        try {
            HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/api/v1/integrasi/bahan-wawancara" + jalur)).header("Authorization", "Bearer " + kunci).build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            assertThat(r.statusCode()).as(r.body()).isEqualTo(status);
            return json.readTree(r.body());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private UUID terbit(String teks) {
        UUID b = mahasiswaTi();
        teks(b, teks);
        bahan.terbitkan(b);
        return b;
    }

    private List<JsonNode> peristiwa() {
        return db.sql("select isi from peristiwa_aplikasi order by dibuat_pada, id").query(String.class).list().stream().map(json::readTree).toList();
    }

    @Test
    void tb50TanpaIzin() {
        UUID b = terbit("Umum.");
        for (String jalur : List.of("?tanggal=2027-01-25", "/" + b)) {
            assertThat(baca(kunciLain, jalur, 422).path("aturan").asString()).isEqualTo("izin_aplikasi_kurang");
        }
        assertThat(db.sql("select distinct aplikasi_id from peristiwa_aplikasi").query(UUID.class).list()).containsExactly(siakad);
    }

    @Test
    void tb51Daftar() {
        UUID b = terbit("Umum.");
        JsonNode d = baca(kunci, "?tanggal=2027-01-24", 200);
        assertThat(d).hasSize(1);
        assertThat(d.get(0).path("id").asString()).isEqualTo(b.toString());
        assertThat(d.get(0).has("bagian")).isFalse();
        assertThat(baca(kunci, "?tanggal=2027-02-05", 200)).hasSize(1);
        assertThat(baca(kunci, "?tanggal=2027-02-06", 200)).isEmpty();
        baca(kunci, "", 400);
    }

    @Test
    void tb52SatuBahanSesuaiOpenApi() throws IOException {
        UUID l = terbitLab("2027-01-10");
        sebagai("fajar");
        UUID b = mahasiswaTi();
        UUID g = bahan.tambahBagian(b, "Sarana");
        bahan.tambahButir(b, g, "lembar", "lembar:" + l, null, null, null);
        bahan.tambahButir(b, g, "teks", null, null, null, "Laboratorium dibuka setiap hari kerja.");
        bahan.terbitkan(b);
        JsonNode x = baca(kunci, "/" + b, 200);
        JsonNode skema = json.readTree(sumber("/api/integrasi-openapi.json").readAllBytes()).path("components").path("schemas");
        assertThat(x.propertyNames()).containsExactlyInAnyOrderElementsOf(skema.path("Bahan").path("properties").propertyNames());
        assertThat(x.path("kodePddikti").asString()).isEqualTo("00001");
        assertThat(x.path("diterbitkanPada").asString()).startsWith("2027-01-20T09:00").endsWith("+07:00");
        JsonNode blok = x.path("bagian").get(0).path("blok");
        assertThat(blok).hasSize(3);
        for (JsonNode k : blok) {
            JsonNode s = skema.path("BlokBahan").path("oneOf").valueStream()
                .filter(y -> y.path("properties").path("tipe").path("const").asString().equals(k.path("tipe").asString())).findFirst().orElseThrow();
            assertThat(k.propertyNames()).containsExactlyInAnyOrderElementsOf(s.path("properties").propertyNames());
        }
        assertThat(blok.get(0).path("nilai").asString()).isEqualTo("40");
        assertThat(blok.get(0).path("perTanggal").asString()).isEqualTo("2027-01-10");
        assertThat(blok.get(0).path("sumber").path("tautan").isNull()).isTrue();
        assertThat(blok.get(2).path("sumber").isNull()).isTrue();
    }

    @Test
    void tb53DitarikTendikTidakDikenal() {
        UUID b = terbit("Umum.");
        bahan.tarik(b, "Jadwal berubah");
        JsonNode x = baca(kunci, "/" + b, 200);
        assertThat(x.path("status").asString()).isEqualTo("ditarik");
        assertThat(x.path("bagian").isNull()).isTrue();
        assertThat(baca(kunci, "?tanggal=2027-01-25", 200)).isEmpty();
        UUID staf = tendik();
        bahan.terbitkan(staf);
        UUID draf = mahasiswaTi();
        for (UUID id : List.of(staf, draf, UUID.randomUUID())) {
            assertThat(baca(kunci, "/" + id, 404).path("aturan").asString()).isEqualTo("bahan_tidak_ada");
        }
    }

    @Test
    void tb54Peristiwa() {
        UUID b = terbit("Umum.");
        bahan.mulaiPengganti(b);
        bahan.terbitkan(b);
        bahan.tarik(b, "Jadwal berubah");
        bahan.terbitkan(tendik());
        List<JsonNode> p = peristiwa();
        assertThat(p).extracting(x -> x.path("peristiwa").asString() + " " + x.path("bahan").path("versi").asInt() + " "
            + x.path("bahan").path("status").asString()).containsExactly("bahan-wawancara.terbit 1 terbit", "bahan-wawancara.diganti 2 terbit",
            "bahan-wawancara.ditarik 2 ditarik");
        assertThat(p).allSatisfy(x -> {
            assertThat(x.path("bahan").path("id").asString()).isEqualTo(b.toString());
            assertThat(x.path("bahan").path("kodePddikti").asString()).isEqualTo("00001");
            assertThat(x.path("bahan").path("kelompok").asString()).isEqualTo("mahasiswa");
        });
    }

    /** The package is written as its export would; exporting one is Module 10's. */
    @Test
    void tb55TautanSitus() {
        UUID l = drafLab("2027-01-10");
        UUID sk = sk("002/YC", null);
        oleh("joko", () -> lembar.terbitkan(l, "keputusan:" + sk));
        UUID b = mahasiswaTi();
        bahan.tambahButir(b, bahan.tambahBagian(b, "Sarana"), "lembar", "lembar:" + l, null, null, null);
        bahan.terbitkan(b);
        String r = "keputusan:" + sk;
        db.sql("insert into zona_rujukan (rujukan, zona, ditetapkan_oleh, ditetapkan_pada) values (?, 'publik', ?, now())").params(r, akun("fajar"))
            .update();
        assertThat(tautan(b).isNull()).as("berzona publik, belum dalam paket").isTrue();
        String indeks = json.writeValueAsString(Map.of("kriteria", List.of(Map.of("butir", List.of(Map.of("bukti",
            List.of(Map.of("rujukan", r, "berkas", List.of("publik/keputusan-" + sk + ".pdf")))))))));
        db.sql("insert into paket (id, pengajuan_id, nomor, dibuat_oleh, dibuat_pada, indeks, berkas_sha256) values (?, ?, 1, ?, now(), ?::jsonb, ?)")
            .params(UUID.randomUUID(), UUID.fromString(akreditasiTi.substring("akreditasi:".length())), akun("fajar"), indeks, "a".repeat(64)).update();
        assertThat(tautan(b).asString()).isEqualTo("https://akreditasi.contoh.invalid/publik/keputusan-" + sk + ".pdf");
        db.sql("update zona_rujukan set zona = 'terbatas', alasan = 'Uji' where rujukan = ?").param(r).update();
        assertThat(tautan(b).isNull()).as("zona berubah").isTrue();
    }

    private JsonNode tautan(UUID b) {
        return baca(kunci, "/" + b, 200).path("bagian").get(0).path("blok").get(0).path("sumber").path("tautan");
    }
}
