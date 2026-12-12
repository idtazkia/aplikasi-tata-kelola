package id.ac.tazkia.tatakelola.organisasi;

import java.util.UUID;

/**
 * Whether Tawqi already knows a position by its code. Asked by the change-set item
 * {@code tetapkan_kode_tawqi}; answered by the module that talks to Tawqi, so that this one does
 * not depend on it.
 */
public interface PenjagaKodeTawqi {

    boolean terpakai(UUID jabatan, String kode);
}
