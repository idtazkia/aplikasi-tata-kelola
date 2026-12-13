package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;

/** The signed-in person's notifications. The installation account has no person and none. */
@Controller
class PemberitahuanController {

    private final Pemberitahuan pemberitahuan;
    private final KueriAkses kueri;

    PemberitahuanController(Pemberitahuan pemberitahuan, KueriAkses kueri) {
        this.pemberitahuan = pemberitahuan;
        this.kueri = kueri;
    }

    @GetMapping("/pemberitahuan")
    String daftar(@RequestParam(required = false) String status, @RequestParam(required = false) Integer hal,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        boolean baru = "baru".equals(status);
        UUID orang = pengguna.orangId();
        model.addAttribute("baru", baru);
        model.addAttribute("daftar", orang == null ? Halaman.dari(List.of(), hal) : kueri.pemberitahuan(orang, baru, hal));
        model.addAttribute("belumDibaca", orang == null ? 0 : pemberitahuan.belumDibaca(orang));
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
