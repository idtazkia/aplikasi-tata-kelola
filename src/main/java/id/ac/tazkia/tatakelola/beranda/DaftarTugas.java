package id.ac.tazkia.tatakelola.beranda;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/** What a person has to do, most urgent first (HOM-10, HOM-12). */
@Component
public class DaftarTugas {

    /**
     * The order of urgency. Work without a date comes after today's and before what is due later:
     * someone is already waiting for it.
     */
    public enum Desakan { terlambat, hari_ini, menunggu, mendatang }

    public record Butir(SumberTugas.Jenis jenis, String judul, String keterangan, LocalDate tenggat, String tautan, Desakan desakan, String sisa) {
    }

    /** A kind with the number of its lines. */
    public record Saringan(SumberTugas.Jenis jenis, int jumlah) {
    }

    private final List<SumberTugas> sumber;
    private final PengaturanBeranda pengaturan;
    private final Clock jam;

    DaftarTugas(List<SumberTugas> sumber, PengaturanBeranda pengaturan, Clock jam) {
        this.sumber = sumber;
        this.pengaturan = pengaturan;
        this.jam = jam;
    }

    public int hari() {
        return pengaturan.hariTugas();
    }

    public List<Butir> untuk(Pengguna p) {
        LocalDate t = LocalDate.now(jam);
        return tanpaGanda(semua(p, t, t.plusDays(pengaturan.hariTugas())));
    }

    /** The lines of one kind; an obligation stays in its own list when its activity is in another. */
    public List<Butir> untuk(Pengguna p, SumberTugas.Jenis jenis) {
        LocalDate t = LocalDate.now(jam);
        return tanpaGanda(saring(semua(p, t, t.plusDays(pengaturan.hariTugas())), jenis));
    }

    /** What is due after the lines of {@link #untuk(Pengguna, SumberTugas.Jenis)}, up to a year ahead. */
    public List<Butir> berikutnya(Pengguna p, SumberTugas.Jenis jenis) {
        LocalDate t = LocalDate.now(jam);
        Set<Butir> kini = new HashSet<>(saring(semua(p, t, t.plusDays(pengaturan.hariTugas())), jenis));
        return tanpaGanda(saring(semua(p, t, t.plusYears(1)), jenis)).stream().filter(b -> !kini.contains(b)).toList();
    }

    /** The kinds the person has something of, with the number of lines each filter shows. */
    public List<Saringan> saringan(Pengguna p) {
        LocalDate t = LocalDate.now(jam);
        List<Butir> semua = semua(p, t, t.plusDays(pengaturan.hariTugas()));
        return Arrays.stream(SumberTugas.Jenis.values()).map(j -> new Saringan(j, tanpaGanda(saring(semua, j)).size()))
            .filter(s -> s.jumlah() > 0).toList();
    }

    private static List<Butir> saring(List<Butir> semua, SumberTugas.Jenis jenis) {
        return semua.stream().filter(b -> b.jenis() == jenis).toList();
    }

    private List<Butir> semua(Pengguna p, LocalDate t, LocalDate batas) {
        return sumber.stream().flatMap(s -> s.tugas(p, t, batas).stream()).map(x -> butir(x, t))
            .sorted(Comparator.comparing(Butir::desakan)
                .thenComparing(Butir::tenggat, Comparator.nullsFirst(Comparator.naturalOrder())).thenComparing(Butir::judul)).toList();
    }

    private static List<Butir> tanpaGanda(List<Butir> semua) {
        // An activity registered for an obligation is named by both modules; the more urgent of the two stays.
        Set<String> halaman = new HashSet<>();
        return semua.stream().filter(b -> !b.tautan().startsWith("/kegiatan/") || halaman.add(b.tautan())).toList();
    }

    private static Butir butir(SumberTugas.Tugas x, LocalDate t) {
        Desakan d;
        String sisa;
        if (x.tenggat() == null) {
            d = Desakan.menunggu;
            sisa = "Menunggu tindakan";
        } else {
            long hari = ChronoUnit.DAYS.between(t, x.tenggat());
            d = hari < 0 ? Desakan.terlambat : hari == 0 ? Desakan.hari_ini : Desakan.mendatang;
            sisa = hari < 0 ? "Terlambat " + -hari + " hari" : hari == 0 ? "Hari ini" : hari == 1 ? "Besok" : hari + " hari lagi";
        }
        return new Butir(x.jenis(), x.judul(), x.keterangan(), x.tenggat(), x.tautan(), d, sisa);
    }
}
