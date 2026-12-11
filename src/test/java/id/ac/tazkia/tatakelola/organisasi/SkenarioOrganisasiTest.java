package id.ac.tazkia.tatakelola.organisasi;

import static id.ac.tazkia.tatakelola.organisasi.SejarahContoh.t;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.bersama.TanggalBerpresisi;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.Akhiri;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.Angkat;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.BubarkanUnit;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.CatatKetidakhadiran;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.CatatOrang;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.DirikanUnit;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.GantiNamaUnit;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.HapusJabatan;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.PindahJabatan;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.PindahUnit;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.UbahKebijakanPelaksana;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi.FaktaTanpaSk;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi.JabatanOrang;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi.Jabatan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi.Pemegang;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi.Peringatan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi.RiwayatUnit;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi.UnitStruktur;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The scenarios of docs/modules/01-organization/test-scenarios.md, against the services. Each
 * test is named after its scenario and starts from the imported fabricated history. Change sets on
 * the approval route go through their steps ({@link PersetujuanUji}); the approval scenarios
 * (TS-45 to TS-51) are in SkenarioPersetujuanTest.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
class SkenarioOrganisasiTest {

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah impor;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananKoreksi koreksi;
    @Autowired
    KueriOrganisasi kueri;
    @Autowired
    JenisUnitRepository jenisUnit;
    @Autowired
    LayananPersetujuan persetujuan;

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

    UUID id(String ref) {
        return h.id(ref);
    }

    static Perubahan cs(String judul, String tanggal) {
        return new Perubahan(null, judul, t(tanggal), "hari", "sk", "SK uji", "persetujuan");
    }

