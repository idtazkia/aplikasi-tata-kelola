package id.ac.tazkia.tatakelola.mutu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.HakBaca;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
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
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import id.ac.tazkia.tatakelola.strategi.RantaiUji;
import id.ac.tazkia.tatakelola.ringkasan.KueriRingkasan;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** Module 9 test scenarios TQ-01 to TQ-120 (docs/modules/09-quality/test-scenarios.md). */
@SpringBootTest
@Import(TestcontainersConfig.class)
class SkenarioMutuTest {

    static final byte[] PDF = "%PDF-1.4\n% bukti contoh\n".getBytes(StandardCharsets.US_ASCII);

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
    LayananKeputusan keputusan;
    @Autowired
    LayananStrategi strategi;
    @Autowired
    KueriStrategi kueriStrategi;
    @Autowired
    LayananAudit audit;
    @Autowired
    LayananMutu mutu;
    @Autowired
    KueriMutu kueri;
    @Autowired
    KueriSiklus siklus;
    @Autowired
    AksesMutu baca;
    @Autowired
    HakBaca hakBaca;
    @Autowired
    KueriRingkasan ringkasan;
    @Autowired
    MasukanRtm masukan;
    @Autowired
    PemeriksaMutu pemeriksa;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;
    RantaiUji r;
    UUID versiStandar;
    final Map<String, UUID> pernyataan = new LinkedHashMap<>();

    UUID ami;
    UUID aTi;
    UUID aSi;
    UUID aLab;
    UUID k01;
    UUID k02;
    UUID pkmLengkap;
    UUID pkmBelum;

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        jenis.impor(sumber("/kegiatan/jenis-kegiatan.yaml").readAllBytes());
        jenis.impor(sumber("/strategi/jenis-kegiatan-strategi.yaml").readAllBytes());
        jenis.impor(sumber("/mutu/jenis-kegiatan-mutu.yaml").readAllBytes());
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        ubahOrganisasi("Fungsi perencanaan dan kepala unit", "2027-01-01",
            new ItemPerubahan.TugaskanFungsi("perencanaan", h.id("stmik"), null, h.id("wk1"), null),
            new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti")));
        TawqiUji.kosongkan();
        pada("2027-03-01");
        r = new RantaiUji(strategi, kueriStrategi, h, this::akun).muat("/strategi/rantai-contoh.yaml", t("2027-01-01"));
        berlakukanVersi(r.versi.get("VMTS-STMIK"), "2027-01-01");
        langsung(() -> db.sql("insert into tahun_libur (tahun, dasar) values (2027, 'Hari libur uji 2027')").update());
        muatStandar();
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
        TawqiUji.kosongkan();
    }

    @Autowired
    id.ac.tazkia.tatakelola.beranda.DaftarTugas beranda;

    /** What the person's home page lists (Module 12, TB-20 to TB-25). */
    List<String> tugasBeranda(String ref, Peran... peran) {
        return beranda.untuk(uji.pengguna(h.id(ref), peran)).stream().map(x -> x.judul() + " | " + x.sisa()).toList();
    }

    // --- Helpers

