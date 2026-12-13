package id.ac.tazkia.tatakelola.keputusan;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.naskah.LayananPemegang;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananKoreksi;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Sending position holders to Tawqi (docs/modules/04-decrees/test-scenarios.md, TP-01 to TP-15),
 * against the stand-in. The clock stands at 11 January 2027.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
class SkenarioPemegangTest {

    static final byte[] SK_NINA = pdf("sk nina");

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah imporSejarah;
    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananPemegang layanan;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;
    @Autowired
    LayananKoreksi koreksi;
    @Autowired
    LayananAkses akses;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    KueriKeputusan kueri;
    @Autowired
    id.ac.tazkia.tatakelola.naskah.LayananPengajuan pengajuan;

    ImporSejarah.Hasil h;

    @BeforeEach
    void mulai() {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(SkenarioKeputusanTest.sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(SkenarioKeputusanTest.sumber("/register/register-contoh.yaml"));
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        Pelaku.tetapkan(new PersetujuanUji(db, perubahan, persetujuan).akun(h.id("wati")));
        TawqiUji.kosongkan();
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Budi Contoh, M.Kom.", "budi@contoh.invalid", true);
        TawqiUji.posisi("wk2", "Wakil Ketua II", "Sari Contoh, M.Kom.", "sari@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.si", "Koordinator Program Studi SI", "Sari Contoh, M.Kom.", "sari@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.ti", "Koordinator Program Studi TI", "Dedi Contoh, M.Kom.", "dedi@contoh.invalid", true);
        TawqiUji.posisi("lpm", "Kepala LPM", "Fajar Contoh, M.Kom.", "fajar@contoh.invalid", true);
        TawqiUji.posisi("sekprodi.si", "Sekretaris Program Studi SI", "Lina Contoh, S.Kom.", "lina@contoh.invalid", true);
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
        TawqiUji.kosongkan();
    }

    // --- Helpers

    static byte[] pdf(String isi) {
        return ("%PDF-1.4\n% " + isi + "\n").getBytes(StandardCharsets.US_ASCII);
    }

    static LocalDate t(String iso) {
        return LocalDate.parse(iso);
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        SkenarioKeputusanTest.ditolak(aturan, aksi);
    }

    UUID impor(String judul, String tanggal, ItemPerubahan... item) {
        return perubahan.berlakukanLangsung(new Perubahan(null, judul, t(tanggal), "hari", "bukti_lain", "Dokumen uji",
            "impor"), List.of(item));
    }

    LayananPemegang.Baris baris(String jabatan, String orang, String mulai) {
        return layanan.daftar().stream().filter(b -> b.pemegang().jabatanId().equals(h.id(jabatan))
            && b.pemegang().orangId().equals(h.id(orang)) && b.pemegang().mulai().equals(t(mulai)))
            .reduce((a, b) -> b).orElseThrow();
    }

    /** Sari's Plt ends; Nina is Koordinator Program Studi SI from 11 January 2027, her letter recorded. */
    UUID nina() {
        impor("Koordinator SI definitif", "2027-01-11", new ItemPerubahan.Akhiri(h.id("kps_si"), h.id("sari")),
            new ItemPerubahan.Angkat(h.id("kps_si"), h.id("nina"), "definitif", t("2031-01-31")));
        UUID id = baris("kps_si", "nina", "2027-01-11").pemegang().id();
        layanan.catatDokumen(id, "010/SK/UJI/I/2027", t("2027-01-08"), "sk.pdf", SK_NINA);
        return id;
    }

    UUID ninaTerkirim() {
        UUID id = nina();
        layanan.konfirmasiSurel(id);
        assertThat(layanan.kirimSekarang()).isEqualTo(new LayananPemegang.Hasil(1, 0, null));
        return id;
    }

    /** The Ketua is absent, Budi is the Plh. */
    UUID plh(String mulai, String sampai) {
        impor("Plh Ketua", mulai, new ItemPerubahan.CatatKetidakhadiran(h.id("ketua"), h.id("rina"), t(sampai)),
            new ItemPerubahan.Angkat(h.id("ketua"), h.id("budi"), "plh", t(sampai)));
        return baris("ketua", "budi", mulai).pemegang().id();
    }

    void lengkapi(UUID id, String nomor, byte[] surat) {
        layanan.catatDokumen(id, nomor, t("2027-01-10"), "surat.pdf", surat);
        layanan.konfirmasiSurel(id);
    }

    List<String> pemberitahuanWati(String potongan) {
        return db.sql("select teks from pemberitahuan where orang_id = ? and teks like ?")
            .params(h.id("wati"), "%" + potongan + "%").query(String.class).list();
    }

    long panggilan(String awalan) {
        return TawqiUji.panggilan().stream().filter(p -> p.startsWith(awalan)).count();
    }

    // --- Scenarios

    @Test
    void tp01SurelBelumDikonfirmasi() {
        nina();
        layanan.berkala();
        layanan.berkala();
        assertThat(TawqiUji.pemegang()).isEmpty();
        LayananPemegang.Baris b = baris("kps_si", "nina", "2027-01-11");
        assertThat(b.keadaan()).isEqualTo("belum_lengkap");
        assertThat(b.uraian()).containsExactly("email nina@contoh.invalid pada dokumen belum dikonfirmasi");
        assertThat(pemberitahuanWati("Nina Contoh")).singleElement().asString().contains("belum dikonfirmasi");
    }

    @Test
    void tp02Terkirim() {
        UUID id = nina();
        layanan.konfirmasiSurel(id);
        layanan.berkala();
        layanan.berkala();
        assertThat(TawqiUji.pemegang()).singleElement().satisfies(p -> {
            assertThat(p.teks("position")).isEqualTo("kaprodi.si");
            assertThat(p.teks("email")).isEqualTo("nina@contoh.invalid");
            assertThat(p.teks("displayName")).isEqualTo("Nina Contoh, S.Kom.");
            assertThat(p.nip).isEqualTo("T-0012");
            assertThat(p.nidn).isNull();
            assertThat(p.teks("skNumber")).isEqualTo("010/SK/UJI/I/2027");
            assertThat(p.teks("skDate")).isEqualTo("2027-01-08");
            assertThat(p.teks("termStart")).isEqualTo("2027-01-11");
            assertThat(p.teks("termEnd")).isEqualTo("2031-01-31");
            assertThat(p.plh()).isFalse();
            assertThat(p.sk).isEqualTo(SK_NINA);
        });
        assertThat(panggilan("POST /api/v1/admin/appointments")).isEqualTo(1);
        LayananPemegang.Baris b = baris("kps_si", "nina", "2027-01-11");
        assertThat(b.keadaan()).isEqualTo("terkirim");
        assertThat(b.pemegang().tawqiId()).hasToString(TawqiUji.pemegang().getFirst().id);
        ditolak("pengangkatan_terkirim", () -> layanan.konfirmasiSurel(id));
        assertThat(db.sql("select kapasitas from jejak where aksi = 'angkat_tawqi'").query(String.class).list())
            .containsExactly("tawqi");
    }

    /** TP-02 with a decree issued here: its number, date, and signed file, without a letter. */
    @Test
    void tp02KeputusanSebagaiDokumen() {
        impor("Rute pengangkatan", "2027-01-01", new ItemPerubahan.TetapkanRute(List.of("angkat", "akhiri"), h.id("kps_si"),
            h.id("wk2"), null, h.id("ketua")));
        UUID k = keputusan.buatDraf(new LayananKeputusan.Draf("KET", "KP", "Pengangkatan Koordinator", "Kota Contoh",
            t("2027-01-15"), null));
        keputusan.simpanDiktum(k, List.of("Mengangkat Nina Contoh (nina@contoh.invalid) sebagai Koordinator."));
        keputusan.tambahPembaca(k, new LayananKeputusan.Pembaca("semua_pegawai", null));
        UUID p = perubahan.buatDraf(new Perubahan(null, "Pengangkatan Koordinator", t("2027-01-15"), "hari", "sk",
            "Keputusan yang sedang disusun", "persetujuan"));
        perubahan.tambahItem(p, new ItemPerubahan.Akhiri(h.id("kps_si"), h.id("sari")));
        perubahan.tambahItem(p, new ItemPerubahan.Angkat(h.id("kps_si"), h.id("nina"), "definitif", t("2031-01-31")));
        keputusan.tautkanPerubahan(k, p);
        persetujuan.ajukan(p);
        UUID sari = new PersetujuanUji(db, perubahan, persetujuan).akun(h.id("sari"));
        Pelaku.sebagai(sari, () -> {
            persetujuan.putuskan(p, "setuju", null, null, new id.ac.tazkia.tatakelola.bersama.Pengguna(sari, h.id("sari"),
                "Sari Contoh", "sari@contoh.invalid", java.util.Set.of(), java.util.Set.of()));
            return null;
        });
        assertThat(keputusan.ajukan(k, "Uji tanpa telaah").terkirim()).isTrue();
        TawqiUji.tandatangani(TawqiUji.satuDokumen());
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 10, 0));
        pengajuan.periksaTertunda();
        assertThat(keputusan.baris(k).status()).isEqualTo("ditetapkan");

