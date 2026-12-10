package id.ac.tazkia.tatakelola.bersama;

import java.time.LocalDate;
import org.springframework.stereotype.Component;

/** Dates in templates: {@code ${@tgl.format(tanggal, presisi)}}. */
@Component("tgl")
public class FormatTanggal {

    public String format(LocalDate tanggal, String presisi) {
        return TanggalBerpresisi.format(tanggal, presisi);
    }

    public String hari(LocalDate tanggal) {
        return tanggal == null ? "" : TanggalBerpresisi.format(tanggal, "hari");
    }
}
