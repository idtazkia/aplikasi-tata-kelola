package id.ac.tazkia.tatakelola.organisasi;

import java.time.LocalDate;
import java.util.List;

/**
 * Told, in the same transaction, that organization data changed: a change set was enacted or a
 * recorded fact corrected. Implemented by the module that passes it on (Module 11, INT-44).
 */
public interface PengamatOrganisasi {

    /** {@code jenis}: the kinds of item, or {@code koreksi}; {@code berlaku}: from which date it holds. */
    void berubah(List<String> jenis, LocalDate berlaku);
}