    UUID berlakukan(String judul, String tanggal, ItemPerubahan... item) {
        return new PersetujuanUji(db, perubahan, persetujuan).berlakukan(cs(judul, tanggal), List.of(item));
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    String namaUnit(String ref, String tanggal) {
        return kueri.namaUnitPada(id(ref), t(tanggal)).orElseThrow().nama();
    }

    List<String> kodeStruktur(String tanggal) {
        return kueri.struktur(t(tanggal)).stream().map(UnitStruktur::kode).toList();
    }

    UnitStruktur unitPada(String ref, String tanggal) {
        return kueri.struktur(t(tanggal)).stream().filter(u -> u.unitId().equals(id(ref))).findFirst().orElseThrow();
    }

    UUID berjudul(String judul) {
        return db.sql("select id from perubahan where judul = ?").param(judul).query(UUID.class).single();
    }

    int jumlahPerubahan() {
        return db.sql("select count(*) from perubahan").query(Integer.class).single();
    }

    @Nested
    class Impor {

        @Test
        void ts01SejarahDiimporPadaRuteImpor() {
            assertThat(h.perubahan()).hasSize(19);
            assertThat(db.sql("select distinct rute from perubahan").query(String.class).list()).containsExactly("impor");
            assertThat(db.sql("select distinct status from perubahan").query(String.class).list()).containsExactly("diberlakukan");
            Perubahan sotk = perubahan.baca(berjudul("Struktur Organisasi dan Tata Kerja STMIK Tazkia"));
            assertThat(sotk.judul()).startsWith("Struktur Organisasi");
            assertThat(sotk.presisiTanggal()).isEqualTo("bulan");
            assertThat(sotk.jenisDasar()).isEqualTo("sk");
        }

        @Test
        void ts02DuaYayasanSekaligusMenghentikanImpor() throws IOException {
            SejarahContoh.kosongkan(db);
            String berkas;
            try (var in = SejarahContoh.class.getResourceAsStream(SejarahContoh.BERKAS)) {
                berkas = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            String tanpaPembubaran = berkas.replace("      - {jenis: bubarkan_unit, unit: ybc}\n", "");
            assertThat(tanpaPembubaran).isNotEqualTo(berkas);

            assertThatThrownBy(() -> impor.impor(new ByteArrayInputStream(tanpaPembubaran.getBytes(StandardCharsets.UTF_8))))
                .isInstanceOfSatisfying(ImporSejarah.ImporBerhenti.class, e -> {
                    assertThat(e.getUrutan()).isEqualTo(3);
                    assertThat(e.getJudul()).startsWith("Alih kelola");
                    assertThat(e.getSebab().getAturan()).isEqualTo("unit_akar_tunggal");
                });
            assertThat(jumlahPerubahan()).isEqualTo(2);
            assertThat(kodeStruktur("2023-03-01")).containsExactlyInAnyOrder("YBC", "STMIK-BC", "TI");
        }
    }

    @Nested
    class StrukturPadaTanggal {

        @Test
        void ts03StrukturMasaPendiri() {
            assertThat(kodeStruktur("2010-01-01")).containsExactlyInAnyOrder("YBC", "STMIK-BC", "TI");
            assertThat(unitPada("stmik", "2010-01-01").indukId()).isEqualTo(id("ybc"));
            assertThat(unitPada("ti", "2010-01-01").indukId()).isEqualTo(id("stmik"));
        }

        @Test
        void ts04StrukturSesudahAlihKelola() {
            assertThat(kodeStruktur("2023-06-01")).containsExactlyInAnyOrder("YTC", "STMIK-TZK", "TI");
            assertThat(unitPada("stmik", "2023-06-01").indukId()).isEqualTo(id("ytc"));
        }

        @Test
        void ts05StrukturSesudahSotk() {
            List<UnitStruktur> anak = kueri.struktur(t("2024-03-01")).stream()
                .filter(u -> id("stmik").equals(u.indukId())).toList();
            assertThat(anak).extracting(UnitStruktur::jenis)
                .filteredOn("prodi"::equals).hasSize(2);
            assertThat(anak).extracting(UnitStruktur::jenis)
                .filteredOn("bagian"::equals).hasSize(8);
            assertThat(anak).filteredOn(u -> u.jenis().equals("lembaga"))
                .extracting(UnitStruktur::nama).containsExactly("Lembaga Penjaminan Mutu");
        }

        @Test
        void ts06NamaInstitusiMenurutTanggal() {
            assertThat(namaUnit("stmik", "2023-02-28")).isEqualTo("STMIK Bahari Contoh");
            assertThat(namaUnit("stmik", "2023-03-01")).isEqualTo("STMIK Tazkia");
        }

        @Test
        void ts07RiwayatInstitusi() {
            List<RiwayatUnit> riwayat = kueri.riwayatUnit(id("stmik"));
            assertThat(riwayat).extracting(RiwayatUnit::apa, RiwayatUnit::nilai, RiwayatUnit::mulai, RiwayatUnit::presisi)
                .containsExactly(
                    org.assertj.core.groups.Tuple.tuple("induk", "Yayasan Bahari Contoh", t("2003-06-10"), "hari"),
                    org.assertj.core.groups.Tuple.tuple("nama", "STMIK Bahari Contoh", t("2003-06-10"), "hari"),
                    org.assertj.core.groups.Tuple.tuple("induk", "Yayasan Tazkia Cendekia", t("2023-03-01"), "bulan"),
                    org.assertj.core.groups.Tuple.tuple("nama", "STMIK Tazkia", t("2023-03-01"), "bulan"));
            assertThat(riwayat).allSatisfy(r -> assertThat(r.jenisDasar()).isEqualTo("sk"));
        }

        @Test
        void ts08ProdiTidakBolehDiBawahBagian() {
            ditolak("unit_induk_jenis", () ->
                berlakukan("Prodi di bawah bagian", "2027-01-01", new PindahUnit(id("si"), id("sdm"))));
        }
    }

    @Nested
    class JabatanDanGarisLapor {

        @Test
        void ts11NamaJabatanMenurutTanggal() {
            assertThat(kueri.namaJabatanPada(id("wk2"), t("2026-05-31")).orElseThrow().nama())
                .isEqualTo("Wakil Ketua II (Sarana Prasarana, Administrasi Umum dan Keuangan)");
            assertThat(kueri.namaJabatanPada(id("wk2"), t("2026-06-01")).orElseThrow().nama())
                .isEqualTo("Wakil Ketua Bidang Sumberdaya dan Kerjasama");
        }

        @Test
        void ts12GarisLaporBerpindah() {
            assertThat(kueri.atasanPada(id("kabag_apk"), t("2026-05-31"))).contains(id("wk1"));
            assertThat(kueri.atasanPada(id("kabag_apk"), t("2026-06-01"))).contains(id("wk2"));
        }

        @Test
        void ts13AtasanKetuaMengikutiYayasan() {
            assertThat(kueri.atasanPada(id("ketua"), t("2020-01-01"))).contains(id("ketua_ybc"));
            assertThat(kueri.atasanPada(id("ketua"), t("2024-01-01"))).contains(id("ketua_ytc"));
        }

        @Test
        void ts14JabatanPindahUnitPemegangTetap() {
            berlakukan("Operator PDDikti pindah ke AAK", "2027-01-01",
                new PindahJabatan(id("operator_pddikti"), id("aak")));
            assertThat(kueri.unitJabatanPada(id("operator_pddikti"), t("2026-12-31"))).contains(id("lpm"));
            assertThat(kueri.unitJabatanPada(id("operator_pddikti"), t("2027-01-01"))).contains(id("aak"));
            assertThat(kueri.pemegangPada(id("operator_pddikti"), t("2026-12-31"))).extracting(Pemegang::orangId)
                .containsExactly(id("joko"));
            assertThat(kueri.pemegangPada(id("operator_pddikti"), t("2027-01-01"))).extracting(Pemegang::orangId)
                .containsExactly(id("joko"));
        }

        @Test
        void ts15JabatanBerpemegangTidakDapatDihapus() {
            ditolak("pemegang_di_luar_jabatan", () ->
                berlakukan("Hapus Kabag SDM", "2027-01-01", new HapusJabatan(id("kabag_sdm"))));
            berlakukan("Hapus Kabag SDM", "2027-01-01",
                new Akhiri(id("kabag_sdm"), id("wati")), new HapusJabatan(id("kabag_sdm")));
            assertThat(kueri.jabatan(t("2027-01-01"))).extracting(Jabatan::jabatanId).doesNotContain(id("kabag_sdm"));
            assertThat(kueri.jabatan(t("2026-12-31"))).extracting(Jabatan::jabatanId).contains(id("kabag_sdm"));
        }

        @Test
        void ts16JabatanPenandaTanganHanyaUntukPegawai() {
            ditolak("pemegang_tawqi_bukan_pegawai", () ->
                berlakukan("Kaprodi SI dari luar", "2027-01-01",
                    new Akhiri(id("kps_si"), id("sari")),
                    new Angkat(id("kps_si"), id("hadi"), "definitif", null)));
        }
    }

    @Nested
    class PemegangJabatan {

        @Test
        void ts17KekosonganJabatan() {
            assertThat(kueri.pemegangPada(id("ketua"), t("2023-03-15"))).isEmpty();
            assertThat(kueri.jabatanKosong(t("2023-03-15"))).extracting(Jabatan::jabatanId)
                .contains(id("ketua"), id("kps_ti"));
        }

        @Test
        void ts18PltDicetakDenganAwalan() {
            assertThat(kueri.pemegangPada(id("kps_si"), t("2024-03-01")))
                .extracting(Pemegang::orangId, Pemegang::status, Pemegang::sebutanJabatan)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(
                    id("sari"), "plt", "Plt. Koordinator Program Studi Sistem Informasi"));
        }

        @Test
        void ts19RangkapWakilKetuaDanPlt() {
            assertThat(kueri.jabatanOrangPada(id("sari"), t("2024-03-01")))
                .extracting(JabatanOrang::kode, JabatanOrang::status)
                .containsExactlyInAnyOrder(
                    org.assertj.core.groups.Tuple.tuple("WK2", "definitif"),
                    org.assertj.core.groups.Tuple.tuple("KPS-SI", "plt"));
        }

        @Test
        void ts20RangkapTigaJabatan() {
            assertThat(kueri.jabatanOrangPada(id("joko"), t("2026-04-01"))).extracting(JabatanOrang::kode)
                .containsExactlyInAnyOrder("KABAG-LAB", "OPERATOR-PDDIKTI", "KABAG-PERPUS");
        }

        @Test
        void ts21PlhKetuaSaatKetuaBerhalangan() {
            assertThat(kueri.pemegangPada(id("ketua"), t("2026-05-13")))
                .extracting(Pemegang::orangId, Pemegang::sebutanJabatan)
                .containsExactlyInAnyOrder(
                    org.assertj.core.groups.Tuple.tuple(id("rina"), "Ketua"),
                    org.assertj.core.groups.Tuple.tuple(id("budi"), "Plh. Ketua"));
        }

        @Test
        void ts22PlhTanpaKetidakhadiranDitolak() {
            ditolak("plh_tanpa_ketidakhadiran", () ->
                berlakukan("Plh tanpa ketidakhadiran", "2026-10-01",
                    new Angkat(id("ketua"), id("budi"), "plh", t("2026-10-05"))));
        }

        @Test
        void ts23PlhMelebihiBatasDiperingatkan() {
            assertThat(kueri.peringatan(t("2026-07-31")))
                .extracting(Peringatan::jenis, Peringatan::jabatanId, Peringatan::orangId)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("plh_melebihi_batas", id("ketua"), id("budi")));
            assertThat(kueri.peringatan(t("2026-07-31")).getFirst().pesan()).contains("45 hari", "30 hari");
            assertThat(kueri.peringatan(t("2026-05-13"))).isEmpty();
        }

        @Test
        void ts24DuaKetuaDefinitifDitolak() {
            ditolak("pemegang_definitif_tunggal", () ->
                berlakukan("Ketua kedua", "2027-01-01", new Angkat(id("ketua"), id("dedi"), "definitif", null)));
        }

        @Test
        void ts25PeriodeKetigaDiperingatkan() {
            berlakukan("Ketua periode ketiga", "2030-04-01",
                new Angkat(id("ketua"), id("rina"), "definitif", t("2035-03-31")));
            assertThat(kueri.peringatan(t("2030-04-01")))
                .extracting(Peringatan::jenis, Peringatan::orangId)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("periode_melebihi_batas", id("rina")));
            assertThat(kueri.peringatan(t("2026-01-01"))).isEmpty();
        }

