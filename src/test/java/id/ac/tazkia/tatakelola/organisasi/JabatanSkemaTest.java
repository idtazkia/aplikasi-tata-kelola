package id.ac.tazkia.tatakelola.organisasi;

import static id.ac.tazkia.tatakelola.organisasi.DataOrganisasi.ditolakOleh;
import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Database rules for positions, persons, holdings and absences (ORG-07 to ORG-14); each rolls back. */
@SpringBootTest
@Import(TestcontainersConfig.class)
@Transactional
class JabatanSkemaTest {

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    AturanOrganisasi aturan;

    DataOrganisasi data;
    UUID jenisBagian;
    UUID yayasan;
    UUID institusi;
    UUID ketua;
    UUID wakil1;
    UUID wakil2;

    @BeforeEach
    void strukturDasar() {
        DataUji.pasangPelaku(jdbc);
        data = new DataOrganisasi(jdbc, aturan);
        UUID jenisYayasan = data.jenis("yayasan");
        UUID jenisInstitusi = data.jenis("institusi", jenisYayasan);
        jenisBagian = data.jenis("bagian", jenisInstitusi);
        yayasan = data.unit(jenisYayasan, "YYS", "[2000-01-01,)", null);
        institusi = data.unit(jenisInstitusi, "INST", "[2003-01-01,)", yayasan);
        ketua = data.jabatan(institusi, "KETUA", "Ketua", "[2003-01-01,)", "ketua");
        wakil1 = data.jabatan(institusi, "WK1", "Wakil Ketua I", "[2003-01-01,)", "wk1");
        wakil2 = data.jabatan(institusi, "WK2", "Wakil Ketua II", "[2003-01-01,)", "wk2");
        data.garisLapor(wakil1, ketua, "[2003-01-01,)");
        data.garisLapor(wakil2, ketua, "[2003-01-01,)");
    }

    @Test
    void strukturDasarSah() {
        data.periksa();
    }

    @Test
    void jabatanPindahUnitDenganPemegangYangSama() {
        UUID akademik = data.unit(jenisBagian, "AKD", "[2020-01-01,)", institusi);
        UUID teknis = data.unit(jenisBagian, "TEK", "[2027-08-01,)", institusi);
        UUID kalab = data.jabatan(akademik, "KALAB", "Kepala Laboratorium", "[2020-01-01,)", null);
        jdbc.update("update jabatan_unit set berlaku = '[2020-01-01,2027-08-01)' where jabatan_id = ?", kalab);
        jdbc.update("""
            insert into jabatan_unit (id, jabatan_id, unit_id, berlaku, perubahan_buka)
            values (?, ?, ?, '[2027-08-01,)', ?)""", UUID.randomUUID(), kalab, teknis, data.perubahan);
        UUID orang = data.pegawai("Budi Contoh");
        data.pegang(kalab, orang, "definitif", "[2025-01-01,2030-01-01)");
        data.periksa();

        assertThat(unitJabatanPada(kalab, LocalDate.of(2027, 7, 1))).isEqualTo(akademik);
        assertThat(unitJabatanPada(kalab, LocalDate.of(2027, 9, 1))).isEqualTo(teknis);
        assertThat(pemegangPada(kalab, LocalDate.of(2027, 9, 1))).containsExactly("Budi Contoh");
    }

    @Test
    void sebutanJabatanMengikutiNamaPadaTanggalItu() {
        jdbc.update("update jabatan_nama set berlaku = '[2003-01-01,2025-01-01)' where jabatan_id = ?", wakil2);
        jdbc.update("""
            insert into jabatan_nama (id, jabatan_id, kode, nama, berlaku, perubahan_buka)
            values (?, ?, 'WK2', 'Wakil Ketua Bidang Sumberdaya dan Kerjasama', '[2025-01-01,)', ?)""",
            UUID.randomUUID(), wakil2, data.perubahan);
        data.pegang(wakil2, data.pegawai("Sari Contoh"), "definitif", "[2020-01-01,2030-01-01)");
        data.periksa();

        assertThat(sebutanPada(wakil2, LocalDate.of(2024, 6, 1))).containsExactly("Wakil Ketua II");
        assertThat(sebutanPada(wakil2, LocalDate.of(2025, 6, 1))).containsExactly("Wakil Ketua Bidang Sumberdaya dan Kerjasama");
    }

    @Test
    void garisLaporMelingkarDitolak() {
        data.garisLapor(ketua, wakil1, "[2020-01-01,)");
        ditolakOleh("garis_lapor_siklus", data::periksa);
    }

    @Test
    void duaPemegangDefinitifBersamaanDitolak() {
        data.pegang(ketua, data.pegawai("Budi Contoh"), "definitif", "[2020-01-01,2025-01-01)");
        ditolakOleh("pemegang_definitif_tunggal",
            () -> data.pegang(ketua, data.pegawai("Sari Contoh"), "definitif", "[2024-01-01,2029-01-01)"));
    }

    @Test
    void pltTidakBolehBersamaanDenganDefinitif() {
        data.pegang(ketua, data.pegawai("Budi Contoh"), "definitif", "[2020-01-01,2025-01-01)");
        ditolakOleh("pemegang_definitif_tunggal",
            () -> data.pegang(ketua, data.pegawai("Sari Contoh"), "plt", "[2024-06-01,2024-12-01)"));
    }

