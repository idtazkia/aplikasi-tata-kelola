package id.ac.tazkia.tatakelola.bersama;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Dates in templates: {@code ${@tgl.format(tanggal, presisi)}}. */
@Component("tgl")
public class FormatTanggal {

    public String format(LocalDate tanggal, String presisi) {
        return TanggalBerpresisi.format(tanggal, presisi);
    }

    private static final DateTimeFormatter WAKTU =
        DateTimeFormatter.ofPattern("d MMMM yyyy HH:mm", Locale.forLanguageTag("id"));
    private static final DateTimeFormatter WAKTU_DETIK =
        DateTimeFormatter.ofPattern("d MMMM yyyy HH:mm:ss", Locale.forLanguageTag("id"));

    /** A moment, with Indonesian month names: 10 Desember 2026 11:54. */
    public String waktu(OffsetDateTime w) {
        return w == null ? "" : WAKTU.format(w);
    }

    public String waktuDetik(OffsetDateTime w) {
        return w == null ? "" : WAKTU_DETIK.format(w);
    }

    public String hari(LocalDate tanggal) {
        return tanggal == null ? "" : TanggalBerpresisi.format(tanggal, "hari");
    }
}
