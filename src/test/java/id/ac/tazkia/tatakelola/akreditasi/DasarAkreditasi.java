package id.ac.tazkia.tatakelola.akreditasi;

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
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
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
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.ObjectMapper;

/** Setup and helpers shared by the Module 10 service and API tests (test-scenarios.md, starting point). */
@Import(TestcontainersConfig.class)
abstract class DasarAkreditasi {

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
    LayananProdi prodi;
    @Autowired
    LayananInstrumen instrumen;
    @Autowired
    LayananAkreditasi akreditasi;
    @Autowired
    LayananPaket paket;
    @Autowired
    KueriAkreditasi kueri;
    @Autowired
    ObjectMapper json;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;
    UUID contoh;
    UUID gelombang;
    UUID ti;
    UUID si;

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        for (String f : List.of("/kegiatan/jenis-kegiatan.yaml", "/strategi/jenis-kegiatan-strategi.yaml")) {
            jenis.impor(sumber(f).readAllBytes());
        }
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        perubahan.berlakukanLangsung(new Perubahan(null, "Fungsi perencanaan dan kepala unit", t("2027-01-01"), "hari", "sk", "SOTK", "impor"),
            List.of(new ItemPerubahan.TugaskanFungsi("perencanaan", h.id("stmik"), null, h.id("wk1"), null),
                new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        pada("2027-03-01");
        new RantaiUji(strategi, kueriStrategi, h, this::akun).muat("/strategi/rantai-contoh.yaml", t("2027-01-01"));
        DataUji.pasangPelaku(db);
        prodi.tambahLembaga("lam_contoh", "LAM Informatika Contoh", t("2003-01-01"));
        prodi.tambahLembaga("ban_contoh", "Badan Akreditasi Contoh", t("2003-01-01"));
        sebagai("fajar");
        contoh = instrumen.muat(sumber("/akreditasi/instrumen-contoh.yaml").readAllBytes());
        gelombang = akreditasi.bukaGelombang("CONTOH-2027-1", contoh, t("2026-09-01"), t("2027-08-31"), Map.of("2.a", "2027"));
        ti = akreditasi.tambahPengajuan(gelombang, h.id("ti"));
        si = akreditasi.tambahPengajuan(gelombang, h.id("si"));
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
    }

    @Autowired
    id.ac.tazkia.tatakelola.beranda.DaftarTugas beranda;

    /** What the person's home page lists (Module 12, TB-20 to TB-25). */
    List<String> tugasBeranda(String ref, Peran... peran) {
        return beranda.untuk(uji.pengguna(h.id(ref), peran)).stream().map(x -> x.judul() + " | " + x.sisa()).toList();
    }

    // --- Helpers

    static InputStream sumber(String jalur) {
        InputStream in = DasarAkreditasi.class.getResourceAsStream(jalur);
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

    static byte[] pdf(String isi) {
        return ("%PDF-1.4\n% " + isi + "\n").getBytes(StandardCharsets.US_ASCII);
    }

    UUID akun(String ref) {
        return uji.akun(h.id(ref));
    }

    void sebagai(String ref) {
        Pelaku.tetapkan(akun(ref));
    }

    /** Runs as another person and returns to the one before. */
    <T> T oleh(String ref, java.util.function.Supplier<T> aksi) {
        UUID semula = Pelaku.wajib();
        sebagai(ref);
        try {
            return aksi.get();
        } finally {
            Pelaku.tetapkan(semula);
        }
    }

    UUID isian(UUID pengajuan, int nomor) {
        return satu(pengajuan, nomor).id();
    }

    KueriAkreditasi.Isian satu(UUID pengajuan, int nomor) {
        return kueri.kesiapan(pengajuan).stream().filter(i -> i.butir().nomor() == nomor).findFirst().orElseThrow();
    }

    String status(UUID pengajuan, int nomor) {
        return satu(pengajuan, nomor).status();
    }

    /** An external decree readable by every employee. */
    UUID sk(String nomor, String tentang, String sampai) {
        return oleh("wati", () -> keputusan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Contoh", nomor, t("2026-10-01"),
            t("2026-10-01"), t("2026-10-01"), sampai == null ? null : t(sampai), tentang, null,
            List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "sk.pdf", pdf(nomor))));
    }

    UUID pkm(String unit, String judul) {
        return oleh("wati", () -> kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id(unit), "pkm", judul, t("2027-03-01"), t("2027-03-01"),
            "Balai desa", "luring", null, h.id("dedi"), List.of(), List.of(), null, "dicatat", false)));
    }

    UUID laporan(UUID k, String isi, UUID menggantikan) {
        return oleh("wati", () -> kegiatan.lampirkanBerkas(k, "laporan", new LayananKegiatan.Berkas("laporan.pdf", "application/pdf", pdf(isi)),
            true, new LayananKegiatan.Isi(t("2027-03-01"), null, "Penyusun Contoh", "Laporan " + isi), menggantikan));
    }

    void sertifikasi(String unit, String nilai) {
        oleh("wati", () -> strategi.laporCapaian(new LayananStrategi.IsianCapaian("IND-SERTIFIKASI", h.id(unit), "2027",
            new BigDecimal(nilai), null, List.of(), "rekap.pdf", pdf("rekap " + unit), false)));
    }

    String naskah(String... ganti) throws IOException {
        String s = new String(sumber("/akreditasi/instrumen-contoh.yaml").readAllBytes(), StandardCharsets.UTF_8)
            .replace("versi: \"1.0\"", "versi: \"2.0\"");
        for (int i = 0; i < ganti.length; i += 2) {
            assertThat(s).contains(ganti[i]);
            s = s.replace(ganti[i], ganti[i + 1]);
        }
        return s;
    }

    UUID asesmen() {
        return oleh("wati", () -> kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("lpm"), "pkm", "Asesmen lapangan TI", t("2027-03-20"),
            t("2027-03-20"), "Kampus", "luring", null, h.id("fajar"), List.of(), List.of(), null, "dicatat", false)));
    }

    UUID keputusanLembaga(String unit, String lembaga, String nomor) {
        UUID k = sk(nomor, "Akreditasi " + unit, null);
        return oleh("wati", () -> prodi.catatAkreditasi(new LayananProdi.Akreditasi(h.id(unit), lembaga, nomor, "Baik", t("2027-02-01"),
            t("2029-01-31"), k, null)));
    }
}
