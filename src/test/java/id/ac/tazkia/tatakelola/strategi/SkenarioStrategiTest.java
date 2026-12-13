package id.ac.tazkia.tatakelola.strategi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.beranda.DaftarTugas;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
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
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Module 8 test scenarios TS-01 to TS-82 (docs/modules/08-strategy/test-scenarios.md). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class SkenarioStrategiTest {

    static final byte[] PDF = "%PDF-1.4\n% bukti contoh\n".getBytes(StandardCharsets.US_ASCII);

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
    LayananKeputusan keputusan;
    @Autowired
    LayananProdi prodi;
    @Autowired
    LayananStrategi layanan;
    @Autowired
    KueriStrategi kueri;

    @Autowired
    DaftarTugas beranda;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;
    RantaiUji r;

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        jenis.impor(sumber("/kegiatan/jenis-kegiatan.yaml").readAllBytes());
        jenis.impor(sumber("/strategi/jenis-kegiatan-strategi.yaml").readAllBytes());
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        ubahOrganisasi("Fungsi perencanaan dan kepala unit", "2027-01-01",
            new ItemPerubahan.TugaskanFungsi("perencanaan", h.id("stmik"), null, h.id("wk1"), null),
            new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti")));
        TawqiUji.kosongkan();
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        pada("2027-03-01");
        r = new RantaiUji(layanan, kueri, h, this::akun).muat("/strategi/rantai-contoh.yaml", t("2027-01-01"));
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
        TawqiUji.kosongkan();
    }

    // --- Helpers

    static InputStream sumber(String jalur) {
        InputStream in = SkenarioStrategiTest.class.getResourceAsStream(jalur);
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

    UUID sebagai(String ref) {
        UUID a = akun(ref);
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

    UUID v(String rencana) {
        return r.versi.get(rencana);
    }

    UUID p(String rencana, String kode) {
        return r.p(rencana, kode);
    }

    List<String> jenisTemuan(UUID versi) {
        return kueri.temuan(versi).stream().map(KueriStrategi.Temuan::jenis).toList();
    }

    List<KueriStrategi.Temuan> temuan(UUID versi, String jenisTemuan) {
        return kueri.temuan(versi).stream().filter(x -> x.jenis().equals(jenisTemuan)).toList();
    }

    /** Puts a draft in force from a date, as an approval would; for scenarios whose subject is not adoption. */
    void berlakukan(String rencana, String mulai) {
        UUID pelaku = Pelaku.saatIni().orElse(null);
        DataUji.pasangPelaku(db);
        db.sql("""
                update versi_rencana set status = 'berlaku', berlaku = daterange(?::date, null),
                       disetujui_oleh = ?, disetujui_pada = ? where id = ?""")
            .params(t(mulai), h.id("rina"), t(mulai), v(rencana)).update();
        if (pelaku != null) {
            Pelaku.tetapkan(pelaku);
        }
    }

    void berlakukanSemua() {
        for (String k : List.of("VMTS-STMIK", "RIP-2024", "RENSTRA-2027", "RENOP-STMIK-2027", "VMTS-TI", "RENOP-TI-2027")) {
            berlakukan(k, "2027-01-01");
        }
    }

    /** A decree of the Ketua adopting a draft, signed in the stand-in Tawqi. Wati drafts and submits it. */
    UUID draf(String tentang, String berlaku) {
        sebagai("wati");
        UUID id = keputusan.buatDraf(new LayananKeputusan.Draf("KET", "KP", tentang, "Kota Contoh", t(berlaku), null));
        keputusan.simpanBagian(id, "menimbang", List.of(new LayananKeputusan.Bagian("bahwa rencana perlu ditetapkan", null)));
        keputusan.simpanBagian(id, "mengingat", List.of(new LayananKeputusan.Bagian("Statuta STMIK Contoh", null)));
        keputusan.simpanDiktum(id, List.of("Menetapkan rencana sebagaimana terlampir."));
        keputusan.tambahPembaca(id, new LayananKeputusan.Pembaca("semua_pegawai", null));
        return id;
    }

    void tetapkan(UUID k) {
        assertThat(keputusan.ajukan(k, "Uji tanpa telaah").terkirim()).isTrue();
        String ref = "tatakelola:keputusan:" + k + ":";
        TawqiUji.Dokumen d = TawqiUji.dokumen().stream().filter(x -> x.referensi.startsWith(ref)).reduce((a, b) -> b).orElseThrow();
        assertThat(kirim(TawqiUji.tandatangani(d))).isEqualTo(200);
    }

    UUID adopsi(UUID versi, String tentang, String berlaku) {
        UUID k = draf(tentang, berlaku);
        layanan.lampirkanKeputusan(versi, k);
        tetapkan(k);
        return k;
    }

    int kirim(TawqiUji.Webhook w) {
        try {
            HttpRequest q = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tawqi/webhook"))
                .header("Content-Type", "application/json").header("X-Tawqi-Signature", w.tanda())
                .header("X-Tawqi-Delivery", w.kiriman()).header("X-Tawqi-Event", "SIGNED")
                .POST(HttpRequest.BodyPublishers.ofString(w.isi())).build();
            return HttpClient.newHttpClient().send(q, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    UUID kegiatanPkm(String unit, String judul, String mulai, List<LayananKegiatan.Dasar> dasar) {
        sebagai("wati");
        return kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id(unit), "pkm", judul, t(mulai), t(mulai), "Balai desa", "luring",
            null, h.id("dedi"), List.of(), dasar, null, "dicatat", false));
    }

    void laporan(UUID k, boolean final_) {
        kegiatan.lampirkanBerkas(k, "laporan", new LayananKegiatan.Berkas("laporan.pdf", "application/pdf", PDF), final_,
            new LayananKegiatan.Isi(LocalDate.now(JamUji.JAM), null, "Penyusun Contoh", "Laporan"), null);
    }

    LayananStrategi.IsianCapaian capaian(String kode, String unit, String periode, String nilai, List<String> bukti) {
        return new LayananStrategi.IsianCapaian(kode, h.id(unit), periode, new BigDecimal(nilai), null, bukti, null, null, false);
    }

    LayananStrategi.IsianIndikator indikatorBaru(String kode, String metode, String agregasi, String bobot, boolean arsip) {
        return new LayananStrategi.IsianIndikator(kode, "Indikator uji " + kode, "Definisi uji", "jumlah", null, "naik", metode,
            null, null, null, null, "tahun", h.id("kabag_sdm"), null, agregasi, bobot, arsip);
    }

    // --- Plans and versions

    @Test
    void ts01Impor() {
        assertThat(kueri.rencana()).extracting(KueriStrategi.Rencana::kode).containsExactlyInAnyOrder("VMTS-STMIK", "RIP-2024",
            "RENSTRA-2027", "RENOP-STMIK-2027", "VMTS-TI", "RENOP-TI-2027");
        assertThat(kueri.rencana()).allSatisfy(x -> {
            assertThat(x.versiDrafId()).isNotNull();
            assertThat(x.versiBerlakuId()).isNull();
        });
        assertThat(kueri.pernyataan(v("VMTS-STMIK"))).hasSize(7);
        assertThat(kueri.turunan(v("RENSTRA-2027"))).hasSize(5);
        assertThat(kueri.indikatorRencana(v("RENSTRA-2027"))).hasSize(3);
        assertThat(kueri.target(v("RENSTRA-2027"))).hasSize(9);
        assertThat(kueri.indikator(t("2027-03-01"))).hasSize(7);
    }

    @Test
    void ts02DitolakSaatMasuk() {
        sebagai("budi");
        ditolak("pernyataan_jenis_rencana", () -> layanan.tambahPernyataan(v("VMTS-STMIK"),
            new LayananStrategi.IsianPernyataan("sasaran", "S9", "Sasaran di VMTS", 9, null, null, null)));
        ditolak("pernyataan_kode_unik", () -> layanan.tambahPernyataan(v("VMTS-STMIK"),
            new LayananStrategi.IsianPernyataan("misi", "M1", "Misi kembar", 9, null, null, null)));
        berlakukan("RENSTRA-2027", "2027-01-01");
        DataUji.pasangPelaku(db);
        assertThatThrownBy(() -> db.sql("""
                insert into versi_rencana (id, rencana_id, nomor, status, berlaku, disetujui_oleh, disetujui_pada, arsip)
                values (gen_random_uuid(), ?, 9, 'berlaku', daterange('2027-06-01', null), ?, '2027-06-01', false)""")
            .params(r.rencana.get("RENSTRA-2027"), h.id("rina")).update())
            .isInstanceOfSatisfying(DataAccessException.class,
                e -> assertThat(PerubahanDitolak.dari(e).getAturan()).isEqualTo("versi_berlaku_tunggal"));
    }

    @Test
    void ts03VmtsDitetapkan() {
        adopsi(v("VMTS-STMIK"), "Penetapan VMTS", "2027-03-01");
        KueriStrategi.Versi x = kueri.versi(v("VMTS-STMIK"));
        assertThat(x.status()).isEqualTo("berlaku");
        assertThat(x.berlakuMulai()).isEqualTo(t("2027-03-01"));
        assertThat(kueri.vmts(h.id("stmik"), t("2027-03-01"))).map(KueriStrategi.Versi::id).contains(v("VMTS-STMIK"));
        assertThat(kueri.vmts(h.id("stmik"), t("2027-02-28"))).isEmpty();
    }

    @Test
    void ts04Ts05RevisiDanBatal() {
        adopsi(v("VMTS-STMIK"), "Penetapan VMTS", "2027-03-01");
        sebagai("budi");
        UUID v2 = layanan.revisi(r.rencana.get("VMTS-STMIK"));
        KueriStrategi.Pernyataan m2 = kueri.pernyataan(v2).stream().filter(x -> x.kode().equals("M2")).findFirst().orElseThrow();
        layanan.ubahPernyataan(m2.id(), new LayananStrategi.IsianPernyataan("misi", "M2",
            "Melaksanakan riset terapan dan inovasi bersama industri", m2.urutan(), null, null, null));
        assertThat(kueri.versi(v2).nomor()).isEqualTo(2);
        assertThat(kueri.pernyataan(v2)).extracting(KueriStrategi.Pernyataan::kode)
            .containsExactly("V", "M1", "M2", "M3", "T1", "T2", "T3");
        assertThat(kueri.turunan(v2)).hasSize(6).allSatisfy(x -> assertThat(x.versiDikonfirmasiId()).isEqualTo(v2));
        assertThat(kueri.vmts(h.id("stmik"), t("2027-03-01"))).map(KueriStrategi.Versi::id).contains(v("VMTS-STMIK"));

        layanan.batal(v2);
        assertThat(kueri.versi(v2).status()).isEqualTo("batal");
        assertThat(kueri.pernyataan(v2)).hasSize(7);
        assertThat(kueri.versi(v("VMTS-STMIK")).status()).isEqualTo("berlaku");
    }

    @Test
    void ts06ArsipDicatat() {
        sebagai("wati");
        UUID k = keputusan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Contoh", "05/YBC/2024", t("2024-02-01"),
            t("2024-02-01"), t("2024-02-01"), null, "Rencana Strategis 2024-2029", null,
            List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf", PDF));
        sebagai("budi");
        UUID versi = layanan.buatRencana(new LayananStrategi.IsianRencana("renstra", h.id("stmik"), "RENSTRA-2024", "Renstra 2024-2029",
            2024, 2029, true));
        UUID s2 = layanan.tambahPernyataan(versi, new LayananStrategi.IsianPernyataan("sasaran", "S2", "Sasaran kemitraan lama", 1,
            null, null, null));
        layanan.catatArsip(versi, k);
        KueriStrategi.Versi x = kueri.versi(versi);
        assertThat(x.status()).isEqualTo("berlaku");
        assertThat(x.arsip()).isTrue();
        assertThat(x.berlakuMulai()).isEqualTo(t("2024-02-01"));
        assertThat(temuan(versi, "tanpa_induk")).extracting(KueriStrategi.Temuan::rujukan).contains("pernyataan:" + s2);
    }

    // --- Links

    @Test
    void ts10TautanDitolak() {
        sebagai("budi");
        ditolak("turunan_tingkat_sah", () -> layanan.tautkan(p("RENSTRA-2027", "P1.1"), "VMTS-STMIK", "T1",
            "Program langsung ke tujuan"));
        ditolak("turunan_kontribusi_isi", () -> layanan.tautkan(p("RENSTRA-2027", "S2"), "VMTS-STMIK", "T3", " "));
        sebagai("sari");
        UUID vsi = layanan.buatRencana(new LayananStrategi.IsianRencana("vmts", h.id("si"), "VMTS-SI", "VMTS SI", null, null, false));
        layanan.tambahPernyataan(vsi, new LayananStrategi.IsianPernyataan("misi", "M-SI1", "Mendidik analis sistem", 1, null, null,
            null));
        sebagai("dedi");
        ditolak("turunan_tingkat_sah", () -> layanan.tautkan(p("VMTS-TI", "M-TI1"), "VMTS-SI", "M-SI1",
            "Misi program studi lain"));
    }

    @Test
    void ts11ButirKeButir() {
        sebagai("dedi");
        UUID b3 = layanan.tambahPernyataan(v("RENOP-TI-2027"), new LayananStrategi.IsianPernyataan("butir", "B-TI3",
            "Pendampingan uji kompetensi mahasiswa", 3, h.id("kps_ti"), t("2027-10-01"), t("2027-10-31")));
        layanan.tautkan(b3, "RENOP-STMIK-2027", "B1", "Mahasiswa ikut diuji bersama dosen di laboratorium");
        sebagai("budi");
        UUID v28 = layanan.buatRencana(new LayananStrategi.IsianRencana("renop", h.id("stmik"), "RENOP-STMIK-2028",
            "Renop 2028", 2028, 2028, false));
        layanan.tambahPernyataan(v28, new LayananStrategi.IsianPernyataan("butir", "B1-28", "Lokakarya lanjutan", 1, h.id("wk1"),
            t("2028-03-01"), t("2028-03-31")));
        sebagai("dedi");
        ditolak("turunan_tingkat_sah", () -> layanan.tautkan(b3, "RENOP-STMIK-2028", "B1-28", "Tahun berbeda"));
    }

    void vmtsVersiDua() {
        adopsi(v("VMTS-STMIK"), "Penetapan VMTS", "2027-03-01");
        pada("2027-03-20");
        sebagai("budi");
        UUID v2 = layanan.revisi(r.rencana.get("VMTS-STMIK"));
        KueriStrategi.Pernyataan m2 = kueri.pernyataan(v2).stream().filter(x -> x.kode().equals("M2")).findFirst().orElseThrow();
        layanan.ubahPernyataan(m2.id(), new LayananStrategi.IsianPernyataan("misi", "M2",
            "Mengembangkan inovasi teknologi melalui penelitian kolaboratif", m2.urutan(), null, null, null));
        pada("2027-04-01");
        adopsi(v2, "Perubahan VMTS", "2027-04-01");
        r.versi.put("VMTS-STMIK-2", v2);
    }

    @Test
    void ts12Ts13TurunanBasi() {
        vmtsVersiDua();
        assertThat(kueri.versi(r.versi.get("VMTS-STMIK-2")).status()).isEqualTo("berlaku");
        List<KueriStrategi.Turunan> ti = kueri.turunan(v("VMTS-TI"));
        assertThat(ti).filteredOn(KueriStrategi.Turunan::basi).extracting(KueriStrategi.Turunan::bawahKode).containsExactly("M-TI2");
        assertThat(kueri.turunan(v("RENSTRA-2027"))).noneMatch(KueriStrategi.Turunan::basi);
        assertThat(temuan(v("VMTS-TI"), "turunan_basi")).hasSize(1);

        sebagai("dedi");
        KueriStrategi.Turunan basi = ti.stream().filter(KueriStrategi.Turunan::basi).findFirst().orElseThrow();
        UUID baru = layanan.konfirmasiUlang(basi.id());
        assertThat(kueri.satuTurunan(baru).versiDikonfirmasiId()).isEqualTo(r.versi.get("VMTS-STMIK-2"));
        assertThat(db.sql("select count(*) from turunan where pernyataan_id = ?").param(p("VMTS-TI", "M-TI2")).query(Integer.class)
            .single()).isEqualTo(2);
        assertThat(temuan(v("VMTS-TI"), "turunan_basi")).isEmpty();
        assertThat(kueri.satuPernyataan(p("VMTS-TI", "M-TI2")).teks()).isEqualTo("Mengembangkan riset keamanan perangkat lunak");
        ditolak("turunan_tidak_basi", () -> layanan.konfirmasiUlang(baru));
    }

    // --- Findings by query

    @Test
    void ts20Ts22Ts23TemuanRenstra() {
        List<KueriStrategi.Temuan> x = kueri.temuan(v("RENSTRA-2027"));
        assertThat(x).filteredOn(y -> y.jenis().equals("tanpa_induk")).extracting(KueriStrategi.Temuan::rujukan)
            .containsExactly("pernyataan:" + p("RENSTRA-2027", "S2"));
        assertThat(x).extracting(KueriStrategi.Temuan::rujukan)
            .doesNotContain("pernyataan:" + p("RENSTRA-2027", "S1"), "pernyataan:" + p("RENSTRA-2027", "P1.1"));
        assertThat(x).filteredOn(y -> y.jenis().equals("target_agregasi"))
            .singleElement().satisfies(y -> assertThat(y.pesan()).contains("IND-AKREDITASI", "Baik Sekali"));
        assertThat(x).filteredOn(y -> y.jenis().equals("target_berlawanan_arah"))
            .singleElement().satisfies(y -> assertThat(y.pesan()).contains("IND-PKM", "2028"));
        assertThat(x).filteredOn(KueriStrategi.Temuan::menghalangi).extracting(KueriStrategi.Temuan::jenis)
            .containsExactlyInAnyOrder("tanpa_induk", "target_agregasi", "target_berlawanan_arah");
    }

    @Test
    void ts21TemuanRenop() {
        List<KueriStrategi.Temuan> x = kueri.temuan(v("RENOP-STMIK-2027"));
        assertThat(x).filteredOn(y -> y.jenis().equals("di_luar_periode")).extracting(KueriStrategi.Temuan::rujukan)
            .containsExactly("pernyataan:" + p("RENOP-STMIK-2027", "B3"));
        assertThat(x).filteredOn(y -> y.jenis().equals("target_bentrok"))
            .singleElement().satisfies(y -> assertThat(y.pesan()).contains("IND-SERTIFIKASI", "45", "40", "RENSTRA-2027"));
        assertThat(jenisTemuan(v("RENSTRA-2027"))).doesNotContain("target_bentrok");
    }

    @Test
    void ts24IndikatorTanpaMetode() {
        sebagai("budi");
        ditolak("indikator_metode_wajib", () -> layanan.tambahIndikator(indikatorBaru("IND-LAMA", null, "jumlah", null, false),
            t("2027-01-01")));
        layanan.tambahIndikator(indikatorBaru("IND-LAMA", null, "jumlah", null, true), t("2027-01-01"));
        layanan.kutipIndikator(v("RENSTRA-2027"), p("RENSTRA-2027", "S1"), "IND-LAMA", "ikt");
        assertThat(temuan(v("RENSTRA-2027"), "indikator_tanpa_metode")).singleElement()
            .satisfies(y -> assertThat(y.menghalangi()).isTrue());
    }

    @Test
    void ts25ProgramTanpaButir() {
        assertThat(temuan(v("RENSTRA-2027"), "program_tanpa_butir")).isEmpty();
        sebagai("dedi");
        layanan.hapusPernyataan(p("RENOP-TI-2027", "B-TI2"));
        assertThat(temuan(v("RENSTRA-2027"), "program_tanpa_butir")).singleElement()
            .satisfies(y -> {
                assertThat(y.rujukan()).isEqualTo("pernyataan:" + p("RENSTRA-2027", "P2.2"));
                assertThat(y.menghalangi()).isFalse();
            });
        assertThat(jenisTemuan(v("RENOP-TI-2027"))).doesNotContain("program_tanpa_butir");
    }

    @Test
    void ts26ButirTanpaKegiatan() {
        berlakukanSemua();
        pada("2028-01-05");
        assertThat(temuan(v("RENOP-STMIK-2027"), "butir_tanpa_kegiatan")).extracting(KueriStrategi.Temuan::rujukan)
            .contains("pernyataan:" + p("RENOP-STMIK-2027", "B2"));
        assertThat(temuan(v("RENSTRA-2027"), "capaian_kosong")).extracting(KueriStrategi.Temuan::pesan)
            .anySatisfy(m -> assertThat(m).contains("IND-MOU", "2027"));
    }

    // --- Suspected findings

    List<KueriStrategi.Dugaan> dugaan(String jenisDugaan) {
        return kueri.dugaan().stream().filter(d -> d.jenis().equals(jenisDugaan)).toList();
    }

    String indikatorRef(String kode) {
        return "indikator:" + kueri.riwayatIndikator(kode).getFirst().id();
    }

    @Test
    void ts30Ts31Kemiripan() {
        sebagai("budi");
        assertThat(layanan.periksaKemiripan(v("RENSTRA-2027"))).isPositive();
        assertThat(dugaan("duplikat")).anySatisfy(d -> {
            assertThat(d.subjek()).containsExactlyInAnyOrder(indikatorRef("IND-MOU"), indikatorRef("IND-MOU-TAHUN"));
            assertThat(d.sumber()).isEqualTo("kemiripan");
        });
        UUID p21 = kueri.turunanPernyataan(p("RENSTRA-2027", "P2.1")).getFirst().id();
        UUID p22 = kueri.turunanPernyataan(p("RENSTRA-2027", "P2.2")).getFirst().id();
        assertThat(dugaan("kontribusi_kosong")).anySatisfy(d ->
            assertThat(d.subjek()).containsExactlyInAnyOrder("turunan:" + p21, "turunan:" + p22));
        assertThat(layanan.periksaKemiripan(v("RENSTRA-2027"))).isZero();
    }

    @Test
    void ts32Ts33Penolakan() {
        sebagai("budi");
        layanan.periksaKemiripan(v("RENSTRA-2027"));
        KueriStrategi.Dugaan d = dugaan("duplikat").stream()
            .filter(x -> x.subjek().contains(indikatorRef("IND-MOU-TAHUN"))).findFirst().orElseThrow();
        sebagai("fajar");
        layanan.putuskanDugaan(d.id(), false, "Yang kedua menghitung perpanjangan");
        sebagai("budi");
        assertThat(layanan.periksaKemiripan(v("RENSTRA-2027"))).isZero();
        KueriStrategi.Dugaan x = kueri.satuDugaan(d.id());
        assertThat(x.status()).isEqualTo("ditolak");
        assertThat(x.diputuskanOleh()).isEqualTo("Fajar Contoh");
        assertThat(x.diputuskanPada()).isEqualTo(t("2027-03-01"));
        assertThat(x.catatanPutusan()).isEqualTo("Yang kedua menghitung perpanjangan");

        KueriStrategi.Indikator lama = kueri.indikatorKode("IND-MOU-TAHUN", t("2027-03-01")).orElseThrow();
        layanan.ubahIndikator("IND-MOU-TAHUN", t("2027-03-01"), new LayananStrategi.IsianIndikator("IND-MOU-TAHUN",
            "Jumlah MoU baru dan perpanjangan", lama.definisi(), lama.satuan(), null, lama.arah(), lama.metode(), null, null, null,
            null, lama.jenisPeriode(), lama.jabatanId(), null, lama.agregasi(), null, false));
        KueriStrategi.Dugaan buka = kueri.satuDugaan(d.id());
        assertThat(buka.status()).isEqualTo("terbuka");
        assertThat(buka.teksBerubah()).isTrue();
    }

    @Test
    void ts35DugaanDiterima() {
        sebagai("fajar");
        UUID d = layanan.ajukanDugaan("kontradiksi", List.of("pernyataan:" + p("RENSTRA-2027", "S1"),
            "pernyataan:" + p("VMTS-STMIK", "T1")), "S1 menyasar sertifikasi, T1 menyasar masa tunggu kerja");
        assertThat(kueri.satuDugaan(d).sumber()).isEqualTo("orang");
        sebagai("budi");
        layanan.putuskanDugaan(d, true, "S1 dirumuskan ulang");
        layanan.ubahPernyataan(p("RENSTRA-2027", "S1"), new LayananStrategi.IsianPernyataan("sasaran", "S1",
            "Lulusan bersertifikat kompetensi terserap kerja lebih cepat", 1, null, null, null));
        KueriStrategi.Dugaan x = kueri.satuDugaan(d);
        assertThat(x.status()).isEqualTo("diterima");
        assertThat(x.teksBerubah()).isTrue();
        sebagai("eko");
        ditolak("bukan_penilai_dugaan", () -> layanan.ajukanDugaan("kontradiksi", List.of("pernyataan:" + p("RENSTRA-2027", "S1")),
            "Dugaan pegawai tanpa peran"));
    }

    // --- Adoption

    @Test
    void ts40Ts41AdopsiRenstra() {
        UUID k = draf("Penetapan Renstra 2027-2031", "2027-03-15");
        layanan.lampirkanKeputusan(v("RENSTRA-2027"), k);
        assertThatThrownBy(() -> keputusan.ajukan(k, "Uji tanpa telaah")).isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
            assertThat(e.getAturan()).isEqualTo("rencana_belum_selaras");
            assertThat(e.getMessage()).contains("S2");
        });

        sebagai("budi");
        layanan.tautkan(p("RENSTRA-2027", "S2"), "VMTS-STMIK", "T3", "Program bersama menambah kerja sama yang dijalankan");
        layanan.tetapkanTarget(v("RENSTRA-2027"), new LayananStrategi.IsianTarget("IND-AKREDITASI", h.id("ti"), "2028", null,
            "Baik Sekali"));
        layanan.tetapkanTarget(v("RENSTRA-2027"), new LayananStrategi.IsianTarget("IND-PKM", h.id("stmik"), "2028",
            new BigDecimal("2"), null));
        layanan.periksaKemiripan(v("RENSTRA-2027"));
        for (KueriStrategi.Dugaan d : kueri.dugaanVersi(v("RENSTRA-2027"))) {
            layanan.putuskanDugaan(d.id(), false, "Dinilai sebelum penetapan");
        }
        pada("2027-03-15");
        sebagai("wati");
        tetapkan(k);
        KueriStrategi.Versi x = kueri.versi(v("RENSTRA-2027"));
        assertThat(x.status()).isEqualTo("berlaku");
        assertThat(x.berlakuMulai()).isEqualTo(t("2027-03-15"));
        assertThat(x.keputusanId()).isEqualTo(k);
    }

    @Test
    void ts42RenopUnit() {
        sebagai("dedi");
        layanan.ajukanRenop(v("RENOP-TI-2027"));
        assertThat(kueri.versi(v("RENOP-TI-2027")).status()).isEqualTo("diajukan");
        sebagai("sari");
        ditolak("bukan_kepala_induk", () -> layanan.setujuiRenop(v("RENOP-TI-2027")));
        sebagai("rina");
        layanan.kembalikanRenop(v("RENOP-TI-2027"), "B-TI2 perlu mitra");
        assertThat(kueri.versi(v("RENOP-TI-2027")).catatanKembali()).isEqualTo("B-TI2 perlu mitra");
        assertThat(kueri.versi(v("RENOP-TI-2027")).status()).isEqualTo("draf");
        sebagai("dedi");
        layanan.ajukanRenop(v("RENOP-TI-2027"));
        pada("2027-03-05");
        sebagai("rina");
        layanan.setujuiRenop(v("RENOP-TI-2027"));
        KueriStrategi.Versi x = kueri.versi(v("RENOP-TI-2027"));
        assertThat(x.status()).isEqualTo("berlaku");
        assertThat(x.berlakuMulai()).isEqualTo(t("2027-03-05"));
        assertThat(x.disetujuiOleh()).isEqualTo("Rina Contoh");
        assertThat(x.keputusanId()).isNull();
    }

    private List<String> tugas(String ref) {
        return beranda.untuk(uji.pengguna(h.id(ref))).stream().map(x -> x.judul()).toList();
    }

    /** TU-32: a plan handed in waits in the list of the head of the parent unit, who is notified. */
    @Test
    void tu32RencanaUnitMenungguPersetujuan() {
        String setujui = "Setujui rencana operasional RENOP-TI-2027";
        assertThat(tugas("rina")).doesNotContain(setujui);
        sebagai("dedi");
        layanan.ajukanRenop(v("RENOP-TI-2027"));
        assertThat(tugas("rina")).contains(setujui);
        assertThat(tugas("dedi")).doesNotContain(setujui);
        assertThat(beranda.untuk(uji.pengguna(h.id("rina")), SumberTugas.Jenis.persetujuan)).extracting(x -> x.judul()).contains(setujui);
        assertThat(db.sql("select teks from pemberitahuan where orang_id = ? order by waktu desc limit 1").param(h.id("rina"))
            .query(String.class).single()).startsWith("Rencana operasional RENOP-TI-2027 dari").endsWith("menunggu persetujuan Anda.");
        sebagai("rina");
        layanan.kembalikanRenop(v("RENOP-TI-2027"), "B-TI2 perlu mitra");
        assertThat(tugas("rina")).doesNotContain(setujui);
        assertThat(tugas("dedi")).contains("Perbaiki rencana operasional RENOP-TI-2027");
        sebagai("dedi");
        layanan.ajukanRenop(v("RENOP-TI-2027"));
        assertThat(tugas("dedi")).doesNotContain("Perbaiki rencana operasional RENOP-TI-2027");
        sebagai("rina");
        layanan.setujuiRenop(v("RENOP-TI-2027"));
        assertThat(tugas("rina")).doesNotContain(setujui);
    }

    /** TU-33: a reported indicator is due after its period, for its person in charge, until the value is there. */
    @Test
    void tu33CapaianDitunggu() {
        berlakukanSemua();
        assertThat(tugas("wati")).noneMatch(x -> x.startsWith("Laporkan capaian"));
        pada("2028-01-03");
        // One line for each program; the institution's value follows from theirs, and IND-PKM is computed.
        List<DaftarTugas.Butir> butir = beranda.untuk(uji.pengguna(h.id("wati")), SumberTugas.Jenis.rencana);
        assertThat(butir).extracting(DaftarTugas.Butir::judul)
            .containsExactly("Laporkan capaian IND-SERTIFIKASI periode 2027", "Laporkan capaian IND-SERTIFIKASI periode 2027");
        assertThat(butir).extracting(DaftarTugas.Butir::keterangan).allMatch(x -> x.startsWith("Persentase dosen bersertifikat kompetensi, "));
        assertThat(tugas("eko")).isEmpty();
        pada("2027-03-01");
        laporDosen();
        pada("2028-01-03");
        assertThat(tugas("wati")).noneMatch(x -> x.startsWith("Laporkan capaian"));
    }

    @Test
    void ts43IndukTanpaKepala() {
        sebagai("sari");
        UUID vsi = layanan.buatRencana(new LayananStrategi.IsianRencana("renop", h.id("si"), "RENOP-SI-2027", "Renop SI 2027",
            2027, 2027, false));
        UUID b = layanan.tambahPernyataan(vsi, new LayananStrategi.IsianPernyataan("butir", "B-SI1", "Kuliah tamu praktisi sistem",
            1, h.id("kps_si"), t("2027-05-01"), t("2027-05-31")));
        layanan.tautkan(b, "RENSTRA-2027", "P2.1", "Praktisi membawa calon mitra ke program studi");
        ubahOrganisasi("Kepala institusi kosong", "2027-03-01", new ItemPerubahan.AkhiriKepalaUnit(h.id("stmik")));
        sebagai("sari");
        ditolak("induk_tanpa_kepala", () -> layanan.ajukanRenop(vsi));
        ditolak("induk_tanpa_kepala", () -> layanan.ajukanRenop(vsi));
        assertThat(db.sql("select count(*) from masalah_strategi").query(Integer.class).single()).isEqualTo(1);
        assertThat(db.sql("select count(*) from pemberitahuan where orang_id = ? and teks like '%tidak memiliki kepala%'")
            .param(h.id("wati")).query(Integer.class).single()).isEqualTo(1);
    }

    // --- Indicators, targets, realization

    @Test
    void ts50IndikatorDitolak() {
        sebagai("budi");
        ditolak("indikator_agregasi_wajib", () -> layanan.tambahIndikator(indikatorBaru("IND-X", "lapor", null, null, false),
            t("2027-01-01")));
        ditolak("indikator_bobot_tertimbang", () -> layanan.tambahIndikator(
            indikatorBaru("IND-X", "lapor", "rata_tertimbang", null, false), t("2027-01-01")));
    }

    UUID laporDosen() {
        UUID k = kegiatanPkm("ti", "Pelatihan dosen", "2027-04-10", List.of());
        sebagai("dedi");
        layanan.laporCapaian(capaian("IND-DOSEN", "ti", "2027", "10", List.of("kegiatan:" + k)));
        layanan.laporCapaian(capaian("IND-SERTIFIKASI", "ti", "2027", "50", List.of("kegiatan:" + k)));
        sebagai("sari");
        UUID dosenSi = layanan.laporCapaian(capaian("IND-DOSEN", "si", "2027", "6", List.of("kegiatan:" + k)));
        layanan.laporCapaian(capaian("IND-SERTIFIKASI", "si", "2027", "25", List.of("kegiatan:" + k)));
        return dosenSi;
    }

    @Test
    void ts51Ts52Ts53Capaian() {
        UUID dosenSi = laporDosen();
        sebagai("sari");
        ditolak("capaian_lapor_berbukti", () -> layanan.laporCapaian(capaian("IND-MOU", "si", "2027", "1", List.of())));
        sebagai("eko");
        ditolak("bukan_pelapor_capaian", () -> layanan.laporCapaian(capaian("IND-MOU", "si", "2027", "1", List.of("kegiatan:x"))));

        KueriStrategi.Nilai n = kueri.nilai("IND-SERTIFIKASI", h.id("stmik"), "2027");
        assertThat(n.nilai()).isEqualByComparingTo("40.6");
        assertThat(n.asal()).isEqualTo("agregasi");
        assertThat(KueriStrategi.tercapai("naik", new BigDecimal("40"), null, n)).isTrue();

        sebagai("sari");
        layanan.koreksiCapaian(dosenSi, new BigDecimal("8"), null, "Dua dosen tetap baru tercatat terlambat");
        assertThat(kueri.capaian("IND-DOSEN")).filteredOn(c -> c.id().equals(dosenSi)).singleElement()
            .satisfies(c -> assertThat(c.berlaku()).isFalse());
        assertThat(kueri.capaian("IND-DOSEN")).anySatisfy(c -> assertThat(c.alasan()).isEqualTo("Dua dosen tetap baru tercatat terlambat"));
        KueriStrategi.Nilai m = kueri.nilai("IND-SERTIFIKASI", h.id("stmik"), "2027");
        assertThat(m.nilai()).isEqualByComparingTo("38.9");
        assertThat(KueriStrategi.tercapai("naik", new BigDecimal("40"), null, m)).isFalse();
        ditolak("capaian_sudah_dikoreksi", () -> layanan.koreksiCapaian(dosenSi, new BigDecimal("7"), null, "lagi"));
    }

    @Test
    void ts54Ts55Pkm() {
        UUID a = kegiatanPkm("ti", "PkM desa A", "2027-06-10", List.of());
        UUID b = kegiatanPkm("ti", "PkM desa B", "2027-07-10", List.of());
        pada("2027-07-20");
        sebagai("wati");
        laporan(a, true);
        laporan(b, false);
        KueriStrategi.Nilai n = kueri.nilai("IND-PKM", h.id("stmik"), "2027");
        assertThat(n.nilai()).isEqualByComparingTo("1");
        assertThat(n.rujukan()).containsExactly("kegiatan:" + a);

        pada("2028-01-10");
        sebagai("wati");
        layanan.tutupPeriode("IND-PKM", "2027");
        ditolak("periode_sudah_ditutup", () -> layanan.tutupPeriode("IND-PKM", "2027"));
        laporan(b, true);
        KueriStrategi.Nilai beku = kueri.nilai("IND-PKM", h.id("stmik"), "2027");
        assertThat(beku.nilai()).isEqualByComparingTo("1");
        assertThat(beku.asal()).isEqualTo("hitung_beku");
        assertThat(beku.rujukan()).containsExactly("kegiatan:" + a);
        ditolak("periode_belum_berakhir", () -> layanan.tutupPeriode("IND-PKM", "2028"));
    }

    @Test
    void ts56Akreditasi() {
        sebagai("wati");
        prodi.tambahLembaga("lam_contoh", "LAM Informatika Contoh", t("2003-01-01"));
        UUID ti = prodi.catatTerpasang(new LayananProdi.Terpasang("S1", "Teknik Informatika", "S.Kom.", "Ilmu Komputer", h.id("ti"),
            sk("001/IZIN/2003", "2003-06-10", null), t("2003-06-10")));
        UUID si = prodi.catatTerpasang(new LayananProdi.Terpasang("S1", "Sistem Informasi", "S.Kom.", "Ilmu Komputer", h.id("si"),
            sk("002/IZIN/2023", "2023-08-01", null), t("2023-08-01")));
        prodi.tetapkanPenanggung(ti, "lam_contoh", t("2003-06-10"));
        prodi.tetapkanPenanggung(si, "lam_contoh", t("2023-08-01"));
        prodi.catatAkreditasi(new LayananProdi.Akreditasi(h.id("ti"), "lam_contoh", "301/AK/2027", "Baik Sekali", t("2027-02-01"),
            t("2032-01-31"), sk("301/AK/2027", "2027-02-01", "2032-01-31"), null));
        prodi.catatAkreditasi(new LayananProdi.Akreditasi(h.id("si"), "lam_contoh", "302/AK/2027", "Baik", t("2027-02-01"),
            t("2032-01-31"), sk("302/AK/2027", "2027-02-01", "2032-01-31"), null));
        pada("2029-01-02");
        KueriStrategi.Nilai n = kueri.nilai("IND-AKREDITASI", h.id("stmik"), "2028");
        assertThat(kueri.namaPeringkat("akreditasi", n.peringkat())).isEqualTo("Baik");
        assertThat(KueriStrategi.tercapai("naik", null, 2, n)).isFalse();
    }

    UUID sk(String nomor, String berlaku, String sampai) {
        return keputusan.catatEksternal(new LayananKeputusan.Eksternal("Kementerian Contoh", nomor, t(berlaku), t(berlaku), t(berlaku),
            sampai == null ? null : t(sampai), "Keputusan " + nomor, null, List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)),
            "sk.pdf", PDF));
    }

    @Test
    void ts57IndikatorLuar() {
        KueriStrategi.Indikator i = kueri.indikatorKode("IND-CPL", t("2027-03-01")).orElseThrow();
        assertThat(i.sumberLuar()).isEqualTo("silincah");
        assertThat(i.rujukanLuar()).isEqualTo("TI K2024 CPL-07");
        sebagai("dedi");
        layanan.laporCapaian(new LayananStrategi.IsianCapaian("IND-CPL", h.id("ti"), "2027", new BigDecimal("72.5"), null, List.of(),
            "cpl-07.pdf", PDF, false));
        assertThat(kueri.capaian("IND-CPL")).singleElement().satisfies(c -> {
            assertThat(c.berkasNama()).isEqualTo("cpl-07.pdf");
            assertThat(c.berkasSha256()).isNotNull();
        });
        ditolak("capaian_sudah_ada", () -> layanan.laporCapaian(new LayananStrategi.IsianCapaian("IND-CPL", h.id("ti"), "2027",
            new BigDecimal("70"), null, List.of(), "cpl-07.pdf", PDF, false)));
        ditolak("capaian_dihitung", () -> layanan.laporCapaian(capaian("IND-PKM", "ti", "2027", "1", List.of("x"))));
    }

    // --- Plan lines and activities

    @Test
    void ts60Ts61Kegiatan() {
        berlakukanSemua();
        UUID k = kegiatanPkm("stmik", "Lokakarya sertifikasi", "2027-05-20", List.of(LayananKegiatan.Dasar.renop(p("RENOP-STMIK-2027", "B1"))));
        KueriStrategi.Jejak j = kueri.jejak(p("RENOP-STMIK-2027", "B1"));
        assertThat(j.diri().kegiatan()).singleElement().satisfies(x -> {
            assertThat(x.id()).isEqualTo(k);
            assertThat(x.kelengkapan()).isNotBlank();
        });
        sebagai("budi");
        UUID v28 = layanan.buatRencana(new LayananStrategi.IsianRencana("renop", h.id("stmik"), "RENOP-STMIK-2028",
            "Renop 2028", 2028, 2028, false));
        UUID b28 = layanan.tambahPernyataan(v28, new LayananStrategi.IsianPernyataan("butir", "B1-28", "Lokakarya lanjutan", 1,
            h.id("wk1"), t("2028-03-01"), t("2028-03-31")));
        ditolak("dasar_renop_berlaku", () -> kegiatanPkm("stmik", "Kegiatan draf", "2028-03-10", List.of(LayananKegiatan.Dasar.renop(b28))));
        ditolak("dasar_renop_tahun", () -> kegiatanPkm("stmik", "Kegiatan 2028", "2028-02-10",
            List.of(LayananKegiatan.Dasar.renop(p("RENOP-STMIK-2027", "B1")))));
    }

    // --- Canonical text and trace

    @Test
    void ts70Ts71VmtsDanKutipan() {
        sebagai("budi");
        layanan.tambahKutipan(r.rencana.get("VMTS-STMIK"), "M2", "Dokumen kurikulum Teknik Informatika");
        layanan.tambahKutipan(r.rencana.get("VMTS-STMIK"), "M2", "Dokumen terkendali Renstra");
        vmtsVersiDua();
        assertThat(kueri.vmts(h.id("stmik"), t("2027-03-15"))).map(KueriStrategi.Versi::nomor).contains(1);
        assertThat(kueri.vmts(h.id("stmik"), t("2027-04-15"))).map(KueriStrategi.Versi::nomor).contains(2);
        assertThat(kueri.versi(v("VMTS-STMIK")).status()).isEqualTo("digantikan");
        assertThat(kueri.versi(v("VMTS-STMIK")).berlakuSampai()).isEqualTo(t("2027-03-31"));
        assertThat(kueri.terbitUlang(r.versi.get("VMTS-STMIK-2")))
            .containsOnlyKeys("M2")
            .hasEntrySatisfying("M2", d -> assertThat(d).containsExactlyInAnyOrder("Dokumen kurikulum Teknik Informatika",
                "Dokumen terkendali Renstra"));
    }

    @Test
    void ts72Ts73Jejak() {
        berlakukanSemua();
        UUID k = kegiatanPkm("stmik", "Lokakarya sertifikasi", "2027-05-20", List.of(LayananKegiatan.Dasar.renop(p("RENOP-STMIK-2027", "B1"))));
        KueriStrategi.Jejak j = kueri.jejak(p("RENSTRA-2027", "S1"));
        assertThat(j.atas()).extracting(KueriStrategi.Simpul::kode).contains("T1", "F1", "M1", "V");
        assertThat(j.bawah()).extracting(KueriStrategi.Simpul::kode).containsSubsequence("P1.1", "B1", "B-TI1");
        assertThat(j.diri().indikator()).extracting(KueriStrategi.BarisCapaian::indikatorKode)
            .contains("IND-SERTIFIKASI", "IND-CPL");
        assertThat(j.bawah()).filteredOn(s -> s.kode().equals("B1")).singleElement()
            .satisfies(s -> assertThat(s.kegiatan()).extracting(KueriStrategi.KegiatanRingkas::id).containsExactly(k));

        assertThat(kueri.jejakKegiatan(k)).extracting(KueriStrategi.Simpul::kode)
            .containsSubsequence("B1", "P1.1", "S1", "T1", "M1", "V");
    }

    @Test
    void ts74Laporan() {
        berlakukanSemua();
        List<KueriStrategi.BarisCapaian> b = kueri.laporan("2027", t("2027-03-01"));
        assertThat(b).filteredOn(x -> x.indikatorKode().equals("IND-MOU")).singleElement().satisfies(x -> {
            assertThat(x.nilai().ada()).isFalse();
            assertThat(x.tercapai()).isNull();
            assertThat(x.metode()).isEqualTo("lapor");
        });
        assertThat(b).extracting(KueriStrategi.BarisCapaian::indikatorKode)
            .contains("IND-SERTIFIKASI", "IND-PKM", "IND-CPL", "IND-MOU");
    }

    // --- Rights

    LayananStrategi.IsianPernyataan sasaran(String kode) {
        return new LayananStrategi.IsianPernyataan("sasaran", kode, "Sasaran tambahan " + kode, 9, null, null, null);
    }

    @Test
    void ts80Ts81Hak() {
        sebagai("budi");
        layanan.tambahPernyataan(v("RENSTRA-2027"), sasaran("S3"));
        sebagai("wati");
        layanan.tambahPernyataan(v("RENSTRA-2027"), sasaran("S4"));
        sebagai("dedi");
        ditolak("bukan_pengelola_rencana", () -> layanan.tambahPernyataan(v("RENSTRA-2027"), sasaran("S5")));
        layanan.tambahPernyataan(v("RENOP-TI-2027"), new LayananStrategi.IsianPernyataan("butir", "B-TI9", "Butir tambahan", 9,
            h.id("kps_ti"), t("2027-12-01"), t("2027-12-15")));
        layanan.tambahPernyataan(v("VMTS-TI"), new LayananStrategi.IsianPernyataan("tujuan", "T-TI9", "Tujuan tambahan", 9, null,
            null, null));
        sebagai("budi");
        ditolak("bukan_pengelola_rencana", () -> layanan.tambahPernyataan(v("RENOP-TI-2027"),
            new LayananStrategi.IsianPernyataan("butir", "B-TI8", "Butir Budi", 8, h.id("kps_ti"), t("2027-12-01"), t("2027-12-15"))));
    }

    @Test
    void ts82PegawaiMembaca() {
        UUID eko = sebagai("eko");
        assertThat(kueri.pengelolaRencana(eko, r.rencana.get("RENSTRA-2027"))).isFalse();
        assertThat(kueri.pengelolaLembaga(eko)).isFalse();
        assertThat(kueri.temuan(v("RENSTRA-2027"))).isNotEmpty();
        assertThat(kueri.laporan("2027", t("2027-03-01"))).isEmpty();
        ditolak("bukan_pengelola_rencana", () -> layanan.revisi(r.rencana.get("RENSTRA-2027")));
    }
}
