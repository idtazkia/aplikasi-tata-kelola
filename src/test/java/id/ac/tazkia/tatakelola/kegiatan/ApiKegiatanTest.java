package id.ac.tazkia.tatakelola.kegiatan;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.akses.LayananToken;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.ByteArrayOutputStream;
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
import java.util.List;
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

/**
 * The agent API scenarios TG-80 to TG-86, over HTTP against the running application, with
 * personal tokens made through the service as their owners.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class ApiKegiatanTest {

    static final ObjectMapper JSON = JsonMapper.builder().build();
    static final byte[] PDF = "%PDF-1.4\n% notulen api\n".getBytes(StandardCharsets.US_ASCII);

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
    LayananJenisKegiatan jenis;
    @Autowired
    LayananKegiatan layanan;
    @Autowired
    LayananToken token;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;

    record Jawab(int status, JsonNode isi) {
    }

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(SkenarioKegiatanTest.sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(SkenarioKegiatanTest.sumber("/register/register-contoh.yaml"));
        jenis.impor(SkenarioKegiatanTest.sumber("/kegiatan/jenis-kegiatan.yaml").readAllBytes());
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        uji = new PersetujuanUji(db, perubahan, persetujuan);
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
    }

    String tokenUntuk(String ref, String nama, LocalDate berakhir) {
        Pelaku.tetapkan(uji.akun(h.id(ref)));
        try {
            return token.buat(nama, berakhir);
        } finally {
            Pelaku.hapus();
        }
    }

    Jawab kirim(String metode, String jalur, String rahasia, Object badan) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + jalur));
        if (rahasia != null) {
            b.header("Authorization", "Bearer " + rahasia);
        }
        if (badan == null) {
            b.method(metode, HttpRequest.BodyPublishers.noBody());
        } else {
            String teks = badan instanceof String s ? s : JSON.writeValueAsString(badan);
            b.header("Content-Type", "application/json").method(metode, HttpRequest.BodyPublishers.ofString(teks));
        }
        return jalankan(b.build());
    }

    Jawab unggah(String jalur, String rahasia, String nama, byte[] isi, Object data) {
        String batas = "batas" + UUID.randomUUID();
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        String kepala = "--" + batas + "\r\nContent-Disposition: form-data; name=\"berkas\"; filename=\"" + nama
            + "\"\r\nContent-Type: application/pdf\r\n\r\n";
        o.writeBytes(kepala.getBytes(StandardCharsets.UTF_8));
        o.writeBytes(isi);
        o.writeBytes(("\r\n--" + batas + "\r\nContent-Disposition: form-data; name=\"data\"\r\n"
            + "Content-Type: application/json\r\n\r\n" + JSON.writeValueAsString(data) + "\r\n--" + batas + "--\r\n")
            .getBytes(StandardCharsets.UTF_8));
        HttpRequest r = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + jalur))
            .header("Authorization", "Bearer " + rahasia).header("Content-Type", "multipart/form-data; boundary=" + batas)
            .POST(HttpRequest.BodyPublishers.ofByteArray(o.toByteArray())).build();
        return jalankan(r);
    }

    static Jawab jalankan(HttpRequest r) {
        try {
            HttpResponse<String> x = HttpClient.newHttpClient().send(r, HttpResponse.BodyHandlers.ofString());
            JsonNode isi = x.body().isBlank() ? null : JSON.readTree(x.body());
            return new Jawab(x.statusCode(), isi);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    static java.util.Map<String, Object> kegiatan(UUID unit, UUID penanggungJawab, String judul, String mulai, String asal) {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("unitId", unit);
        m.put("jenis", "rapat");
        m.put("judul", judul);
        m.put("mulai", mulai);
        m.put("selesai", mulai);
        m.put("tempat", "Ruang Rapat");
        m.put("moda", "luring");
        m.put("uraian", null);
        m.put("penanggungJawab", penanggungJawab);
        m.put("peserta", List.of());
        m.put("dasar", List.of());
        m.put("alasanTerlambat", null);
        m.put("asal", asal);
        m.put("rekonstruksi", false);
        return m;
    }

    @Test
    void tg80Token() {
        String rahasia = tokenUntuk("dewi", "Claude di laptop", LocalDate.of(2027, 2, 10));
        assertThat(rahasia).startsWith("tk_");
        Pelaku.tetapkan(uji.akun(h.id("dewi")));
        assertThat(token.milik()).singleElement().satisfies(t -> {
            assertThat(t.nama()).isEqualTo("Claude di laptop");
            assertThat(t.berakhir()).isEqualTo(LocalDate.of(2027, 2, 10));
        });
        assertThat(db.sql("select count(*) from token_api where hash = ?").param(rahasia).query(Integer.class).single()).isZero();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> token.buat("Terlalu lama", LocalDate.of(2027, 6, 1)))
            .isInstanceOfSatisfying(PerubahanDitolak.class, e -> assertThat(e.getAturan()).isEqualTo("token_berakhir_sah"));
    }

    @Test
    void tg81AlurAgen() {
        String rahasia = tokenUntuk("dewi", "Claude di laptop", LocalDate.of(2027, 2, 10));
        Jawab unit = kirim("GET", "/unit?cari=LPM", rahasia, null);
        assertThat(unit.status()).isEqualTo(200);
        UUID lpm = UUID.fromString(unit.isi().get(0).get("id").asString());
        assertThat(lpm).isEqualTo(h.id("lpm"));
        assertThat(kirim("GET", "/jenis-kegiatan", rahasia, null).isi().findValuesAsString("kode")).contains("rtm");
        UUID fajar = UUID.fromString(kirim("GET", "/orang?cari=Fajar", rahasia, null).isi().get(0).get("id").asString());

        Jawab k = kirim("POST", "/kegiatan", rahasia, kegiatan(lpm, fajar, "Rapat koordinasi", "2027-01-15", "dicatat"));
        assertThat(k.status()).as(String.valueOf(k.isi())).isEqualTo(201);
        String id = k.isi().get("id").asString();

        Jawab b = unggah("/kegiatan/" + id + "/bukti", rahasia, "notulen.pdf", PDF,
            java.util.Map.of("jenisArtefak", "notulen", "akhir", false));
        assertThat(b.status()).as(String.valueOf(b.isi())).isEqualTo(201);
        String bukti = b.isi().get("id").asString();
        Jawab f = kirim("POST", "/bukti/" + bukti + "/final", rahasia, java.util.Map.of("tanggal", "2027-01-15",
            "penandatangan", "Fajar Contoh", "ringkasan", "Koordinasi jadwal AMI"));
        assertThat(f.status()).as(String.valueOf(f.isi())).isEqualTo(204);

        Jawab detail = kirim("GET", "/kegiatan/" + id, rahasia, null);
        assertThat(detail.isi().get("bukti").get(0).get("keadaan").asString()).isEqualTo("final");
        assertThat(db.sql("select count(*) from jejak where token = 'Claude di laptop' and akun_id = ?")
            .param(uji.akun(h.id("dewi"))).query(Integer.class).single()).isGreaterThanOrEqualTo(3);
    }

    @Test
    void tg82TanpaTokenSah() {
        String rahasia = tokenUntuk("dewi", "Dicabut", LocalDate.of(2027, 2, 10));
        String kedaluwarsa = tokenUntuk("dewi", "Pendek", LocalDate.of(2027, 1, 12));
        String bukanToken = "select count(*) from jejak where aksi not in ('buat_token', 'cabut_token')";
        int jejak = db.sql(bukanToken).query(Integer.class).single();
        assertThat(kirim("GET", "/jenis-kegiatan", null, null).status()).isEqualTo(401);
        assertThat(kirim("GET", "/jenis-kegiatan", "tk_tidakdikenal", null).status()).isEqualTo(401);
        Pelaku.tetapkan(uji.akun(h.id("dewi")));
        token.cabut(token.milik().stream().filter(t -> t.nama().equals("Dicabut")).findFirst().orElseThrow().id());
        Pelaku.hapus();
        assertThat(kirim("GET", "/jenis-kegiatan", rahasia, null).status()).isEqualTo(401);
        JamUji.pada(LocalDateTime.of(2027, 1, 13, 9, 0));
        Jawab x = kirim("GET", "/jenis-kegiatan", kedaluwarsa, null);
        assertThat(x.status()).isEqualTo(401);
        assertThat(x.isi().get("aturan").asString()).isEqualTo("token_tidak_sah");
        assertThat(db.sql(bukanToken).query(Integer.class).single()).isEqualTo(jejak);
    }

    @Test
    void tg83HakDicabut() {
        DataUji.pasangPelaku(db);
        UUID hak = layanan.beriPerekam(h.id("tono"), h.id("lpm"), "Staf administrasi LPM");
        String rahasia = tokenUntuk("tono", "Agen Tono", LocalDate.of(2027, 2, 10));
        DataUji.pasangPelaku(db);
        layanan.cabutPerekam(hak, "Pindah tugas");
        Pelaku.hapus();
        Jawab x = kirim("POST", "/kegiatan", rahasia, kegiatan(h.id("lpm"), h.id("fajar"), "Rapat", "2027-01-15", "dicatat"));
        assertThat(x.status()).isEqualTo(422);
        assertThat(x.isi().get("aturan").asString()).isEqualTo("bukan_perekam_unit");
        assertThat(x.isi().get("pesan").asString()).contains("Lembaga Penjaminan Mutu");
        assertThat(kirim("GET", "/kegiatan?unit=" + h.id("lpm"), rahasia, null).status()).isEqualTo(200);
    }

    @Test
    void tg84Arsip() {
        String dewi = tokenUntuk("dewi", "Agen Dewi", LocalDate.of(2027, 2, 10));
        String wati = tokenUntuk("wati", "Agen Wati", LocalDate.of(2027, 2, 10));
        java.util.Map<String, Object> arsip = kegiatan(h.id("lpm"), h.id("fajar"), "Benchmarking 2024", "2024-07-03", "arsip");
        Jawab x = kirim("POST", "/kegiatan", dewi, arsip);
        assertThat(x.status()).isEqualTo(422);
        assertThat(x.isi().get("aturan").asString()).isEqualTo("arsip_hanya_admin");
        assertThat(kirim("POST", "/kegiatan", wati, arsip).status()).isEqualTo(201);
    }

    @Test
    void tg85Galat() {
        String rahasia = tokenUntuk("dewi", "Agen Dewi", LocalDate.of(2027, 2, 10));
        Jawab salah = kirim("POST", "/kegiatan", rahasia, "{\"unitId\": \"bukan-uuid\"}");
        assertThat(salah.status()).isEqualTo(400);
        assertThat(salah.isi().get("aturan").asString()).isEqualTo("permintaan_tidak_sah");
        assertThat(salah.isi().get("pesan").asString()).contains("unitId");
        Jawab tolak = kirim("POST", "/kegiatan", rahasia, kegiatan(h.id("lpm"), h.id("fajar"), "Rapat lalu", "2027-01-08",
            "dicatat"));
        assertThat(tolak.status()).isEqualTo(422);
        assertThat(tolak.isi().get("aturan").asString()).isEqualTo("kegiatan_terlambat_beralasan");
        assertThat(kirim("GET", "/kegiatan/" + UUID.randomUUID(), rahasia, null).status()).isEqualTo(404);
    }

    /** TG-86: every endpoint of ApiKegiatanController is in the agent guide. */
    @Test
    void tg86PanduanLengkap() throws IOException {
        String panduan = Files.readString(Path.of("docs/api/kegiatan.md"));
        String kode = Files.readString(Path.of("src/main/java/id/ac/tazkia/tatakelola/kegiatan/ApiKegiatanController.java"));
        Matcher m = Pattern.compile("@(Get|Post|Put)Mapping\\((?:path = )?\"([^\"]+)\"").matcher(kode);
        List<String> hilang = new ArrayList<>();
        int n = 0;
        while (m.find()) {
            n++;
            String jalur = m.group(1).toUpperCase() + " " + m.group(2);
            if (!panduan.contains("`" + jalur) ) {
                hilang.add(jalur);
            }
        }
        assertThat(n).isGreaterThan(15);
        assertThat(hilang).as("endpoint tanpa panduan di docs/api/kegiatan.md").isEmpty();
    }
}
