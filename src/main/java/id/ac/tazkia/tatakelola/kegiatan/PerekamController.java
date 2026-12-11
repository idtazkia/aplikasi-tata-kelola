package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Recorder grants per unit (R2; design section 3), for the system administrator. */
@Controller
@RequestMapping("/akses/perekam")
class PerekamController {

    private final LayananKegiatan layanan;
    private final KueriKegiatan kueri;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    PerekamController(LayananKegiatan layanan, KueriKegiatan kueri, PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    @GetMapping
    String daftar(Model model) {
        model.addAttribute("daftar", kueri.perekam());
        model.addAttribute("daftarPegawai", kueri.pegawai(""));
        model.addAttribute("daftarUnit", kueri.unit(""));
        return "kegiatan/perekam";
    }

    @PostMapping
    String beri(@RequestParam UUID orang, @RequestParam UUID unit, @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi(redirect, "Hak perekam diberikan.", () -> layanan.beriPerekam(orang, unit, alasan));
    }

    @PostMapping("/{id}/cabut")
    String cabut(@PathVariable UUID id, @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi(redirect, "Hak perekam dicabut.", () -> layanan.cabutPerekam(id, alasan));
    }

    private String aksi(RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/akses/perekam";
    }
}
