package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Label;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;

/** The user's own access: roles, and the positions exercised on a date (ACC-11). */
@Controller
class SayaController {

    private final KueriAkses kueri;
    private final Clock jam;

    SayaController(KueriAkses kueri, Clock jam) {
        this.kueri = kueri;
        this.jam = jam;
    }

    @GetMapping("/saya")
    String saya(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        if (tanggal == null) {
            return "redirect:/saya?tanggal=" + LocalDate.now(jam);
        }
        model.addAttribute("tanggal", tanggal);
        model.addAttribute("namaPeran", pengguna.peran().stream().sorted().map(Peran::nama).toList());
        model.addAttribute("jabatan", pengguna.orangId() == null ? List.of()
            : kueri.jabatanBerwenang(pengguna.orangId(), tanggal));
        return "saya";
    }
}
