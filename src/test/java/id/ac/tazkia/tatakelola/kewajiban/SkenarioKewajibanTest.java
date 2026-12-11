package id.ac.tazkia.tatakelola.kewajiban;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Module 7 test scenarios TK-01 to TK-53 (docs/modules/07-obligations/test-scenarios.md). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class SkenarioKewajibanTest {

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
        akses.beriPeran(h.id("wati"), "admin_organisasi", "Administrator data organisasi uji");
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
        InputStream in = SkenarioKewajibanTest.class.getResourceAsStream(jalur);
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

    // --- Obligations

    @Test
    void tk01Impor() {
        List<KueriKewajiban.Kewajiban> d = kueri.daftar(t("2027-01-11"));
        assertThat(d).extracting(KueriKewajiban.Kewajiban::kode).containsExactlyInAnyOrder("ami", "rtm", "kalender", "rps",
            "survei", "laporan_survei", "diseminasi", "rtl_survei", "ac");
        assertThat(d).allSatisfy(k -> {
            assertThat(k.sumber()).isNotBlank();
            assertThat(k.pemilik()).isNotBlank();
            assertThat(k.cakupan()).isNotBlank();
            assertThat(k.jadwal()).isNotBlank();
            assertThat(k.hariSebelum()).isPositive();
            assertThat(k.hariIngat()).isPositive();
        });
        assertThat(kueri.libur()).singleElement().satisfies(y -> assertThat(y.hari()).hasSize(3));
    }

    @Test
    void tk02Ditolak() {
        LayananKewajiban.Isian i = isian("baru");
        ditolak("kewajiban_hari_sebelum_wajib", () -> layanan.tambah(new LayananKewajiban.Isian(i.kode(), i.judul(), i.sumber(),
            i.jenisKegiatan(), i.pemilik(), null, i.fungsi(), i.unitId(), null, null, 14, i.tempat(), i.moda(), i.jadwal(),
            i.periode(), i.bulanKe(), i.hariKe(), null, null, null, null, null, null, i.dijadwalkanSejak()), t("2027-01-11")));
        ditolak("kewajiban_pemilik_satu", () -> layanan.tambah(new LayananKewajiban.Isian(i.kode(), i.judul(), i.sumber(),
            i.jenisKegiatan(), "fungsi", h.id("ketua"), i.fungsi(), i.unitId(), null, 30, 14, i.tempat(), i.moda(), i.jadwal(),
            i.periode(), i.bulanKe(), i.hariKe(), null, null, null, null, null, null, i.dijadwalkanSejak()), t("2027-01-11")));
        ditolak("kewajiban_jenis_kegiatan_tidak_ada", () -> layanan.tambah(new LayananKewajiban.Isian(i.kode(), i.judul(),
            i.sumber(), "tidak_ada", i.pemilik(), null, i.fungsi(), i.unitId(), null, 30, 14, i.tempat(), i.moda(), i.jadwal(),
            i.periode(), i.bulanKe(), i.hariKe(), null, null, null, null, null, null, i.dijadwalkanSejak()), t("2027-01-11")));
        ditolak("kewajiban_kode_ada", () -> layanan.tambah(isian("ami"), t("2027-01-11")));
    }

    @Test
    void tk03Pengelola() {
        sebagai("fajar");
        layanan.tambah(isian("oleh_mutu"), t("2027-01-11"));
        sebagai("wati");
        layanan.tambah(isian("oleh_admin"), t("2027-01-11"));
        sebagai("eko");
        ditolak("bukan_pengelola_kewajiban", () -> layanan.tambah(isian("oleh_pegawai"), t("2027-01-11")));
        assertThat(kueri.daftar(t("2027-01-11"))).extracting(KueriKewajiban.Kewajiban::kode)
            .contains("oleh_mutu", "oleh_admin").doesNotContain("oleh_pegawai");
    }

    @Test
    void tk04UbahSurvei() {
        jalankan("2027-05-26");
        assertThat(jt("survei", "stmik").tanggal()).isEqualTo(t("2027-06-16"));
        UUID kegiatanGenap = jt("survei", "stmik").kegiatanId();

        sebagai("wati");
        LayananKewajiban.Isian lama = kueri.isian(kueri.riwayat("survei").getLast().id());
        layanan.ubah("survei", t("2027-03-01"), new LayananKewajiban.Isian(lama.kode(), lama.judul(),
            "Standar Kepuasan Contoh butir 1, rev 01", lama.jenisKegiatan(), lama.pemilik(), lama.jabatanId(), lama.fungsi(),
            lama.unitId(), lama.jenisUnitId(), lama.hariSebelum(), lama.hariIngat(), lama.tempat(), lama.moda(), lama.jadwal(),
            null, null, null, lama.acuan(), -21, null, null, null, null, lama.dijadwalkanSejak()));
        jalankan("2027-05-26");

        assertThat(jt("survei")).extracting(KueriKewajiban.JatuhTempo::periode, KueriKewajiban.JatuhTempo::tanggal)
            .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("2026/2027-ganjil", t("2027-01-17")),
                org.assertj.core.groups.Tuple.tuple("2026/2027-genap", t("2027-06-09")));
        assertThat(kueriKegiatan.ringkas(kegiatanGenap).orElseThrow().mulai()).isEqualTo(t("2027-06-09"));
        assertThat(kueri.riwayat("survei")).extracting(KueriKewajiban.Kewajiban::sumber)
            .containsExactly("Standar Kepuasan Contoh butir 1, rev 00", "Standar Kepuasan Contoh butir 1, rev 01");
    }

    @Test
    void tk05Tk14TutupDanBerselang() {
        // TK-14: fulfilled on 10 Jan, the next is due three months later.
        jalankan("2027-01-03");
        KueriKewajiban.JatuhTempo pertama = jt("ac", "stmik");
        assertThat(pertama.tanggal()).isEqualTo(t("2027-01-10"));
        assertThat(penanggung(pertama.kegiatanId())).isEqualTo(h.id("tono"));
        laporanPada(pertama.kegiatanId(), "2027-01-10", "tono");
        assertThat(status(pertama.id())).isEqualTo("terpenuhi");
        jalankan("2027-04-03");
        KueriKewajiban.JatuhTempo kedua = jt("ac", "stmik");
        assertThat(kedua.tanggal()).isEqualTo(t("2027-04-10"));
        laporanPada(kedua.kegiatanId(), "2027-04-20", "tono");
        assertThat(status(kedua.id())).isEqualTo("terlambat");
        jalankan("2027-07-13");
        assertThat(jt("ac", "stmik").tanggal()).isEqualTo(t("2027-07-20"));

        // TK-05: closed from 1 Aug; nothing after, earlier occurrences remain.
        sebagai("wati");
        ditolak("kewajiban_tutup_beralasan", () -> layanan.tutup("ac", t("2027-08-01"), " "));
        layanan.tutup("ac", t("2027-08-01"), "Standar sarana tidak lagi memuat pemeliharaan AC");
        laporanPada(jt("ac", "stmik").kegiatanId(), "2027-07-20", "tono");
        jalankan("2027-10-13");
        assertThat(jt("ac")).hasSize(3);
        assertThat(kueri.daftar(t("2027-08-01"))).extracting(KueriKewajiban.Kewajiban::kode).doesNotContain("ac");
        assertThat(kueri.laporan(t("2027-01-01"), t("2027-12-31"))).filteredOn(b -> b.kode().equals("ac")).singleElement()
            .satisfies(b -> {
                assertThat(b.terpenuhi()).isEqualTo(2);
                assertThat(b.terlambat()).isEqualTo(1);
            });
    }

    @Test
    void tk06Berputar() {
        sebagai("wati");
        LayananKewajiban.Isian d = kueri.isian(kueri.riwayat("diseminasi").getLast().id());
        ditolak("kewajiban_berputar", () -> layanan.ubah("diseminasi", t("2027-03-01"), new LayananKewajiban.Isian(d.kode(),
            d.judul(), d.sumber(), d.jenisKegiatan(), d.pemilik(), d.jabatanId(), d.fungsi(), d.unitId(), d.jenisUnitId(),
            d.hariSebelum(), d.hariIngat(), d.tempat(), d.moda(), "sesudah", null, null, null, null, 14, null, null,
            "rtl_survei", false, d.dijadwalkanSejak())));
    }

    // --- Schedules

    @Test
    void tk10Tk33Tk43Ami() {
        jalankan("2027-05-30");
        assertThat(jt("ami")).isEmpty();
        jalankan("2027-05-31");
        KueriKewajiban.JatuhTempo ami = jt("ami", "stmik");
        assertThat(ami.tanggal()).isEqualTo(t("2027-06-30"));
        assertThat(ami.periode()).isEqualTo("2027");

        // TK-33 and TK-43: no evidence by 1 Jul.
        jalankan("2027-07-01");
        assertThat(status(ami.id())).isEqualTo("terlewat");
        String terlewat = "Kewajiban Audit mutu internal 2027 (STMIK Tazkia) terlewat";
        assertThat(hitung("fajar", terlewat)).isEqualTo(1);
        assertThat(hitung("dewi", terlewat)).isEqualTo(1);
        assertThat(hitung("rina", terlewat)).isEqualTo(1);
        jalankan("2027-07-02");
        assertThat(hitung("fajar", terlewat)).isEqualTo(1);

        jalankan("2028-05-31");
        assertThat(jt("ami")).extracting(KueriKewajiban.JatuhTempo::tanggal)
            .containsExactlyInAnyOrder(t("2027-06-30"), t("2028-06-30"));
    }

    @Test
    void tk11Tk30Tk31Tk32Tk40Tk41Tk42Rps() {
        jalankan("2027-01-31");
        assertThat(jt("rps")).isEmpty();
        jalankan("2027-02-01");
        jalankan("2027-02-01");
        List<KueriKewajiban.JatuhTempo> rps = jt("rps");
        assertThat(rps).extracting(KueriKewajiban.JatuhTempo::unitId).containsExactlyInAnyOrder(h.id("ti"), h.id("si"));
        assertThat(rps).allSatisfy(j -> {
            assertThat(j.tanggal()).isEqualTo(t("2027-02-22"));
            assertThat(j.periode()).isEqualTo("2026/2027-genap");
            assertThat(kueriKegiatan.ringkas(j.kegiatanId()).orElseThrow().unitId()).isEqualTo(j.unitId());
        });
        KueriKewajiban.JatuhTempo ti = jt("rps", "ti");
        KueriKewajiban.JatuhTempo si = jt("rps", "si");
        assertThat(penanggung(ti.kegiatanId())).isEqualTo(h.id("dedi"));
        assertThat(penanggung(si.kegiatanId())).isEqualTo(h.id("sari"));
        assertThat(status(ti.id())).isEqualTo("berjalan");

        // TK-40
        jalankan("2027-02-15");
        jalankan("2027-02-15");
        assertThat(hitung("dedi", "(Teknik Informatika) jatuh tempo 22 Februari 2027")).isEqualTo(1);
        assertThat(hitung("sari", "(Sistem Informasi) jatuh tempo 22 Februari 2027")).isEqualTo(1);

        // TK-41
        laporanPada(si.kegiatanId(), "2027-02-20", "sari");
        jalankan("2027-02-22");
        assertThat(hitung("dedi", "jatuh tempo hari ini")).isEqualTo(1);
        assertThat(hitung("sari", "jatuh tempo hari ini")).isZero();

        // TK-42
        jalankan("2027-02-23");
        jalankan("2027-02-24");
        assertThat(status(ti.id())).isEqualTo("terlewat");
        String terlewat = "Kewajiban Pengumpulan RPS dan kontrak kuliah 2026/2027-genap (Teknik Informatika) terlewat";
        assertThat(hitung("dedi", terlewat)).isEqualTo(1);
        assertThat(hitung("fajar", terlewat)).isEqualTo(1);

        // TK-32
        laporanPada(ti.kegiatanId(), "2027-02-25", "dedi");
        assertThat(status(si.id())).isEqualTo("terpenuhi");
        assertThat(status(ti.id())).isEqualTo("terlambat");
    }

    @Test
    void tk12LaporanSurvei() {
        jalankan("2027-05-26");
        KueriKewajiban.JatuhTempo survei = jt("survei").stream().filter(j -> j.periode().equals("2026/2027-genap"))
            .findFirst().orElseThrow();
        jalankan("2027-06-19");
        assertThat(jt("laporan_survei")).isEmpty();
        laporanPada(survei.kegiatanId(), "2027-06-20", "wati");
        jalankan("2027-07-06");
        assertThat(jt("laporan_survei")).singleElement().satisfies(j -> {
            assertThat(j.tanggal()).isEqualTo(t("2027-07-20"));
            assertThat(j.periode()).isEqualTo("2026/2027-genap");
        });
    }

    /** An archived, fulfilled occurrence of {@code diseminasi} completed on a date. */
    void diseminasiArsip(String tanggal) {
        sebagai("wati");
        UUID k = kegiatanArsip("diseminasi_survei", "stmik", tanggal, "fajar");
        laporan(k);
        layanan.catatArsip("diseminasi", h.id("stmik"), "2026/2027-ganjil", t(tanggal), k);
    }

    @Test
    void tk13HariKerja() {
        pada("2027-03-19");
        diseminasiArsip("2027-03-18");
        sebagai("wati");
        layanan.tetapkanLibur(2027, "Keputusan bersama contoh", List.of(
            new LayananKewajiban.Libur(t("2027-01-29"), "Libur contoh Januari"),
            new LayananKewajiban.Libur(t("2027-02-17"), "Libur contoh Februari")));
        jalankan("2027-04-01");
        assertThat(jt("rtl_survei")).extracting(KueriKewajiban.JatuhTempo::unitId, KueriKewajiban.JatuhTempo::tanggal)
            .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple(h.id("ti"), t("2027-04-07")),
                org.assertj.core.groups.Tuple.tuple(h.id("si"), t("2027-04-07")));

        sebagai("wati");
        layanan.tetapkanLibur(2027, "Keputusan bersama contoh", List.of(
            new LayananKewajiban.Libur(t("2027-01-29"), "Libur contoh Januari"),
            new LayananKewajiban.Libur(t("2027-02-17"), "Libur contoh Februari"),
            new LayananKewajiban.Libur(t("2027-03-22"), "Libur contoh Maret")));
        jalankan("2027-04-01");
        assertThat(jt("rtl_survei")).extracting(KueriKewajiban.JatuhTempo::tanggal).containsOnly(t("2027-04-08"));
    }

    @Test
    void tk15KalenderBelumAda() {
        jalankan("2027-06-08");
        assertThat(hitung("wati", "Kalender akademik 2027/2028 belum ditandatangani")).isZero();
        jalankan("2027-06-09");
        jalankan("2027-06-10");
        assertThat(hitung("wati", "Kalender akademik 2027/2028 belum ditandatangani")).isEqualTo(1);
        assertThat(hitung("lina", "Kalender akademik 2027/2028 belum ditandatangani")).isEqualTo(1);
        assertThat(jt("rps")).noneMatch(j -> j.periode().startsWith("2027/2028"));
    }

    @Test
    void tk16LiburBelumAda() {
        pada("2027-12-21");
        diseminasiArsip("2027-12-20");
        jalankan("2027-12-21");
        jalankan("2027-12-22");
        assertThat(jt("rtl_survei")).isEmpty();
        assertThat(hitung("wati", "Hari libur tahun 2028 belum ditetapkan")).isEqualTo(1);
    }

    // --- The academic calendar

    @Test
    void tk20Tk21Tk22Tk23Tk24Tk25Kalender() {
        // TK-20
        jalankan("2027-07-01");
        KueriKewajiban.JatuhTempo kal = jt("kalender", "stmik");
        assertThat(kal.tanggal()).isEqualTo(t("2027-07-31"));
        assertThat(penanggung(kal.kegiatanId())).isEqualTo(h.id("lina"));

        // TK-22, TK-24
        sebagai("wati");
        ditolak("bukan_pembawa_kalender",
            () -> naskah.buatDraf(kal.kegiatanId(), kalender(isiKalender("2027/2028", "2027-09-13", "2027-11-01"))));
        sebagai("lina");
        ditolak("kalender_kuliah_sebelum_semester",
            () -> naskah.buatDraf(kal.kegiatanId(), kalender(isiKalender("2027/2028", "2027-08-30", "2027-11-01"))));
        ditolak("kalender_ujian_urut",
            () -> naskah.buatDraf(kal.kegiatanId(), kalender(isiKalender("2027/2028", "2027-09-13", "2028-01-10"))));

        // TK-21
        UUID n = naskah.buatDraf(kal.kegiatanId(), kalender(isiKalender("2027/2028", "2027-09-13", "2027-11-01")));
        assertThat(kueri.kalenderAkademik()).extracting(KueriKewajiban.Kalender::tahunAkademik).containsExactly("2026/2027");

        // TK-23
        tandatangani(n, "2027-07-20");
        assertThat(kueri.kalenderAkademik()).extracting(KueriKewajiban.Kalender::tahunAkademik)
            .contains("2026/2027", "2027/2028");
        assertThat(status(kal.id())).isEqualTo("terpenuhi");
        jalankan("2027-08-16");
        assertThat(jt("rps")).filteredOn(j -> j.periode().equals("2027/2028-ganjil"))
            .extracting(KueriKewajiban.JatuhTempo::tanggal).containsOnly(t("2027-09-06")).hasSize(2);

        // TK-25: TI has started; SI has not.
        laporanPada(jt("rps", "ti").kegiatanId(), "2027-08-16", "dedi");
        sebagai("lina");
        pada("2027-08-17");
        UUID revisi = naskah.buatDraf(kal.kegiatanId(), kalender(isiKalender("2027/2028", "2027-09-20", "2027-11-01")));
        tandatangani(revisi, "2027-08-17");
        jalankan("2027-08-17");
        assertThat(jt("rps", "ti").tanggal()).isEqualTo(t("2027-09-06"));
        assertThat(jt("rps", "si").tanggal()).isEqualTo(t("2027-09-13"));
        assertThat(kueri.kalenderAkademik()).filteredOn(k -> k.tahunAkademik().equals("2027/2028")).hasSize(2);
    }

    // --- Occurrences

    @Test
    void tk34Digantikan() {
        jalankan("2027-02-01");
        KueriKewajiban.JatuhTempo si = jt("rps", "si");
        UUID b = laporanPada(si.kegiatanId(), "2027-02-20", "sari");
        assertThat(status(si.id())).isEqualTo("terpenuhi");
        pada("2027-02-21");
        kegiatan.lampirkanBerkas(si.kegiatanId(), "laporan", new LayananKegiatan.Berkas("revisi.pdf", "application/pdf", PDF),
            false, null, b);
        assertThat(status(si.id())).isEqualTo("berjalan");
        pada("2027-02-23");
        assertThat(status(si.id())).isEqualTo("terlewat");
    }

    @Test
    void tk35Tk36UnitBaru() {
        UUID kb = Uuid7.baru();
        ubahOrganisasi("Pendirian Kecerdasan Buatan", "2027-03-01",
            new ItemPerubahan.DirikanUnit(kb, "prodi", "KB", "Kecerdasan Buatan", h.id("stmik"), List.of()));
        pada("2027-07-21");
        sebagai("wati");
        UUID arsip = kegiatanArsip("penyusunan_kalender", "stmik", "2027-07-20", "lina");
        layanan.catatKalenderArsip("2027/2028", List.of(
            semester("ganjil", "2027-09-01", "2027-09-13", "2027-11-01", "2028-01-03", "2028-01-31"),
            semester("genap", "2028-02-14", "2028-02-28", "2028-04-17", "2028-06-12", "2028-06-30")), arsip, t("2027-07-20"));

        // TK-36: no head of KB yet.
        jalankan("2027-08-16");
        jalankan("2027-08-17");
        assertThat(jt("rps")).filteredOn(j -> j.periode().equals("2027/2028-ganjil"))
            .extracting(KueriKewajiban.JatuhTempo::unitId).containsExactlyInAnyOrder(h.id("ti"), h.id("si"));
        assertThat(hitung("wati", "Kecerdasan Buatan tidak memiliki pemilik")).isEqualTo(1);

        UUID kps = Uuid7.baru();
        ubahOrganisasi("Koordinator Kecerdasan Buatan", "2027-08-18",
            new ItemPerubahan.DirikanJabatan(kps, kb, "KPS-KB", "Koordinator Program Studi Kecerdasan Buatan", h.id("wk1"),
                null, null),
            new ItemPerubahan.Angkat(kps, h.id("nina"), "definitif", null),
            new ItemPerubahan.TetapkanKepalaUnit(kb, kps));
        jalankan("2027-08-18");
        KueriKewajiban.JatuhTempo j = jt("rps").stream().filter(x -> x.unitId().equals(kb)).findFirst().orElseThrow();
        assertThat(j.tanggal()).isEqualTo(t("2027-09-06"));
        assertThat(penanggung(j.kegiatanId())).isEqualTo(h.id("nina"));
    }

    @Test
    void tk37Tk38Tk52Tk53TutupTautkanLaporan() {
        jalankan("2027-02-01");
        KueriKewajiban.JatuhTempo ti = jt("rps", "ti");
        KueriKewajiban.JatuhTempo si = jt("rps", "si");

        // TK-37
        sebagai("wati");
        ditolak("jatuh_tempo_tutup_beralasan", () -> layanan.tutupJatuhTempo(ti.id(), ""));
        layanan.tutupJatuhTempo(ti.id(), "semester dibatalkan");
        assertThat(status(ti.id())).isEqualTo("ditutup");
        assertThat(kueri.jatuhTempo(ti.id()).alasanTutup()).isEqualTo("semester dibatalkan");

        // TK-38
        UUID lain = kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("si"), "rapat", "Rapat prodi", t("2027-02-10"),
            t("2027-02-10"), "Ruang", "luring", null, h.id("sari"), List.of(), List.of(), null, "dicatat", false));
        ditolak("jatuh_tempo_kegiatan_tidak_cocok", () -> layanan.tautkan(si.id(), lain));
        ditolak("jatuh_tempo_kegiatan_tidak_cocok", () -> layanan.tautkan(si.id(), ti.kegiatanId()));

        // TK-52
        laporanPada(si.kegiatanId(), "2027-02-20", "sari");
        pada("2027-07-01");
        assertThat(kueri.laporan(t("2027-01-01"), t("2027-06-30"))).filteredOn(b -> b.kode().equals("rps"))
            .extracting(KueriKewajiban.Baris::unit, KueriKewajiban.Baris::terpenuhi, KueriKewajiban.Baris::ditutup)
            .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("Teknik Informatika", 0, 1),
                org.assertj.core.groups.Tuple.tuple("Sistem Informasi", 1, 0));

        // TK-53
        KueriKegiatan.Status s = kueriKegiatan.status(si.rujukan());
        assertThat(s.keadaan()).isEqualTo("terpenuhi");
        assertThatThrownBy(() -> kueri.jatuhTempo(UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
    }

    // --- Reading

    @Test
    void tk50Tk51Baca() {
        jalankan("2027-02-01");
        assertThat(kueri.kalender(t("2027-02-01"), t("2027-07-31"), h.id("si"), null, null))
            .extracting(KueriKewajiban.JatuhTempo::kode).containsExactly("rps");
        assertThat(kueri.milik(h.id("sari"))).extracting(KueriKewajiban.JatuhTempo::kode, KueriKewajiban.JatuhTempo::unitId)
            .containsExactly(org.assertj.core.groups.Tuple.tuple("rps", h.id("si")));
        assertThat(kueri.milik(h.id("fajar"))).extracting(KueriKewajiban.JatuhTempo::kode).contains("survei")
            .doesNotContain("rps");
    }
}
