package id.ac.tazkia.tatakelola.organisasi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.TestcontainersConfig;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Persistence of unit types and parent rules against a real PostgreSQL; each test rolls back. */
@SpringBootTest
@Import(TestcontainersConfig.class)
@Transactional
class JenisUnitRepositoryTest {

    @Autowired
    JenisUnitRepository repo;

    @Autowired
    AturanIndukRepository aturanRepo;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void idDibuatSaatDisimpanSebagaiUuidVersi7() {
        JenisUnit prodi = new JenisUnit("prodi", "Program Studi");
        assertThat(prodi.getId()).isNull();

        repo.saveAndFlush(prodi);

        assertThat(prodi.getId()).isNotNull();
        assertThat(prodi.getId().version()).isEqualTo(7);
    }

    @Test
    void simpanDanBacaUrutKode() {
        repo.save(new JenisUnit("prodi", "Program Studi"));
        repo.save(new JenisUnit("fakultas", "Fakultas"));
        repo.flush();

        assertThat(repo.findAllByOrderByKode())
            .extracting(JenisUnit::getKode)
            .containsExactly("fakultas", "prodi");
    }

    @Test
    void kodeGandaDitolakOlehDatabase() {
        repo.saveAndFlush(new JenisUnit("prodi", "Program Studi"));

        assertThatThrownBy(() -> repo.saveAndFlush(new JenisUnit("prodi", "Nama Lain")))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("jenis_unit_kode_unik");
    }

    @Test
    void ubahKodeTetapBarisYangSama() {
        UUID id = repo.saveAndFlush(new JenisUnit("upt", "UPT")).getId();

        JenisUnit upt = repo.findById(id).orElseThrow();
        upt.ubah("upt_pusat", "UPT Pusat");
        repo.saveAndFlush(upt);

        JenisUnit dibaca = repo.findById(id).orElseThrow();
        assertThat(dibaca.getKode()).isEqualTo("upt_pusat");
        assertThat(repo.count()).isEqualTo(1);
    }

    @Test
    void aturanIndukDisimpanDanDibaca() {
        JenisUnit yayasan = repo.saveAndFlush(new JenisUnit("yayasan", "Yayasan"));
        JenisUnit institusi = repo.saveAndFlush(new JenisUnit("institusi", "Institusi"));

        AturanInduk aturan = aturanRepo.saveAndFlush(new AturanInduk(institusi, yayasan));

        assertThat(aturan.getId()).isNotNull();
        assertThat(aturan.getId().version()).isEqualTo(7);
        assertThat(aturanRepo.findIndukIdsByJenisUnitId(institusi.getId()))
            .containsExactly(yayasan.getId());
        assertThat(aturanRepo.findAllDenganJenis())
            .extracting(a -> a.getJenisUnit().getKode() + "->" + a.getJenisInduk().getKode())
            .containsExactly("institusi->yayasan");
    }

    @Test
    void aturanIndukGandaDitolakOlehDatabase() {
        JenisUnit yayasan = repo.saveAndFlush(new JenisUnit("yayasan", "Yayasan"));
        JenisUnit institusi = repo.saveAndFlush(new JenisUnit("institusi", "Institusi"));
        aturanRepo.saveAndFlush(new AturanInduk(institusi, yayasan));

        assertThatThrownBy(() -> aturanRepo.saveAndFlush(new AturanInduk(institusi, yayasan)))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("aturan_induk_unik");
    }

    @Test
    void deteksiAturanIndukYangDipakaiUnit() {
        DataOrganisasi data = new DataOrganisasi(jdbc);
        UUID yayasan = data.jenis("yayasan");
        UUID institusi = data.jenis("institusi", yayasan);
        UUID fakultas = data.jenis("fakultas", institusi);
        UUID unitYayasan = data.unit(yayasan, "YYS", "[2020-01-01,)", null);
        data.unit(institusi, "INST", "[2020-01-01,)", unitYayasan);

        assertThat(aturanRepo.dipakaiOlehUnit(institusi, yayasan)).isTrue();
        assertThat(aturanRepo.dipakaiOlehUnit(fakultas, institusi)).isFalse();
    }
}
