package id.ac.tazkia.tatakelola.kegiatan;

import java.util.UUID;

/**
 * A module whose follow-ups need verification before they close (Module 9 B5: an audit
 * nonconformity). Closing such a follow-up leaves it waiting for verification, still counted open.
 */
public interface VerifikasiTindakLanjut {

    boolean perlu(UUID tindakLanjut);
}
