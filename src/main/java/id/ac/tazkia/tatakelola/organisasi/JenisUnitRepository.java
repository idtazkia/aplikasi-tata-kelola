package id.ac.tazkia.tatakelola.organisasi;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JenisUnitRepository extends JpaRepository<JenisUnit, UUID> {

    List<JenisUnit> findAllByOrderByKode();
}
