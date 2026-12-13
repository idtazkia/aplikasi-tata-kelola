package id.ac.tazkia.tatakelola.bahan;

import java.util.UUID;

/**
 * Told when material for lecturers or students is published, replaced, or withdrawn, inside that
 * transaction (design E15). Staff material is not offered to other applications.
 */
public interface PengamatBahan {

    /** {@code status}: {@code terbit} or {@code ditarik}; {@code versi} 1 is the first publication. */
    record Berubah(UUID id, int versi, String status, String kodePddikti, String kelompok) {
    }

    void berubah(Berubah b);
}
