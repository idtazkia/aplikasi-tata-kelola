package id.ac.tazkia.tatakelola.beranda;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberCari;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;

/** The search field of the top bar (Module 13, UI-16). */
@Controller
class CariController {

    static final int BATAS = 10;
    static final int PANJANG_TERPENDEK = 2;

    /** {@code lebih}: there are more than the page shows. */
    public record Kelompok(String nama, List<SumberCari.Hasil> hasil, boolean lebih) {
    }

    private final List<SumberCari> sumber;

    CariController(List<SumberCari> sumber) {
        this.sumber = sumber.stream().sorted(Comparator.comparing(SumberCari::jenis)).toList();
    }

    @GetMapping("/cari")
    String cari(@RequestParam String teks, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        String t = teks.strip();
        model.addAttribute("teksCari", t);
        model.addAttribute("batas", BATAS);
        model.addAttribute("pendek", t.length() < PANJANG_TERPENDEK);
        model.addAttribute("kelompok", t.length() < PANJANG_TERPENDEK ? List.of() : sumber.stream().map(s -> {
            List<SumberCari.Hasil> h = s.cari(pengguna, t, BATAS + 1);
            return new Kelompok(s.jenis().nama(), h.stream().limit(BATAS).toList(), h.size() > BATAS);
        }).filter(k -> !k.hasil().isEmpty()).toList());
        return "cari";
    }
}
