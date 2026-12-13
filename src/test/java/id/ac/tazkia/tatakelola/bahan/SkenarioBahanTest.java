package id.ac.tazkia.tatakelola.bahan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.mutu.LayananMutu;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.prodi.LayananProdi;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Interview material (test-scenarios.md, TB-30 to TB-39). Fajar composes. */
class SkenarioBahanTest extends DasarBahan {

    @Autowired
    LayananBahan bahan;
    @Autowired
    KueriBahan kueriBahan;
    @Autowired
    AksesBahan aksesBahan;
    @Autowired
    PemeriksaBahan pemeriksa;
    @Autowired
    Pemberitahuan pemberitahuan;
    @Autowired
    LayananMutu mutu;

    private UUID ti;
    /** Without a PDDikti code. */
    private UUID si;

    @BeforeEach
    void programTi() {
        pada("2027-01-20");
        ti = program("Teknik Informatika", "ti", "2003-06-10");
        si = program("Sistem Informasi", "si", "2023-08-01");
        oleh("wati", () -> prodi.kodePddikti(ti, "00001"));
        sebagai("fajar");
    }

    /** Puts a plan of the sample chain in force without its decree, whose making is tested in Module 8. */
    private void berlaku(String rencana) {
        db.sql("""
                update versi_rencana set status = 'berlaku', berlaku = daterange('2027-01-01', null), disetujui_oleh = ?, disetujui_pada = '2027-01-01'
                where rencana_id = (select id from rencana where kode = ?)""").params(h.id("rina"), rencana).update();
    }

    private UUID program(String nama, String unit, String mulai) {
        return oleh("wati", () -> prodi.catatTerpasang(new LayananProdi.Terpasang("S1", nama, "S.Kom.", "Ilmu Komputer", h.id(unit),
            keputusan.catatEksternal(new LayananKeputusan.Eksternal("Kementerian Contoh", "IZIN/" + unit, t(mulai), t(mulai), t(mulai), null,
                "Izin penyelenggaraan " + nama, null, List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "izin.pdf",
                ("%PDF-1.4\n% " + unit).getBytes(StandardCharsets.US_ASCII))), t(mulai))));
    }

    private static LayananBahan.Kepala kepala(String mulai, String selesai) {
        return new LayananBahan.Kepala("Bahan wawancara", "Asesmen lapangan", t(mulai), t(selesai));
    }

    private UUID mahasiswaTi() {
        return bahan.buat(akreditasiTi, "mahasiswa", ti, List.of(), kepala("2027-01-25", "2027-02-05"));
    }

    private UUID tendik(UUID... unit) {
        UUID b = bahan.buat(akreditasiTi, "tendik", null, List.of(unit), kepala("2027-01-20", "2027-02-05"));
        teks(b, "Asesor berkunjung dua hari.");
        return b;
    }

    private void teks(UUID b, String teks) {
        bahan.tambahButir(b, bahan.tambahBagian(b, "Umum"), "teks", null, null, null, teks);
    }

    private List<IsiBahan.Blok> blok(UUID b) {
        return kueriBahan.isi(kueriBahan.terbit(b).orElseThrow().id()).bagian().stream().flatMap(x -> x.blok().stream()).toList();
    }

    @Test
    void tb30TerbitDenganTanggalDanSumber() {
        berlaku("VMTS-STMIK");
        UUID l = terbitLab("2027-01-10");
        sebagai("fajar");
        UUID b = mahasiswaTi();
        UUID g = bahan.tambahBagian(b, "Sarana");
        bahan.tambahButir(b, g, "lembar", "lembar:" + l, null, null, null);
        UUID g2 = bahan.tambahBagian(b, "Arah institusi");
        bahan.tambahButir(b, g2, "vmts", null, h.id("stmik"), null, null);
        bahan.tambahButir(b, g2, "teks", null, null, null, "Jawab sesuai pengalaman sendiri.");
        assertThat(bahan.terbitkan(b)).isEqualTo(1);
        List<IsiBahan.Blok> isi = blok(b);
        assertThat(isi.getFirst()).isInstanceOfSatisfying(IsiBahan.Fakta.class, f -> {
            assertThat(f.label()).isEqualTo("Jumlah komputer");
            assertThat(f.nilai() + " " + f.satuan()).isEqualTo("40 unit");
            assertThat(f.perTanggal()).isEqualTo(t("2027-01-10"));
            assertThat(f.sumber().nomor()).isNotBlank();
        });
        assertThat(isi).filteredOn(IsiBahan.Paragraf.class::isInstance).extracting(x -> ((IsiBahan.Paragraf) x).teks())
            .anyMatch(x -> x.startsWith("Visi: Menjadi sekolah tinggi")).contains("Misi:", "Jawab sesuai pengalaman sendiri.");
        assertThat(isi).filteredOn(IsiBahan.Daftar.class::isInstance).hasSize(2);
        assertThat(kueriBahan.perubahan(kueriBahan.terbit(b).orElseThrow().id())).isEmpty();
    }

