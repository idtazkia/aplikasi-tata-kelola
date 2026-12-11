package id.ac.tazkia.tatakelola.keputusan;

import java.util.UUID;

/**
 * What another module does with a decree it is attached to (Module 8, design section 5): checks
 * before the decree is sent for signature, and acts in the transaction that enacts it. Implemented
 * by the module that owns the attached records, so this module does not depend on it.
 */
public interface AkibatKeputusan {

    /** Refuses, with a {@code PerubahanDitolak}, a decree whose attached records are not ready. */
    void periksaSebelumAjukan(UUID keputusan);

    /** The decree was signed and set; runs inside the enacting transaction. */
    void ditetapkan(UUID keputusan);
}
