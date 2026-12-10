package id.ac.tazkia.tatakelola.organisasi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.TestcontainersConfig;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Integration tests for change sets, rollback preview, enactment routes, and as-of-date queries
 * (ORG-05, ORG-06, ORG-12c, ORG-18, ORG-20a, ORG-23 to ORG-25h).
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
@Transactional
class PerubahanStrukturTest {

    @Autowired
    PerubahanService perubahanService;

    @Autowired
    StrukturService strukturService;

    @Autowired
    JenisUnitRepository jenisRepo;

    @Autowired
    AturanIndukRepository aturanRepo;

    @Autowired
    OrangService orangService;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void pratinjauMengembalikanRollbackDanMenolakAturanTidakSah() {
        JenisUnit yayasan = jenisRepo.saveAndFlush(new JenisUnit("yayasan", "Yayasan"));
        JenisUnit bagian = jenisRepo.saveAndFlush(new JenisUnit("bagian", "Bagian"));
        JenisUnit prodi = jenisRepo.saveAndFlush(new JenisUnit("prodi", "Program Studi"));
        aturanRepo.saveAndFlush(new AturanInduk(bagian, yayasan));
        aturanRepo.saveAndFlush(new AturanInduk(prodi, yayasan));

        UUID pid = perubahanService.buatDraf(new PerubahanForm(
            "Uji pratinjau", LocalDate.of(2025, 1, 1), "hari", "sk", "SK 1", "impor"
        ));
        UUID unitYayasan = UuidV7.buat();
        UUID unitBagian = UuidV7.buat();
        perubahanService.tambahItem(pid, new ItemPerubahan.DirikanUnit(
            unitYayasan, yayasan.getId(), "YYS", "Yayasan", null, List.of()
        ));
        perubahanService.tambahItem(pid, new ItemPerubahan.DirikanUnit(
            unitBagian, bagian.getId(), "KEU", "Keuangan", unitYayasan, List.of()
        ));

        PerubahanService.Pratinjau sah = perubahanService.pratinjau(pid);
        assertThat(sah.sah()).isTrue();
        assertThat(sah.sesudah()).extracting(StrukturService.SimpulUnit::kode).containsExactly("YYS", "KEU");
        // Preview must roll back: fact tables remain untouched.
        assertThat(jdbc.queryForObject("select count(*) from unit", Integer.class)).isZero();

        // Adding a prodi under bagian violates aturan_induk and is caught in preview.
        perubahanService.tambahItem(pid, new ItemPerubahan.DirikanUnit(
            UuidV7.buat(), prodi.getId(), "SI", "Sistem Informasi", unitBagian, List.of()
        ));
        PerubahanService.Pratinjau ditolak = perubahanService.pratinjau(pid);
        assertThat(ditolak.sah()).isFalse();
        assertThat(ditolak.pesanPenolakan()).contains("tidak boleh berinduk");
    }

    @Test
    void ruteCatatSajaHanyaUntukUnitAkar() {
        JenisUnit yayasan = jenisRepo.saveAndFlush(new JenisUnit("yayasan", "Yayasan"));
        JenisUnit institusi = jenisRepo.saveAndFlush(new JenisUnit("institusi", "Institusi"));
        aturanRepo.saveAndFlush(new AturanInduk(institusi, yayasan));

        UUID pYayasan = perubahanService.buatDraf(new PerubahanForm(
            "Dirikan Yayasan", LocalDate.of(2020, 1, 1), "hari", "sk", "Akta Yayasan", "catat_saja"
        ));
        UUID unitYayasan = UuidV7.buat();
        perubahanService.tambahItem(pYayasan, new ItemPerubahan.DirikanUnit(
            unitYayasan, yayasan.getId(), "YYS", "Yayasan", null, List.of()
        ));
        perubahanService.berlakukan(pYayasan);

        UUID pInstitusi = perubahanService.buatDraf(new PerubahanForm(
            "Dirikan Institusi via catat_saja", LocalDate.of(2021, 1, 1), "hari", "sk", "SK", "catat_saja"
        ));
        perubahanService.tambahItem(pInstitusi, new ItemPerubahan.DirikanUnit(
            UuidV7.buat(), institusi.getId(), "INST", "STMIK", unitYayasan, List.of()
        ));
        assertThatThrownBy(() -> perubahanService.berlakukan(pInstitusi))
            .isInstanceOf(PerubahanService.AturanPerubahanException.class)
            .hasMessageContaining("catat_saja");
    }

