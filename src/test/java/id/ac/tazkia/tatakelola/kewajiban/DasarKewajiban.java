package id.ac.tazkia.tatakelola.kewajiban;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananNaskahKegiatan;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Setup and helpers shared by the scenarios of Module 7 and of the home page (test-scenarios.md, starting point). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
abstract class DasarKewajiban {

    static final byte[] PDF = "%PDF-1.4\n% laporan contoh\n".getBytes(StandardCharsets.US_ASCII);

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
    LayananKewajiban layanan;
    @Autowired
    KueriKewajiban kueri;
    @Autowired
    PemeriksaKewajiban pemeriksa;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;
    UUID kalenderLama;

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        jenis.impor(sumber("/kegiatan/jenis-kegiatan.yaml").readAllBytes());
        jenis.impor(sumber("/kewajiban/jenis-kegiatan-kewajiban.yaml").readAllBytes());
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        ubahOrganisasi("Fungsi kalender akademik dan kepala TI", "2027-01-01",
            new ItemPerubahan.TugaskanFungsi("kalender_akademik", h.id("stmik"), null, h.id("kabag_aak"), null),
            new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti")));
        // The Kepala Bagian AAK signs in Tawqi (R1); the fabricated history gives the position no Tawqi code.
        db.sql("update jabatan set kode_tawqi = 'kabag.aak' where id = ?").param(h.id("kabag_aak")).update();
        TawqiUji.kosongkan();
        TawqiUji.posisi("kabag.aak", "Kepala Bagian AAK", "Lina Contoh", "lina@contoh.invalid", true);

        // The calendar 2026/2027 from the archive.
        pada("2027-01-11");
        sebagai("wati");
        UUID arsip = kegiatanArsip("penyusunan_kalender", "stmik", "2026-07-20", "lina");
        kalenderLama = layanan.catatKalenderArsip("2026/2027", List.of(
            semester("ganjil", "2026-09-01", "2026-09-14", "2026-11-02", "2027-01-04", "2027-01-31"),
            semester("genap", "2027-02-15", "2027-03-01", "2027-04-19", "2027-06-14", "2027-06-30")), arsip, t("2026-07-25"));
        assertThat(layanan.impor(sumber("/kewajiban/kewajiban-contoh.yaml").readAllBytes())).isEqualTo(10);
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
        TawqiUji.kosongkan();
    }

    // --- Helpers

    static InputStream sumber(String jalur) {
        InputStream in = DasarKewajiban.class.getResourceAsStream(jalur);
        if (in == null) {
            throw new UncheckedIOException(new IOException("Tidak ada " + jalur));
        }
        return in;
    }

