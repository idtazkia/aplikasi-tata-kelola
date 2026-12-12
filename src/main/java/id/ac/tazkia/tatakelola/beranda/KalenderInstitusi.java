package id.ac.tazkia.tatakelola.beranda;

import id.ac.tazkia.tatakelola.bersama.SumberAcara;
import id.ac.tazkia.tatakelola.bersama.SumberAcara.Acara;
import id.ac.tazkia.tatakelola.bersama.SumberAcara.Jenis;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** The institution's calendar (HOM-20 to HOM-24): a month as a grid of weeks, a year as a list per month. */
@Component
public class KalenderInstitusi {

    /** An activity longer than this is shown on its first and last day only, not on every day between. */
    private static final int HARI_PENUH = 7;

    private static final List<String> STATUS = List.of("terlewat", "terlambat", "menunggu", "berjalan", SumberAcara.DIRENCANAKAN, "terpenuhi", "ditutup");

    /** One line in the calendar. {@code unit}: the unit's name, or how many units share the line. */
    public record Baris(Jenis jenis, String judul, String unit, String status, String tautan, LocalDate mulai, LocalDate selesai) {
    }

    public record Hari(LocalDate tanggal, boolean dalamBulan, boolean hariIni, boolean libur, List<Baris> baris) {
    }

    public record Bulan(YearMonth bulan, List<Baris> baris) {
    }

    private final List<SumberAcara> sumber;
    private final KueriOrganisasi organisasi;
    private final Clock jam;

    KalenderInstitusi(List<SumberAcara> sumber, KueriOrganisasi organisasi, Clock jam) {
        this.sumber = sumber;
        this.organisasi = organisasi;
        this.jam = jam;
    }

    /** Weeks from Monday that cover the month, with the days of the neighbouring months that complete them. */
    public List<List<Hari>> bulan(YearMonth bulan, UUID unit, Jenis jenis) {
        LocalDate dari = bulan.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate sampai = bulan.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        List<Acara> semua = acara(dari, sampai, unit, jenis);
        LocalDate t = LocalDate.now(jam);
        List<List<Hari>> minggu = new ArrayList<>();
        for (LocalDate d = dari; !d.isAfter(sampai); d = d.plusDays(1)) {
            if (d.getDayOfWeek() == DayOfWeek.MONDAY) {
                minggu.add(new ArrayList<>());
            }
            LocalDate h = d;
            List<Acara> padaHari = semua.stream().filter(a -> tampil(a, h)).map(a -> batasTampil(a, h)).toList();
            minggu.getLast().add(new Hari(d, YearMonth.from(d).equals(bulan), d.equals(t),
                d.getDayOfWeek() == DayOfWeek.SUNDAY || semua.stream().anyMatch(a -> a.jenis() == Jenis.libur && a.mulai().equals(h)),
                gabung(padaHari)));
        }
        return minggu;
    }

    /** Each month of the year with what starts in it; what began the year before is in January. */
    public List<Bulan> tahun(int tahun, UUID unit, Jenis jenis) {
        LocalDate awal = LocalDate.of(tahun, 1, 1);
        List<Acara> semua = acara(awal, LocalDate.of(tahun, 12, 31), unit, jenis);
        List<Bulan> hasil = new ArrayList<>();
        for (int b = 1; b <= 12; b++) {
            YearMonth ym = YearMonth.of(tahun, b);
            hasil.add(new Bulan(ym, gabung(semua.stream()
                .filter(a -> YearMonth.from(a.mulai().isBefore(awal) ? awal : a.mulai()).equals(ym)).toList())));
        }
        return hasil;
    }

    /** Entries for the whole institution or a unit above stay when a unit is chosen: they hold for it too. */
    private List<Acara> acara(LocalDate dari, LocalDate sampai, UUID unit, Jenis jenis) {
        List<Acara> semua = sumber.stream().flatMap(s -> s.acara(dari, sampai).stream()).toList();
        Set<String> diganti = semua.stream().filter(a -> jenis == null && a.menggantikan() != null).map(a -> a.menggantikan() + "|" + a.mulai())
            .collect(Collectors.toSet());
        Set<UUID> cakupan = denganInduk(unit);
        return semua.stream()
            .filter(a -> !(a.mulai().equals(a.selesai()) && diganti.contains(a.tautan() + "|" + a.mulai())))
            .filter(a -> a.unitId() == null || cakupan.isEmpty() || cakupan.contains(a.unitId()))
            .filter(a -> jenis == null || a.jenis() == jenis || a.jenis() == Jenis.libur)
            .sorted(Comparator.comparing(Acara::mulai).thenComparing(a -> a.jenis() != Jenis.libur).thenComparing(Acara::jenis)
                .thenComparing(Acara::judul)).toList();
    }

    /** The unit and the units above it today; empty for no choice. */
    private Set<UUID> denganInduk(UUID unit) {
        Map<UUID, UUID> induk = new HashMap<>();
        organisasi.struktur(LocalDate.now(jam)).forEach(u -> induk.put(u.unitId(), u.indukId()));
        Set<UUID> hasil = new HashSet<>();
        for (UUID u = unit; u != null; u = induk.get(u)) {
            hasil.add(u);
        }
        return hasil;
    }

    private static boolean panjang(Acara a) {
        return ChronoUnit.DAYS.between(a.mulai(), a.selesai()) >= HARI_PENUH;
    }

    private static boolean tampil(Acara a, LocalDate h) {
        return panjang(a) ? h.equals(a.mulai()) || h.equals(a.selesai()) : !h.isBefore(a.mulai()) && !h.isAfter(a.selesai());
    }

    private static Acara batasTampil(Acara a, LocalDate h) {
        if (!panjang(a)) {
            return a;
        }
        return new Acara(a.jenis(), a.mulai(), a.selesai(), a.judul() + (h.equals(a.mulai()) ? " (mulai)" : " (selesai)"), a.unitId(),
            a.unit(), a.status(), a.tautan());
    }

    /**
     * The same obligation of several units on the same day becomes one line with the number of units
     * and the state that needs attention most; it leads to the list of that day.
     */
    private static List<Baris> gabung(List<Acara> acara) {
        Map<String, List<Acara>> kelompok = new LinkedHashMap<>();
        for (Acara a : acara) {
            kelompok.computeIfAbsent(a.jenis() == Jenis.kewajiban ? a.mulai() + "|" + a.judul() : "#" + kelompok.size(),
                k -> new ArrayList<>()).add(a);
        }
        return kelompok.values().stream().map(g -> {
            Acara a = g.getFirst();
            if (g.size() == 1) {
                return new Baris(a.jenis(), a.judul(), a.unit(), a.status(), a.tautan(), a.mulai(), a.selesai());
            }
            String status = g.stream().map(Acara::status).min(Comparator.comparing(STATUS::indexOf)).orElseThrow();
            // Planned dates have no list of their own; they lead to the obligation.
            String tautan = g.stream().allMatch(x -> x.status().equals(SumberAcara.DIRENCANAKAN)) ? a.tautan()
                : "/kewajiban/kalender?dari=" + a.mulai() + "&sampai=" + a.mulai();
            return new Baris(a.jenis(), a.judul(), g.size() + " unit", status, tautan, a.mulai(), a.selesai());
        }).toList();
    }
}
