package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.akses.LayananPeran.Nilai;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.PemeriksaIzin;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Roles and permissions (Module 13 design section 4): the whole table to read, one role at a time
 * to change.
 */
@Controller
@RequestMapping("/akses/peran")
class PeranController {

    private final LayananPeran layanan;

    PeranController(LayananPeran layanan) {
        this.layanan = layanan;
    }

    @GetMapping
    String peran(@RequestParam(required = false) String peran, Model model) {
        model.addAttribute("daftarPeran", Peran.values());
        model.addAttribute("pegawai", Peran.PEGAWAI);
        model.addAttribute("daftarKelompok", Izin.Kelompok.values());
        model.addAttribute("daftarIzin", Izin.values());
        model.addAttribute("matriks", layanan.matriks());
        model.addAttribute("dipilih", peran == null ? null : baca(peran));
        model.addAttribute("tetap", PemeriksaIzin.TETAP_ADMIN_SISTEM);
        return "akses/peran";
    }

    /** {@code izin_X} is the chosen value of permission X, {@code semula_X} the one the page showed. */
    @PostMapping
    String simpan(@RequestParam String peran, @RequestParam Map<String, String> isian, RedirectAttributes redirect) {
        Peran p = baca(peran);
        try {
            int n = layanan.simpan(p, nilai(isian, "semula_"), nilai(isian, "izin_"));
            redirect.addFlashAttribute("pesan", n == 0 ? "Tidak ada yang berubah." : n + " izin " + p.nama() + " diubah.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", e.getMessage());
        }
        return "redirect:/akses/peran?peran=" + p.kode();
    }

    private static Peran baca(String kode) {
        try {
            return Peran.dari(kode);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
        }
    }

    private static Map<Izin, Nilai> nilai(Map<String, String> isian, String awalan) {
        Map<Izin, Nilai> m = new EnumMap<>(Izin.class);
        for (Izin i : Izin.values()) {
            String n = isian.get(awalan + i.name());
            try {
                m.put(i, Nilai.valueOf(String.valueOf(n)));
            } catch (IllegalArgumentException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "nilai " + awalan + i + " tidak sah: " + n);
            }
        }
        return m;
    }
}
