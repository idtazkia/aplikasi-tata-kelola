package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;

/** Change sets awaiting a step the signed-in user can take (ORG-25c). */
@Controller
class PersetujuanController {

    private final LayananPersetujuan persetujuan;

    PersetujuanController(LayananPersetujuan persetujuan) {
        this.persetujuan = persetujuan;
    }

    @GetMapping("/persetujuan")
    String tugas(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", persetujuan.tugas(pengguna));
        return "persetujuan/tugas";
    }
}
