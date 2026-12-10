package id.ac.tazkia.tatakelola.bersama;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * A date as precise as it is known (ORG-11b): "10 Juni 2003", "Februari 2024", or "2026". A date
 * known only to the month or year is stored as the first day of that period and never shown as
 * that day.
 */
public final class TanggalBerpresisi {

    private static final Locale ID = Locale.forLanguageTag("id-ID");
    private static final DateTimeFormatter HARI = DateTimeFormatter.ofPattern("d MMMM yyyy", ID);
    private static final DateTimeFormatter BULAN = DateTimeFormatter.ofPattern("MMMM yyyy", ID);

    private TanggalBerpresisi() {
    }

    public static String format(LocalDate tanggal, String presisi) {
        return switch (presisi) {
            case "hari" -> HARI.format(tanggal);
            case "bulan" -> BULAN.format(tanggal);
            case "tahun" -> String.valueOf(tanggal.getYear());
            default -> throw new IllegalArgumentException("presisi tanggal tidak dikenal: " + presisi);
        };
    }
}