    @Test
    void tb31SemuaPenolakanDalamSatuJawaban() throws IOException {
        byte[] jenisMutu = sumber("/mutu/jenis-kegiatan-mutu.yaml").readAllBytes();
        oleh("wati", () -> jenis.impor(jenisMutu));
        // A sheet resting on a decree that only one person may read.
        UUID terbatas = oleh("wati", () -> keputusan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Contoh", "009/YC", t("2026-10-01"),
            t("2026-10-01"), t("2026-10-01"), null, "Hibah tertutup", null, List.of(new LayananKeputusan.Pembaca("orang", h.id("joko"))),
            "sk.pdf", "%PDF-1.4\n% 009".getBytes(StandardCharsets.US_ASCII))));
        UUID hibah = oleh("tono", () -> {
            UUID x = lembar.mulaiVersi(lembar.tambahTopik(h.id("lab"), "Hibah"), t("2027-01-10"));
            lembar.simpan(x, t("2027-01-10"), isiLab("1", "1"));
            return x;
        });
        oleh("joko", () -> lembar.terbitkan(hibah, "keputusan:" + terbatas));
        UUID draf = drafLab("2027-01-10");
        sebagai("fajar");
        UUID survei = mutu.catatSurvei(new LayananMutu.IsianKegiatan(h.id("lpm"), "Survei mahasiswa", t("2027-01-18"), t("2027-01-18"),
                "Kampus", "luring", h.id("fajar"), List.of(), "dicatat", "Dicatat setelah survei selesai"),
            new LayananMutu.IsianSurvei("mahasiswa", "2026/2027", 100, 20));
        UUID b = mahasiswaTi();
        UUID g = bahan.tambahBagian(b, "Isi");
        bahan.tambahButir(b, g, "lembar", "lembar:" + draf, null, null, null);
        bahan.tambahButir(b, g, "indikator", "IND-SERTIFIKASI", h.id("ti"), "2027", null);
        bahan.tambahButir(b, g, "survei", "kegiatan:" + survei, null, null, null);
        bahan.tambahButir(b, g, "temuan", "temuan:" + UUID.randomUUID(), null, null, null);
        bahan.tambahButir(b, g, "lembar", "lembar:" + hibah, null, null, null);
        assertThatThrownBy(() -> bahan.terbitkan(b)).isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
            assertThat(e.getAturan()).isEqualTo("bahan_belum_dapat_terbit");
            assertThat(e.getMessage()).contains("belum terbit", "belum memiliki nilai", "20%, di bawah batas minimum 60%", "Temuan wajib ditulis ulang",
                "hanya untuk pembaca tertentu");
        });
        assertThat(kueriBahan.terbit(b)).isEmpty();
    }

    @Test
    void tb32KelompokDanProgram() {
        UUID b = bahan.buat(akreditasiSi, "mahasiswa", si, List.of(), kepala("2027-01-25", "2027-02-05"));
        teks(b, "Umum.");
        ditolak("bahan_kode_pddikti", () -> bahan.terbitkan(b));
        ditolak("bahan_program_kelompok", () -> bahan.buat(akreditasiTi, "dosen", null, List.of(), kepala("2027-01-25", "2027-02-05")));
        ditolak("bahan_program_kelompok", () -> bahan.buat(akreditasiTi, "tendik", ti, List.of(), kepala("2027-01-25", "2027-02-05")));
        sebagai("eko");
        ditolak("bukan_penjaminan_mutu", () -> bahan.terbitkan(b));
    }

    @Test
    void tb33Sampai34PerubahanDanPengganti() {
        UUID l = terbitLab("2027-01-10");
        sebagai("fajar");
        UUID b = mahasiswaTi();
        bahan.tambahButir(b, bahan.tambahBagian(b, "Sarana"), "lembar", "lembar:" + l, null, null, null);
        bahan.terbitkan(b);
        List<IsiBahan.Blok> semula = blok(b);
        pemeriksa.periksa();
        assertThat(pesan()).isZero();
        UUID l2 = oleh("tono", () -> {
            UUID x = lembar.mulaiVersi(kueri.lembar(l).topikId(), t("2027-01-20"));
            lembar.simpan(x, t("2027-01-20"), isiLab("45", "30"));
            return x;
        });
        tandatangani(memo(l2));
        pemeriksa.periksa();
        pemeriksa.periksa();
        assertThat(pesan()).isEqualTo(1);
        assertThat(blok(b)).isEqualTo(semula);
        assertThat(kueriBahan.perubahan(kueriBahan.terbit(b).orElseThrow().id()).getFirst().pesan().getFirst()).endsWith("memiliki versi 2.");

        sebagai("fajar");
        bahan.mulaiPengganti(b);
        ditolak("versi_bahan_draf_tunggal", () -> bahan.mulaiPengganti(b));
        assertThat(bahan.terbitkan(b)).isEqualTo(2);
        assertThat(kueriBahan.versi(b)).extracting(KueriBahan.Versi::nomor).containsExactly(2, 1);
    }

    @Test
    void tb33NilaiIndikatorDikoreksi() {
        berlaku("RENSTRA-2027");
        UUID c = oleh("wati", () -> strategi.laporCapaian(new LayananStrategi.IsianCapaian("IND-SERTIFIKASI", h.id("ti"), "2027",
            new BigDecimal("42.5"), null, List.of(), "rekap.pdf",
            "%PDF-1.4\n% rekap".getBytes(StandardCharsets.US_ASCII), false)));
        UUID b = mahasiswaTi();
        bahan.tambahButir(b, bahan.tambahBagian(b, "Dosen"), "indikator", "IND-SERTIFIKASI", h.id("ti"), "2027", null);
        bahan.terbitkan(b);
        UUID v = kueriBahan.terbit(b).orElseThrow().id();
        assertThat(baris(blok(b))).containsExactly("RENSTRA-2027", "2027", "40%", "42,5%");
        assertThat(kueriBahan.perubahan(v)).isEmpty();
        oleh("wati", () -> strategi.koreksiCapaian(c, new BigDecimal("45"), null, "Salah hitung"));
        assertThat(baris(kueriBahan.perubahan(v).getFirst().baru())).endsWith("45%");
        assertThat(baris(blok(b))).endsWith("42,5%");
    }

    private static List<String> baris(List<IsiBahan.Blok> blok) {
        return ((IsiBahan.Tabel) blok.getFirst()).baris().getFirst();
    }

    private long pesan() {
        return pemberitahuan.untuk(h.id("fajar"), 50).stream().filter(x -> x.teks().startsWith("Data pada bahan wawancara")).count();
    }

    @Test
    void tb35Sampai36PeriodeDanPenarikan() {
        UUID b = tendik();
        bahan.terbitkan(b);
        pada("2027-02-05");
        assertThat(kueriBahan.beranda(h.id("eko"))).hasSize(1);
        pada("2027-02-06");
        assertThat(kueriBahan.beranda(h.id("eko"))).isEmpty();
        assertThat(kueriBahan.terbuka(akun("eko"))).isEmpty();
        assertThat(kueriBahan.keperluan(akreditasiTi)).hasSize(1);
        pada("2027-01-21");
        ditolak("bahan_tarik_beralasan", () -> bahan.tarik(b, " "));
        bahan.tarik(b, "Jadwal asesmen berubah");
        assertThat(kueriBahan.beranda(h.id("eko"))).isEmpty();
        ditolak("bahan_ditarik", () -> bahan.mulaiPengganti(b));
    }

    @Test
    void tb37Sampai38Pembaca() {
        UUID staf = tendik();
        bahan.terbitkan(staf);
        UUID mhs = mahasiswaTi();
        teks(mhs, "Umum.");
        assertThat(aksesBahan.boleh(akun("dedi"), mhs)).as("belum terbit").isFalse();
        bahan.terbitkan(mhs);
        assertThat(aksesBahan.boleh(akun("eko"), staf)).isTrue();
        assertThat(aksesBahan.boleh(akun("eko"), mhs)).isFalse();
        assertThat(aksesBahan.boleh(akun("dedi"), mhs)).isTrue();
        assertThat(aksesBahan.boleh(akun("fajar"), mhs)).isTrue();
        assertThat(hakBaca.boleh(akun("eko"), "bahan:" + mhs)).isFalse();
    }

    @Test
    void tb39DibatasiUnit() {
        UUID b = tendik(h.id("lab"));
        bahan.terbitkan(b);
        assertThat(kueriBahan.beranda(h.id("tono"))).hasSize(1);
        assertThat(kueriBahan.beranda(h.id("eko"))).isEmpty();
        assertThat(kueriBahan.terbuka(akun("eko"))).extracting(KueriBahan.Bahan::id).containsExactly(b);
    }
}
