package id.ac.tazkia.tatakelola.organisasi;

import java.util.UUID;

/** Refuses the dissolution of a unit another module still needs, with {@link PerubahanDitolak}. */
public interface PenjagaPembubaran {

    void periksa(UUID unit);
}
