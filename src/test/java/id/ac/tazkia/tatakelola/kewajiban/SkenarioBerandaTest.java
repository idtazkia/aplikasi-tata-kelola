package id.ac.tazkia.tatakelola.kewajiban;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.beranda.DaftarTugas;
import id.ac.tazkia.tatakelola.beranda.DaftarTugas.Desakan;
import id.ac.tazkia.tatakelola.beranda.KalenderInstitusi;
import id.ac.tazkia.tatakelola.beranda.KalenderInstitusi.Baris;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import id.ac.tazkia.tatakelola.bersama.SumberAcara.Jenis;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Home page scenarios TB-01 to TB-17 (docs/modules/12-home/test-scenarios.md). */
class SkenarioBerandaTest extends DasarKewajiban {

    @Autowired
    DaftarTugas tugas;
    @Autowired
    KalenderInstitusi kalenderInstitusi;

    private List<DaftarTugas.Butir> tugas(String ref) {
        return tugas.untuk(uji.pengguna(h.id(ref)));
    }

    private List<Baris> pada(String tanggal, UUID unit, Jenis jenis) {
        LocalDate d = t(tanggal);
        return kalenderInstitusi.bulan(YearMonth.from(d), unit, jenis).stream().flatMap(List::stream)
            .filter(x -> x.tanggal().equals(d)).findFirst().orElseThrow().baris();
    }

    private List<Baris> dalamBulan(int bulan) {
        return kalenderInstitusi.tahun(2027, null, null).get(bulan - 1).baris();
    }

