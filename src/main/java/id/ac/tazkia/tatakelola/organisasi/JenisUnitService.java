package id.ac.tazkia.tatakelola.organisasi;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Transactional operations for unit types and their allowed parent rules (ORG-02, ORG-28).
 * Kept outside the controller so database constraint failures can be caught after rollback
 * without triggering {@code UnexpectedRollbackException}.
 */
@Service
class JenisUnitService {

    private final JenisUnitRepository jenisRepo;
    private final AturanIndukRepository aturanRepo;

    JenisUnitService(JenisUnitRepository jenisRepo, AturanIndukRepository aturanRepo) {
        this.jenisRepo = jenisRepo;
        this.aturanRepo = aturanRepo;
    }

    @Transactional(readOnly = true)
    List<JenisUnit> semuaUrutKode() {
        return jenisRepo.findAllByOrderByKode();
    }

    @Transactional(readOnly = true)
    Map<UUID, List<JenisUnit>> petaAturanInduk() {
        Map<UUID, List<JenisUnit>> peta = new LinkedHashMap<>();
        for (AturanInduk aturan : aturanRepo.findAllDenganJenis()) {
            peta.computeIfAbsent(aturan.getJenisUnit().getId(), ignored -> new java.util.ArrayList<>())
                .add(aturan.getJenisInduk());
        }
        return peta;
    }

    @Transactional(readOnly = true)
    JenisUnit cari(UUID id) {
        return jenisRepo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "jenis unit " + id + " tidak ada"));
    }

    @Transactional(readOnly = true)
    List<UUID> indukIds(UUID jenisUnitId) {
        return aturanRepo.findIndukIdsByJenisUnitId(jenisUnitId);
    }

    @Transactional
    void simpanBaru(JenisUnitForm form) {
        List<JenisUnit> indukList = muatIndukSah(form.indukIds());
        JenisUnit jenis = jenisRepo.saveAndFlush(new JenisUnit(form.kode(), form.nama()));
        if (!indukList.isEmpty()) {
            aturanRepo.saveAll(indukList.stream().map(induk -> new AturanInduk(jenis, induk)).toList());
            aturanRepo.flush();
        }
    }

    @Transactional
    void simpanUbah(UUID id, JenisUnitForm form) {
        JenisUnit jenis = cari(id);
        List<JenisUnit> targetInduk = muatIndukSah(form.indukIds());
        Set<UUID> targetIds = new LinkedHashSet<>(form.indukIds());

        List<AturanInduk> ada = aturanRepo.findByJenisUnitId(id);
        Set<UUID> adaIds = new LinkedHashSet<>();
        List<AturanInduk> dihapus = new java.util.ArrayList<>();

        for (AturanInduk aturan : ada) {
            UUID indukId = aturan.getJenisInduk().getId();
            adaIds.add(indukId);
            if (!targetIds.contains(indukId)) {
                if (aturanRepo.dipakaiOlehUnit(id, indukId)) {
                    throw new AturanIndukDipakaiException(aturan.getJenisInduk().getKode());
                }
                dihapus.add(aturan);
            }
        }

        jenis.ubah(form.kode(), form.nama());
        jenisRepo.saveAndFlush(jenis);

        if (!dihapus.isEmpty()) {
            aturanRepo.deleteAllInBatch(dihapus);
        }
        List<AturanInduk> ditambah = targetInduk.stream()
            .filter(induk -> !adaIds.contains(induk.getId()))
            .map(induk -> new AturanInduk(jenis, induk))
            .toList();
        if (!ditambah.isEmpty()) {
            aturanRepo.saveAll(ditambah);
        }
        aturanRepo.flush();
    }

    @Transactional
    String hapus(UUID id) {
        JenisUnit jenis = cari(id);
        String kode = jenis.getKode();
        // Remove this type's own parent rules first; if any unit uses this type or another type
        // lists it as an allowed parent, the foreign key on jenis_unit still refuses the delete.
        aturanRepo.deleteByJenisUnitId(id);
        aturanRepo.flush();
        jenisRepo.delete(jenis);
        jenisRepo.flush();
        return kode;
    }

    private List<JenisUnit> muatIndukSah(List<UUID> indukIds) {
        if (indukIds.isEmpty()) {
            return List.of();
        }
        List<JenisUnit> ditemukan = jenisRepo.findAllById(indukIds);
        if (ditemukan.size() != indukIds.size()) {
            throw new IndukTidakDitemukanException();
        }
        return ditemukan;
    }

    static final class IndukTidakDitemukanException extends RuntimeException {
    }

    static final class AturanIndukDipakaiException extends RuntimeException {
        private final String kodeInduk;

        AturanIndukDipakaiException(String kodeInduk) {
            this.kodeInduk = kodeInduk;
        }

        String kodeInduk() {
            return kodeInduk;
        }
    }
}