    @Test
    void strukturPerTanggalUbahNamaJabatanKosongDanTanpaSk() {
        JenisUnit yayasan = jenisRepo.saveAndFlush(new JenisUnit("yayasan", "Yayasan"));
        JenisUnit institusi = jenisRepo.saveAndFlush(new JenisUnit("institusi", "Institusi"));
        aturanRepo.saveAndFlush(new AturanInduk(institusi, yayasan));

        UUID p1 = perubahanService.buatDraf(new PerubahanForm(
            "Impor awal", LocalDate.of(2020, 1, 1), "tahun", "tidak_terdokumentasi", "Catatan pendirian", "impor"
        ));
        UUID unitYayasan = UuidV7.buat();
        UUID unitInstitusi = UuidV7.buat();
        UUID jabKetua = UuidV7.buat();
        perubahanService.tambahItem(p1, new ItemPerubahan.DirikanUnit(
            unitYayasan, yayasan.getId(), "YYS", "Yayasan", null, List.of()
        ));
        perubahanService.tambahItem(p1, new ItemPerubahan.DirikanUnit(
            unitInstitusi, institusi.getId(), "INST", "STMIK Lama", unitYayasan, List.of()
        ));
        perubahanService.tambahItem(p1, new ItemPerubahan.DirikanJabatan(
            jabKetua, unitInstitusi, "KETUA", "Ketua", "ketua", null
        ));
        perubahanService.berlakukan(p1);

        UUID p2 = perubahanService.buatDraf(new PerubahanForm(
            "Ganti nama institusi", LocalDate.of(2027, 3, 1), "hari", "sk", "SK Statuta", "impor"
        ));
        perubahanService.tambahItem(p2, new ItemPerubahan.UbahNamaUnit(unitInstitusi, "INST", "STMIK Baru"));
        perubahanService.berlakukan(p2);

        assertThat(strukturService.pohonUnit(LocalDate.of(2027, 2, 15)))
            .extracting(StrukturService.SimpulUnit::nama)
            .containsExactly("Yayasan", "STMIK Lama");
        assertThat(strukturService.pohonUnit(LocalDate.of(2027, 3, 15)))
            .extracting(StrukturService.SimpulUnit::nama)
            .containsExactly("Yayasan", "STMIK Baru");

        assertThat(strukturService.jabatanKosong(LocalDate.of(2027, 3, 15)))
            .extracting(StrukturService.JabatanKosong::kode)
            .containsExactly("KETUA");

        assertThat(strukturService.faktaTanpaSk(LocalDate.of(2027, 2, 15), true))
            .extracting(StrukturService.FaktaTanpaSk::kode)
            .contains("INST", "KETUA");

        // Appoint employee + absence + Plh > 30 days triggers warning (ORG-12c)
        Orang ketua = orangService.simpanBaru(new OrangForm(
            "pegawai", "Dr. Budi", "budi@tazkia.invalid", "0812", "NIP-1", "", ""
        ));
        Orang plh = orangService.simpanBaru(new OrangForm(
            "pegawai", "Andi", "andi@tazkia.invalid", "0813", "NIP-2", "", ""
        ));
        UUID p3 = perubahanService.buatDraf(new PerubahanForm(
            "Pengangkatan & Plh panjang", LocalDate.of(2027, 4, 1), "hari", "sk", "SK Ketua", "impor"
        ));
        UUID pemegangKetua = UuidV7.buat();
        perubahanService.tambahItem(p3, new ItemPerubahan.AngkatPemegang(
            pemegangKetua, jabKetua, ketua.getId(), "definitif", null
        ));
        perubahanService.tambahItem(p3, new ItemPerubahan.CatatKetidakhadiran(
            UuidV7.buat(), pemegangKetua, LocalDate.of(2027, 5, 15)
        ));
        perubahanService.tambahItem(p3, new ItemPerubahan.AngkatPemegang(
            UuidV7.buat(), jabKetua, plh.getId(), "plh", LocalDate.of(2027, 5, 15)
        ));
        perubahanService.berlakukan(p3);

        assertThat(strukturService.peringatanPada(LocalDate.of(2027, 4, 10)))
            .singleElement()
            .satisfies(w -> assertThat(w.aturan()).contains("Plh melebihi batas"));
    }
}
