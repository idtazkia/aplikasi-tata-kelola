package id.ac.tazkia.tatakelola.beranda;

import id.ac.tazkia.tatakelola.bahan.KueriBahan;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberAcara;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The page after signing in (Module 12): what the person has to do, and the institution's calendar.
 * {@code tugas} filters the list by kind (Module 13, UI-11).
 * {@code bulan} ("2027-01") shows a month, {@code tahun} a whole year; neither, the current month.
 */
@Controller
class BerandaController {

    private final DaftarTugas tugas;
    private final KalenderInstitusi kalender;
    private final KueriOrganisasi organisasi;
    private final KueriBahan bahan;
    private final Clock jam;

    BerandaController(DaftarTugas tugas, KalenderInstitusi kalender, KueriOrganisasi organisasi, KueriBahan bahan, Clock jam) {
        this.tugas = tugas;
        this.kalender = kalender;
        this.organisasi = organisasi;
        this.bahan = bahan;
        this.jam = jam;
    }

    /** Pages of their own until Module 13; links in old notifications and bookmarks lead to the filter. */
    @GetMapping("/persetujuan")
    String persetujuan() {
        return "redirect:/?tugas=" + SumberTugas.Jenis.persetujuan;
    }

    @GetMapping("/kewajiban/saya")
    String kewajiban() {
        return "redirect:/?tugas=" + SumberTugas.Jenis.kewajiban;
    }

    @GetMapping("/")
    String beranda(@RequestParam(required = false) YearMonth bulan, @RequestParam(required = false) Integer tahun,
                   @RequestParam(required = false) UUID unit, @RequestParam(required = false) SumberAcara.Jenis jenis,
                   @RequestParam(name = "tugas", required = false) SumberTugas.Jenis jenisTugas,
                   @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        LocalDate t = LocalDate.now(jam);
        model.addAttribute("tugas", jenisTugas == null ? tugas.untuk(pengguna) : tugas.untuk(pengguna, jenisTugas));
        model.addAttribute("jenisTugas", jenisTugas);
        // An account without a person, such as the installation's, belongs to no unit.
        model.addAttribute("bahan", pengguna.orangId() == null ? List.of() : bahan.beranda(pengguna.orangId()));
        model.addAttribute("saringan", tugas.saringan(pengguna));
        model.addAttribute("berikutnya", jenisTugas == null ? List.of() : tugas.berikutnya(pengguna, jenisTugas));
        model.addAttribute("hariTugas", tugas.hari());
        model.addAttribute("unit", unit);
        model.addAttribute("jenis", jenis);
        model.addAttribute("daftarUnit", organisasi.struktur(t));
        model.addAttribute("daftarJenis", SumberAcara.Jenis.values());
        model.addAttribute("bulanIni", YearMonth.from(t));
        if (tahun != null) {
            model.addAttribute("tahun", tahun);
            model.addAttribute("perBulan", kalender.tahun(tahun, unit, jenis));
        } else {
            YearMonth b = bulan == null ? YearMonth.from(t) : bulan;
            model.addAttribute("bulan", b);
            model.addAttribute("minggu", kalender.bulan(b, unit, jenis));
        }
        return "beranda";
    }
}
