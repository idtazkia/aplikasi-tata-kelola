package id.ac.tazkia.tatakelola.kewajiban;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.akses.LayananToken;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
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

/** The archive of past cycles through the agent API, TK-60 to TK-62, over HTTP with personal tokens. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class ApiKewajibanTest {

    static final ObjectMapper JSON = JsonMapper.builder().build();
    static final byte[] PDF = "%PDF-1.4\n% arsip\n".getBytes(StandardCharsets.US_ASCII);
    static final byte[] JPG = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01};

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
    LayananKegiatan kegiatan;
    @Autowired
    LayananKewajiban layanan;
    @Autowired
    KueriKewajiban kueri;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;

    record Jawab(int status, JsonNode isi) {
    }

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(SkenarioKewajibanTest.sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(SkenarioKewajibanTest.sumber("/register/register-contoh.yaml"));
        jenis.impor(SkenarioKewajibanTest.sumber("/kegiatan/jenis-kegiatan.yaml").readAllBytes());
        jenis.impor(SkenarioKewajibanTest.sumber("/kewajiban/jenis-kegiatan-kewajiban.yaml").readAllBytes());
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        Pelaku.tetapkan(uji.akun(h.id("wati")));
        layanan.impor(SkenarioKewajibanTest.sumber("/kewajiban/kewajiban-contoh.yaml").readAllBytes());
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

    Jawab kirim(String jalur, String rahasia, Object badan) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + jalur));
            if (rahasia != null) {
                b.header("Authorization", "Bearer " + rahasia);
            }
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

    /** An archived activity of the institution with every required artefact final, as the activities API enters it. */
    UUID kegiatanArsip(String jenisKegiatan, String tanggal, String... artefak) {
        Pelaku.tetapkan(uji.akun(h.id("wati")));
        UUID k = kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("stmik"), jenisKegiatan, "Arsip " + jenisKegiatan + " " + tanggal,
            LocalDate.parse(tanggal), LocalDate.parse(tanggal), "Ruang rapat", "luring", null, h.id("fajar"), List.of(),
            List.of(), null, "arsip", false));
        for (String a : artefak) {
            LayananKegiatan.Berkas b = a.equals("foto") ? new LayananKegiatan.Berkas("foto.jpg", "image/jpeg", JPG)
                : new LayananKegiatan.Berkas(a + ".pdf", "application/pdf", PDF);
            kegiatan.lampirkanBerkas(k, a, b, true, new LayananKegiatan.Isi(LocalDate.parse(tanggal), null, "Fajar Contoh", a), null);
        }
        return k;
    }

    Map<String, Object> arsip(String kode, String periode, String tanggal, UUID kegiatanId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kode", kode);
        m.put("unit", h.id("stmik"));
        m.put("periode", periode);
        m.put("tanggal", tanggal);
        m.put("kegiatan", kegiatanId);
        return m;
    }

    @Test
    void tk60Tk61Arsip() {
        UUID ami = kegiatanArsip("ami", "2025-06-20", "surat_tugas", "laporan");
        UUID rtm = kegiatanArsip("rtm", "2025-07-25", "undangan", "daftar_hadir", "notulen", "berita_acara");
        UUID kal = kegiatanArsip("penyusunan_kalender", "2025-07-20");
        String wati = tokenUntuk("wati");

        Jawab a = kirim("/kewajiban/jatuh-tempo/arsip", wati, arsip("ami", "2025", "2025-06-30", ami));
        assertThat(a.status()).as(String.valueOf(a.isi())).isEqualTo(201);
        Jawab r = kirim("/kewajiban/jatuh-tempo/arsip", wati, arsip("rtm", "2025", "2025-07-30", rtm));
        assertThat(r.status()).as(String.valueOf(r.isi())).isEqualTo(201);
        Jawab satu = kirim("/kewajiban/jatuh-tempo/" + a.isi().get("id").asString(), wati, null);
        assertThat(satu.isi().get("status").asString()).isEqualTo("terpenuhi");
        Jawab rentang = kirim("/kewajiban/jatuh-tempo?dari=2025-01-01&sampai=2025-12-31", wati, null);
        assertThat(rentang.isi()).hasSize(2);
        assertThat(kueri.laporan(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31)))
            .extracting(KueriKewajiban.Baris::kode, KueriKewajiban.Baris::terpenuhi)
            .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("ami", 1), org.assertj.core.groups.Tuple.tuple("rtm", 1));

        Map<String, Object> kalender = new LinkedHashMap<>();
        kalender.put("tahunAkademik", "2025/2026");
        kalender.put("semester", List.of(
            Map.of("semester", "ganjil", "mulaiSemester", "2025-09-01", "mulaiKuliah", "2025-09-15", "uts", "2025-11-03",
                "uas", "2026-01-05", "akhirSemester", "2026-01-31"),
            Map.of("semester", "genap", "mulaiSemester", "2026-02-16", "mulaiKuliah", "2026-03-02", "uts", "2026-04-20",
                "uas", "2026-06-15", "akhirSemester", "2026-06-30")));
        kalender.put("kegiatan", kal);
        kalender.put("ditandatangani", "2025-07-25");
        Jawab k = kirim("/kalender-akademik/arsip", wati, kalender);
        assertThat(k.status()).as(String.valueOf(k.isi())).isEqualTo(201);
        assertThat(kueri.kalenderAkademik()).extracting(KueriKewajiban.Kalender::tahunAkademik).containsExactly("2025/2026");

        // TK-61: the obligations are in force from March 2024.
        Jawab x = kirim("/kewajiban/jatuh-tempo/arsip", wati, arsip("ami", "2023", "2023-06-30", ami));
        assertThat(x.status()).isEqualTo(422);
        assertThat(x.isi().get("aturan").asString()).isEqualTo("kewajiban_tidak_berlaku");
    }

    @Test
    void tk62Akses() {
        assertThat(kirim("/kewajiban", null, null).status()).isEqualTo(401);
        String eko = tokenUntuk("eko");
        Jawab daftar = kirim("/kewajiban?tanggal=2027-01-11", eko, null);
        assertThat(daftar.status()).isEqualTo(200);
        assertThat(daftar.isi()).hasSize(9);
        Jawab x = kirim("/kewajiban/jatuh-tempo/arsip", eko, arsip("ami", "2025", "2025-06-30", UUID.randomUUID()));
        assertThat(x.status()).isEqualTo(403);
        assertThat(x.isi().get("aturan").asString()).isEqualTo("izin_kurang");

        Map<String, Object> isian = new LinkedHashMap<>();
        isian.put("kode", "lewat_api");
        isian.put("judul", "Kewajiban lewat API");
        isian.put("sumber", "Pedoman Contoh butir 9, rev 00");
        isian.put("jenisKegiatan", "ami");
        isian.put("pemilik", "fungsi");
        isian.put("fungsi", "penjaminan_mutu");
        isian.put("unitId", h.id("stmik"));
        isian.put("hariSebelum", 30);
        isian.put("hariIngat", 14);
        isian.put("tempat", "Ruang rapat");
        isian.put("moda", "luring");
        isian.put("jadwal", "kalender");
        isian.put("periode", "semester");
        isian.put("bulanKe", 3);
        isian.put("hariKe", 15);
        isian.put("dijadwalkanSejak", "2027-01-11");
        Map<String, Object> badan = new LinkedHashMap<>();
        badan.put("mulai", "2027-01-11");
        badan.put("isian", isian);
        assertThat(kirim("/kewajiban", eko, badan).status()).isEqualTo(403);
        Jawab ok = kirim("/kewajiban", tokenUntuk("wati"), badan);
        assertThat(ok.status()).as(String.valueOf(ok.isi())).isEqualTo(201);
    }

    /** Every endpoint of ApiKewajibanController is in the agent guide. */
    @Test
    void panduanLengkap() throws IOException {
        String panduan = Files.readString(Path.of("docs/api/kewajiban.md"));
        String kode = Files.readString(Path.of("src/main/java/id/ac/tazkia/tatakelola/kewajiban/ApiKewajibanController.java"));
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
        assertThat(n).isEqualTo(6);
        assertThat(hilang).as("endpoint tanpa panduan di docs/api/kewajiban.md").isEmpty();
    }
}
