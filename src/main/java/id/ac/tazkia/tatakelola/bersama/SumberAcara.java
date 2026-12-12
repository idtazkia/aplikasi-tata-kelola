package id.ac.tazkia.tatakelola.bersama;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Dates of the institution's calendar (Module 12, HOM-20); each module answers for its own records. */
public interface SumberAcara {

    /** Kinds, in the order of the legend; the key is the CSS class and the filter's value. */
    enum Jenis {
        kewajiban("Kewajiban"), kegiatan("Kegiatan"), akademik("Kalender akademik"), akreditasi("Akreditasi"), libur("Hari libur");

        private final String nama;

        Jenis(String nama) {
            this.nama = nama;
        }

        public String nama() {
            return nama;
        }
    }

    /** The state of an obligation's date worked out from its schedule, before anything is recorded for it. */
    String DIRENCANAKAN = "direncanakan";

    /**
     * {@code unitId} null: for the whole institution. {@code status}: an obligation's state, null for
     * other kinds. {@code tautan}: null when no page shows it. {@code menggantikan}: the page of the
     * activity registered for this entry, so the same date is not shown twice.
     */
    record Acara(Jenis jenis, LocalDate mulai, LocalDate selesai, String judul, UUID unitId, String unit, String status,
                 String tautan, String menggantikan) {

        public Acara(Jenis jenis, LocalDate mulai, LocalDate selesai, String judul, UUID unitId, String unit, String status, String tautan) {
            this(jenis, mulai, selesai, judul, unitId, unit, status, tautan, null);
        }
    }

    /** Everything that touches the range, both ends included. */
    List<Acara> acara(LocalDate dari, LocalDate sampai);
}
