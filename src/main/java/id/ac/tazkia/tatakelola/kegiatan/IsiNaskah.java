package id.ac.tazkia.tatakelola.kegiatan;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What another module adds to one internal document template (Module 7 design A2): its own checks
 * when the draft is written, the fields as the template shows them, and what follows its
 * signature, run in the signing transaction. The academic calendar is the first.
 */
public interface IsiNaskah {

    /** The template code, as {@code jenis_artefak.naskah}. */
    String naskah();

    /** Refuses a draft with a {@code PerubahanDitolak}; the acting account is {@code Pelaku}. */
    void periksa(UUID kegiatanId, Map<String, Object> isi);

    /**
     * Refuses to submit a draft whose content moved on since it was written; {@code penanda}: its
     * signing positions in order.
     */
    void periksaAjukan(UUID naskahId, UUID kegiatanId, Map<String, Object> isi, List<UUID> penanda);

    /** The fields as the template reads them. */
    Map<String, Object> tampilan(Map<String, Object> isi);

    /** The document was signed by all its signers. */
    void ditandatangani(UUID naskahId, UUID kegiatanId, Map<String, Object> isi);
}
