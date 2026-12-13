package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.akses.LayananPeran.Nilai;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.PemeriksaIzin;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.util.Arrays;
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
import org.springframework.web.servlet.view.RedirectView;

/**
 * Roles and permissions (Module 13 design section 4): one role at a time, to
 * read and to change.
 */
@Controller
@RequestMapping("/akses/peran")
class PeranController {

    private final LayananPeran layanan;

    PeranController(LayananPeran layanan) {
        this.layanan = layanan;
    }

    @GetMapping
    @Tindakan(value = "ubah", bila = "bolehUbah")
    String peran(@RequestParam(required = false) String peran, @RequestParam(required = false) Izin.Kelompok bagian, Model model) {
        model.addAttribute("daftarPeran", Peran.values());
        model.addAttribute("pegawai", Peran.PEGAWAI);
        model.addAttribute("bagian", bagian);
        model.addAttribute("semuaKelompok", Izin.Kelompok.values());
        model.addAttribute("daftarKelompok", bagian == null ? Izin.Kelompok.values() : new Izin.Kelompok[] {bagian});
        model.addAttribute("daftarIzin", Izin.values());
        // The role everybody has comes first.
        Peran dipilih = peran == null ? Peran.PEGAWAI : baca(peran);
        Map<Izin, Map<Peran, Nilai>> matriks = layanan.matriks();
        model.addAttribute("matriks", matriks);
        model.addAttribute("dipilih", dipilih);
        model.addAttribute("dimiliki", Arrays.stream(Izin.values()).filter(i -> bagian == null || i.kelompok() == bagian)
            .filter(i -> matriks.get(i).get(dipilih) != Nilai.TIDAK).toList());
        // The address itself is open only to those who may change roles.
        model.addAttribute("bolehUbah", true);
        model.addAttribute("tetap", PemeriksaIzin.TETAP_ADMIN_SISTEM);
        return "akses/peran";
    }

    /**
     * {@code izin_X} is the chosen value of permission X, {@code semula_X} the one the page showed. The
     * form holds the permissions of {@code bagian}, or all of them without it.
     */
    @PostMapping
    Object simpan(@RequestParam String peran, @RequestParam(required = false) Izin.Kelompok bagian,
                  @RequestParam Map<String, String> isian, RedirectAttributes redirect) {
        Peran p = baca(peran);
        String halaman = "/akses/peran?peran=" + p.kode() + (bagian == null ? "" : "&bagian=" + bagian);
        try {
            int n = layanan.simpan(p, nilai(isian, "semula_", bagian), nilai(isian, "izin_", bagian));
            redirect.addFlashAttribute("pesan", n == 0 ? "Tidak ada yang berubah." : n + " izin " + p.nama() + " diubah.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", e.getMessage());
            if (e.getAturan().equals("izin_berubah")) {
                // A view object, not a name: the form must come back with the stored values, or saving it
                // again would undo what the other administrator changed.
                return new RedirectView(halaman + "&aksi=ubah", true);
            }
        }
        return "redirect:" + halaman;
    }

    private static Peran baca(String kode) {
        try {
            return Peran.dari(kode);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
        }
    }

    private static Map<Izin, Nilai> nilai(Map<String, String> isian, String awalan, Izin.Kelompok bagian) {
        Map<Izin, Nilai> m = new EnumMap<>(Izin.class);
        for (Izin i : Izin.values()) {
            if (bagian != null && i.kelompok() != bagian) {
                continue;
            }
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
