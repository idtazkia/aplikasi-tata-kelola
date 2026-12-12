package id.ac.tazkia.tatakelola.organisasi;

import static id.ac.tazkia.tatakelola.organisasi.DataOrganisasi.ditolakOleh;
import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Database rules for units over time (ORG-02 to ORG-06a). Each test proves that a
 * constraint or {@link AturanOrganisasi} accepts or refuses the data (ADR-0003); each rolls back.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
@Transactional
class UnitSkemaTest {

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    AturanOrganisasi aturan;

    DataOrganisasi data;
    UUID jenisYayasan;
    UUID jenisInstitusi;
    UUID jenisFakultas;
    UUID jenisBagian;
    UUID jenisProdi;
    UUID yayasan;
    UUID institusi;

    @BeforeEach
    void strukturDasar() {
        DataUji.pasangPelaku(jdbc);
        data = new DataOrganisasi(jdbc, aturan);
        jenisYayasan = data.jenis("yayasan");
        jenisInstitusi = data.jenis("institusi", jenisYayasan);
        jenisFakultas = data.jenis("fakultas", jenisInstitusi);
        jenisBagian = data.jenis("bagian", jenisInstitusi);
        jenisProdi = data.jenis("prodi", jenisInstitusi, jenisFakultas);
        yayasan = data.unit(jenisYayasan, "YYS", "[2000-01-01,)", null);
        institusi = data.unit(jenisInstitusi, "INST", "[2003-01-01,)", yayasan);
    }

    @Test
    void strukturDasarSah() {
        data.periksa();
    }

    @Test
    void prodiPindahKeFakultasTanpaMengubahMasaLalu() {
        UUID fakultas = data.unit(jenisFakultas, "FIK", "[2028-01-01,)", institusi);
        UUID prodi = UUID.randomUUID();
        jdbc.update("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, '[2010-01-01,)')", prodi, jenisProdi);
        data.nama(prodi, "SI", "Sistem Informasi", "[2010-01-01,)");
        data.induk(prodi, institusi, "[2010-01-01,2028-01-01)");
        data.induk(prodi, fakultas, "[2028-01-01,)");
        data.periksa();

        assertThat(jalurKode(prodi, LocalDate.of(2027, 6, 1))).containsExactly("SI", "INST", "YYS");
        assertThat(jalurKode(prodi, LocalDate.of(2028, 6, 1))).containsExactly("SI", "FIK", "INST", "YYS");
    }

    @Test
    void indukTumpangTindihDitolak() {
        UUID fakultas = data.unit(jenisFakultas, "FIK", "[2020-01-01,)", institusi);
        UUID prodi = data.unit(jenisProdi, "SI", "[2020-01-01,)", institusi);
        ditolakOleh("unit_induk_tumpang_tindih", () -> data.induk(prodi, fakultas, "[2025-01-01,)"));
    }

    @Test
    void jenisIndukTidakDiizinkanDitolak() {
        UUID bagian = data.unit(jenisBagian, "KEU", "[2020-01-01,)", institusi);
        data.unit(jenisProdi, "SI", "[2020-01-01,)", bagian);
        ditolakOleh("unit_induk_jenis", data::periksa);
    }

    @Test
    void siklusDitolak() {
        UUID jenisUpt = data.jenis("upt", jenisInstitusi);
        jdbc.update("insert into aturan_induk (id, jenis_unit_id, jenis_induk_id) values (?, ?, ?)",
            UUID.randomUUID(), jenisUpt, jenisUpt);
        UUID u1 = data.unit(jenisUpt, "U1", "[2020-01-01,)", institusi);
        UUID u2 = data.unit(jenisUpt, "U2", "[2020-01-01,)", u1);
        jdbc.update("update unit_induk set induk_id = ? where unit_id = ?", u2, u1);
        ditolakOleh("unit_induk_siklus", data::periksa);
    }

    @Test
    void indukMelewatiMasaUnitDitolak() {
        UUID bagian = UUID.randomUUID();
        jdbc.update("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, '[2020-01-01,2025-01-01)')", bagian, jenisBagian);
        data.nama(bagian, "AUK", "Bagian AUK", "[2020-01-01,2025-01-01)");
        data.induk(bagian, institusi, "[2020-01-01,)");
        ditolakOleh("unit_induk_di_luar_masa", data::periksa);
    }

