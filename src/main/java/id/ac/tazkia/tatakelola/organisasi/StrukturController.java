package id.ac.tazkia.tatakelola.organisasi;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * As-of-date views of the organization structure, reporting chart, vacancies, facts without a
 * decree, policy warnings, and unit history (ORG-06, ORG-08a, ORG-16 to ORG-20a, ORG-26).
 */
@Controller
@RequestMapping("/struktur")
class StrukturController {

    private final StrukturService service;

    StrukturController(StrukturService service) {
        this.service = service;
    }

    @GetMapping
    String pohon(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                 Model model) {
        LocalDate tgl = tanggal != null ? tanggal : LocalDate.now();
        model.addAttribute("tanggal", tgl);
        model.addAttribute("pohon", service.pohonUnit(tgl));
        return "struktur/pohon";
    }

    @GetMapping("/bagan")
    String bagan(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                 Model model) {
        LocalDate tgl = tanggal != null ? tanggal : LocalDate.now();
        model.addAttribute("tanggal", tgl);
        model.addAttribute("bagan", service.baganGarisLapor(tgl));
        return "struktur/bagan";
    }

    @GetMapping("/kosong")
    String kosong(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                  Model model) {
        LocalDate tgl = tanggal != null ? tanggal : LocalDate.now();
        model.addAttribute("tanggal", tgl);
        model.addAttribute("daftar", service.jabatanKosong(tgl));
        return "struktur/kosong";
    }

    @GetMapping("/tanpa-sk")
    String tanpaSk(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                   @RequestParam(defaultValue = "false") boolean impor,
                   Model model) {
        LocalDate tgl = tanggal != null ? tanggal : LocalDate.now();
        model.addAttribute("tanggal", tgl);
        model.addAttribute("impor", impor);
        model.addAttribute("daftar", service.faktaTanpaSk(tgl, impor));
        return "struktur/tanpa-sk";
    }

    @GetMapping("/peringatan")
    String peringatan(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                      Model model) {
        LocalDate tgl = tanggal != null ? tanggal : LocalDate.now();
        model.addAttribute("tanggal", tgl);
        model.addAttribute("daftar", service.peringatanPada(tgl));
        return "struktur/peringatan";
    }

    @GetMapping("/unit/{id}")
    String riwayatUnit(@PathVariable UUID id, Model model) {
        model.addAttribute("riwayat", service.riwayatUnit(id));
        return "struktur/riwayat-unit";
    }
}
