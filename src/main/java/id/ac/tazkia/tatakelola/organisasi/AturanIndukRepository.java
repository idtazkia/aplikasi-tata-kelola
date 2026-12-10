package id.ac.tazkia.tatakelola.organisasi;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AturanIndukRepository extends JpaRepository<AturanInduk, UUID> {

    @Query("""
        select a from AturanInduk a
        join fetch a.jenisUnit
        join fetch a.jenisInduk
        order by a.jenisUnit.kode, a.jenisInduk.kode
        """)
    List<AturanInduk> findAllDenganJenis();

    @Query("select a.jenisInduk.id from AturanInduk a where a.jenisUnit.id = :jenisUnitId order by a.jenisInduk.kode")
    List<UUID> findIndukIdsByJenisUnitId(@Param("jenisUnitId") UUID jenisUnitId);

    @Query("select a from AturanInduk a join fetch a.jenisInduk where a.jenisUnit.id = :jenisUnitId")
    List<AturanInduk> findByJenisUnitId(@Param("jenisUnitId") UUID jenisUnitId);

    void deleteByJenisUnitId(UUID jenisUnitId);

    @Query(value = """
        select exists (
            select 1
            from unit_induk ui
            join unit u on u.id = ui.unit_id
            join unit p on p.id = ui.induk_id
            where u.jenis_unit_id = :jenisUnitId
              and p.jenis_unit_id = :jenisIndukId
        )
        """, nativeQuery = true)
    boolean dipakaiOlehUnit(@Param("jenisUnitId") UUID jenisUnitId, @Param("jenisIndukId") UUID jenisIndukId);
}