    @Test
    void indukYangBelumBerdiriDitolak() {
        UUID fakultas = data.unit(jenisFakultas, "FIK", "[2028-01-01,)", institusi);
        UUID prodi = UUID.randomUUID();
        jdbc.update("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, '[2020-01-01,)')", prodi, jenisProdi);
        data.nama(prodi, "SI", "Sistem Informasi", "[2020-01-01,)");
        data.induk(prodi, fakultas, "[2020-01-01,)");
        ditolakOleh("unit_anak_di_luar_masa", data::periksa);
    }

    @Test
    void namaLamaTampilUntukTanggalSebelumGantiNama() {
        UUID bagian = UUID.randomUUID();
        jdbc.update("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, '[2020-01-01,)')", bagian, jenisBagian);
        data.induk(bagian, institusi, "[2020-01-01,)");
        data.nama(bagian, "AUK", "Bagian Administrasi Umum", "[2020-01-01,2027-03-01)");
        data.nama(bagian, "AUK", "Bagian Administrasi Umum dan Keuangan", "[2027-03-01,)");
        data.periksa();

        assertThat(namaPada(bagian, LocalDate.of(2027, 2, 15))).isEqualTo("Bagian Administrasi Umum");
        assertThat(namaPada(bagian, LocalDate.of(2027, 3, 15))).isEqualTo("Bagian Administrasi Umum dan Keuangan");
    }

    @Test
    void unitTanpaNamaPadaSebagianMasanyaDitolak() {
        UUID bagian = UUID.randomUUID();
        jdbc.update("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, '[2020-01-01,)')", bagian, jenisBagian);
        data.induk(bagian, institusi, "[2020-01-01,)");
        data.nama(bagian, "AUK", "Bagian AUK", "[2021-01-01,)");
        ditolakOleh("unit_nama_menutup_unit", data::periksa);
    }

    @Test
    void unitBukanAkarTanpaIndukDitolak() {
        UUID bagian = UUID.randomUUID();
        jdbc.update("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, '[2020-01-01,)')", bagian, jenisBagian);
        data.nama(bagian, "AUK", "Bagian AUK", "[2020-01-01,)");
        ditolakOleh("unit_induk_menutup_unit", data::periksa);
    }

    @Test
    void duaAkarPadaTanggalYangSamaDitolak() {
        data.unit(jenisYayasan, "YYS2", "[2010-01-01,)", null);
        ditolakOleh("unit_akar_tunggal", data::periksa);
    }

    @Test
    void membubarkanUnitYangMasihPunyaAnakDitolak() {
        UUID fakultas = data.unit(jenisFakultas, "FIK", "[2020-01-01,)", institusi);
        data.unit(jenisProdi, "SI", "[2020-01-01,)", fakultas);
        jdbc.update("update unit set berlaku = '[2020-01-01,2027-01-01)' where id = ?", fakultas);
        jdbc.update("update unit_nama set berlaku = '[2020-01-01,2027-01-01)' where unit_id = ?", fakultas);
        jdbc.update("update unit_induk set berlaku = '[2020-01-01,2027-01-01)' where unit_id = ?", fakultas);
        ditolakOleh("unit_anak_di_luar_masa", data::periksa);
    }

    @Test
    void kodeSamaPadaTanggalYangSamaDitolak() {
        data.unit(jenisBagian, "AUK", "[2020-01-01,)", institusi);
        ditolakOleh("unit_nama_kode_unik", () -> data.unit(jenisBagian, "AUK", "[2025-01-01,)", institusi));
    }

    @Test
    void kodeBolehDipakaiLagiSetelahUnitLamaBubar() {
        data.unit(jenisBagian, "AUK", "[2020-01-01,2025-01-01)", institusi);
        data.unit(jenisBagian, "AUK", "[2025-01-01,)", institusi);
        data.periksa();
    }

    @Test
    void dasarPerubahanWajibDiisi() {
        ditolakOleh("perubahan_keterangan_dasar_isi", () -> jdbc.update("""
            insert into perubahan (id, judul, tanggal_berlaku, presisi_tanggal, jenis_dasar,
                                   keterangan_dasar, rute, status, putaran)
            values (?, 'Uji', '2027-01-01', 'hari', 'tidak_terdokumentasi', ' ', 'persetujuan', 'draf', 0)""",
            UUID.randomUUID()));
    }

    private java.util.List<String> jalurKode(UUID unit, LocalDate tanggal) {
        return jdbc.queryForList("select kode from jalur_unit(?, ?)", String.class, unit, tanggal);
    }

    private String namaPada(UUID unit, LocalDate tanggal) {
        return jdbc.queryForObject("select nama from nama_unit_pada(?, ?)", String.class, unit, tanggal);
    }
}