        @Test
        void ts26UsulanPlhMengikutiUrutanStatuta() {
            assertThat(kueri.usulanPlh(id("ketua"), t("2027-02-01"), t("2027-02-05")).orElseThrow().jabatanId())
                .isEqualTo(id("wk1"));
            berlakukan("Wakil Ketua I bertugas", "2027-02-01",
                new CatatKetidakhadiran(id("wk1"), id("budi"), t("2027-02-05")));
            KueriOrganisasi.UsulanPlh usulan = kueri.usulanPlh(id("ketua"), t("2027-02-01"), t("2027-02-05")).orElseThrow();
            assertThat(usulan.jabatanId()).isEqualTo(id("wk2"));
            assertThat(usulan.orangId()).isEqualTo(id("sari"));
        }

        @Test
        void ts27GelarMenurutTanggal() {
            assertThat(kueri.pemegangPada(id("wk1"), t("2026-08-31")).getFirst().namaLengkap())
                .isEqualTo("Budi Contoh, M.Kom.");
            assertThat(kueri.pemegangPada(id("wk1"), t("2026-09-01")).getFirst().namaLengkap())
                .isEqualTo("Dr. Budi Contoh, M.Kom.");
        }

        @Test
        void ts28DataOrangWajib() {
            ditolak("orang_pegawai_nip", () -> berlakukan("Pegawai tanpa NIP", "2027-01-01",
                new CatatOrang(Uuid7.baru(), "pegawai", "Rudi Contoh", "rudi@contoh.invalid", "000-0000-0000",
                    null, null, null, "S.Kom.")));
            berlakukan("Pegawai tanpa NIDN", "2027-01-01",
                new CatatOrang(Uuid7.baru(), "pegawai", "Rudi Contoh", "rudi@contoh.invalid", "000-0000-0000",
                    "T-0100", null, null, "S.Kom."));
            berlakukan("Pihak luar tanpa NIP", "2027-01-01",
                new CatatOrang(Uuid7.baru(), "eksternal", "Tari Contoh", "tari@contoh.invalid", "000-0000-0000",
                    null, null, null, null));
        }