    private UUID kegiatanFajar(String judul, String mulai, String selesai) {
        return kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("lpm"), "ami", judul, t(mulai), t(selesai), "Ruang LPM", "luring", null,
            h.id("fajar"), List.of(), List.of(), null, "dicatat", false));
    }

    @Test
    void tb01UrutanDesakan() {
        jalankan("2027-01-11");
        sebagai("wati");
        UUID k = kegiatanFajar("Rapat persiapan audit", "2027-01-11", "2027-01-11");
        kegiatan.catatTindakLanjut(k, "Susun jadwal audit", h.id("kepala_lpm"), t("2027-02-05"));
        kegiatan.catatTindakLanjut(k, "Kirim undangan", h.id("kepala_lpm"), t("2027-01-18"));
        pada("2027-01-18");
        List<DaftarTugas.Butir> d = tugas("fajar");
        assertThat(d).extracting(DaftarTugas.Butir::desakan).isSorted();
        assertThat(d.getFirst().judul()).isEqualTo("Survei kepuasan");
        assertThat(d.getFirst().sisa()).isEqualTo("Terlambat 1 hari");
        assertThat(d).filteredOn(x -> x.desakan() == Desakan.hari_ini).extracting(DaftarTugas.Butir::judul)
            .contains("Tindak lanjut: Kirim undangan");
        assertThat(d).filteredOn(x -> x.judul().equals("Tindak lanjut: Susun jadwal audit")).singleElement()
            .satisfies(x -> assertThat(x.sisa()).isEqualTo("18 hari lagi"));
        pada("2027-02-04");
        assertThat(tugas("fajar")).filteredOn(x -> x.judul().endsWith("Susun jadwal audit")).singleElement()
            .satisfies(x -> assertThat(x.sisa()).isEqualTo("Besok"));
        assertThat(tugas("fajar")).filteredOn(x -> x.desakan() == Desakan.terlambat)
            .extracting(DaftarTugas.Butir::tenggat).isSorted();
    }

    @Test
    void tb02BatasHari() {
        jalankan("2027-01-11");
        sebagai("wati");
        UUID k = kegiatanFajar("Rapat persiapan audit", "2027-01-11", "2027-01-11");
        kegiatan.catatTindakLanjut(k, "Susun jadwal audit", h.id("kepala_lpm"), t("2027-02-11"));
        assertThat(tugas("fajar")).noneMatch(x -> x.judul().endsWith("Susun jadwal audit"));
        pada("2027-01-12");
        assertThat(tugas("fajar")).anyMatch(x -> x.judul().endsWith("Susun jadwal audit"));
        assertThat(tugas("eko")).isEmpty();
        assertThat(tugas.untuk(new Pengguna(db.sql("select id from akun where instalasi").query(UUID.class).single(), null,
            "Akun instalasi", null, java.util.Set.of(), java.util.Set.of()))).isEmpty();
    }

    /** TU-30: each filter shows its kind, and its count is the number of its lines. */
    @Test
    void tu30Saringan() {
        jalankan("2027-01-11");
        sebagai("wati");
        UUID k = kegiatanFajar("Rapat persiapan audit", "2027-01-11", "2027-01-11");
        kegiatan.catatTindakLanjut(k, "Susun jadwal audit", h.id("kepala_lpm"), t("2027-02-05"));
        kegiatan.catatTindakLanjut(k, "Susun laporan audit", h.id("kepala_lpm"), t("2027-08-05"));
        pada("2027-01-18");
        Pengguna fajar = uji.pengguna(h.id("fajar"));
        List<DaftarTugas.Saringan> saringan = tugas.saringan(fajar);
        assertThat(saringan).extracting(DaftarTugas.Saringan::jenis)
            .contains(SumberTugas.Jenis.kewajiban, SumberTugas.Jenis.kegiatan, SumberTugas.Jenis.tindak_lanjut);
        for (DaftarTugas.Saringan s : saringan) {
            assertThat(tugas.untuk(fajar, s.jenis())).hasSize(s.jumlah()).allMatch(b -> b.jenis() == s.jenis());
        }
        assertThat(tugas.untuk(fajar, SumberTugas.Jenis.tindak_lanjut)).extracting(DaftarTugas.Butir::judul)
            .containsExactly("Tindak lanjut: Susun jadwal audit");
        assertThat(tugas.berikutnya(fajar, SumberTugas.Jenis.tindak_lanjut)).extracting(DaftarTugas.Butir::judul)
            .containsExactly("Tindak lanjut: Susun laporan audit");
        assertThat(tugas.saringan(uji.pengguna(h.id("eko")))).isEmpty();
    }

    @Test
    void tb03SatuBaris() {
        jalankan("2027-05-26");
        UUID k = jt("survei", "stmik").kegiatanId();
        pada("2027-06-17");
        assertThat(tugas("fajar")).filteredOn(x -> x.tautan().equals("/kegiatan/" + k)).singleElement()
            .satisfies(x -> assertThat(x.sisa()).isEqualTo("Terlambat 1 hari"));
        laporanPada(k, "2027-06-17", "fajar");
        assertThat(tugas("fajar")).noneMatch(x -> x.tautan().equals("/kegiatan/" + k));
    }

    @Test
    void tb10Tb11BeberapaUnit() {
        jalankan("2027-02-05");
        assertThat(pada("2027-02-22", null, null)).singleElement().satisfies(b -> {
            assertThat(b.judul()).isEqualTo("Pengumpulan RPS dan kontrak kuliah");
            assertThat(b.unit()).isEqualTo("2 unit");
            assertThat(b.status()).isEqualTo("berjalan");
            assertThat(b.tautan()).isEqualTo("/kewajiban/kalender?dari=2027-02-22&sampai=2027-02-22");
        });
        assertThat(pada("2027-02-22", h.id("si"), null)).singleElement()
            .satisfies(b -> assertThat(b.unit()).isEqualTo("Sistem Informasi"));
        laporanPada(jt("rps", "si").kegiatanId(), "2027-02-22", "sari");
        pada("2027-02-23");
        assertThat(pada("2027-02-22", null, null).getFirst().status()).isEqualTo("terlewat");
        assertThat(pada("2027-02-22", h.id("si"), null).getFirst().status()).isEqualTo("terpenuhi");
    }

    @Test
    void tb13Saringan() {
        assertThat(pada("2027-02-17", h.id("si"), null)).extracting(Baris::jenis).containsExactly(Jenis.libur);
        assertThat(pada("2027-02-15", h.id("si"), null)).extracting(Baris::judul).containsExactly("Awal semester genap 2026/2027");
        assertThat(pada("2027-02-17", null, Jenis.kegiatan)).extracting(Baris::jenis).containsExactly(Jenis.libur);
        assertThat(pada("2027-02-15", null, Jenis.kegiatan)).isEmpty();
        assertThat(pada("2027-06-30", h.id("si"), Jenis.kewajiban)).extracting(Baris::judul).containsExactly("Audit mutu internal");
    }

    @Test
    void tb14KegiatanPanjang() {
        sebagai("wati");
        kegiatanFajar("Audit lapangan", "2027-03-01", "2027-03-10");
        kegiatanFajar("Lokakarya", "2027-03-15", "2027-03-17");
        assertThat(pada("2027-03-01", null, Jenis.kegiatan)).extracting(Baris::judul).containsExactly("Audit lapangan (mulai)");
        assertThat(pada("2027-03-05", null, Jenis.kegiatan)).isEmpty();
        assertThat(pada("2027-03-10", null, Jenis.kegiatan)).extracting(Baris::judul).containsExactly("Audit lapangan (selesai)");
        for (String d : List.of("2027-03-15", "2027-03-16", "2027-03-17")) {
            assertThat(pada(d, null, Jenis.kegiatan)).extracting(Baris::judul).containsExactly("Lokakarya");
        }
        assertThat(dalamBulan(3)).extracting(Baris::judul).containsOnlyOnce("Audit lapangan", "Lokakarya");
    }

    @Test
    void tb15KegiatanKewajiban() {
        jalankan("2027-06-01");
        assertThat(pada("2027-06-30", null, null)).filteredOn(b -> b.judul().startsWith("Audit mutu internal")).singleElement()
            .satisfies(b -> assertThat(b.jenis()).isEqualTo(Jenis.kewajiban));
        assertThat(pada("2027-06-30", null, Jenis.kegiatan)).hasSize(1);
    }

    @Test
    void tb12Tb16SetahunDirencanakan() {
        assertThat(db.sql("select count(*) from jatuh_tempo").query(Integer.class).single()).isZero();
        assertThat(kalenderInstitusi.tahun(2027, null, null)).hasSize(12);
        assertThat(dalamBulan(6)).filteredOn(b -> b.judul().equals("Audit mutu internal")).singleElement().satisfies(b -> {
            assertThat(b.mulai()).isEqualTo(t("2027-06-30"));
            assertThat(b.status()).isEqualTo("direncanakan");
            assertThat(b.tautan()).isEqualTo("/kewajiban/v/ami");
        });
        assertThat(dalamBulan(7)).filteredOn(b -> b.judul().equals("Rapat tinjauan manajemen")).singleElement()
            .satisfies(b -> assertThat(b.mulai()).isEqualTo(t("2027-07-30")));
        // The first maintenance, due 10 January, has passed without an occurrence; the daily check creates it.
        jalankan("2027-01-11");
        assertThat(kalenderInstitusi.tahun(2027, null, null)).flatExtracting(KalenderInstitusi.Bulan::baris)
            .filteredOn(b -> b.judul().equals("Pemeliharaan AC")).extracting(Baris::mulai)
            .containsExactly(t("2027-01-10"), t("2027-04-10"), t("2027-07-10"), t("2027-10-10"));
        assertThat(kalenderInstitusi.tahun(2027, null, null)).flatExtracting(KalenderInstitusi.Bulan::baris)
            .filteredOn(b -> b.judul().contains("urvei") && !b.mulai().isBefore(t("2027-06-01"))).extracting(Baris::mulai)
            .containsExactly(t("2027-06-16"), t("2027-07-16"), t("2027-07-30"), t("2027-08-19"));
        assertThat(dalamBulan(2)).filteredOn(b -> b.judul().startsWith("Pengumpulan RPS")).singleElement()
            .satisfies(b -> assertThat(b.unit()).isEqualTo("2 unit"));
    }

    @Test
    void tb17RencanaMenjadiJatuhTempo() {
        jalankan("2027-05-26");
        assertThat(dalamBulan(6)).filteredOn(b -> b.judul().equals("Survei kepuasan")).singleElement()
            .satisfies(b -> assertThat(b.status()).isEqualTo("berjalan"));
        assertThat(dalamBulan(7)).filteredOn(b -> b.judul().equals("Laporan survei kepuasan")).singleElement()
            .satisfies(b -> assertThat(b.mulai()).isEqualTo(t("2027-07-16")));
        laporanPada(jt("survei", "stmik").kegiatanId(), "2027-06-01", "fajar");
        assertThat(dalamBulan(7)).filteredOn(b -> b.judul().equals("Laporan survei kepuasan")).singleElement().satisfies(b -> {
            assertThat(b.mulai()).isEqualTo(t("2027-07-01"));
            assertThat(b.status()).isEqualTo("direncanakan");
        });
    }
}
