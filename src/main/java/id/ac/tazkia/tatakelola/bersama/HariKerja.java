package id.ac.tazkia.tatakelola.bersama;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Working days (OBL-12): Saturdays, Sundays and the holidays of Module 7 are skipped. */
@Component
public class HariKerja {

    /** {@code tanggal}: the result; {@code tahunTanpaLibur}: the year whose holidays are not entered, when it stopped there (TK-16). */
    public record Hasil(LocalDate tanggal, Integer tahunTanpaLibur) {
    }

    private final JdbcClient db;

    HariKerja(JdbcClient db) {
        this.db = db;
    }

    /** N working days after a date. */
    public Hasil tambah(LocalDate dari, int n) {
        LocalDate d = dari;
        int dihitung = 0;
        Map<Integer, Boolean> adaTahun = new HashMap<>();
        while (dihitung < n) {
            d = d.plusDays(1);
            int y = d.getYear();
            boolean ada = adaTahun.computeIfAbsent(y, x -> db.sql("select exists (select 1 from tahun_libur where tahun = ?)")
                .param(x).query(Boolean.class).single());
            if (!ada) {
                return new Hasil(null, y);
            }
            boolean libur = d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY
                || db.sql("select exists (select 1 from hari_libur where tanggal = ?)").param(d).query(Boolean.class).single();
            if (!libur) {
                dihitung++;
            }
        }
        return new Hasil(d, null);
    }
}
