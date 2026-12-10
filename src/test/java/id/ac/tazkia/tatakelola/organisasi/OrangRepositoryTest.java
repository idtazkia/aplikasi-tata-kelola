package id.ac.tazkia.tatakelola.organisasi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.TestcontainersConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

/** Persistence and correction rules for persons (ORG-10, ORG-10a, ORG-27). */
@SpringBootTest
@Import(TestcontainersConfig.class)
@Transactional
class OrangRepositoryTest {

    @Autowired
    OrangRepository repo;

    @Autowired
    OrangService service;

    @Autowired
    KoreksiRepository koreksiRepo;

    @Test
    void pegawaiDanEksternalDisimpanDenganUuidV7() {
        Orang pegawai = repo.saveAndFlush(new Orang(
            "pegawai", "Budi Santoso", "Budi@Tazkia.Invalid", "081234567890", "199001012020011001", null
        ));
        Orang eksternal = repo.saveAndFlush(new Orang(
            "eksternal", "Hasan Basri", "hasan@yayasan.invalid", "081298765432", null, null
        ));

        assertThat(pegawai.getId().version()).isEqualTo(7);
        assertThat(pegawai.getEmail()).isEqualTo("budi@tazkia.invalid");
        assertThat(eksternal.getNip()).isNull();
    }

    @Test
    void pegawaiTanpaNipDitolakDatabase() {
        assertThatThrownBy(() -> repo.saveAndFlush(new Orang(
            "pegawai", "Tanpa NIP", "tanpanip@tazkia.invalid", "081234", null, null
        )))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("orang_pegawai_nip");
    }

    @Test
    void koreksiMencatatNilaiLamaBaruDanAlasan() {
        Orang pegawai = service.simpanBaru(new OrangForm(
            "pegawai", "Nama Salah", "salah@tazkia.invalid", "08111", "NIP-01", "", ""
        ));

        service.simpanKoreksi(pegawai.getId(), new OrangForm(
            "pegawai", "Nama Benar", "salah@tazkia.invalid", "08111", "NIP-01", "", "Perbaikan ejaan KTP"
        ));

        assertThat(repo.findById(pegawai.getId()).orElseThrow().getNama()).isEqualTo("Nama Benar");
        assertThat(koreksiRepo.findByTabelAndBarisIdOrderByWaktuDesc("orang", pegawai.getId()))
            .singleElement()
            .satisfies(k -> {
                assertThat(k.getKolom()).isEqualTo("nama");
                assertThat(k.getNilaiLama()).isEqualTo("Nama Salah");
                assertThat(k.getNilaiBaru()).isEqualTo("Nama Benar");
                assertThat(k.getAlasan()).isEqualTo("Perbaikan ejaan KTP");
            });
    }
}
