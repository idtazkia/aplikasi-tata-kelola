package id.ac.tazkia.tatakelola.bersama;

import java.time.LocalDate;
import java.util.List;

/**
 * Things a person has to do, shown on the home page (Module 12, HOM-10). Each module answers for
 * its own records, so the home page knows no module's tables.
 */
public interface SumberTugas {

    /**
     * One thing to do. {@code tenggat}: null when nothing sets a date, so someone simply waits;
     * {@code tautan}: the page where it is done.
     */
    record Tugas(String judul, String keterangan, LocalDate tenggat, String tautan) {
    }

    /**
     * What the person has to do on {@code t}. Dated work that is due after {@code batas} is left out;
     * a source with a longer lead time, such as an accreditation that ends, uses its own.
     */
    List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas);
}
