package id.ac.tazkia.tatakelola.organisasi;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KoreksiRepository extends JpaRepository<Koreksi, UUID> {

    List<Koreksi> findByTabelAndBarisIdOrderByWaktuDesc(String tabel, UUID barisId);
}
