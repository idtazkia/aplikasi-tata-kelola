package id.ac.tazkia.tatakelola.akses;

import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** The sign-in page, with the reason a sign-in was refused or a session ended (ACC-03). */
@Controller
class MasukController {

    /** Refusal codes in words a user can act on; none tells whether an email is recorded. */
    static final Map<String, String> ALASAN = Map.of(
        "email_belum_terverifikasi", "Surel akun Google ini belum terverifikasi.",
        "domain_tidak_diizinkan", "Hanya akun Google institusi yang dapat masuk.",
        "bukan_pegawai", "Hanya pegawai institusi yang tercatat yang dapat masuk. Pegawai yang belum tercatat dapat menghubungi administrator data organisasi.",
        "akun_tidak_cocok", "Akun Google ini tidak cocok dengan akun yang tercatat. Hubungi administrator sistem.",
        "diblokir", "Akses akun ini diblokir. Hubungi administrator sistem.",
        "akun_tidak_ada", "Akun tidak lagi tercatat. Silakan masuk kembali.",
        "instalasi_berakhir", "Akun instalasi berakhir karena institusi sudah memiliki administrator sistem. Masuk dengan akun Google pegawai.");

    @GetMapping("/masuk")
    String masuk(@RequestParam(required = false) String ditolak, @RequestParam(required = false) String keluar,
                 @RequestParam(required = false) String habis, Model model) {
        if (ditolak != null) {
            model.addAttribute("galat", ALASAN.containsKey(ditolak) ? ALASAN.get(ditolak)
                : "Masuk gagal (kode: " + ditolak + ").");
        }
        if (keluar != null) {
            model.addAttribute("pesan", "Sudah keluar dari aplikasi.");
        }
        if (habis != null) {
            model.addAttribute("pesan", "Sesi telah berakhir. Silakan masuk kembali.");
        }
        return "masuk";
    }
}
