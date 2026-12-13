package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.integrasi.KueriPermintaan;
import id.ac.tazkia.tatakelola.keputusan.KueriKeputusan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.register.KueriRegister;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** The menu of a person (Module 13 design section 3): the entries of their roles, by kind of work. */
@Component
public class MenuPengguna {

    public record Entri(Izin izin, String nama, String alamat, int lencana, boolean kini) {
    }

    /** {@code terbuka}: shown unfolded when the page loads. */
    public record Grup(String nama, boolean terbuka, List<Entri> entri) {
    }

    /** Pages whose address does not start with that of their entry. */
    private static final Map<String, Izin> LAIN = Map.of(
        "/mutu/auditi", Izin.LIHAT_AUDIT,
        "/kewajiban/jatuh-tempo", Izin.LIHAT_JATUH_TEMPO,
        "/kewajiban/baru", Izin.LIHAT_KEWAJIBAN);

    private final HakAkses hak;
    private final LayananPersetujuan persetujuan;
    private final KueriRegister register;
    private final KueriKeputusan keputusan;
    private final KueriPermintaan permintaan;

    MenuPengguna(HakAkses hak, LayananPersetujuan persetujuan, KueriRegister register, KueriKeputusan keputusan,
                 KueriPermintaan permintaan) {
        this.hak = hak;
        this.persetujuan = persetujuan;
        this.register = register;
        this.keputusan = keputusan;
        this.permintaan = permintaan;
    }

    /** {@code jenis}: the request parameter that tells the standards from the other plans. */
    public List<Grup> untuk(Pengguna p, String jalur, String jenis) {
        Optional<Izin> kini = kini(jalur, jenis);
        return hak.menu(p.peran()).entrySet().stream().map(g -> {
            List<Entri> entri = g.getValue().stream().map(i -> new Entri(i, i.nama(), i.alamat(), lencana(i, p),
                kini.filter(i::equals).isPresent())).toList();
            boolean terbuka = g.getKey() == Izin.GrupMenu.CARI || g.getKey() == Izin.GrupMenu.KERJA
                || entri.stream().anyMatch(Entri::kini);
            return new Grup(g.getKey().nama(), terbuka, entri);
        }).toList();
    }

    /** The entry with the longest address the page stands under. */
    static Optional<Izin> kini(String jalur, String jenis) {
        if (jalur.equals("/")) {
            return Optional.of(Izin.BERANDA);
        }
        if (jalur.equals("/strategi") && "standar".equals(jenis)) {
            return Optional.of(Izin.LIHAT_STANDAR);
        }
        Optional<Izin> lain = LAIN.entrySet().stream().filter(x -> dalam(jalur, x.getKey())).map(Map.Entry::getValue).findFirst();
        return lain.isPresent() ? lain : Arrays.stream(Izin.values())
            .filter(i -> i.alamat() != null && i != Izin.BERANDA && dalam(jalur, i.alamat()))
            .max(Comparator.comparingInt(i -> i.alamat().length()));
    }

    private static boolean dalam(String jalur, String alamat) {
        return jalur.equals(alamat) || jalur.startsWith(alamat + "/");
    }

    /** What waits behind an entry, for whoever can act on it. */
    private int lencana(Izin i, Pengguna p) {
        return switch (i) {
            case LIHAT_TUGAS_PERSETUJUAN -> persetujuan.tugas(p).size();
            // Decrees near an end (DEC-23).
            case LIHAT_KEPUTUSAN -> p.boleh(Izin.KELOLA_KEPUTUSAN_SEMUA) ? keputusan.peringatan().size() : 0;
            // Reserved numbers past their limit without a file (REG-22).
            case LIHAT_NOMOR -> p.boleh(Izin.KELOLA_NOMOR) ? register.jumlahCadanganTerlambat() : 0;
            // Requests of other applications that wait for someone here, and events that failed (Module 11).
            case KELOLA_PERMINTAAN -> permintaan.jumlahPerluTindakan();
            default -> 0;
        };
    }
}