    static InputStream sumber(String jalur) {
        InputStream in = SkenarioMutuTest.class.getResourceAsStream(jalur);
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

    /** Puts a draft in force from a date, as an approval would; for scenarios whose subject is not adoption. */
    void berlakukanVersi(UUID versi, String mulai) {
        langsung(() -> db.sql("""
                update versi_rencana set status = 'berlaku', berlaku = daterange(?::date, null),
                       disetujui_oleh = ?, disetujui_pada = ? where id = ?""")
            .params(t(mulai), h.id("rina"), t(mulai), versi).update());
    }

    /** Direct SQL for setup, written as the test actor; the current actor is restored afterwards. */
    void langsung(Runnable aksi) {
        UUID pelaku = Pelaku.saatIni().orElse(null);
        DataUji.pasangPelaku(db);
        try {
            aksi.run();
        } finally {
            if (pelaku != null) {
                Pelaku.tetapkan(pelaku);
            }
        }
    }

    /** Loads standar-contoh.yaml as Fajar, who carries quality assurance. */
    void muatStandar() {
        JsonNode akar;
        try (InputStream in = sumber("/mutu/standar-contoh.yaml")) {
            akar = YAMLMapper.builder().build().readTree(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        sebagai("fajar");
        versiStandar = strategi.buatRencana(new LayananStrategi.IsianRencana("standar", h.id("stmik"), akar.path("kode").asString(),
            akar.path("judul").asString(), null, null, false));
        int urutan = 1;
        for (JsonNode s : akar.path("standar")) {
            String kode = s.path("kode").asString();
            pernyataan.put(kode, strategi.tambahStandar(versiStandar, kode, s.path("teks").asString(), urutan++,
                s.path("kelompok").asString()));
            for (JsonNode b : s.path("butir")) {
                JsonNode a = b.path("abcd");
                String kb = b.path("kode").asString();
                UUID id = strategi.tambahButirStandar(versiStandar, kode, kb, b.path("teks").asString(), urutan++,
                    new LayananStrategi.Abcd(a.path("audience").asString(), a.path("behavior").asString(),
                        a.path("condition").asString(), a.path("degree").asString()));
                pernyataan.put(kb, id);
                if (b.has("indikator")) {
                    strategi.kutipIndikator(versiStandar, id, b.path("indikator").asString(), "iku");
                }
                if (b.has("rujukan")) {
                    strategi.rujukStandar(id, b.path("rujukan").path("jenis").asString(), b.path("rujukan").path("rujukan").asString());
                }
                if (b.has("turunan")) {
                    JsonNode d = b.path("turunan");
                    strategi.tautkan(id, d.path("rencana").asString(), d.path("kode").asString(), d.path("kontribusi").asString());
                }
            }
        }
    }

    List<String> jenisTemuan(UUID versi) {
        return kueriStrategi.temuan(versi).stream().map(KueriStrategi.Temuan::jenis).toList();
    }

    UUID pkm(String unit, String judul, boolean lengkap) {
        pada("2027-02-01");
        sebagai("wati");
        UUID k = kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id(unit), "pkm", judul, t("2027-02-10"), t("2027-02-10"), "Balai desa",
            "luring", null, h.id("dedi"), List.of(), List.of(), null, "dicatat", false));
        if (lengkap) {
            pada("2027-02-11");
            kegiatan.lampirkanBerkas(k, "laporan", new LayananKegiatan.Berkas("laporan.pdf", "application/pdf", PDF), true,
                new LayananKegiatan.Isi(t("2027-02-11"), null, "Penyusun Contoh", "Laporan"), null);
        }
        pada("2027-03-01");
        return k;
    }

    LayananAudit.IsianAuditi auditi(String unit, String mulai, String... standar) {
        return new LayananAudit.IsianAuditi(h.id(unit), t(mulai), t(mulai), List.of(standar), "Ruang rapat", "luring");
    }

    /** TQ-20: the plan AMI-2027 with its three auditees and teams, and checklist items K-01 and K-02 (TQ-40). */
    void rencanaAudit() {
        pkmLengkap = pkm("ti", "PkM TI lengkap", true);
        pkmBelum = pkm("ti", "PkM TI belum lengkap", false);
        sebagai("fajar");
        ami = audit.buatAudit(new LayananAudit.IsianAudit("AMI-2027", "2026/2027", "Memeriksa ketercapaian standar contoh",
            "STANDAR-CONTOH", t("2026-09-01"), t("2027-08-31"), false));
        aTi = audit.tambahAuditi(ami, auditi("ti", "2027-04-15", "A.1", "B.1"));
        aSi = audit.tambahAuditi(ami, auditi("si", "2027-04-16", "A.1", "B.1"));
        aLab = audit.tambahAuditi(ami, auditi("lab", "2027-04-16", "C.1"));
        audit.tetapkanAuditor(aTi, h.id("nina"), "ketua");
        audit.tetapkanAuditor(aTi, h.id("tono"), "anggota");
        audit.tetapkanAuditor(aSi, h.id("dewi"), "ketua");
        audit.tetapkanAuditor(aSi, h.id("nina"), "anggota");
        audit.tetapkanAuditor(aLab, h.id("tono"), "ketua");
        audit.tetapkanAuditor(aLab, h.id("dewi"), "anggota");
        k01 = audit.tambahButir(ami, new LayananAudit.IsianButir("K-01", "A.1.1", "Apakah dosen mengikuti PkM yang tuntas?", "aplikasi",
            "kegiatan_lengkap", "{\"jenis\": [\"pkm\"]}", null));
        k02 = audit.tambahButir(ami, new LayananAudit.IsianButir("K-02", "B.1.1", "Apakah ada MoU industri baru?", "unggah", null, null,
            "MoU bertanda tangan dengan mitra"));
    }

    void setujui() {
        sebagai("fajar");
        audit.ajukan(ami);
        sebagai("rina");
        audit.setujui(ami);
    }

    /** TI through its final report on 15 Apr 2027: findings -01 (KTS minor, accepted), -02 (observation, disputed and kept), -03 (good practice). */
    Map<String, UUID> laporanTi() {
        rencanaAudit();
        setujui();
        sebagai("dedi");
        audit.jawab(aTi, k01, true, null, List.of("kegiatan:" + pkmLengkap), null);
        audit.jawab(aTi, k02, true, null, List.of(), new LayananAudit.Berkas("mou.pdf", PDF));
        pada("2027-04-15");
        sebagai("nina");
        audit.nilai(aTi, k01, "mencapai");
        audit.nilai(aTi, k02, "belum_mencapai");
        Map<String, UUID> t = new LinkedHashMap<>();
        t.put("01", audit.catatTemuan(aTi, new LayananAudit.IsianTemuan("B.1.1", "kts_minor", "Belum ada MoU industri baru tahun ini",
            "Tidak ada penanggung jawab penjajakan mitra", "Kerja sama tidak bertambah", "Tetapkan penanggung jawab penjajakan", List.of())));
        t.put("02", audit.catatTemuan(aTi, new LayananAudit.IsianTemuan("A.1.2", "observasi", "Dua RPS terbit pada minggu pertama", null,
            null, "Tetapkan tenggat RPS sebelum semester", List.of())));
        t.put("03", audit.catatTemuan(aTi, new LayananAudit.IsianTemuan("A.1.1", "praktik_baik", "Dosen bersertifikat membimbing PkM",
            null, null, null, List.of())));
        sebagai("dedi");
        audit.terimaTemuan(t.get("01"));
        audit.sanggahTemuan(t.get("02"), "RPS terbit sebelum kuliah pertama");
        audit.terimaTemuan(t.get("03"));
        sebagai("fajar");
        audit.putuskanSanggah(t.get("02"), "Temuan tetap: RPS terbit sesudah semester dimulai");
        sebagai("nina");
        audit.finalkanLaporan(aTi);
        return t;
    }

    long pemberitahuan(String ref, String teks) {
        return db.sql("select count(*) from pemberitahuan where orang_id = ? and teks like ?").params(h.id(ref), "%" + teks + "%")
            .query(Long.class).single();
    }

    void kalenderAkademik(UUID kegiatanAcuan) {
        UUID k = UUID.randomUUID();
        langsung(() -> {
        db.sql("insert into kalender_akademik (id, tahun_akademik, kegiatan_id, berlaku_sejak) values (?, '2026/2027', ?, '2026-06-01')")
            .params(k, kegiatanAcuan).update();
        db.sql("""
                insert into tanggal_kalender (kalender_id, semester, acuan, tanggal) values
                    (?, 'ganjil', 'mulai_semester', '2026-09-01'), (?, 'genap', 'akhir_semester', '2027-08-31')""")
            .params(k, k).update();
        });
    }

    LayananMutu.IsianKegiatan kegiatanLpm(String judul, String tanggal) {
        return new LayananMutu.IsianKegiatan(h.id("lpm"), judul, t(tanggal), t(tanggal), "Ruang LPM", "luring", h.id("fajar"), List.of(),
            "dicatat", null);
    }

    // --- Standards (QC-01 to QC-05)

    @Test
    void tq01Standar() {
        List<KueriMutu.PernyataanStandar> isi = kueri.standarVersi(versiStandar);
        assertThat(isi).extracting(KueriMutu.PernyataanStandar::kode).containsExactly("A.1", "A.1.1", "A.1.2", "B.1", "B.1.1", "C.1",
            "C.1.1");
        KueriMutu.PernyataanStandar a11 = isi.get(1);
        assertThat(a11.indukKode()).isEqualTo("A.1");
        assertThat(a11.audience()).isEqualTo("Dosen tetap");
        assertThat(a11.degree()).isEqualTo("45 persen");
        assertThat(a11.rujukan()).containsExactly("regulasi: Peraturan Contoh 1/2025 Pasal 3");
        assertThat(isi.get(0).kelompok()).isEqualTo("sn_dikti");
    }

    @Test
    void tq02IndukTidakAda() {
        sebagai("fajar");
        ditolak("butir_standar_induk_tidak_ada", () -> strategi.tambahButirStandar(versiStandar, "A.9", "A.1.3", "Pernyataan tanpa induk",
            9, new LayananStrategi.Abcd("Dosen", "melakukan", "selalu", "penuh")));
    }

    @Test
    void tq03Celah() {
        List<KueriStrategi.Temuan> temuan = kueriStrategi.temuan(versiStandar);
        assertThat(temuan).filteredOn(x -> x.jenis().equals("butir_tanpa_indikator")).extracting(KueriStrategi.Temuan::rujukan)
            .containsExactlyInAnyOrder("pernyataan:" + pernyataan.get("A.1.2"), "pernyataan:" + pernyataan.get("C.1.1"));
        assertThat(temuan).filteredOn(x -> x.jenis().equals("tanpa_induk")).extracting(KueriStrategi.Temuan::rujukan)
            .contains("pernyataan:" + pernyataan.get("B.1.1"));
        assertThat(kueriStrategi.turunan(versiStandar)).noneMatch(x -> x.pernyataanId().equals(pernyataan.get("B.1.1")));
    }

    @Test
    void tq04IndikatorBersama() {
        List<String> pengutip = db.sql("""
                select distinct r.kode from indikator_rencana ir join versi_rencana v on v.id = ir.versi_rencana_id
                join rencana r on r.id = v.rencana_id where ir.indikator_kode = 'IND-SERTIFIKASI' order by 1""")
            .query(String.class).list();
        assertThat(pengutip).containsExactly("RENSTRA-2027", "STANDAR-CONTOH");
        assertThat(db.sql("select count(*) from indikator where kode = 'IND-SERTIFIKASI'").query(Long.class).single()).isEqualTo(1L);
    }

    @Test
    void tq05BukanPengelola() {
        sebagai("eko");
        ditolak("bukan_pengelola_rencana", () -> strategi.tambahStandar(versiStandar, "D.1", "Standar lain", 20, "melampaui"));
    }

    @Test
    void tq06Tq07Gerbang() {
        UUID k = keputusanKetua("Penetapan Standar Mutu Contoh");
        sebagai("fajar");
        strategi.lampirkanKeputusan(versiStandar, k);
        sebagai("wati");
        ditolak("standar_persetujuan_yayasan", () -> keputusan.ajukan(k, "Uji tanpa telaah"));
        UUID yayasan = keputusan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Contoh", "07/YBC/2027", t("2027-02-20"),
            t("2027-02-20"), t("2027-02-21"), null, "Persetujuan Standar Mutu Contoh", null,
            List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "yayasan.pdf", PDF));
        sebagai("fajar");
        strategi.catatPersetujuanYayasan(versiStandar, yayasan);
        assertThat(kueri.persetujuanYayasan(versiStandar)).isEqualTo("keputusan:" + yayasan);
        sebagai("wati");
        ditolak("standar_pertimbangan_senat", () -> keputusan.ajukan(k, "Uji tanpa telaah"));
    }

    @Test
    void tq06PersetujuanBukanEksternal() {
        UUID k = keputusanKetua("Bukan keputusan yayasan");
        sebagai("fajar");
        ditolak("persetujuan_yayasan_eksternal", () -> strategi.catatPersetujuanYayasan(versiStandar, k));
    }

    UUID keputusanKetua(String tentang) {
        sebagai("wati");
        UUID id = keputusan.buatDraf(new LayananKeputusan.Draf("KET", "KP", tentang, "Kota Contoh", t("2027-03-15"), null));
        keputusan.simpanBagian(id, "menimbang", List.of(new LayananKeputusan.Bagian("bahwa standar perlu ditetapkan", null)));
        keputusan.simpanBagian(id, "mengingat", List.of(new LayananKeputusan.Bagian("Statuta STMIK Contoh", null)));
        keputusan.simpanDiktum(id, List.of("Menetapkan standar mutu sebagaimana terlampir."));
        keputusan.tambahPembaca(id, new LayananKeputusan.Pembaca("semua_pegawai", null));
        return id;
    }

    @Test
    void tq09Arsip() {
        sebagai("wati");
        UUID k = keputusan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Contoh", "03/YBC/2024", t("2024-03-01"),
            t("2024-03-01"), t("2024-03-01"), null, "Standar Mutu 2024", null,
            List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf", PDF));
        sebagai("fajar");
        UUID v = strategi.buatRencana(new LayananStrategi.IsianRencana("standar", h.id("stmik"), "STANDAR-2024", "Standar 2024", null,
            null, true));
        UUID s = strategi.tambahStandar(v, "A.1", "Standar lama", 1, "sn_dikti");
        strategi.tambahButirStandar(v, "A.1", "A.1.1", "Pernyataan lama", 2, new LayananStrategi.Abcd("Dosen", "mengajar", "terjadwal", "penuh"));
        strategi.catatArsip(v, k);
        KueriStrategi.Versi x = kueriStrategi.versi(v);
        assertThat(x.status()).isEqualTo("berlaku");
        assertThat(x.berlakuMulai()).isEqualTo(t("2024-03-01"));
        assertThat(jenisTemuan(v)).contains("butir_tanpa_indikator");
        assertThat(s).isNotNull();
    }

    @Test
    void tq10AlasanRevisi() {
        berlakukanVersi(versiStandar, "2027-01-01");
        sebagai("fajar");
        UUID v2 = strategi.revisi(kueriStrategi.versi(versiStandar).rencanaId());
        Map<String, UUID> baru = new LinkedHashMap<>();
        for (KueriMutu.PernyataanStandar p : kueri.standarVersi(v2)) {
            baru.put(p.kode(), p.id());
        }
        assertThat(kueri.standarVersi(v2).get(1).audience()).isEqualTo("Dosen tetap");
        strategi.ubahPernyataan(baru.get("A.1.2"), new LayananStrategi.IsianPernyataan("butir_standar", "A.1.2",
            "Setiap mata kuliah memiliki RPS dua minggu sebelum semester dimulai", 3, null, null, null));
        strategi.ubahPernyataan(baru.get("A.1.1"), new LayananStrategi.IsianPernyataan("butir_standar", "A.1.1",
            "Dosen tetap memiliki sertifikat kompetensi yang berlaku", 2, null, null, null));
        UUID temuan = UUID.randomUUID();
        strategi.catatAlasanRevisi(baru.get("A.1.2"), "temuan:" + temuan, "Temuan RPS terlambat");
        assertThat(kueri.standarVersi(v2)).filteredOn(p -> p.kode().equals("A.1.2")).singleElement()
            .satisfies(p -> assertThat(p.alasan()).singleElement().asString().startsWith("temuan:" + temuan));
        kalenderAkademik(pkm("ti", "Acuan kalender", false));
        KueriSiklus.Siklus s = siklus.siklus("2026/2027");
        assertThat(s.revisi()).singleElement().satisfies(x -> {
            assertThat(x.berubah()).isEqualTo(2);
            assertThat(x.tanpaAlasan()).isEqualTo(1);
        });
    }

    @Test
    void tq11StandarTanpaButirPeriksa() {
        berlakukanVersi(versiStandar, "2027-01-01");
        rencanaAudit();
        setujui();
        assertThat(kueriStrategi.temuan(versiStandar)).filteredOn(x -> x.jenis().equals("standar_tanpa_butir_periksa"))
            .extracting(KueriStrategi.Temuan::pesan).singleElement().asString().contains("C.1");
    }

    // --- Audit plan and team (QC-20 to QC-22)

    @Test
    void tq20Draf() {
        rencanaAudit();
        KueriMutu.Audit a = kueri.audit(ami);
        assertThat(a.status()).isEqualTo("draf");
        assertThat(kueri.daftarAuditi(ami)).extracting(KueriMutu.Auditi::unitId)
            .containsExactly(h.id("ti"), h.id("lab"), h.id("si"));
        assertThat(kueri.tim(aTi)).extracting(KueriMutu.Auditor::nama).containsExactly("Nina Contoh", "Tono Contoh");
    }

    @Test
    void tq21AuditorTunggal() {
        rencanaAudit();
        audit.hapusAuditor(aLab, h.id("dewi"));
        ditolak("auditi_auditor_tunggal", () -> audit.ajukan(ami));
    }

    @Test
    void tq22Tq23Tq24Tq25Independensi() {
        rencanaAudit();
        assertThatThrownBy(() -> audit.tetapkanAuditor(aTi, h.id("agus"), "anggota")).isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
            assertThat(e.getAturan()).isEqualTo("auditor_tidak_independen");
            assertThat(e.getMessage()).contains("Agus").contains("memegang jabatan");
        });
        assertThatThrownBy(() -> audit.tetapkanAuditor(aTi, h.id("budi"), "anggota")).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getMessage()).contains("Budi").contains("atasan"));
        ditolak("auditor_tidak_independen", () -> audit.tetapkanAuditor(aSi, h.id("lina"), "anggota"));
        audit.tetapkanAuditor(aTi, h.id("dewi"), "anggota");
        assertThat(kueri.tim(aTi)).extracting(KueriMutu.Auditor::nama).contains("Nina Contoh");
    }

    @Test
    void tq26Tq27Tq28Persetujuan() {
        rencanaAudit();
        audit.ajukan(ami);
        assertThat(tugasBeranda("rina")).containsExactly("Setujui rencana audit AMI-2027 | Menunggu tindakan");
        assertThat(tugasBeranda("fajar")).isEmpty();
        sebagai("eko");
        ditolak("bukan_ketua", () -> audit.setujui(ami));
        sebagai("rina");
        audit.kembalikan(ami, "Lengkapi tujuan audit");
        assertThat(kueri.audit(ami).status()).isEqualTo("draf");
        assertThat(kueri.audit(ami).catatanKembali()).isEqualTo("Lengkapi tujuan audit");
        assertThat(pemberitahuan("fajar", "dikembalikan")).isEqualTo(1);
        setujui();
        KueriMutu.Audit a = kueri.audit(ami);
        assertThat(a.status()).isEqualTo("disetujui");
        assertThat(a.disetujuiOleh()).isEqualTo("Rina Contoh");
        KueriMutu.Auditi ti = kueri.auditi(aTi);
        KueriKegiatan.Ringkas k = kueriKegiatan.ringkas(ti.kegiatanId()).orElseThrow();
        assertThat(k.unitId()).isEqualTo(h.id("ti"));
        assertThat(k.jenis()).isEqualTo("ami");
        assertThat(pemberitahuan("dedi", "15 April 2027")).isEqualTo(1);
        assertThat(kueri.daftarAuditi(ami)).allMatch(x -> x.kegiatanId() != null);
    }

    @Test
    void tq29Pemberitahuan() {
        rencanaAudit();
        pada("2027-04-10");
        sebagai("fajar");
        audit.ajukan(ami);
        sebagai("rina");
        assertThatThrownBy(() -> audit.setujui(ami)).isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
            assertThat(e.getAturan()).isEqualTo("audit_pemberitahuan_kurang");
            assertThat(e.getMessage()).contains("15 April 2027");
        });
    }

    @Test
    void tq30KeputusanTim() {
        rencanaAudit();
        assertThat(kueri.audit(ami).keputusanTim()).isNull();
        UUID k = keputusanKetua("Tim Audit Mutu Internal 2027");
        sebagai("fajar");
        audit.namaiKeputusanTim(ami, k);
        assertThat(kueri.audit(ami).keputusanTimId()).isEqualTo(k);
        assertThat(kueri.audit(ami).keputusanTim()).contains("Tim Audit Mutu Internal 2027");
    }

    // --- Checklist and self-assessment (QC-23 to QC-25)

    @Test
    void tq40Tq41Butir() {
        rencanaAudit();
        assertThat(kueri.butir(k01).pencari()).isEqualTo("kegiatan_lengkap");
        assertThat(kueri.butir(k02).uraianBukti()).isEqualTo("MoU bertanda tangan dengan mitra");
        assertThatThrownBy(() -> audit.tambahButir(ami, new LayananAudit.IsianButir("K-09", "A.1.1", "Pertanyaan", "aplikasi",
            "cari_sembarang", "{}", null))).isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
                assertThat(e.getAturan()).isEqualTo("pencari_tidak_ada");
                assertThat(e.getMessage()).contains("cari_sembarang");
            });
        ditolak("pencari_parameter_sah", () -> audit.tambahButir(ami, new LayananAudit.IsianButir("K-09", "A.1.1", "Pertanyaan",
            "aplikasi", "kegiatan_lengkap", "{\"jenis\": []}", null)));
    }

    @Test
    void tq42Tq43Tq44Tq45Tq46Jawaban() {
        rencanaAudit();
        setujui();
        sebagai("dedi");
        assertThat(tugasBeranda("dedi")).noneMatch(x -> x.contains("daftar periksa"));
        pada("2027-03-31");
        assertThat(tugasBeranda("dedi")).contains("Jawab daftar periksa audit Teknik Informatika | 15 hari lagi");
        assertThat(tugasBeranda("nina")).contains("Audit Teknik Informatika: nilai butir dan selesaikan laporan | 15 hari lagi");
        assertThat(tugasBeranda("eko")).isEmpty();
        assertThat(audit.cocok(aTi, k01)).containsExactly("kegiatan:" + pkmLengkap);
        audit.jawab(aTi, k01, true, "PkM tuntas", List.of("kegiatan:" + pkmLengkap), null);
        ditolak("jawaban_bukti_tidak_cocok", () -> audit.jawab(aTi, k01, true, null, List.of("kegiatan:" + pkmBelum), null));
        ditolak("jawaban_berkas_ditolak", () -> audit.jawab(aTi, k01, true, null, List.of(), new LayananAudit.Berkas("a.pdf", PDF)));
        audit.jawab(aTi, k02, true, null, List.of(), new LayananAudit.Berkas("mou.pdf", PDF));
        ditolak("jawaban_berkas_pdf", () -> audit.jawab(aTi, k02, true, null, List.of(),
            new LayananAudit.Berkas("mou.txt", "bukan pdf".getBytes(StandardCharsets.US_ASCII))));
        List<KueriMutu.Jawaban> j = kueri.jawaban(aTi);
        assertThat(j.get(0).bukti()).containsExactly("kegiatan:" + pkmLengkap);
        assertThat(j.get(1).berkasSha256()).isNotNull();
        assertThat(j.get(1).berkasNama()).isEqualTo("mou.pdf");
        assertThat(tugasBeranda("dedi")).noneMatch(x -> x.contains("daftar periksa"));
    }

    @Test
    void tq47Tq48Tq49Tq50PenilaianAuditor() {
        rencanaAudit();
        setujui();
        sebagai("sari");
        assertThat(audit.cocok(aSi, k01)).isEmpty();
        audit.jawab(aSi, k01, false, "Belum ada PkM", List.of(), null);
        assertThat(kueri.jawaban(aSi).get(0).terpenuhi()).isFalse();
        assertThat(pembaca(a -> baca.bolehAuditi(a, aTi), "eko", "nina", "fajar", "dedi", "rina", "agus"))
            .containsExactly("nina", "fajar", "dedi");
        sebagai("nina");
        audit.tandaiLiput(aTi, k02, true);
        audit.nilai(aTi, k01, "mencapai");
        ditolak("jawaban_hasil_sah", () -> audit.nilai(aTi, k02, "bagus"));
        KueriMutu.Jawaban j = kueri.jawaban(aTi).get(0);
        assertThat(j.hasil()).isEqualTo("mencapai");
        assertThat(j.dinilaiOleh()).isEqualTo("Nina Contoh");
        assertThat(kueri.jawaban(aTi).get(1).diliput()).isTrue();
        assertThatThrownBy(() -> audit.finalkanLaporan(aTi)).isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
            assertThat(e.getAturan()).isEqualTo("laporan_butir_tanpa_hasil");
            assertThat(e.getMessage()).contains("K-02");
        });
        sebagai("tono");
        ditolak("bukan_auditor", () -> audit.finalkanLaporan(aTi));
        sebagai("eko");
        ditolak("bukan_auditi", () -> audit.jawab(aTi, k02, true, null, List.of(), new LayananAudit.Berkas("a.pdf", PDF)));
    }

    // --- Findings, RTL, verification (QC-26 to QC-31)

    @Test
    void tq60Tq61Tq62Temuan() {
        rencanaAudit();
        setujui();
        sebagai("nina");
        ditolak("temuan_kts_lengkap", () -> audit.catatTemuan(aTi, new LayananAudit.IsianTemuan("B.1.1", "kts_minor", "Belum ada MoU",
            null, "Kerja sama tidak bertambah", "Tetapkan penanggung jawab", List.of())));
        UUID t1 = audit.catatTemuan(aTi, new LayananAudit.IsianTemuan("B.1.1", "kts_minor", "Belum ada MoU", "Tidak ada penanggung jawab",
            "Kerja sama tidak bertambah", "Tetapkan penanggung jawab", List.of()));
        UUID t2 = audit.catatTemuan(aTi, new LayananAudit.IsianTemuan("A.1.2", "observasi", "RPS terlambat", null, null, "Tetapkan tenggat",
            List.of()));
        UUID t3 = audit.catatTemuan(aTi, new LayananAudit.IsianTemuan("A.1.1", "praktik_baik", "Dosen bersertifikat", null, null, null,
            List.of()));
        String unit = kueri.auditi(aTi).unitKode();
        assertThat(tugasBeranda("dedi")).contains("Tanggapi temuan " + kueri.temuan(t1).kode() + " | Menunggu tindakan");
        sebagai("dedi");
        audit.sanggahTemuan(t2, "RPS tepat waktu");
        assertThat(tugasBeranda("dedi")).noneMatch(x -> x.contains(kueri.temuan(t2).kode()));
        assertThat(tugasBeranda("fajar")).contains("Putuskan sanggahan temuan " + kueri.temuan(t2).kode() + " | Menunggu tindakan");
        assertThat(List.of(kueri.temuan(t1).kode(), kueri.temuan(t2).kode(), kueri.temuan(t3).kode()))
            .containsExactly("2027-AMI-" + unit + "-01", "2027-AMI-" + unit + "-02", "2027-AMI-" + unit + "-03");
        sebagai("tono");
        UUID x = audit.catatTemuan(aTi, new LayananAudit.IsianTemuan("A.1.1", "observasi", "Catatan anggota", null, null, "Saran", List.of()));
        assertThat(x).isNotNull();
        sebagai("dewi");
        ditolak("bukan_auditor", () -> audit.catatTemuan(aTi, new LayananAudit.IsianTemuan("A.1.1", "observasi", "Bukan tim", null, null,
            "Saran", List.of())));
        ditolak("temuan_pernyataan_tidak_ada", () -> audit.catatTemuan(aSi, new LayananAudit.IsianTemuan("Z.9", "observasi", "Kode salah",
            null, null, "Saran", List.of())));
    }

    @Test
    void tq63Tq64Tq65Tq66Tq67Rtl() {
        Map<String, UUID> t = laporanTi();
        KueriMutu.Temuan t2 = kueri.temuan(t.get("02"));
        assertThat(t2.statusKonfirmasi()).isEqualTo("diputuskan");
        assertThat(t2.alasanSanggah()).isEqualTo("RPS terbit sebelum kuliah pertama");
        assertThat(t2.putusanSanggah()).startsWith("Temuan tetap");
        assertThat(kueri.auditi(aTi).laporanFinalPada()).isEqualTo(t("2027-04-15"));
        assertThat(kueri.daftarTemuan(akun("fajar"), ami, null, null)).hasSize(3);
        sebagai("dedi");
        assertThat(audit.batasTenggat(t.get("01"))).isEqualTo(t("2027-07-14"));
        ditolak("rtl_melewati_batas", () -> audit.catatRtl(t.get("01"), "Tetapkan penanggung jawab mitra", t("2027-08-01")));
        UUID tl = audit.catatRtl(t.get("01"), "Tetapkan penanggung jawab mitra", t("2027-06-30"));
        KueriKegiatan.TindakLanjut x = kueriKegiatan.tindakLanjut(tl);
        assertThat(x.kegiatanId()).isEqualTo(kueri.auditi(aTi).kegiatanId());
        assertThat(x.jabatanId()).isEqualTo(h.id("kps_ti"));
        assertThat(x.tenggat()).isEqualTo(t("2027-06-30"));
        assertThat(x.menjawab()).isEqualTo("temuan:" + t.get("01"));
        ditolak("rtl_sudah_ada", () -> audit.catatRtl(t.get("01"), "Lagi", t("2027-06-30")));
        ditolak("praktik_baik_tanpa_rtl", () -> audit.catatRtl(t.get("03"), "Tidak perlu", t("2027-06-30")));
        assertThat(kueri.temuan(t.get("03")).terbuka()).isFalse();
        sebagai("eko");
        ditolak("bukan_auditi", () -> audit.catatRtl(t.get("02"), "Bukan kepala", t("2027-06-30")));
    }

    @Test
    void tq68TanpaRtl() {
        Map<String, UUID> t = laporanTi();
        sebagai("dedi");
        audit.catatRtl(t.get("01"), "Tetapkan penanggung jawab mitra", t("2027-06-30"));
        pada("2027-05-05");
        assertThat(tugasBeranda("dedi")).contains("Susun RTL temuan " + kueri.temuan(t.get("02")).kode() + " | Hari ini")
            .noneMatch(x -> x.contains(kueri.temuan(t.get("01")).kode()) || x.contains(kueri.temuan(t.get("03")).kode()));
        pemeriksa.periksa();
        assertThat(pemberitahuan("dedi", "belum memiliki RTL")).isZero();
        pada("2027-05-06");
        pemeriksa.periksa();
        pemeriksa.periksa();
        assertThat(pemberitahuan("dedi", "belum memiliki RTL")).isEqualTo(1);
        assertThat(pemberitahuan("dedi", kueri.temuan(t.get("02")).kode())).isEqualTo(1);
        assertThat(pemberitahuan("fajar", "belum memiliki RTL")).isEqualTo(1);
    }

    @Test
    void tq68TahunLiburBelumAda() {
        Map<String, UUID> t = laporanTi();
        langsung(() -> db.sql("delete from tahun_libur").update());
        pada("2027-05-06");
        pemeriksa.periksa();
        assertThat(pemberitahuan("wati", "Hari libur tahun 2027")).isEqualTo(1);
        assertThat(pemberitahuan("dedi", "belum memiliki RTL")).isZero();
        assertThat(t).isNotEmpty();
    }

    @Test
    void tq69BatasStandar() {
        rencanaAudit();
        setujui();
        sebagai("fajar");
        audit.aturBatasStandar("STANDAR-CONTOH", "C.1", "kts_mayor", 14, t("2024-01-01"));
        pada("2027-04-16");
        sebagai("tono");
        UUID tm = audit.catatTemuan(aLab, new LayananAudit.IsianTemuan("C.1.1", "kts_mayor", "Latihan kebakaran tidak dilaksanakan",
            "Tidak terjadwal", "Risiko keselamatan", "Jadwalkan latihan", List.of()));
        sebagai("joko");
        audit.terimaTemuan(tm);
        sebagai("tono");
        audit.finalkanLaporan(aLab);
        sebagai("joko");
        assertThat(audit.batasTenggat(tm)).isEqualTo(t("2027-04-30"));
        ditolak("rtl_melewati_batas", () -> audit.catatRtl(tm, "Latihan kebakaran", t("2027-05-16")));
        audit.catatRtl(tm, "Latihan kebakaran", t("2027-04-30"));
    }

    @Test
    void tq70Tq71Tq72Tq73Verifikasi() {
        Map<String, UUID> t = laporanTi();
        sebagai("dedi");
        UUID tl = audit.catatRtl(t.get("01"), "Tetapkan penanggung jawab mitra", t("2027-06-30"));
        pada("2027-05-10");
        kegiatan.tutupTindakLanjut(tl, "Penanggung jawab ditetapkan", "kegiatan:" + pkmLengkap);
        assertThat(kueriKegiatan.tindakLanjut(tl).status()).isEqualTo("menunggu_verifikasi");
        assertThat(kueri.temuan(t.get("01")).terbuka()).isTrue();
        assertThat(tugasBeranda("nina")).contains("Verifikasi penutupan temuan " + kueri.temuan(t.get("01")).kode() + " | Menunggu tindakan");
        assertThat(tugasBeranda("tono")).noneMatch(x -> x.startsWith("Verifikasi"));
        assertThat(kueriKegiatan.laporan(h.id("ti"), t("2027-04-01"), t("2027-04-30")).lewatTenggat()).isEmpty();
        sebagai("tono");
        ditolak("bukan_verifikator", () -> audit.verifikasi(t.get("01"), true, null));
        sebagai("nina");
        ditolak("verifikasi_kembali_beralasan", () -> audit.verifikasi(t.get("01"), false, " "));
        audit.verifikasi(t.get("01"), false, "Surat penugasan belum ada");
        assertThat(kueriKegiatan.tindakLanjut(tl).status()).isEqualTo("terbuka");
        sebagai("dedi");
        kegiatan.tutupTindakLanjut(tl, "Surat penugasan terbit", "kegiatan:" + pkmLengkap);
        sebagai("nina");
        audit.verifikasi(t.get("01"), true, "Cukup");
        assertThat(kueriKegiatan.tindakLanjut(tl).status()).isEqualTo("selesai");
        assertThat(kueriKegiatan.riwayatTindakLanjut(tl)).extracting(KueriKegiatan.Riwayat::aksi)
            .containsSubsequence("ajukan_tutup", "kembalikan", "ajukan_tutup", "terima");
        assertThat(kueriKegiatan.riwayatTindakLanjut(tl)).extracting(KueriKegiatan.Riwayat::catatan).contains("Surat penugasan belum ada");
        ditolak("tindak_lanjut_tidak_menunggu", () -> audit.verifikasi(t.get("01"), true, null));
        ditolak("temuan_tanpa_verifikasi", () -> audit.verifikasi(t.get("03"), true, null));
    }

    @Test
    void tq74KetuaAuditorBerhenti() {
        Map<String, UUID> t = laporanTi();
        sebagai("dedi");
        UUID tl = audit.catatRtl(t.get("01"), "Tetapkan penanggung jawab mitra", t("2027-06-30"));
        kegiatan.tutupTindakLanjut(tl, "Penanggung jawab ditetapkan", "kegiatan:" + pkmLengkap);
        sebagai("fajar");
        ditolak("bukan_verifikator", () -> audit.verifikasi(t.get("01"), true, null));
        pada("2027-05-20");
        ubahOrganisasi("Nina berhenti", "2027-05-20", new ItemPerubahan.Akhiri(h.id("kabag_apk"), h.id("nina")));
        sebagai("fajar");
        audit.verifikasi(t.get("01"), true, "Diverifikasi penjaminan mutu");
        assertThat(kueriKegiatan.tindakLanjut(tl).status()).isEqualTo("selesai");
    }

    @Test
    void tq75ObservasiLangsungSelesai() {
        Map<String, UUID> t = laporanTi();
        sebagai("dedi");
        UUID tl = audit.catatRtl(t.get("02"), "Tenggat RPS", t("2027-09-30"));
        kegiatan.tutupTindakLanjut(tl, "Tenggat ditetapkan", "kegiatan:" + pkmLengkap);
        assertThat(kueriKegiatan.tindakLanjut(tl).status()).isEqualTo("selesai");
        assertThat(kueri.temuan(t.get("02")).terbuka()).isFalse();
    }

    @Test
    void tq76KebijakanBerubah() {
        Map<String, UUID> t = laporanTi();
        sebagai("eko");
        ditolak("bukan_pengelola_mutu", () -> audit.ubahKebijakanTemuan("kts_minor", 60, t("2027-06-01")));
        sebagai("fajar");
        audit.ubahKebijakanTemuan("kts_minor", 60, t("2027-06-01"));
        assertThat(audit.batasTenggat(t.get("01"))).isEqualTo(t("2027-07-14"));
        pada("2027-06-02");
        sebagai("dewi");
        audit.nilai(aSi, k01, "belum_mencapai");
        audit.nilai(aSi, k02, "mencapai");
        UUID ts = audit.catatTemuan(aSi, new LayananAudit.IsianTemuan("A.1.1", "kts_minor", "PkM belum ada", "Tidak terjadwal",
            "Dosen tidak terlibat", "Jadwalkan PkM", List.of()));
        sebagai("sari");
        audit.terimaTemuan(ts);
        sebagai("dewi");
        audit.finalkanLaporan(aSi);
        assertThat(audit.batasTenggat(ts)).isEqualTo(t("2027-08-01"));
        assertThat(kueri.kebijakanTemuan()).filteredOn(k -> k.kategori().equals("kts_minor")).extracting(KueriMutu.Kebijakan::batasHari)
            .containsExactly(90, 60);
    }

    @Test
    void tq77Konsolidasi() {
        laporanTi();
        KueriMutu.Konsolidasi k = kueri.konsolidasi(ami);
        assertThat(k.perKategori()).containsEntry("kts_minor", 1).containsEntry("observasi", 1).containsEntry("praktik_baik", 1);
        assertThat(k.perUnit()).hasSize(1);
        assertThat(k.perStandar()).containsKeys("B.1", "A.1");
        assertThat(k.perHasil()).containsEntry("mencapai", 1).containsEntry("belum_mencapai", 1);
        assertThat(k.standarTanpaButir()).containsExactly("C.1");
        assertThat(k.praktikBaik()).hasSize(1);
        assertThat(k.temuan()).isEqualTo(2);
        assertThat(k.ditutup()).isZero();
    }

    // --- Monitoring and surveys (QC-10, QC-11, QC-40 to QC-42)

    /** Targets for 2027 on the standards book, the book in force, and realizations: TI 50, SI 30 (TQ-80). */
    void capaian() {
        sebagai("fajar");
        strategi.tetapkanTarget(versiStandar, new LayananStrategi.IsianTarget("IND-SERTIFIKASI", h.id("ti"), "2027", new BigDecimal("45"),
            null));
        strategi.tetapkanTarget(versiStandar, new LayananStrategi.IsianTarget("IND-SERTIFIKASI", h.id("si"), "2027", new BigDecimal("45"),
            null));
        strategi.tetapkanTarget(versiStandar, new LayananStrategi.IsianTarget("IND-MOU", h.id("stmik"), "2027", new BigDecimal("1"), null));
        berlakukanVersi(versiStandar, "2027-01-01");
        sebagai("wati");
        strategi.laporCapaian(new LayananStrategi.IsianCapaian("IND-SERTIFIKASI", h.id("ti"), "2027", new BigDecimal("50"), null, List.of(),
            "capaian.pdf", PDF, false));
        strategi.laporCapaian(new LayananStrategi.IsianCapaian("IND-SERTIFIKASI", h.id("si"), "2027", new BigDecimal("30"), null, List.of(),
            "capaian.pdf", PDF, false));
    }

    KueriMutu.BarisMonev baris(String indikator, String unit) {
        return kueri.monev("2027").stream().filter(b -> b.indikatorKode().equals(indikator) && b.unitId().equals(h.id(unit))).findFirst()
            .orElseThrow();
    }

    @Test
    void tq80Tq81Monev() {
        capaian();
        assertThat(baris("IND-SERTIFIKASI", "ti").hasil()).isEqualTo("melampaui");
        assertThat(baris("IND-SERTIFIKASI", "si").hasil()).isEqualTo("belum_mencapai");
        assertThat(baris("IND-SERTIFIKASI", "si").perluTindakan()).isTrue();
        assertThat(baris("IND-MOU", "stmik").hasil()).isNull();
        sebagai("fajar");
        ditolak("penilaian_menyimpang_beralasan", () -> mutu.nilaiMenyimpang("IND-MOU", h.id("stmik"), "2027", true, null));
        mutu.nilaiMenyimpang("IND-MOU", h.id("stmik"), "2027", true, "Penjajakan mitra tidak dijalankan");
        assertThat(baris("IND-MOU", "stmik").perluTindakan()).isTrue();
        mutu.nilaiMenyimpang("IND-MOU", h.id("stmik"), "2027", false, null);
        assertThat(baris("IND-MOU", "stmik").perluTindakan()).isFalse();
        sebagai("eko");
        ditolak("bukan_pengelola_mutu", () -> mutu.nilaiMenyimpang("IND-MOU", h.id("stmik"), "2027", false, null));
    }

    @Test
    void tq82Tq83LaporanMonev() {
        capaian();
        sebagai("fajar");
        UUID k = mutu.buatMonev(kegiatanLpm("Monev 2027", "2027-03-10"), "2027");
        LayananKegiatan.Berkas b = new LayananKegiatan.Berkas("monev.pdf", "application/pdf", PDF);
        LayananKegiatan.Isi isi = new LayananKegiatan.Isi(t("2027-03-01"), null, "Fajar Contoh", "Laporan monev");
        assertThatThrownBy(() -> kegiatan.lampirkanBerkas(k, "laporan", b, true, isi, null)).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> {
                assertThat(e.getAturan()).isEqualTo("monev_belum_ditindaklanjuti");
                assertThat(e.getMessage()).contains("IND-SERTIFIKASI");
            });
        UUID draf = kegiatan.lampirkanBerkas(k, "laporan", b, false, isi, null);
        ditolak("monev_belum_ditindaklanjuti", () -> kegiatan.tandaiFinal(draf, isi));
        ditolak("monev_tidak_perlu_tindakan", () -> mutu.analisis(k, "IND-SERTIFIKASI", h.id("ti"), "Analisis", "Tindakan",
            h.id("kps_ti"), t("2027-09-30")));
        UUID tl = mutu.analisis(k, "IND-SERTIFIKASI", h.id("si"), "Dosen baru belum mengikuti uji kompetensi", "Uji kompetensi dosen SI",
            h.id("kps_si"), t("2027-09-30"));
        assertThat(kueriKegiatan.tindakLanjut(tl).menjawab()).isEqualTo("indikator:IND-SERTIFIKASI");
        assertThat(baris("IND-SERTIFIKASI", "si").analisis()).startsWith("Dosen baru");
        ditolak("monev_sudah_ditindaklanjuti", () -> mutu.analisis(k, "IND-SERTIFIKASI", h.id("si"), "Lagi", "Lagi", h.id("kps_si"),
            t("2027-09-30")));
        kegiatan.tandaiFinal(draf, isi);
        assertThat(kueri.daftarMonev()).singleElement().satisfies(l -> assertThat(l.periode()).isEqualTo("2027"));
    }

    @Test
    void tq84Survei() {
        sebagai("fajar");
        UUID k = mutu.catatSurvei(kegiatanLpm("Survei kepuasan mahasiswa 2026/2027", "2027-03-10"),
            new LayananMutu.IsianSurvei("mahasiswa", "2026/2027", 47, 25));
        KueriMutu.Survei s = kueri.daftarSurvei().getFirst();
        assertThat(s.kegiatanId()).isEqualTo(k);
        assertThat(s.tingkat()).isEqualByComparingTo("53.19");
        assertThat(s.minimum()).isEqualByComparingTo("60");
        assertThat(s.kurang()).isTrue();
        ditolak("survei_responden_populasi", () -> mutu.catatSurvei(kegiatanLpm("Survei dosen", "2027-03-11"),
            new LayananMutu.IsianSurvei("dosen", "2026/2027", 10, 12)));
        ditolak("survei_jumlah_wajib", () -> mutu.catatSurvei(kegiatanLpm("Survei dosen", "2027-03-11"),
            new LayananMutu.IsianSurvei("dosen", "2026/2027", null, 12)));
    }

    // --- RTM (QC-50 to QC-52)

    @Test
    void tq90Tq91Tq92Tq93Rtm() {
        capaian();
        Map<String, UUID> t = laporanTi();
        sebagai("dedi");
        audit.catatRtl(t.get("02"), "Tenggat RPS", t("2027-09-30"));
        pada("2027-07-01");
        sebagai("fajar");
        mutu.catatSurvei(kegiatanLpm("Survei kepuasan mahasiswa", "2027-07-02"), new LayananMutu.IsianSurvei("mahasiswa", "2026/2027", 47, 25));
        UUID rtm = mutu.buatRtm(new LayananMutu.IsianKegiatan(h.id("stmik"), "RTM 2027", t("2027-07-20"), t("2027-07-20"), "Ruang rapat",
            "luring", h.id("fajar"), List.of(h.id("rina"), h.id("budi")), "dicatat", null), t("2026-09-01"), t("2027-07-19"));
        MasukanRtm.Masukan m = masukan.masukan(rtm);
        assertThat(m.dibekukanPada()).isNull();
        assertThat(m.temuan()).extracting(KueriMutu.Temuan::kode).hasSize(3);
        assertThat(m.monev()).anySatisfy(b -> assertThat(b.nilai()).isEqualByComparingTo("50"));
        assertThat(m.survei()).singleElement().satisfies(s -> assertThat(s.kurang()).isTrue());
        assertThat(m.putusanSebelumnya()).isEmpty();

        pada("2027-07-20");
        pemeriksa.periksa();
        MasukanRtm.Masukan beku = masukan.masukan(rtm);
        assertThat(beku.dibekukanPada()).isNotNull();
        assertThat(beku.temuan()).hasSize(3);
        sebagai("fajar");
        ditolak("rtm_sudah_dibekukan", () -> mutu.bekukan(rtm));

        sebagai("wati");
        UUID ti = db.sql("select id from capaian_indikator where indikator_kode = 'IND-SERTIFIKASI' and unit_id = ?").param(h.id("ti"))
            .query(UUID.class).single();
        strategi.koreksiCapaian(ti, new BigDecimal("55"), null, "Salah hitung");
        assertThat(masukan.masukan(rtm).monev()).filteredOn(b -> b.unitId().equals(h.id("ti"))).singleElement()
            .satisfies(b -> assertThat(b.nilai()).isEqualByComparingTo("50"));
        assertThat(baris("IND-SERTIFIKASI", "ti").nilai()).isEqualByComparingTo("55");

        sebagai("fajar");
        LocalDate jauh = t("2027-12-31");
        mutu.putuskanTemuan(rtm, t.get("02"), "perpanjang", jauh, "RTM memperpanjang tenggat RPS");
        assertThat(kueri.temuan(t.get("02")).tenggat()).isEqualTo(jauh);
        ditolak("putusan_rtm_perpanjang", () -> mutu.putuskanTemuan(rtm, t.get("02"), "perpanjang", null, "Tanpa tanggal"));
        UUID p = mutu.catatPutusan(rtm, "Tambah satu MoU industri", h.id("kabag_apk"), t("2027-12-31"), "indikator:IND-MOU");
        assertThat(kueriKegiatan.tindakLanjut(p).menjawab()).isEqualTo("indikator:IND-MOU");
        ditolak("indikator_tidak_ada", () -> mutu.catatPutusan(rtm, "Salah", h.id("kabag_apk"), jauh, "indikator:IND-TIDAK-ADA"));
        ditolak("rujukan_tidak_sah", () -> mutu.catatPutusan(rtm, "Salah", h.id("kabag_apk"), jauh, "sembarang"));
        assertThat(mutu.putusanTemuan(rtm)).singleElement().satisfies(x -> assertThat(x.putusan()).isEqualTo("perpanjang"));

        sebagai("dedi");
        ditolak("rtl_melewati_batas", () -> audit.ubahTenggatRtl(t.get("02"), t("2028-03-01"), "Mundur lagi"));
    }

    @Test
    void tq94UbahTenggatAuditi() {
        Map<String, UUID> t = laporanTi();
        sebagai("dedi");
        audit.catatRtl(t.get("01"), "Tetapkan penanggung jawab mitra", t("2027-06-30"));
        audit.ubahTenggatRtl(t.get("01"), t("2027-07-10"), "Menunggu rapat pimpinan");
        assertThat(kueri.temuan(t.get("01")).tenggat()).isEqualTo(t("2027-07-10"));
        ditolak("rtl_melewati_batas", () -> audit.ubahTenggatRtl(t.get("01"), t("2027-08-10"), "Terlalu jauh"));
        ditolak("tenggat_alasan_wajib", () -> audit.ubahTenggatRtl(t.get("01"), t("2027-07-11"), " "));
    }

    @Test
    void tq95Tq96RtmBerikutnya() {
        pada("2027-01-10");
        sebagai("fajar");
        UUID rtm1 = mutu.buatRtm(new LayananMutu.IsianKegiatan(h.id("stmik"), "RTM Januari 2027", t("2027-01-20"), t("2027-01-20"),
            "Ruang rapat", "luring", h.id("fajar"), List.of(), "dicatat", null), t("2026-07-01"), t("2027-01-19"));
        UUID putusan = mutu.catatPutusan(rtm1, "Susun SOP penjajakan mitra", h.id("kabag_apk"), t("2027-06-30"), null);
        pada("2027-01-28");
        assertThat(kueriKegiatan.ringkas(rtm1).orElseThrow().kelengkapan()).isEqualTo("terlambat");
        pada("2027-03-01");
        UUID rtm2 = mutu.buatRtm(new LayananMutu.IsianKegiatan(h.id("stmik"), "RTM Juli 2027", t("2027-07-20"), t("2027-07-20"),
            "Ruang rapat", "luring", h.id("fajar"), List.of(), "dicatat", null), t("2027-01-20"), t("2027-07-19"));
        assertThat(masukan.masukan(rtm2).putusanSebelumnya()).extracting(KueriKegiatan.TindakLanjut::id).containsExactly(putusan);
        assertThat(masukan.daftar()).hasSize(2);
    }

    // --- Who reads audit details (Module 13, UI-30 to UI-34), and the summary (UI-20, UI-21)

    /** Of these people, those the rule lets read. */
    List<String> pembaca(java.util.function.Predicate<UUID> boleh, String... ref) {
        return java.util.Arrays.stream(ref).filter(r -> boleh.test(akun(r))).toList();
    }

    static final String[] SEMUA = {"dedi", "agus", "budi", "sari", "rina", "fajar", "dewi", "wati", "nina", "tono", "joko", "gita",
        "lina", "maya", "eko"};

    /** Officials of the program and of the institution above it, quality assurance, administrator, audit team. */
    static final String[] PEMBACA_TI = {"dedi", "agus", "budi", "sari", "rina", "fajar", "dewi", "wati", "nina", "tono", "joko", "gita"};

    @Test
    void tu50Tu52PembacaTemuan() {
        Map<String, UUID> t = laporanTi();
        UUID satu = t.get("01");
        assertThat(pembaca(a -> baca.bolehAuditi(a, aTi), SEMUA)).containsExactly(PEMBACA_TI);
        assertThat(pembaca(a -> baca.bolehTemuan(a, satu), SEMUA)).containsExactly(PEMBACA_TI);
        assertThat(pembaca(a -> kueri.daftarTemuan(a, ami, null, null).size() == 3, SEMUA)).containsExactly(PEMBACA_TI);
        assertThat(pembaca(a -> kueri.daftarTemuan(a, ami, null, null).isEmpty(), SEMUA)).containsExactly("lina", "maya", "eko");
        assertThat(kueri.konsolidasiUntuk(akun("eko"), ami).praktikBaik()).isEmpty();
        assertThat(kueri.konsolidasiUntuk(akun("eko"), ami).temuan()).isEqualTo(2);
        assertThat(kueri.konsolidasiUntuk(akun("agus"), ami).praktikBaik()).hasSize(1);

        sebagai("dedi");
        UUID tl = audit.catatRtl(satu, "Tetapkan penanggung jawab mitra", t("2027-06-30"));
        assertThat(pembaca(a -> hakBaca.boleh(a, "tindak_lanjut:" + tl), SEMUA)).containsExactly(PEMBACA_TI);
        // The follow-up moves to the head of academic administration: the finding behind it, not the rest of the report.
        langsung(() -> db.sql("update tindak_lanjut set jabatan_id = ? where id = ?").params(h.id("kabag_aak"), tl).update());
        UUID lina = akun("lina");
        assertThat(hakBaca.boleh(lina, "tindak_lanjut:" + tl)).isTrue();
        assertThat(baca.bolehTemuan(lina, satu)).isTrue();
        assertThat(baca.bolehTemuan(lina, t.get("02"))).isFalse();
        assertThat(baca.bolehAuditi(lina, aTi)).isFalse();
        assertThat(kueri.daftarTemuan(lina, ami, null, null)).extracting(KueriMutu.Temuan::id).containsExactly(satu);
    }

    @Test
    void tu53RujukanTertutup() {
        Map<String, UUID> t = laporanTi();
        sebagai("dedi");
        UUID tl = audit.catatRtl(t.get("01"), "Tetapkan penanggung jawab mitra", t("2027-06-30"));
        UUID eko = akun("eko");
        KueriKegiatan.Status s = kueriKegiatan.statusUntuk(eko, "temuan:" + t.get("01"));
        assertThat(s.judul()).isEqualTo("Temuan " + kueri.temuan(t.get("01")).kode());
        assertThat(s.keadaan()).isNull();
        assertThat(kueriKegiatan.statusUntuk(eko, "tindak_lanjut:" + tl).judul()).isEqualTo("Tindak lanjut");
        assertThat(kueriKegiatan.statusUntuk(akun("agus"), "tindak_lanjut:" + tl).judul()).endsWith("Tetapkan penanggung jawab mitra");
        KueriKegiatan.TindakLanjut x = kueriKegiatan.untuk(eko, List.of(kueriKegiatan.tindakLanjut(tl))).getFirst();
        assertThat(x.uraian()).isNull();
        assertThat(x.tenggat()).isEqualTo(t("2027-06-30"));
        assertThatThrownBy(() -> kueriKegiatan.statusUntuk(eko, "temuan:" + UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tu54KepalaBerganti() {
        laporanTi();
        pada("2027-06-01");
        assertThat(baca.bolehAuditi(akun("dedi"), aTi)).isTrue();
        ubahOrganisasi("Ketua Program Studi TI berganti", "2027-06-01", new ItemPerubahan.Akhiri(h.id("kps_ti"), h.id("dedi")),
            new ItemPerubahan.Angkat(h.id("kps_ti"), h.id("eko"), "definitif", t("2029-01-31")));
        assertThat(baca.bolehAuditi(akun("eko"), aTi)).isTrue();
        assertThat(baca.bolehAuditi(akun("dedi"), aTi)).isFalse();
    }

    @Test
    void tu50MonevDanRtm() {
        capaian();
        sebagai("fajar");
        UUID monev = mutu.buatMonev(kegiatanLpm("Monev 2027", "2027-03-10"), "2027");
        UUID analisis = mutu.analisis(monev, "IND-SERTIFIKASI", h.id("si"), "Dosen baru belum mengikuti uji kompetensi",
            "Uji kompetensi dosen SI", h.id("kps_si"), t("2027-09-30"));
        for (String ref : List.of("lina", "eko")) {
            KueriMutu.BarisMonev b = kueri.monevUntuk(akun(ref), "2027").stream().filter(x -> x.unitId().equals(h.id("si"))).findFirst()
                .orElseThrow();
            assertThat(b.nilai()).isEqualByComparingTo("30");
            assertThat(b.analisis() != null).isEqualTo(ref.equals("lina"));
            assertThat(hakBaca.boleh(akun(ref), "tindak_lanjut:" + analisis)).isEqualTo(ref.equals("lina"));
        }
        UUID rtm = mutu.buatRtm(new LayananMutu.IsianKegiatan(h.id("stmik"), "RTM 2027", t("2027-03-20"), t("2027-03-20"), "Ruang rapat",
            "luring", h.id("fajar"), List.of(h.id("rina")), "dicatat", null), t("2026-09-01"), t("2027-03-19"));
        UUID putusan = mutu.catatPutusan(rtm, "Tambah satu MoU industri", h.id("kabag_aak"), t("2027-12-31"), null);
        assertThat(pembaca(a -> baca.boleh(a, h.id("stmik")), SEMUA)).contains("rina", "budi", "sari", "fajar", "dewi", "wati")
            .doesNotContain("dedi", "agus", "lina", "eko");
        assertThat(pembaca(a -> hakBaca.boleh(a, "tindak_lanjut:" + putusan), "lina", "dedi", "eko")).containsExactly("lina");
    }

    @Test
    void tu60Tu61Ringkasan() {
        capaian();
        Map<String, UUID> t = laporanTi();
        sebagai("fajar");
        UUID survei = mutu.catatSurvei(kegiatanLpm("Survei kepuasan mahasiswa", "2027-04-20"),
            new LayananMutu.IsianSurvei("mahasiswa", "2026/2027", 47, 25));
        sebagai("wati");
        strategi.laporCapaian(new LayananStrategi.IsianCapaian("IND-MOU", h.id("stmik"), "2027", new BigDecimal("1"), null,
            List.of("kegiatan:" + survei), null, null, false));
        KueriRingkasan.Ringkasan r = ringkasan.ringkasan(2027);
        assertThat(r.indikator()).extracting(KueriRingkasan.Indikator::baris)
            .containsExactlyInAnyOrderElementsOf(kueriStrategi.laporan("2027", t("2027-04-15")));
        KueriMutu.Konsolidasi k = kueri.konsolidasi(ami);
        assertThat(r.audit()).singleElement().satisfies(a -> {
            assertThat(a.minor()).isEqualTo(k.perKategori().get("kts_minor"));
            assertThat(a.observasi()).isEqualTo(k.perKategori().get("observasi"));
            assertThat(a.praktikBaik()).isEqualTo(k.perKategori().get("praktik_baik"));
            assertThat(a.perluTindakan()).isEqualTo(k.temuan());
            assertThat(a.ditutup()).isEqualTo(k.ditutup());
        });
        assertThat(r.survei()).singleElement().satisfies(s -> {
            assertThat(s.survei().tingkat()).isEqualByComparingTo("53.19");
            assertThat(s.survei().kurang()).isTrue();
            assertThat(s.aspek()).extracting(KueriStrategi.BarisCapaian::indikatorKode).containsExactly("IND-MOU");
        });
        assertThat(r.indikator()).filteredOn(KueriRingkasan.Indikator::ditahan).extracting(i -> i.baris().indikatorKode())
            .containsExactly("IND-MOU");
        assertThat(r.toString()).doesNotContain("Contoh, M.Kom.", kueri.temuan(t.get("01")).kondisi(), kueri.temuan(t.get("03")).kondisi());
        assertThat(ringkasan.ringkasan(2026).audit()).isEmpty();
        assertThat(ringkasan.ringkasan(2028).survei()).isEmpty();
    }

    // --- Benchmarking and cycle report (QC-61, QC-70)

    @Test
    void tq100Tq101Siklus() {
        Map<String, UUID> t = laporanTi();
        kalenderAkademik(pkmLengkap);
        sebagai("wati");
        UUID bm = kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("lpm"), "benchmarking", "Benchmarking ke kampus contoh",
            t("2027-05-20"), t("2027-05-20"), "Kampus contoh", "luring", null, h.id("fajar"), List.of(), List.of(), null, "dicatat", false));
        KueriSiklus.Siklus s = siklus.siklus("2026/2027");
        assertThat(s.mulai()).isEqualTo(t("2026-09-01"));
        assertThat(s.audit()).singleElement().satisfies(a -> {
            assertThat(a.kode()).isEqualTo("AMI-2027");
            assertThat(a.temuan()).isEqualTo(2);
            assertThat(a.ditutup()).isZero();
        });
        assertThat(s.benchmarking()).singleElement().satisfies(b -> {
            assertThat(b.kegiatanId()).isEqualTo(bm);
            assertThat(b.tindakLanjut()).isZero();
        });
        assertThat(s.tahapKosong()).containsExactly("penetapan", "pelaksanaan", "pengendalian");
        berlakukanVersi(versiStandar, "2027-01-01");
        sebagai("fajar");
        mutu.buatMonev(kegiatanLpm("Monev 2027", "2027-06-10"), "2027");
        mutu.buatRtm(kegiatanLpm("RTM 2027", "2027-07-20"), t("2026-09-01"), t("2027-07-19"));
        KueriSiklus.Siklus lengkap = siklus.siklus("2026/2027");
        assertThat(lengkap.tahapKosong()).isEmpty();
        assertThat(lengkap.standar()).singleElement().satisfies(x -> assertThat(x.kode()).isEqualTo("STANDAR-CONTOH"));
        assertThat(t).isNotEmpty();
        ditolak("periode_kalender_tidak_ada", () -> siklus.siklus("2030/2031"));
    }

    // --- Archive (QC-81)

    @Test
    void tq110AuditArsip() {
        pada("2027-03-01");
        sebagai("fajar");
        UUID a = audit.buatAudit(new LayananAudit.IsianAudit("AMI-2025", "2024/2025", "Audit mutu internal 2025", "STANDAR-CONTOH",
            t("2024-09-01"), t("2025-03-31"), true));
        UUID x = audit.tambahAuditi(a, auditi("ti", "2025-04-15", "B.1"));
        audit.tetapkanAuditor(x, h.id("nina"), "ketua");
        ditolak("audit_arsip_dicatat", () -> audit.ajukan(a));
        audit.catatArsip(a);
        UUID tm = audit.catatTemuan(x, new LayananAudit.IsianTemuan("B.1.1", "kts_minor", "Belum ada MoU", "Tidak dijajaki", "Kerja sama tetap",
            "Jajaki mitra", List.of()));
        audit.finalkanLaporanArsip(x, t("2025-04-30"));
        UUID tl = audit.catatRtl(tm, "Jajaki mitra industri", t("2025-06-19"));
        assertThat(kueri.temuan(tm).statusKonfirmasi()).isEqualTo("diterima");
        assertThat(kueri.temuan(tm).terbuka()).isTrue();
        assertThat(kueriKegiatan.tindakLanjutLewat(t("2027-03-01"))).extracting(KueriKegiatan.TindakLanjut::id).contains(tl);
        assertThat(kueriKegiatan.ringkas(kueri.auditi(x).kegiatanId()).orElseThrow().jenis()).isEqualTo("ami");
        pemeriksa.periksa();
        assertThat(pemberitahuan("dedi", "belum memiliki RTL")).isZero();
    }
}
