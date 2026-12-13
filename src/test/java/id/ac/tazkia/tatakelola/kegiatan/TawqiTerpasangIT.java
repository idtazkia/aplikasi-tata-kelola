package id.ac.tazkia.tatakelola.kegiatan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.integrasi.LayananAplikasi;
import id.ac.tazkia.tatakelola.integrasi.LayananPermintaan;
import id.ac.tazkia.tatakelola.integrasi.PemrosesIntegrasi;
import id.ac.tazkia.tatakelola.integrasi.PermintaanUji;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.keputusan.PdfUji;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * The signing scenarios against a real Tawqi: the sandbox of the published image
 * (docker/tawqi-uji, Tawqi developer guide "Sandbox for client CI"), started before the run:
 *
 * <pre>
 * cd docker/tawqi-uji && TAWQI_IMAGE_TAG=2026.12.12 docker compose up -d --wait
 * ./mvnw -B -Ptawqi-terpasang verify
 * docker compose down -v
 * </pre>
 *
 * Officials sign and reject in Tawqi's portal with their authenticator codes; Tawqi's webhook
 * reaches this application on the host. The default build runs the same scenarios against the
 * in-process stand-in (SkenarioKegiatanTest); this class checks that the stand-in matches Tawqi.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@Import(TawqiTerpasangIT.Konfigurasi.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class TawqiTerpasangIT {

    static final int PORT = portBebas();
    static final Duration BATAS_TUNGGU = Duration.ofSeconds(60);

    /** The database, the sign-in stand-in and the clock as in the other tests; Tawqi is the sandbox. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Konfigurasi {

        @Bean
        @ServiceConnection
        PostgreSQLContainer<?> postgres() {
            return new PostgreSQLContainer<>("postgres:17");
        }

        @Bean
        @Primary
        Clock jamUji() {
            return JamUji.JAM;
        }
    }

    /**
     * Before the context starts, so the web server takes the port Tawqi calls back to (a
     * DynamicPropertyRegistrar bean comes too late for server.port). Tawqi holds 8080 itself.
     */
    @DynamicPropertySource
    static void tawqiTerpasang(DynamicPropertyRegistry r) {
        r.add("server.port", () -> PORT);
        r.add("spring.security.oauth2.client.provider.google.issuer-uri",
            () -> "http://localhost:" + TestcontainersConfig.OIDC.getMappedPort(8080) + "/default");
        r.add("tatakelola.tawqi.url", () -> PortalTawqi.API);
        r.add("tatakelola.tawqi.kunci-api", () -> PortalTawqi.KUNCI_API);
        // The sandbox pack cannot grant holder-admin; its admin token reaches the same endpoints.
        r.add("tatakelola.tawqi.kunci-pemegang", () -> PortalTawqi.TOKEN_ADMIN);
        r.add("tatakelola.tawqi.rahasia-webhook", () -> PortalTawqi.RAHASIA_WEBHOOK);
        r.add("tatakelola.tawqi.url-callback", () -> "http://host.docker.internal:" + PORT + "/tawqi/webhook");
    }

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
    id.ac.tazkia.tatakelola.organisasi.LayananKoreksi koreksi;
    @Autowired
    id.ac.tazkia.tatakelola.naskah.KlienTawqi tawqi;
    @Autowired
    LayananJenisKegiatan jenis;
    @Autowired
    LayananKegiatan layanan;
    @Autowired
    LayananNaskahKegiatan naskah;
    @Autowired
    KueriKegiatan kueri;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    id.ac.tazkia.tatakelola.naskah.LayananPengajuan pengajuan;
    @Autowired
    id.ac.tazkia.tatakelola.naskah.LayananPemegang pemegang;

    @Autowired
    LayananAplikasi aplikasi;
    @Autowired
    LayananPermintaan permintaan;
    @Autowired
    PemrosesIntegrasi pemroses;

    static PortalTawqi portal;
    ImporSejarah.Hasil h;
    PersetujuanUji uji;

    @BeforeAll
    static void sandbox() {
        try {
            HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://localhost:8081/actuator/health/readiness")).timeout(Duration.ofSeconds(5)).build(),
                HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200) {
                throw new IllegalStateException("Sandbox Tawqi belum siap: " + r.statusCode() + " " + r.body());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Sandbox Tawqi tidak berjalan. Jalankan: cd docker/tawqi-uji && "
                + "TAWQI_IMAGE_TAG=<rilis> docker compose up -d --wait", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
        portal = new PortalTawqi();
    }

    @AfterAll
    static void tutup() {
        portal.close();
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
        Pelaku.tetapkan(uji.akun(h.id("dewi")));
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
    }

    // --- Helpers

    static int portBebas() {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    UUID rtm() {
        return layanan.daftarkan(new LayananKegiatan.Daftar(h.id("lpm"), "rtm", "Rapat Tinjauan Manajemen 2027",
            LocalDate.of(2027, 1, 20), LocalDate.of(2027, 1, 20), "Ruang Rapat", "luring", null, h.id("fajar"),
            List.of(h.id("rina"), h.id("sari")), List.of(), null, "dicatat", false));
    }

    UUID beritaAcara(UUID kegiatan, String... penanda) {
        Map<String, Object> isi = new LinkedHashMap<>();
        isi.put("tempat", "Kota Contoh");
        isi.put("uraian", "Rapat tinjauan manajemen membahas hasil AMI dan survei kepuasan.");
        UUID n = naskah.buatDraf(kegiatan, new LayananNaskahKegiatan.Draf("berita_acara", isi, "LPM", "PM",
            java.util.Arrays.stream(penanda).map(h::id).toList()));
        LayananNaskahKegiatan.Kiriman k = naskah.ajukan(n);
        assertThat(k.terkirim()).as(k.galat()).isTrue();
        return n;
    }

    String dokumenTawqi(String pemilik, UUID id) {
        return db.sql("select dokumen_tawqi_id from pengajuan_tawqi where " + pemilik + "_id = ? order by putaran desc limit 1")
            .param(id).query(String.class).single();
    }

    /** Waits for Tawqi's webhook to change the record; the webhook is retried by Tawqi, not here. */
    static <T> T tunggu(String apa, Supplier<T> baca, java.util.function.Predicate<T> selesai) {
        Instant batas = Instant.now().plus(BATAS_TUNGGU);
        T x = baca.get();
        while (!selesai.test(x)) {
            if (Instant.now().isAfter(batas)) {
                throw new AssertionError("Tidak tercapai dalam " + BATAS_TUNGGU + ": " + apa + "; terakhir " + x);
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
            x = baca.get();
        }
        return x;
    }

    String statusNaskah(UUID n) {
        return naskah.baris(n).status();
    }

    /** First day of a term in force both for Tawqi, whose clock is real, and here (11 January 2027). */
    static LocalDate mulaiBersama() {
        LocalDate disini = LocalDate.of(2027, 1, 11);
        return LocalDate.now().isBefore(disini) ? LocalDate.now() : disini;
    }

    static LocalDate sampaiBersama() {
        return mulaiBersama().plusYears(4);
    }

    /** Last day of an absence that contains both clocks' today. */
    static LocalDate sampaiPlh() {
        LocalDate disini = LocalDate.of(2027, 1, 11);
        return (LocalDate.now().isAfter(disini) ? LocalDate.now() : disini).plusDays(10);
    }

    /** Enacts a change of holders, completes the appointment of the new one, and sends it to Tawqi. */
    void angkatDanKirim(String judul, String jabatan, String orang, String nomorSk,
                        id.ac.tazkia.tatakelola.organisasi.ItemPerubahan... item) {
        UUID pelaku = Pelaku.wajib();
        DataUji.pasangPelaku(db);
        perubahan.berlakukanLangsung(new id.ac.tazkia.tatakelola.organisasi.Perubahan(null, judul, mulaiBersama(), "hari", "sk",
            "SK uji pengangkatan", "impor"), List.of(item));
        Pelaku.tetapkan(pelaku);
        UUID baru = pemegang.daftar().stream().map(id.ac.tazkia.tatakelola.naskah.LayananPemegang.Baris::pemegang)
            .filter(p -> p.jabatanId().equals(h.id(jabatan)) && p.orangId().equals(h.id(orang))).findFirst().orElseThrow().id();
        pemegang.catatDokumen(baru, nomorSk, mulaiBersama(), "sk.pdf",
            ("%PDF-1.4\n% " + nomorSk + "\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        pemegang.konfirmasiSurel(baru);
        assertThat(pemegang.kirimSekarang()).as(() -> pemegang.daftar().toString())
            .isEqualTo(new id.ac.tazkia.tatakelola.naskah.LayananPemegang.Hasil(1, 0, null));
        assertThat(pemegang.kirimSekarang().terkirim()).isZero();
    }

    // --- Scenarios

    /** The public page of a document, as whoever scans its code reads it: status and text. */
    static HttpResponse<String> halamanVerifikasi(String url) {
        try {
            return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** TI-83 and TI-87: a closed letter another application asked for, up to Tawqi's public page. */
    @Test
    @Order(0)
    void permintaanAplikasiSampaiHalamanVerifikasi() {
        UUID a = aplikasi.daftarkan(new LayananAplikasi.Isian("siakad", "Aplikasi siakad", h.id("lina"), "http://localhost:1/callback", false, false));
        aplikasi.beriIzin(a, "S", "WK1", "AK");
        UUID akun = db.sql("select akun_id from aplikasi where id = ?").param(a).query(UUID.class).single();
        LayananAplikasi.Pemakai siakad = new LayananAplikasi.Pemakai(a, "siakad", akun, "uji", false, false);
        Map<String, Object> isi = PermintaanUji.keterangan("terpasang-" + UUID.randomUUID());
        isi.put("subjek", Map.of("nama", "Putri Contoh", "pengenal", "M-0001", "labelPengenal", "NIM"));
        UUID id = Pelaku.sebagai(akun, () -> permintaan.terima(siakad,
            tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsBytes(isi)).id());
        pemroses.proses();
        assertThat(permintaan.baris(id)).satisfies(p -> {
            assertThat(p.tertundaKarena()).isNull();
            assertThat(p.status()).isEqualTo("menunggu_tanda_tangan");
        });
        String url = db.sql("select url_verifikasi from pengajuan_tawqi where permintaan_id = ?").param(id).query(String.class).single();
        assertThat(halamanVerifikasi(url).statusCode()).isEqualTo(404);

        portal.tandatangani(dokumenTawqi("permintaan", id), "budi@contoh.invalid");
        tunggu("permintaan ditandatangani", () -> permintaan.baris(id).status(), "ditandatangani"::equals);
        HttpResponse<String> halaman = halamanVerifikasi(url);
        assertThat(halaman.statusCode()).isEqualTo(200);
        assertThat(halaman.body()).contains("Putri Contoh", "M-0001", "NIM", permintaan.baris(id).nomorTeks())
            .doesNotContain("Keterangan aktif kuliah");
    }

    /** TG-41 to TG-43: three signers in ANY_ORDER, signed in reverse order through the portal. */
    @Test
    @Order(1)
    void tigaPenandaUrutanTerbalik() {
        UUID k = rtm();
        UUID n = beritaAcara(k, "kepala_lpm", "kps_si", "ketua");
        String dok = dokumenTawqi("naskah", n);
        assertThat(naskah.baris(n).nomorTeks()).isEqualTo("001/BA-LPM/PM/STMIK-TZK/2027");

        portal.tandatangani(dok, "rina@contoh.invalid");
        portal.tandatangani(dok, "sari@contoh.invalid");
        assertThat(naskah.progres(n)).extracting(LayananNaskahKegiatan.Progres::kode, LayananNaskahKegiatan.Progres::status)
            .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("lpm", "PENDING"),
                org.assertj.core.groups.Tuple.tuple("kaprodi.si", "SIGNED"),
                org.assertj.core.groups.Tuple.tuple("ketua", "SIGNED"));
        assertThat(statusNaskah(n)).isEqualTo("menunggu_tanda_tangan");

        portal.tandatangani(dok, "fajar@contoh.invalid");
        tunggu("naskah ditandatangani", () -> statusNaskah(n), "ditandatangani"::equals);
        byte[] pdf = naskah.berkas(n, true);
        assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(pdf).isNotEqualTo(naskah.berkas(n, false));
        assertThat(kueri.detail(k).bukti()).singleElement().satisfies(b -> {
            assertThat(b.sumber()).isEqualTo("naskah");
            assertThat(b.keadaan()).isEqualTo("final");
        });
        assertThat(db.sql("select status from nomor where id = ?").param(naskah.baris(n).nomorId()).query(String.class)
            .single()).isEqualTo("ditetapkan");
    }

    /** TG-44: one signer rejects after another signed; the whole document ends. */
    @Test
    @Order(2)
    void satuMenolak() {
        UUID k = rtm();
        UUID n = beritaAcara(k, "kepala_lpm", "ketua");
        UUID nomor = naskah.baris(n).nomorId();
        String dok = dokumenTawqi("naskah", n);
        portal.tandatangani(dok, "rina@contoh.invalid");
        portal.tolak(dok, "fajar@contoh.invalid", "Peserta kurang");
        tunggu("naskah kembali menjadi draf", () -> statusNaskah(n), "draf"::equals);
        assertThat(naskah.baris(n).nomorId()).isNull();
        assertThat(db.sql("select status from nomor where id = ?").param(nomor).query(String.class).single())
            .isEqualTo("batal");
        assertThat(kueri.detail(k).bukti()).isEmpty();
    }

    /** TG-49: revoked after signing, in Tawqi and as evidence. */
    @Test
    @Order(3)
    void cabut() {
        UUID k = rtm();
        UUID n = beritaAcara(k, "kepala_lpm");
        String dok = dokumenTawqi("naskah", n);
        portal.tandatangani(dok, "fajar@contoh.invalid");
        tunggu("naskah ditandatangani", () -> statusNaskah(n), "ditandatangani"::equals);
        naskah.cabut(n, "Salah nama petugas");
        assertThat(statusNaskah(n)).isEqualTo("dicabut");
        assertThat(kueri.detail(k).bukti()).singleElement().satisfies(b -> assertThat(b.keadaan()).isEqualTo("dicabut"));
    }

    /** DEC-11: a holder who has not activated in Tawqi is refused before anything is submitted. */
    @Test
    @Order(4)
    void belumAktivasi() {
        UUID k = rtm();
        Map<String, Object> isi = new LinkedHashMap<>();
        isi.put("tempat", "Kota Contoh");
        isi.put("uraian", "Uraian.");
        UUID n = naskah.buatDraf(k, new LayananNaskahKegiatan.Draf("berita_acara", isi, "LPM", "PM", List.of(h.id("kps_ti"))));
        assertThatThrownBy(() -> naskah.ajukan(n)).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).isEqualTo("tawqi_belum_aktivasi"));
        assertThat(naskah.baris(n).nomorId()).isNull();
    }

    /** Module 4: a decree of the Ketua, one signer (SINGLE), set when signed. */
    @Test
    @Order(5)
    void keputusan() {
        Pelaku.tetapkan(uji.akun(h.id("wati")));
        UUID id = keputusan.buatDraf(new LayananKeputusan.Draf("KET", "KP", "Tim Auditor Mutu Internal", "Kota Contoh",
            LocalDate.of(2027, 1, 11), null));
        keputusan.simpanBagian(id, "menimbang", List.of(new LayananKeputusan.Bagian("bahwa perlu ditetapkan", null)));
        keputusan.simpanBagian(id, "mengingat", List.of(new LayananKeputusan.Bagian("Statuta STMIK Contoh", null)));
        keputusan.simpanDiktum(id, List.of("Menetapkan Tim Auditor Mutu Internal."));
        keputusan.tambahPembaca(id, new LayananKeputusan.Pembaca("semua_pegawai", null));
        // Joined after the decree (DEC-18); Tawqi signs the whole file.
        keputusan.tambahLampiran(id, "Susunan tim", "tim.pdf", PdfUji.halaman(
            PDRectangle.A4, 90, "susunan tim"));
        assertThat(keputusan.ajukan(id, "Uji tanpa telaah").terkirim()).isTrue();
        portal.tandatangani(dokumenTawqi("keputusan", id), "rina@contoh.invalid");
        tunggu("keputusan ditetapkan", () -> db.sql("select status from keputusan where id = ?").param(id)
            .query(String.class).single(), "ditetapkan"::equals);
        assertThat(db.sql("select nomor_teks from keputusan where id = ?").param(id).query(String.class).single())
            .isEqualTo("001/SK-KET/KP/STMIK-TZK/2027");
    }

    /**
     * TP-04, TP-10 and TP-13 against Tawqi: the Plh of the Ketua is sent beside Rina, activates, and
     * signs a surat tugas as the acting holder; an NIP correction and the early end are accepted.
     */
    @Test
    @Order(6)
    void plhMenandatangani() {
        angkatDanKirim("Plh Ketua", "ketua", "nina", "020/ST/UJI/2027",
            new id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.CatatKetidakhadiran(h.id("ketua"), h.id("rina"), sampaiPlh()),
            new id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.Angkat(h.id("ketua"), h.id("nina"), "plh", sampaiPlh()));
        Map<String, Object> isi = new LinkedHashMap<>();
        isi.put("tempat", "Kota Contoh");
        isi.put("petugas", List.of(h.id("dewi").toString()));
        isi.put("tugas", "Melaksanakan audit mutu internal");
        isi.put("waktu", "15 Januari 2027");
        UUID n = naskah.buatDraf(rtm(), new LayananNaskahKegiatan.Draf("surat_tugas", isi, "KET", "PM", List.of(h.id("ketua"))));
        assertThatThrownBy(() -> naskah.ajukan(n)).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).isEqualTo("tawqi_belum_aktivasi"));
        portal.aktivasi("nina@contoh.invalid");
        assertThat(naskah.ajukan(n).terkirim()).isTrue();
        portal.tandatangani(dokumenTawqi("naskah", n), "nina@contoh.invalid");
        tunggu("surat tugas ditandatangani", () -> statusNaskah(n), "ditandatangani"::equals);

        koreksi.koreksi("orang", h.id("nina"), "nip", "T-0099", "Salah ketik");
        assertThat(pemegang.kirimSekarang()).isEqualTo(new id.ac.tazkia.tatakelola.naskah.LayananPemegang.Hasil(1, 0, null));
        assertThat(pemegang.perubahanDarurat()).isEmpty();
        // Left in term in the sandbox, so ended there for the tests that follow.
        tawqi.akhiri(pemegang.daftar().stream().filter(b -> b.pemegang().orangId().equals(h.id("nina"))).findFirst()
            .orElseThrow().pemegang().tawqiId(), "Akhir skenario");
    }

    /**
     * TG-45 and TG-45b against Tawqi: the Plt's holding of kaprodi.si is ended in Tawqi while a
     * document waits; the document waits with its number. The successor (Eko) is appointed here by
     * change set, sent to Tawqi by this application, activates through the portal, and the waiting
     * document is sent again with the same number and signed. Last, since it changes the sandbox
     * for the rest of the run (until compose down -v).
     */
    @Test
    @Order(7)
    void pemegangBerakhir() {
        UUID k = rtm();
        UUID n = beritaAcara(k, "kepala_lpm", "kps_si");
        String nomor = naskah.baris(n).nomorTeks();
        String dok = dokumenTawqi("naskah", n);
        portal.tandatangani(dok, "fajar@contoh.invalid");
        PortalTawqi.akhiriPemegang("kaprodi.si", "Masa Plt berakhir");
        tunggu("naskah menunggu penanda tangan baru", () -> naskah.tertunda(n), java.util.Optional::isPresent);
        assertThat(statusNaskah(n)).isEqualTo("menunggu_tanda_tangan");
        assertThat(naskah.baris(n).nomorTeks()).isEqualTo(nomor);
        assertThat(db.sql("select status from nomor where id = ?").param(naskah.baris(n).nomorId()).query(String.class)
            .single()).isEqualTo("dicadangkan");

        // The successor: a change set ending Sari's Plt holding and appointing Eko, sent to Tawqi with
        // the decree's PDF. Not yet activated, so the document still waits.
        angkatDanKirim("Koordinator SI definitif", "kps_si", "eko", "010/SK/UJI/2027",
            new id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.Akhiri(h.id("kps_si"), h.id("sari")),
            new id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.Angkat(h.id("kps_si"), h.id("eko"), "definitif", sampaiBersama()));
        pengajuan.cobaSemua();
        assertThat(naskah.tertunda(n)).hasValueSatisfying(x -> assertThat(x.tertundaKarena()).contains("mengaktifkan"));
        assertThat(dokumenTawqi("naskah", n)).isEqualTo(dok);

        portal.aktivasi("eko@contoh.invalid");
        pengajuan.cobaSemua();
        assertThat(naskah.tertunda(n)).isEmpty();
        String baru = dokumenTawqi("naskah", n);
        assertThat(baru).isNotEqualTo(dok);
        assertThat(naskah.baris(n).nomorTeks()).isEqualTo(nomor);

        portal.tandatangani(baru, "eko@contoh.invalid");
        portal.tandatangani(baru, "fajar@contoh.invalid");
        tunggu("naskah ditandatangani", () -> statusNaskah(n), "ditandatangani"::equals);
        assertThat(db.sql("select status from nomor where id = ?").param(naskah.baris(n).nomorId()).query(String.class)
            .single()).isEqualTo("ditetapkan");
    }
}
