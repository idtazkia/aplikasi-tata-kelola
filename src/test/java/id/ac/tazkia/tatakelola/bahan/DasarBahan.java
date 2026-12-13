package id.ac.tazkia.tatakelola.bahan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akreditasi.KeadaanBukti;
import id.ac.tazkia.tatakelola.akreditasi.LayananAkreditasi;
import id.ac.tazkia.tatakelola.akreditasi.LayananInstrumen;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.beranda.DaftarTugas;
import id.ac.tazkia.tatakelola.bersama.HakBaca;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananNaskahKegiatan;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.prodi.LayananProdi;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import id.ac.tazkia.tatakelola.strategi.RantaiUji;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Setup and helpers shared by the Module 14 tests (test-scenarios.md, starting point). Joko heads
 * the laboratory (LAB) and signs in Tawqi; Tono is its recorder; Fajar carries quality assurance;
 * Dedi heads TI; Eko has no role.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
abstract class DasarBahan {

    static final String TOPIK = "Laboratorium komputer";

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
    LayananKegiatan kegiatan;
    @Autowired
    KueriKegiatan kueriKegiatan;
    @Autowired
    LayananNaskahKegiatan naskah;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    LayananStrategi strategi;
    @Autowired
    KueriStrategi kueriStrategi;
    @Autowired
    LayananProdi prodi;
    @Autowired
    LayananInstrumen instrumen;
    @Autowired
    LayananAkreditasi akreditasi;
    @Autowired
    KeadaanBukti keadaan;
    @Autowired
    HakBaca hakBaca;
    @Autowired
    DaftarTugas beranda;
    @Autowired
    LayananLembar lembar;
    @Autowired
    LayananPermintaanData permintaan;
    @Autowired
    KueriLembar kueri;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;
    /** The accreditation rounds of TI and SI, as references. */
    String akreditasiTi;
    String akreditasiSi;

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        for (String f : List.of("/kegiatan/jenis-kegiatan.yaml", "/strategi/jenis-kegiatan-strategi.yaml", "/bahan/jenis-kegiatan-bahan.yaml")) {
            jenis.impor(sumber(f).readAllBytes());
        }
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        perubahan.berlakukanLangsung(new Perubahan(null, "Fungsi perencanaan dan kepala unit", t("2027-01-01"), "hari", "sk", "SOTK", "impor"),
            List.of(new ItemPerubahan.TugaskanFungsi("perencanaan", h.id("stmik"), null, h.id("wk1"), null),
                new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        // The fabricated history gives the head of the laboratory no Tawqi code.
        db.sql("update jabatan set kode_tawqi = 'kabag.lab' where id = ?").param(h.id("kabag_lab")).update();
        TawqiUji.kosongkan();
        TawqiUji.posisi("kabag.lab", "Kepala Laboratorium Komputer", "Joko Contoh", "joko@contoh.invalid", true);
        pada("2027-01-10");
        new RantaiUji(strategi, kueriStrategi, h, this::akun).muat("/strategi/rantai-contoh.yaml", t("2027-01-01"));
        DataUji.pasangPelaku(db);
        kegiatan.beriPerekam(h.id("tono"), h.id("lab"), "Staf administrasi laboratorium");
        prodi.tambahLembaga("lam_contoh", "LAM Informatika Contoh", t("2003-01-01"));
        prodi.tambahLembaga("ban_contoh", "Badan Akreditasi Contoh", t("2003-01-01"));
        sebagai("fajar");
        UUID contoh = instrumen.muat(sumber("/akreditasi/instrumen-contoh.yaml").readAllBytes());
        UUID gelombang = akreditasi.bukaGelombang("CONTOH-2027-1", contoh, t("2026-09-01"), t("2027-08-31"), Map.of("2.a", "2027"));
        akreditasiTi = "akreditasi:" + akreditasi.tambahPengajuan(gelombang, h.id("ti"));
        akreditasiSi = "akreditasi:" + akreditasi.tambahPengajuan(gelombang, h.id("si"));
        sebagai("tono");
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
        TawqiUji.kosongkan();
    }

    // --- Helpers

    static InputStream sumber(String jalur) {
        InputStream in = DasarBahan.class.getResourceAsStream(jalur);
        if (in == null) {
            throw new UncheckedIOException(new IOException("Tidak ada " + jalur));
        }
        return in;
    }

    static LocalDate t(String iso) {
        return LocalDate.parse(iso);
    }

    static void pada(String tanggal) {
        JamUji.pada(LocalDateTime.of(t(tanggal), LocalTime.of(9, 0)));
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    UUID akun(String ref) {
        return uji.akun(h.id(ref));
    }

    void sebagai(String ref) {
        Pelaku.tetapkan(akun(ref));
    }

    /** Runs as another person and returns to the one before. */
    <T> T oleh(String ref, Supplier<T> aksi) {
        UUID semula = Pelaku.wajib();
        sebagai(ref);
        try {
            return aksi.get();
        } finally {
            Pelaku.tetapkan(semula);
        }
    }

    void oleh(String ref, Runnable aksi) {
        oleh(ref, () -> {
            aksi.run();
            return null;
        });
    }

    static KueriLembar.Baris baris(String label, String nilai, String satuan) {
        return new KueriLembar.Baris(label, nilai, satuan, null);
    }

    static List<KueriLembar.Baris> isiLab(String komputer, String kursi) {
        return List.of(baris("Jumlah komputer", komputer, "unit"), baris("Kapasitas ruang", kursi, "kursi"));
    }

    /** A filled draft of the laboratory's topic, by its recorder. */
    UUID drafLab(String tanggal) {
        return oleh("tono", () -> {
            UUID topik = lembar.topik(h.id("lab"), TOPIK).orElseGet(() -> lembar.tambahTopik(h.id("lab"), TOPIK));
            UUID l = lembar.mulaiVersi(topik, t(tanggal));
            lembar.simpan(l, t(tanggal), isiLab("40", "30"));
            return l;
        });
    }

    UUID memo(UUID l) {
        return oleh("tono", () -> lembar.buatMemo(l, new LayananLembar.Memo(null, "Kota Contoh", "SP")));
    }

    /** The recorder sends the memo to Tawqi. */
    TawqiUji.Dokumen ajukan(UUID n) {
        LayananNaskahKegiatan.Kiriman x = oleh("tono", () -> naskah.ajukan(n));
        assertThat(x.terkirim()).as(x.galat()).isTrue();
        String ref = "tatakelola:naskah:" + n + ":";
        return TawqiUji.dokumen().stream().filter(y -> y.referensi.startsWith(ref)).reduce((a, b) -> b).orElseThrow();
    }

    void tandatangani(UUID n) {
        assertThat(kirim(TawqiUji.tandatanganiOleh(ajukan(n), "kabag.lab"), "SIGNED")).isEqualTo(200);
    }

    /** A published version of the laboratory's topic through its memo. */
    UUID terbitLab(String tanggal) {
        UUID l = drafLab(tanggal);
        tandatangani(memo(l));
        return l;
    }

    String status(UUID l) {
        return kueri.lembar(l).status();
    }

    /** A decree from outside, readable by every employee. */
    UUID sk(String nomor, String sampai) {
        return oleh("wati", () -> keputusan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Contoh", nomor, t("2026-10-01"),
            t("2026-10-01"), t("2026-10-01"), sampai == null ? null : t(sampai), "Hibah perangkat laboratorium", null,
            List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf", ("%PDF-1.4\n% " + nomor).getBytes(StandardCharsets.US_ASCII))));
    }

    List<String> tugas(String ref, Peran... peran) {
        return beranda.untuk(uji.pengguna(h.id(ref), peran)).stream().filter(x -> x.tautan().startsWith("/data-rujukan/"))
            .map(x -> x.judul() + " | " + x.keterangan()).toList();
    }

    int kirim(TawqiUji.Webhook w, String peristiwa) {
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tawqi/webhook"))
                .header("Content-Type", "application/json").header("X-Tawqi-Signature", w.tanda())
                .header("X-Tawqi-Delivery", w.kiriman()).header("X-Tawqi-Event", peristiwa)
                .POST(HttpRequest.BodyPublishers.ofString(w.isi())).build();
            return HttpClient.newHttpClient().send(r, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