    static LocalDate t(String iso) {
        return LocalDate.parse(iso);
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    static LayananKewajiban.Semester semester(String nama, String mulai, String kuliah, String uts, String uas, String akhir) {
        return new LayananKewajiban.Semester(nama, t(mulai), t(kuliah), t(uts), t(uas), t(akhir));
    }

    static void pada(String tanggal) {
        JamUji.pada(LocalDateTime.of(t(tanggal), java.time.LocalTime.of(7, 0)));
    }

    UUID sebagai(String ref) {
        UUID a = uji.akun(h.id(ref));
        Pelaku.tetapkan(a);
        return a;
    }

    void ubahOrganisasi(String judul, String tanggal, ItemPerubahan... item) {
        UUID pelaku = Pelaku.saatIni().orElse(null);
        DataUji.pasangPelaku(db);
        try {
            perubahan.berlakukanLangsung(new Perubahan(null, judul, t(tanggal), "hari", "sk", "SOTK", "impor"), List.of(item));
        } finally {
            if (pelaku != null) {
                Pelaku.tetapkan(pelaku);
            }
        }
    }

    /** The daily job on a date. */
    void jalankan(String tanggal) {
        pada(tanggal);
        pemeriksa.periksa();
    }

    UUID kegiatanArsip(String jenisKegiatan, String unit, String tanggal, String penanggung) {
        UUID k = kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id(unit), jenisKegiatan, "Arsip " + jenisKegiatan + " " + tanggal,
            t(tanggal), t(tanggal), "Ruang rapat", "luring", null, h.id(penanggung), List.of(), List.of(), null, "arsip", false));
        return k;
    }

    UUID laporan(UUID k) {
        return kegiatan.lampirkanBerkas(k, "laporan", new LayananKegiatan.Berkas("laporan.pdf", "application/pdf", PDF), true,
            new LayananKegiatan.Isi(LocalDate.now(JamUji.JAM), null, "Penyusun Contoh", "Laporan"), null);
    }

    /** The required report of an activity made final on a date by a person. */
    UUID laporanPada(UUID k, String tanggal, String oleh) {
        pada(tanggal);
        sebagai(oleh);
        return laporan(k);
    }

    List<KueriKewajiban.JatuhTempo> jt(String kode) {
        return kueri.perKode(kode);
    }

    KueriKewajiban.JatuhTempo jt(String kode, String unit) {
        return jt(kode).stream().filter(j -> j.unitId().equals(h.id(unit)))
            .max(java.util.Comparator.comparing(KueriKewajiban.JatuhTempo::tanggal)).orElseThrow();
    }

    String status(UUID jatuhTempo) {
        return kueri.jatuhTempo(jatuhTempo).status();
    }

    UUID penanggung(UUID k) {
        return db.sql("select penanggung_jawab from kegiatan where id = ?").param(k).query(UUID.class).single();
    }

    List<String> pemberitahuan(String ref) {
        return db.sql("select teks from pemberitahuan where orang_id = ? order by waktu, id").param(h.id(ref))
            .query(String.class).list();
    }

    long hitung(String ref, String bagian) {
        return pemberitahuan(ref).stream().filter(x -> x.contains(bagian)).count();
    }

    LayananKewajiban.Isian isian(String kode) {
        return new LayananKewajiban.Isian(kode, "Kewajiban " + kode, "Pedoman Contoh butir 1, rev 00", "ami", "fungsi", null,
            "penjaminan_mutu", h.id("stmik"), null, 30, 14, "Ruang rapat", "luring", "kalender", "tahun", 9, 30, null, null,
            null, null, null, null, t("2027-01-01"));
    }

    Map<String, Object> isiKalender(String tahun, String kuliahGanjil, String utsGanjil) {
        Map<String, Object> isi = new LinkedHashMap<>();
        isi.put("tempat", "Kota Contoh");
        isi.put("tahun_akademik", tahun);
        isi.put("semester", List.of(
            Map.of("semester", "ganjil", "mulai_semester", "2027-09-01", "mulai_kuliah", kuliahGanjil, "uts", utsGanjil,
                "uas", "2028-01-03", "akhir_semester", "2028-01-31"),
            Map.of("semester", "genap", "mulai_semester", "2028-02-14", "mulai_kuliah", "2028-02-28", "uts", "2028-04-17",
                "uas", "2028-06-12", "akhir_semester", "2028-06-30")));
        return isi;
    }

    LayananNaskahKegiatan.Draf kalender(Map<String, Object> isi) {
        return new LayananNaskahKegiatan.Draf("kalender_akademik", isi, null, null, List.of(h.id("kabag_aak")));
    }

    /** Lina submits the calendar and signs it in Tawqi on a date. */
    void tandatangani(UUID n, String tanggal) {
        pada(tanggal);
        sebagai("lina");
        LayananNaskahKegiatan.Kiriman x = naskah.ajukan(n);
        assertThat(x.terkirim()).as(x.galat()).isTrue();
        String ref = "tatakelola:naskah:" + n + ":";
        TawqiUji.Dokumen d = TawqiUji.dokumen().stream().filter(y -> y.referensi.startsWith(ref)).reduce((a, b) -> b)
            .orElseThrow();
        assertThat(d.jenisDokumen()).isEqualTo("KALENDER_TATA_KELOLA");
        assertThat(kirim(TawqiUji.tandatanganiOleh(d, "kabag.aak"))).isEqualTo(200);
    }

    int kirim(TawqiUji.Webhook w) {
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tawqi/webhook"))
                .header("Content-Type", "application/json").header("X-Tawqi-Signature", w.tanda())
                .header("X-Tawqi-Delivery", w.kiriman()).header("X-Tawqi-Event", "SIGNED")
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