        @Test
        void ts29PltTidakBolehBersamaPejabatDefinitif() {
            ditolak("pemegang_definitif_tunggal", () ->
                berlakukan("Plt Kaprodi TI", "2027-01-01", new Angkat(id("kps_ti"), id("agus"), "plt", null)));
        }
    }

    @Nested
    class DokumenTidakLengkap {

        @Test
        void ts30FaktaTanpaSk() {
            List<FaktaTanpaSk> fakta = kueri.faktaTanpaSk(t("2026-04-01"), true);
            assertThat(fakta).extracting(FaktaTanpaSk::keterangan).contains(
                "Hadi Contoh sebagai Ketua Yayasan Tazkia Cendekia (definitif)",
                "Rina Contoh sebagai Ketua (definitif)",
                "Sekretaris Program Studi Sistem Informasi",
                "Joko Contoh sebagai Kepala Perpustakaan (definitif)");
            assertThat(fakta).allSatisfy(f -> assertThat(f.jenisDasar()).isNotEqualTo("sk"));
            assertThat(kueri.faktaTanpaSk(t("2010-01-01"), true))
                .filteredOn(f -> f.keterangan().equals("Eko Contoh sebagai Ketua (definitif)"))
                .extracting(FaktaTanpaSk::jenisDasar).containsExactly("tidak_terdokumentasi");
        }

        @Test
        void ts31TanggalDitampilkanSesuaiPresisi() {
            Perubahan sekprodi = perubahan.baca(berjudul("Sekretaris Program Studi"));
            Perubahan sotk = perubahan.baca(berjudul("Struktur Organisasi dan Tata Kerja STMIK Tazkia"));
            assertThat(TanggalBerpresisi.format(sekprodi.tanggalBerlaku(), sekprodi.presisiTanggal())).isEqualTo("2026");
            assertThat(TanggalBerpresisi.format(sotk.tanggalBerlaku(), sotk.presisiTanggal())).isEqualTo("Februari 2024");
        }

        @Test
        void ts32LanjutanTanpaSk() {
            assertThat(kueri.pemegangPada(id("kabag_perpus"), t("2025-06-01"))).extracting(Pemegang::orangId)
                .containsExactly(id("maya"));
            assertThat(kueri.faktaTanpaSk(t("2025-06-01"), true))
                .filteredOn(f -> f.keterangan().startsWith("Maya Contoh"))
                .extracting(FaktaTanpaSk::jenisDasar).containsExactly("tidak_terdokumentasi");
        }
    }

    @Nested
    class MembuatPerubahan {

        UUID drafSdm() {
            UUID cs = perubahan.buatDraf(cs("Bagian SDM menjadi Bagian Kepegawaian", "2027-01-01"));
            perubahan.tambahItem(cs, new GantiNamaUnit(id("sdm"), "SDM", "Bagian Kepegawaian"));
            return cs;
        }

        @Test
        void ts33DrafTidakMenyentuhFakta() {
            UUID cs = drafSdm();
            assertThat(namaUnit("sdm", "2027-02-01")).isEqualTo("Bagian Sumber Daya Manusia");

            LayananPerubahan.Pratinjau p = perubahan.pratinjau(cs);
            assertThat(p.diterima()).isTrue();
            assertThat(p.berbeda()).containsExactly(id("sdm"));
            assertThat(p.sesudah()).filteredOn(u -> u.unitId().equals(id("sdm")))
                .extracting(UnitStruktur::nama).containsExactly("Bagian Kepegawaian");
            assertThat(namaUnit("sdm", "2027-02-01")).isEqualTo("Bagian Sumber Daya Manusia");
        }

        @Test
        void ts34PemberlakuanMengubahMulaiTanggalBerlaku() {
            UUID cs = drafSdm();
            ditolak("perlu_persetujuan", () -> perubahan.berlakukan(cs));
            new PersetujuanUji(db, perubahan, persetujuan).setujuiSemua(cs);
            assertThat(namaUnit("sdm", "2026-12-31")).isEqualTo("Bagian Sumber Daya Manusia");
            assertThat(namaUnit("sdm", "2027-01-01")).isEqualTo("Bagian Kepegawaian");
            ditolak("perubahan_bukan_draf", () -> perubahan.berlakukan(cs));
        }

        @Test
        void ts35UnitBerjabatanTidakDapatDibubarkan() {
            UUID cs = perubahan.buatDraf(cs("Pembubaran Perpustakaan", "2027-01-01"));
            perubahan.tambahItem(cs, new BubarkanUnit(id("perpus")));
            LayananPerubahan.Pratinjau p = perubahan.pratinjau(cs);
            assertThat(p.diterima()).isFalse();
            assertThat(p.ditolak().getAturan()).isEqualTo("jabatan_unit_di_luar_unit");

            berlakukan("Pembubaran Perpustakaan", "2027-01-01",
                new Akhiri(id("kabag_perpus"), id("joko")),
                new HapusJabatan(id("kabag_perpus")),
                new BubarkanUnit(id("perpus")));
            assertThat(kodeStruktur("2027-01-01")).doesNotContain("PERPUS");
            assertThat(kodeStruktur("2026-12-31")).contains("PERPUS");
        }

        @Test
        void ts36PenggabunganUnit() {
            UUID baru = Uuid7.baru();
            berlakukan("Penggabungan AUK dan SDM", "2027-07-01",
                new DirikanUnit(baru, "bagian", "KEU-SDM", "Bagian Keuangan dan SDM", id("stmik"), List.of(id("auk"), id("sdm"))),
                new PindahJabatan(id("kabag_auk"), baru),
                new PindahJabatan(id("kabag_sdm"), baru),
                new BubarkanUnit(id("auk")),
                new BubarkanUnit(id("sdm")));
            assertThat(kueri.pendahulu(baru)).containsExactlyInAnyOrder(id("auk"), id("sdm"));
            assertThat(kueri.penerus(id("auk"))).containsExactly(baru);
            assertThat(kueri.penerus(id("sdm"))).containsExactly(baru);
            assertThat(kodeStruktur("2027-07-01")).contains("KEU-SDM").doesNotContain("AUK", "SDM");
        }

        @Test
        void ts37SemuaAtauTidakSamaSekali() {
            int sebelum = jumlahPerubahan();
            ditolak("unit_induk_jenis", () -> berlakukan("Tiga butir", "2027-01-01",
                new GantiNamaUnit(id("lab"), "LAB", "Laboratorium Terpadu"),
                new GantiNamaUnit(id("perpus"), "PERPUS", "Perpustakaan Digital"),
                new PindahUnit(id("si"), id("sdm"))));
            assertThat(namaUnit("lab", "2027-01-01")).isEqualTo("Laboratorium Komputer");
            assertThat(namaUnit("perpus", "2027-01-01")).isEqualTo("Perpustakaan");
            assertThat(jumlahPerubahan()).isEqualTo(sebelum);
        }

        @Test
        void ts38PerubahanBentukMenjadiUniversitas() {
            UUID fakultas = jenisUnit.saveAndFlush(new JenisUnit("fakultas", "Fakultas")).getId();
            UUID institusi = jenisUnit.findAll().stream().filter(j -> j.getKode().equals("institusi")).findFirst().orElseThrow().getId();
            UUID prodi = jenisUnit.findAll().stream().filter(j -> j.getKode().equals("prodi")).findFirst().orElseThrow().getId();
            koreksi.izinkanInduk(fakultas, institusi);
            koreksi.izinkanInduk(prodi, fakultas);

            UUID fti = Uuid7.baru();
            berlakukan("Perubahan bentuk menjadi Universitas Tazkia", "2027-09-01",
                new DirikanUnit(fti, "fakultas", "FTI", "Fakultas Teknologi Informasi", id("stmik"), null),
                new PindahUnit(id("si"), fti),
                new PindahUnit(id("ti"), fti),
                new GantiNamaUnit(id("stmik"), "UT", "Universitas Tazkia"));

            assertThat(kodeStruktur("2027-08-31")).doesNotContain("FTI");
            assertThat(unitPada("si", "2027-08-31").indukId()).isEqualTo(id("stmik"));
            assertThat(unitPada("si", "2027-09-01").indukId()).isEqualTo(fti);
            assertThat(unitPada("ti", "2027-09-01").indukId()).isEqualTo(fti);
            assertThat(namaUnit("stmik", "2027-09-01")).isEqualTo("Universitas Tazkia");
            // TS-39: a document dated before the conversion keeps the old issuer's name.
            assertThat(namaUnit("stmik", "2027-08-15")).isEqualTo("STMIK Tazkia");
        }

        @Test
        void ts40BatasPlhBerlakuMenurutTanggal() {
            berlakukan("Batas Plh 14 hari", "2027-01-01", new UbahKebijakanPelaksana(14));
            berlakukan("Ketua cuti; Plh Ketua", "2027-02-01",
                new CatatKetidakhadiran(id("ketua"), id("rina"), t("2027-02-20")),
                new Angkat(id("ketua"), id("budi"), "plh", t("2027-02-20")));
            assertThat(kueri.peringatan(t("2027-02-10"))).extracting(Peringatan::pesan)
                .containsExactly("Plh 20 hari, melebihi batas 14 hari");
            assertThat(kueri.peringatan(t("2026-07-31"))).extracting(Peringatan::pesan)
                .containsExactly("Plh 45 hari, melebihi batas 30 hari");
        }
    }

    @Nested
    class KoreksiDanPenghapusan {

        @Test
        void ts41KoreksiNipDenganAlasan() {
            koreksi.koreksi("orang", id("tono"), "nip", "T-0070", "Salah ketik saat impor");
            assertThat(db.sql("select nip from orang where id = ?").param(id("tono")).query(String.class).single())
                .isEqualTo("T-0070");
            assertThat(db.sql("select nilai_lama || ' > ' || nilai_baru || ': ' || alasan from koreksi")
                .query(String.class).list()).containsExactly("T-0007 > T-0070: Salah ketik saat impor");
            ditolak("koreksi_alasan_isi", () -> koreksi.koreksi("orang", id("tono"), "nip", "T-0071", " "));
        }

        @Test
        void ts42KoreksiNamaUnitBerlakuSepanjangMasa() {
            UUID baris = db.sql("select id from unit_nama where unit_id = ?").param(id("lab")).query(UUID.class).single();
            koreksi.koreksi("unit_nama", baris, "nama", "Laboratorium Komputasi", "Salah ketik pada SOTK");
            assertThat(namaUnit("lab", "2024-02-01")).isEqualTo("Laboratorium Komputasi");
            assertThat(namaUnit("lab", "2026-12-31")).isEqualTo("Laboratorium Komputasi");
            // The count of documents issued under the old name arrives with the Register module.
        }

        @Test
        void ts43HanyaOrangTanpaRiwayatYangDihapus() {
            UUID salah = Uuid7.baru();
            berlakukan("Salah input", "2027-01-01",
                new CatatOrang(salah, "pegawai", "Salah Contoh", "salah@contoh.invalid", "000-0000-0000",
                    "T-0999", null, null, null));
            koreksi.hapusOrang(salah);
            assertThat(db.sql("select count(*) from orang where id = ?").param(salah).query(Integer.class).single()).isZero();
            ditolak("pemegang_jabatan_orang_id_fkey", () -> koreksi.hapusOrang(id("joko")));
        }

        @Test
        void ts44JenisUnitTerpakaiTidakDapatDihapus() {
            UUID bagian = jenisUnit.findAll().stream().filter(j -> j.getKode().equals("bagian")).findFirst().orElseThrow().getId();
            ditolak("unit_jenis_unit_id_fkey", () -> koreksi.hapusJenisUnit(bagian));
            UUID upt = jenisUnit.saveAndFlush(new JenisUnit("upt", "Unit Pelaksana Teknis")).getId();
            koreksi.hapusJenisUnit(upt);
            assertThat(jenisUnit.findById(upt)).isEmpty();
        }
    }
}