        LayananPemegang.Pemegang n = baris("kps_si", "nina", "2027-01-15").pemegang();
        assertThat(n.berSk()).isTrue();
        ditolak("pengangkatan_ber_sk", () -> layanan.catatDokumen(n.id(), "1", t("2027-01-10"), "x.pdf", SK_NINA));
        layanan.konfirmasiSurel(n.id());
        layanan.kirimSekarang();
        assertThat(TawqiUji.pemegang()).singleElement().satisfies(x -> {
            assertThat(x.teks("skNumber")).isEqualTo(keputusan.baris(k).nomorTeks());
            assertThat(x.teks("skDate")).isEqualTo("2027-01-11");
            assertThat(x.sk).isEqualTo(TawqiUji.satuDokumen().ditandatangani);
        });
    }

    @Test
    void tp03TanpaDokumenDanHariTerakhir() {
        LayananPemegang.Baris b = layanan.daftar().stream().filter(x -> x.pemegang().status().equals("plt")).findFirst().orElseThrow();
        assertThat(b.pemegang().nama()).startsWith("Sari Contoh");
        assertThat(b.keadaan()).isEqualTo("belum_lengkap");
        assertThat(b.uraian()).containsExactly("dokumen pengangkatan belum ada", "hari terakhir masa jabatan belum ditetapkan");
        ditolak("pengangkatan_tanpa_dokumen", () -> layanan.konfirmasiSurel(b.pemegang().id()));
        ditolak("pengangkatan_tanpa_dokumen", () -> layanan.dokumen(b.pemegang().id()));
        ditolak("pengangkatan_wajib_isi", () -> layanan.catatDokumen(b.pemegang().id(), " ", null, "x.pdf", SK_NINA));
        ditolak("berkas_bukan_pdf", () -> layanan.catatDokumen(b.pemegang().id(), "1", t("2027-01-10"), "x.txt",
            "teks".getBytes(StandardCharsets.US_ASCII)));
        ditolak("pemegang_tawqi_tidak_ada", () -> layanan.konfirmasiSurel(UUID.randomUUID()));
    }

    @Test
    void tp04Plh() {
        UUID id = plh("2027-01-11", "2027-01-20");
        assertThat(baris("ketua", "budi", "2027-01-11").uraian()).containsExactly("dokumen pengangkatan belum ada");
        lengkapi(id, "001/ST/UJI/2027", pdf("surat plh"));
        assertThat(layanan.dokumen(id)).isEqualTo(pdf("surat plh"));
        layanan.kirimSekarang();
        assertThat(TawqiUji.pemegang()).singleElement().satisfies(p -> {
            assertThat(p.plh()).isTrue();
            assertThat(p.teks("position")).isEqualTo("ketua");
            assertThat(p.teks("termEnd")).isEqualTo("2027-01-20");
        });
    }

    @Test
    void tp05PlhSatuHari() {
        UUID id = plh("2027-01-11", "2027-01-11");
        lengkapi(id, "001/ST/UJI/2027", pdf("surat plh"));
        layanan.kirimSekarang();
        assertThat(baris("ketua", "budi", "2027-01-11").uraian()).containsExactly("masa jabatan satu hari tidak diterima Tawqi");
        assertThat(TawqiUji.pemegang()).isEmpty();
    }

    @Test
    void tp06PenggantiMenunggu() {
        ninaTerkirim();
        JamUji.pada(LocalDateTime.of(2027, 2, 1, 9, 0));
        impor("Pergantian Koordinator SI", "2027-03-01", new ItemPerubahan.Akhiri(h.id("kps_si"), h.id("nina")),
            new ItemPerubahan.Angkat(h.id("kps_si"), h.id("eko"), "definitif", t("2031-02-28")));
        lengkapi(baris("kps_si", "eko", "2027-03-01").pemegang().id(), "011/SK/UJI/II/2027", pdf("sk eko"));
        layanan.kirimSekarang();
        LayananPemegang.Baris eko = baris("kps_si", "eko", "2027-03-01");
        assertThat(eko.keadaan()).isEqualTo("menunggu");
        assertThat(eko.uraian().getFirst()).contains("Nina Contoh", "31 Januari 2031");
        assertThat(TawqiUji.pemegang()).singleElement().satisfies(p -> assertThat(p.status).isNotEqualTo("ENDED"));

        JamUji.pada(LocalDateTime.of(2027, 3, 1, 0, 5));
        assertThat(baris("kps_si", "nina", "2027-01-11").keadaan()).isEqualTo("akan_diakhiri");
        assertThat(layanan.kirimSekarang()).isEqualTo(new LayananPemegang.Hasil(2, 0, null));
        assertThat(TawqiUji.pemegang()).hasSize(2);
        assertThat(TawqiUji.pemegang().getFirst().status).isEqualTo("ENDED");
        assertThat(TawqiUji.pemegang().getFirst().alasanAkhir).isEqualTo("Pergantian Koordinator SI (Dokumen uji)");
        assertThat(TawqiUji.pemegang().getLast().teks("email")).isEqualTo("eko@contoh.invalid");
        assertThat(layanan.kirimSekarang()).isEqualTo(new LayananPemegang.Hasil(0, 0, null));
    }

    /** TP-06 when Tawqi's admin ended the predecessor first: the refusal of the end is not an error. */
    @Test
    void tp06SudahDiakhiriDiTawqi() {
        ninaTerkirim();
        impor("Nina berhenti", "2027-02-01", new ItemPerubahan.Akhiri(h.id("kps_si"), h.id("nina")));
        TawqiUji.akhiriDarurat(TawqiUji.pemegang().getFirst(), "Permintaan mendesak");
        JamUji.pada(LocalDateTime.of(2027, 2, 1, 9, 0));
        assertThat(layanan.kirimSekarang()).isEqualTo(new LayananPemegang.Hasil(1, 0, null));
        assertThat(layanan.daftar()).noneMatch(b -> b.pemegang().orangId().equals(h.id("nina")));
    }

    @Test
    void tp07DitolakTawqi() {
        ninaTerkirim();
        UUID id = plh("2027-01-11", "2027-01-20");
        TawqiUji.hapusPosisi("ketua");
        lengkapi(id, "001/ST/UJI/2027", pdf("surat plh"));
        assertThat(layanan.kirimSekarang()).isEqualTo(new LayananPemegang.Hasil(0, 1, null));
        LayananPemegang.Baris b = baris("ketua", "budi", "2027-01-11");
        assertThat(b.keadaan()).isEqualTo("ditolak");
        assertThat(b.uraian().getFirst()).contains("Unknown position ketua");
        layanan.berkala();
        layanan.berkala();
        assertThat(panggilan("POST /api/v1/admin/appointments")).isEqualTo(2);
        assertThat(pemberitahuanWati("Plh. Ketua")).singleElement().asString().contains("Unknown position");

        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        lengkapi(id, "001/ST/UJI/2027", pdf("surat plh, diperbaiki"));
        assertThat(layanan.kirimSekarang()).isEqualTo(new LayananPemegang.Hasil(1, 0, null));
        assertThat(baris("ketua", "budi", "2027-01-11").keadaan()).isEqualTo("terkirim");
    }

    @Test
    void tp08Dan09TawqiGagal() {
        UUID id = nina();
        layanan.konfirmasiSurel(id);
        for (int status : List.of(503, 401)) {
            TawqiUji.gagalkanAdmin(status);
            LayananPemegang.Hasil hasil = layanan.kirimSekarang();
            assertThat(hasil.galat()).contains(String.valueOf(status));
            assertThat(hasil.ditolak()).isZero();
            assertThat(baris("kps_si", "nina", "2027-01-11").keadaan()).isEqualTo("siap");
        }
        TawqiUji.gagalkanAdmin(0);
        assertThat(layanan.kirimSekarang().terkirim()).isEqualTo(1);
    }

    @Test
    void tp10KoreksiNip() {
        String nidn = "%010d".formatted(1);  // invented: the column takes ten digits
        ninaTerkirim();
        koreksi.koreksi("orang", h.id("nina"), "nip", "T-0099", "Salah ketik");
        koreksi.koreksi("orang", h.id("nina"), "nidn", nidn, "NIDN terbit");
        assertThat(baris("kps_si", "nina", "2027-01-11").keadaan()).isEqualTo("koreksi");
        layanan.kirimSekarang();
        TawqiUji.Pemegang p = TawqiUji.pemegang().getFirst();
        assertThat(p.nip).isEqualTo("T-0099");
        assertThat(p.nidn).isEqualTo(nidn);
        assertThat(p.alasanKoreksi).isNotBlank();
        assertThat(baris("kps_si", "nina", "2027-01-11").keadaan()).isEqualTo("terkirim");
    }

    @Test
    void tp11SuratYangSama() {
        lengkapi(plh("2027-01-11", "2027-01-20"), "001/ST/UJI/2027", pdf("surat plh"));
        layanan.kirimSekarang();
        lengkapi(plh("2027-02-01", "2027-02-10"), "001/ST/UJI/2027", pdf("surat plh"));
        assertThat(layanan.kirimSekarang()).isEqualTo(new LayananPemegang.Hasil(0, 1, null));
        assertThat(baris("ketua", "budi", "2027-02-01").uraian().getFirst()).contains("sudah digunakan", "20 Januari 2027");
        assertThat(TawqiUji.pemegang()).hasSize(1);
    }

    @Test
    void tp12DiakhiriDarurat() {
        UUID id = ninaTerkirim();
        ditolak("pemegang_masih_di_tawqi", () -> layanan.kirimUlang(id));
        TawqiUji.akhiriDarurat(TawqiUji.pemegang().getFirst(), "Ponsel hilang");
        assertThat(layanan.perubahanDarurat()).singleElement().satisfies(d -> {
            assertThat(d.change()).isEqualTo("end");
            assertThat(d.reason()).isEqualTo("Ponsel hilang");
        });
        layanan.kirimSekarang();
        assertThat(TawqiUji.pemegang()).hasSize(1);
        assertThat(layanan.kirimUlang(id)).isEqualTo(new LayananPemegang.Hasil(1, 0, null));
        assertThat(TawqiUji.pemegang()).extracting(p -> p.status).containsExactly("ENDED", "PENDING_ACTIVATION");
    }

    @Test
    void tp14PemeriksaanSaatKetuaTidakHadir() {
        plh("2027-01-11", "2027-01-20");
        TawqiUji.plh("ketua", "Budi Contoh, M.Kom.", "budi@contoh.invalid", true);
        assertThat(kueri.rekonsiliasi()).isEmpty();
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        TawqiUji.hapusPlh("ketua");
        assertThat(kueri.rekonsiliasi()).extracting(KueriKeputusan.Selisih::kasus, KueriKeputusan.Selisih::jabatan)
            .containsExactly(Tuple.tuple("belum_diangkat", "Plh. Ketua"));
    }

    @Test
    void tp15KodeTawqi() {
        impor("Kode Tawqi Ketua Senat", "2027-01-11", new ItemPerubahan.TetapkanKodeTawqi(h.id("ketua_senat"), "senat"));
        assertThat(db.sql("select kode_tawqi from jabatan where id = ?").param(h.id("ketua_senat")).query(String.class).single())
            .isEqualTo("senat");
        assertThat(layanan.daftar()).anyMatch(b -> b.pemegang().kode().equals("senat"));
        ditolak("jabatan_kode_tawqi_unik", () -> impor("Kode ganda", "2027-01-11",
            new ItemPerubahan.TetapkanKodeTawqi(h.id("ketua_senat"), "wk1")));
        ninaTerkirim();
        ditolak("kode_tawqi_terpakai", () -> impor("Ganti kode", "2027-01-11",
            new ItemPerubahan.TetapkanKodeTawqi(h.id("kps_si"), "kaprodi.sisfo")));
    }
}
