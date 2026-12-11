package id.ac.tazkia.tatakelola.organisasi;

import static id.ac.tazkia.tatakelola.organisasi.SejarahContoh.t;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.util.List;
import java.util.UUID;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Bodies and functions, TS-52 to TS-61 (docs/modules/01-organization/test-scenarios.md), on the
 * fabricated history: the Senate as a body, quality assurance carried by the LPM from 1 Jan 2027.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
class SkenarioBadanTest {

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah impor;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;
    @Autowired
    KueriOrganisasi kueri;
    @Autowired
    PembawaFungsi pembawa;
    @Autowired
    LayananAkses akses;

    ImporSejarah.Hasil h;

    @BeforeEach
    void sejarah() {
        SejarahContoh.kosongkan(db);
        h = SejarahContoh.impor(impor);
    }

    @AfterEach
    void kosongkan() {
        SejarahContoh.kosongkan(db);
    }

    UUID berlakukan(String judul, String tanggal, ItemPerubahan... item) {
        return perubahan.berlakukanLangsung(new Perubahan(null, judul, t(tanggal), "hari", "sk", "SK uji", "impor"),
            List.of(item));
    }

    static void ditolak(String aturan, org.assertj.core.api.ThrowableAssert.ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    UUID senat() {
        return kueri.badan(t("2027-01-11")).stream().filter(b -> b.kode().equals("SENAT")).findFirst().orElseThrow().id();
    }

    List<String> pembawaNama(String unit, String tanggal) {
        return pembawa.pembawa("penjaminan_mutu", h.id(unit), t(tanggal)).stream()
            .map(o -> kueri.orang(o).orElseThrow().nama()).sorted().toList();
    }

    /** TS-56: a task force from 1 Feb to 30 Jun 2027. */
    UUID tim() {
        UUID tim = timTerbuka();
        berlakukan("Tim Penyusun SPMI selesai", "2027-07-01", new ItemPerubahan.BubarkanBadan(tim));
        return tim;
    }

    UUID timTerbuka() {
        UUID tim = Uuid7.baru();
        berlakukan("Tim Penyusun SPMI", "2027-02-01",
            new ItemPerubahan.BentukBadan(tim, "tim", "TIM-SPMI", "Tim Penyusun SPMI", h.id("stmik"), true, false, null, List.of()),
            new ItemPerubahan.TetapkanAnggota(tim, "ketua", null, h.id("eko")),
            new ItemPerubahan.TetapkanAnggota(tim, "anggota", null, h.id("tono")),
            new ItemPerubahan.TetapkanAnggota(tim, "anggota", null, h.id("wati")));
        return tim;
    }

    @Test
    void ts52AnggotaSenat() {
        assertThat(kueri.anggota(senat(), t("2027-01-11")))
            .extracting(KueriOrganisasi.Anggota::nama, KueriOrganisasi.Anggota::peran, KueriOrganisasi.Anggota::jabatan)
            .containsExactlyInAnyOrder(
                Tuple.tuple("Gita Contoh", "ketua", "Ketua Senat"),
                Tuple.tuple("Dedi Contoh", "sekretaris", null),
                Tuple.tuple("Rina Contoh", "anggota", "Ketua"),
                Tuple.tuple("Budi Contoh", "anggota", kueri.namaPada(h.id("wk1"), t("2027-01-11")).orElseThrow()),
                Tuple.tuple("Sari Contoh", "anggota", kueri.namaPada(h.id("wk2"), t("2027-01-11")).orElseThrow()),
                Tuple.tuple("Sari Contoh", "anggota", "Koordinator Program Studi Sistem Informasi"),
                Tuple.tuple("Dedi Contoh", "anggota", "Koordinator Program Studi Teknik Informatika"),
                Tuple.tuple("Agus Contoh", "anggota", null),
                Tuple.tuple("Nina Contoh", "anggota", null));
    }

    @Test
    void ts53AnggotaKarenaJabatanMengikutiPemegang() {
        berlakukan("Wakil Ketua I baru", "2027-03-01",
            new ItemPerubahan.Akhiri(h.id("wk1"), h.id("budi")),
            new ItemPerubahan.Angkat(h.id("wk1"), h.id("eko"), "definitif", null));
        assertThat(kueri.anggota(senat(), t("2027-02-28"))).extracting(KueriOrganisasi.Anggota::nama).contains("Budi Contoh");
        assertThat(kueri.anggota(senat(), t("2027-03-01"))).extracting(KueriOrganisasi.Anggota::nama)
            .contains("Eko Contoh").doesNotContain("Budi Contoh");
    }

    @Test
    void ts54AturanSenat() {
        UUID senat = senat();
        ditolak("badan_peran_terlarang", () -> berlakukan("Sekretaris Senat baru", "2027-02-01",
            new ItemPerubahan.AkhiriAnggota(senat, null, h.id("dedi")),
            new ItemPerubahan.TetapkanAnggota(senat, "sekretaris", null, h.id("rina"))));
        ditolak("badan_sekretaris_wajib", () -> berlakukan("Sekretaris Senat berhenti", "2027-02-01",
            new ItemPerubahan.AkhiriAnggota(senat, null, h.id("dedi"))));
        assertThat(kueri.anggota(senat, t("2027-02-01"))).extracting(KueriOrganisasi.Anggota::peran).contains("sekretaris");
    }

    @Test
    void ts55DewanPenyantun() {
        UUID dp = Uuid7.baru();
        List<ItemPerubahan> empat = List.of(
            new ItemPerubahan.BentukBadan(dp, "dewan_penyantun", "DP", "Dewan Penyantun", h.id("stmik"), true, false, 5, List.of()),
            new ItemPerubahan.TetapkanAnggota(dp, "ketua", null, h.id("yudi")),
            new ItemPerubahan.TetapkanAnggota(dp, "anggota", null, h.id("hadi")),
            new ItemPerubahan.TetapkanAnggota(dp, "anggota", null, h.id("maya")),
            new ItemPerubahan.TetapkanAnggota(dp, "anggota", null, h.id("agus")));
        ditolak("badan_anggota_minimum", () -> berlakukan("Dewan Penyantun", "2027-02-01", empat.toArray(ItemPerubahan[]::new)));
        List<ItemPerubahan> lima = new java.util.ArrayList<>(empat);
        lima.add(new ItemPerubahan.TetapkanAnggota(dp, "anggota", null, h.id("nina")));
        berlakukan("Dewan Penyantun", "2027-02-01", lima.toArray(ItemPerubahan[]::new));
        assertThat(kueri.anggota(dp, t("2027-02-01"))).hasSize(5)
            .extracting(KueriOrganisasi.Anggota::nama).contains("Yudi Contoh", "Hadi Contoh");
    }

    @Test
    void ts56Tim() {
        UUID tim = tim();
        assertThat(kueri.badan(t("2027-03-01"))).extracting(KueriOrganisasi.Badan::kode).contains("TIM-SPMI");
        assertThat(kueri.anggota(tim, t("2027-03-01"))).extracting(KueriOrganisasi.Anggota::nama)
            .containsExactlyInAnyOrder("Eko Contoh", "Tono Contoh", "Wati Contoh");
        assertThat(kueri.badan(t("2027-07-01"))).extracting(KueriOrganisasi.Badan::kode).doesNotContain("TIM-SPMI");
    }

    @Test
    void ts57PembawaUnit() {
        assertThat(pembawaNama("si", "2027-01-11")).containsExactly("Dewi Contoh", "Fajar Contoh", "Joko Contoh");
    }

    @Test
    void ts58CakupanTerdekat() {
        berlakukan("Penjaminan mutu SI oleh koordinatornya", "2027-03-01",
            new ItemPerubahan.TugaskanFungsi("penjaminan_mutu", h.id("si"), null, h.id("kps_si"), null));
        assertThat(pembawaNama("si", "2027-03-01")).containsExactly("Sari Contoh");
        assertThat(pembawaNama("ti", "2027-03-01")).containsExactly("Dewi Contoh", "Fajar Contoh", "Joko Contoh");
    }

    @Test
    void ts59PembawaBadan() {
        UUID tim = timTerbuka();
        berlakukan("Penjaminan mutu oleh tim", "2027-02-01",
            new ItemPerubahan.AkhiriFungsi("penjaminan_mutu", h.id("stmik")),
            new ItemPerubahan.TugaskanFungsi("penjaminan_mutu", h.id("stmik"), null, null, tim));
        berlakukan("Tim Penyusun SPMI selesai", "2027-07-01", new ItemPerubahan.BubarkanBadan(tim));
        assertThat(pembawaNama("ti", "2027-03-01")).containsExactly("Eko Contoh", "Tono Contoh", "Wati Contoh");
        assertThat(pembawaNama("ti", "2027-01-31")).containsExactly("Dewi Contoh", "Fajar Contoh", "Joko Contoh");
    }

    @Test
    void ts60TanpaPembawa() {
        akses.beriPeran(h.id("wati"), "admin_organisasi", "Administrator data organisasi uji");
        berlakukan("Penjaminan mutu berakhir", "2027-07-01", new ItemPerubahan.AkhiriFungsi("penjaminan_mutu", h.id("stmik")));
        assertThatThrownBy(() -> pembawa.pembawa("penjaminan_mutu", h.id("ti"), t("2027-07-01")))
            .isInstanceOf(PembawaFungsi.TanpaPembawa.class).hasMessageContaining("Teknik Informatika");
        assertThat(db.sql("select teks from pemberitahuan where orang_id = ?").param(h.id("wati")).query(String.class).list())
            .singleElement().asString().contains("penjaminan mutu").contains("Teknik Informatika");
    }

    @Test
    void ts61SenatSebagaiBadan() {
        assertThat(kueri.struktur(t("2027-01-11"))).extracting(KueriOrganisasi.UnitStruktur::kode).doesNotContain("SENAT");
        assertThat(kueri.anggota(senat(), t("2027-01-11"))).filteredOn(a -> a.peran().equals("ketua"))
            .singleElement().satisfies(a -> {
                assertThat(a.nama()).isEqualTo("Gita Contoh");
                assertThat(a.jabatanId()).isEqualTo(h.id("ketua_senat"));
            });
        UUID id = perubahan.buatDraf(new Perubahan(null, "KPS SI definitif", t("2027-01-01"), "hari", "sk", "SK uji",
            "persetujuan"));
        perubahan.tambahItem(id, new ItemPerubahan.Angkat(h.id("kps_si"), h.id("agus"), "definitif", null));
        assertThat(persetujuan.ruteHariIni(id)).extracting(l -> l.peran() + ":" + l.jabatan())
            .contains("pertimbangan:Ketua Senat");
    }
}
