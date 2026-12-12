package id.ac.tazkia.tatakelola.strategi;

import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.LocalDate;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The dates of an indicator's period (STR-20): a year {@code 2027}, an academic year
 * {@code 2027/2028}, or a semester {@code 20271} (odd) or {@code 20272} (even) of 2027/2028.
 * Academic periods take their dates from the academic calendar in force (Module 7); a year without
 * a calendar is refused, not guessed.
 */
public record PeriodeIndikator(String teks, LocalDate mulai, LocalDate akhir) {

    public static PeriodeIndikator dari(JdbcClient db, String jenis, String teks) {
        if (teks == null) {
            throw new PerubahanDitolak("periode_wajib", "Periode wajib diisi.");
        }
        switch (jenis) {
            case "tahun" -> {
                if (!teks.matches("[0-9]{4}")) {
                    throw salah(jenis, teks);
                }
                int t = Integer.parseInt(teks);
                return new PeriodeIndikator(teks, LocalDate.of(t, 1, 1), LocalDate.of(t, 12, 31));
            }
            case "tahun_akademik" -> {
                if (!teks.matches("[0-9]{4}/[0-9]{4}")
                        || Integer.parseInt(teks.substring(5)) != Integer.parseInt(teks.substring(0, 4)) + 1) {
                    throw salah(jenis, teks);
                }
                return new PeriodeIndikator(teks, kalender(db, teks, "ganjil", "mulai_semester"),
                    kalender(db, teks, "genap", "akhir_semester"));
            }
            case "semester" -> {
                if (!teks.matches("[0-9]{4}[12]")) {
                    throw salah(jenis, teks);
                }
                int t = Integer.parseInt(teks.substring(0, 4));
                String ta = t + "/" + (t + 1);
                String smt = teks.endsWith("1") ? "ganjil" : "genap";
                return new PeriodeIndikator(teks, kalender(db, ta, smt, "mulai_semester"), kalender(db, ta, smt, "akhir_semester"));
            }
            default -> throw new IllegalStateException("jenis periode tidak dikenal: " + jenis);
        }
    }

    private static LocalDate kalender(JdbcClient db, String ta, String semester, String acuan) {
        return db.sql("select t from (select tanggal_akademik(?, ?, ?) as t) x where t is not null").params(ta, semester, acuan).query(LocalDate.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("periode_kalender_tidak_ada",
                "Kalender akademik " + ta + " belum ditetapkan; periode " + semester + " tidak dapat dihitung."));
    }

    private static PerubahanDitolak salah(String jenis, String teks) {
        return new PerubahanDitolak("periode_sah", "Periode " + teks + " tidak sesuai jenis periode " + jenis
            + " (tahun 2027, tahun akademik 2027/2028, semester 20271 atau 20272).");
    }
}