    @Test
    void plhSelamaKetuaTidakHadir() {
        UUID budi = data.pegawai("Budi Contoh");
        UUID sari = data.pegawai("Sari Contoh");
        UUID pegangKetua = data.pegang(ketua, budi, "definitif", "[2020-01-01,2025-01-01)");
        data.pegang(wakil1, sari, "definitif", "[2020-01-01,2025-01-01)");
        data.tidakHadir(pegangKetua, "[2023-03-03,2023-03-08)");
        data.pegang(ketua, sari, "plh", "[2023-03-03,2023-03-08)");
        data.periksa();

        assertThat(sebutanPada(ketua, LocalDate.of(2023, 3, 5))).containsExactly("Ketua", "Plh. Ketua");
    }

    @Test
    void plhTanpaKetidakhadiranDitolak() {
        data.pegang(ketua, data.pegawai("Budi Contoh"), "definitif", "[2020-01-01,2025-01-01)");
        data.pegang(ketua, data.pegawai("Sari Contoh"), "plh", "[2023-03-03,2023-03-08)");
        ditolakOleh("plh_tanpa_ketidakhadiran", data::periksa);
    }

    @Test
    void duaPlhBersamaanDitolak() {
        UUID pegangKetua = data.pegang(ketua, data.pegawai("Budi Contoh"), "definitif", "[2020-01-01,2025-01-01)");
        data.tidakHadir(pegangKetua, "[2023-03-03,2023-03-08)");
        data.pegang(ketua, data.pegawai("Sari Contoh"), "plh", "[2023-03-03,2023-03-08)");
        ditolakOleh("pemegang_plh_tunggal",
            () -> data.pegang(ketua, data.pegawai("Dewi Contoh"), "plh", "[2023-03-05,2023-03-06)"));
    }

    @Test
    void membubarkanUnitYangMasihPunyaJabatanDitolak() {
        UUID bagian = data.unit(jenisBagian, "KEU", "[2020-01-01,)", institusi);
        UUID kabag = data.jabatan(bagian, "KABAG-KEU", "Kepala Bagian Keuangan", "[2020-01-01,)", null);
        data.pegang(kabag, data.pegawai("Budi Contoh"), "definitif", "[2024-01-01,2029-01-01)");
        for (String tabel : List.of("unit", "unit_nama", "unit_induk")) {
            String kolom = tabel.equals("unit") ? "id" : "unit_id";
            jdbc.update("update " + tabel + " set berlaku = '[2020-01-01,2028-01-01)' where " + kolom + " = ?", bagian);
        }
        ditolakOleh("jabatan_unit_di_luar_unit", data::periksa);
    }

    @Test
    void pemegangDiLuarMasaJabatanDitolak() {
        UUID kabag = data.jabatan(institusi, "KABAG", "Kepala Bagian", "[2025-01-01,)", null);
        data.pegang(kabag, data.pegawai("Budi Contoh"), "definitif", "[2024-01-01,2029-01-01)");
        ditolakOleh("pemegang_di_luar_jabatan", data::periksa);
    }

    @Test
    void pegawaiTanpaNipDitolak() {
        ditolakOleh("orang_pegawai_nip", () -> jdbc.update("""
            insert into orang (id, jenis, nama, email, ponsel)
            values (?, 'pegawai', 'Budi Contoh', 'budi@contoh.invalid', '000-0000-0000')""", UUID.randomUUID()));
    }

    @Test
    void ketuaYayasanTanpaNipDiterima() {
        UUID ketuaYayasan = data.jabatan(yayasan, "KETUA-YYS", "Ketua Yayasan", "[2000-01-01,)", null);
        data.pegang(ketuaYayasan, data.eksternal("Hadi Contoh"), "definitif", "[2020-01-01,2025-01-01)");
        data.periksa();
    }

    @Test
    void jabatanPenandaTanganUntukBukanPegawaiDitolak() {
        data.pegang(ketua, data.eksternal("Hadi Contoh"), "definitif", "[2020-01-01,2025-01-01)");
        ditolakOleh("pemegang_tawqi_bukan_pegawai", data::periksa);
    }

    @Test
    void gelarMengikutiTanggal() {
        UUID budi = data.pegawai("Budi Contoh");
        for (String[] g : new String[][] {{"[2015-01-01,2026-07-01)", null, "M.Kom."}, {"[2026-07-01,)", "Dr.", "M.Kom."}}) {
            jdbc.update("""
                insert into orang_gelar (id, orang_id, gelar_depan, gelar_belakang, berlaku, perubahan_buka)
                values (?, ?, ?, ?, ?::daterange, ?)""", UUID.randomUUID(), budi, g[1], g[2], g[0], data.perubahan);
        }
        data.pegang(ketua, budi, "definitif", "[2020-01-01,2030-01-01)");
        data.periksa();

        assertThat(pemegangPada(ketua, LocalDate.of(2026, 1, 1))).containsExactly("Budi Contoh, M.Kom.");
        assertThat(pemegangPada(ketua, LocalDate.of(2027, 1, 1))).containsExactly("Dr. Budi Contoh, M.Kom.");
    }

    private UUID unitJabatanPada(UUID jabatan, LocalDate tanggal) {
        return jdbc.queryForObject("select unit_id from jabatan_unit where jabatan_id = ? and berlaku @> ?::date",
            UUID.class, jabatan, tanggal);
    }

    private List<String> pemegangPada(UUID jabatan, LocalDate tanggal) {
        return jdbc.queryForList("select nama_lengkap from pemegang_jabatan_pada(?, ?)", String.class, jabatan, tanggal);
    }

    private List<String> sebutanPada(UUID jabatan, LocalDate tanggal) {
        return jdbc.queryForList("select sebutan_jabatan from pemegang_jabatan_pada(?, ?)", String.class, jabatan, tanggal);
    }
}
