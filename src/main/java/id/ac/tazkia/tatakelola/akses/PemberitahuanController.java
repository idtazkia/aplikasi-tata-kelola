package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;

/** The signed-in person's notifications. The installation account has no person and none. */
@Controller
class PemberitahuanController {

    private final Pemberitahuan pemberitahuan;

    PemberitahuanController(Pemberitahuan pemberitahuan) {
        this.pemberitahuan = pemberitahuan;
    }

    @GetMapping("/pemberitahuan")
    String daftar(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", pengguna.orangId() == null ? java.util.List.of()
            : pemberitahuan.untuk(pengguna.orangId(), 100));
        return "akses/pemberitahuan";
    }

    @PostMapping("/pemberitahuan/dibaca")
    String dibaca(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        if (pengguna.orangId() != null) {
            pemberitahuan.tandaiDibaca(pengguna.orangId());
        }
        return "redirect:/pemberitahuan";
    }
}
