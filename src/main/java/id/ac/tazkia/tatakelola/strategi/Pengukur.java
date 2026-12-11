package id.ac.tazkia.tatakelola.strategi;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/**
 * A measure of a computed indicator (design A3): code shipped in a release, named by
 * {@code indikator.pengukur}, with its parameters as data. The value opens to the records it counted.
 */
public interface Pengukur {

    /**
     * A value with the references counted. {@code nilai} or {@code peringkat} is null when the measure
     * has nothing to count for the unit and period; {@code catatan} then says why.
     */
    record Hasil(BigDecimal nilai, Integer peringkat, List<String> rujukan, String catatan) {
    }

    String kode();

    /** Refuses, with a {@code PerubahanDitolak}, parameters the measure cannot use. */
    void periksaParameter(JsonNode parameter);

    /** Whether the measure computes a value for this unit itself; otherwise its value is aggregated from its children. */
    boolean berlakuUntuk(UUID unit, LocalDate tanggal);

    Hasil hitung(JsonNode parameter, UUID unit, LocalDate mulai, LocalDate akhir, LocalDate hariIni);
}
