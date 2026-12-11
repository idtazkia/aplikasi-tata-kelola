package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** A person's own API tokens (ACT-81): make, list, revoke. The secret is shown once, after making. */
@Controller
@RequestMapping("/akun/token")
class TokenController {

    private final LayananToken layanan;
    private final PengaturanApi pengaturan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    TokenController(LayananToken layanan, PengaturanApi pengaturan, PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.pengaturan = pengaturan;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    @GetMapping
    String daftar(Model model) {
        model.addAttribute("daftar", layanan.milik());
        model.addAttribute("maksHari", pengaturan.tokenMaksHari());
        model.addAttribute("batas", LocalDate.now(jam).plusDays(pengaturan.tokenMaksHari()));
        return "akses/token";
    }

    @PostMapping
    String buat(@RequestParam String nama, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                LocalDate berakhir, RedirectAttributes redirect) {
        try {
            redirect.addFlashAttribute("rahasia", layanan.buat(nama, berakhir));
            redirect.addFlashAttribute("pesan", "Token dibuat. Salin sekarang; token ini tidak ditampilkan lagi.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/akun/token";
    }

    @PostMapping("/{id}/cabut")
    String cabut(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            layanan.cabut(id);
            redirect.addFlashAttribute("pesan", "Token dicabut.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/akun/token";
    }
}
