package id.ac.tazkia.tatakelola.mutu;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/**
 * A search for the records that answer a checklist item of the first kind (QC-23, design B4):
 * written in code, named on the item, with its parameters as data. It returns references (Module 5
 * A7) to records of this application held by the auditee's unit or about it in the audit's period.
 */
public interface PencariBukti {

    /** The name an item gives, such as {@code kegiatan_lengkap}. */
    String kode();

    /** Refuses parameters the search cannot use, with a {@code PerubahanDitolak}. */
    void periksaParameter(JsonNode parameter);

    List<String> cari(JsonNode parameter, UUID unit, LocalDate mulai, LocalDate sampai);
}
