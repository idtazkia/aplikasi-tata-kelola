package id.ac.tazkia.tatakelola.bersama;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Dates in templates: {@code ${@tgl.format(tanggal, presisi)}}. Moments are shown in the
 * application clock's zone (Asia/Jakarta), whatever offset the database driver returned them in.
 */
@Component("tgl")
public class FormatTanggal {

    private final ZoneId zona;

    public FormatTanggal(Clock jam) {
        this.zona = jam.getZone();
    }

    public String format(LocalDate tanggal, String presisi) {
        return TanggalBerpresisi.format(tanggal, presisi);
    }

    private static final DateTimeFormatter WAKTU =
        DateTimeFormatter.ofPattern("d MMMM yyyy HH:mm", Locale.forLanguageTag("id"));
    private static final DateTimeFormatter WAKTU_DETIK =
        DateTimeFormatter.ofPattern("d MMMM yyyy HH:mm:ss", Locale.forLanguageTag("id"));

    /** A moment, with Indonesian month names: 10 Desember 2026 11:54. */
    public String waktu(OffsetDateTime w) {
        return w == null ? "" : WAKTU.format(w.atZoneSameInstant(zona));
    }

    public String waktuDetik(OffsetDateTime w) {
        return w == null ? "" : WAKTU_DETIK.format(w.atZoneSameInstant(zona));
    }

    public String hari(LocalDate tanggal) {
        return tanggal == null ? "" : TanggalBerpresisi.format(tanggal, "hari");
    }

    private static final DateTimeFormatter BULAN = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("id"));
    private static final DateTimeFormatter HARI_BULAN = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("id"));

    /** A month: Januari 2027. */
    public String bulan(YearMonth bulan) {
        return BULAN.format(bulan);
    }

    /** A day within a year already named on the page: 5 Jan. */
    public String hariBulan(LocalDate tanggal) {
        return HARI_BULAN.format(tanggal);
    }
}
