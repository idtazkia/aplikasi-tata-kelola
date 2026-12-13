package id.ac.tazkia.tatakelola.beranda;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberCari;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;

/** The search field of the top bar (Module 13, UI-16). */
@Controller
class CariController {

    /** Records read of one kind; with more, the person adds a word. */
    static final int BATAS = 200;
    static final int PANJANG_TERPENDEK = 2;

    /** {@code lebih}: there are more than {@link #BATAS}. */
    public record Kelompok(SumberCari.Jenis jenis, int jumlah, boolean lebih) {
    }

    private final List<SumberCari> sumber;

    CariController(List<SumberCari> sumber) {
        this.sumber = sumber.stream().sorted(Comparator.comparing(SumberCari::jenis)).toList();
    }

    /** The kinds that have something, each a tab; {@code jenis} null opens the first. */
    @GetMapping("/cari")
    String cari(@RequestParam String teks, @RequestParam(required = false) SumberCari.Jenis jenis,
                @RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        String t = teks.strip();
        boolean pendek = t.length() < PANJANG_TERPENDEK;
        Map<SumberCari.Jenis, List<SumberCari.Hasil>> hasil = new EnumMap<>(SumberCari.Jenis.class);
        if (!pendek) {
            for (SumberCari s : sumber) {
                List<SumberCari.Hasil> h = s.cari(pengguna, t, BATAS + 1);
                if (!h.isEmpty()) {
                    hasil.put(s.jenis(), h);
                }
            }
        }
        model.addAttribute("teksCari", t);
        model.addAttribute("batas", BATAS);
        model.addAttribute("pendek", pendek);
        model.addAttribute("kelompok", hasil.entrySet().stream()
            .map(e -> new Kelompok(e.getKey(), e.getValue().size(), e.getValue().size() > BATAS)).toList());
        if (!hasil.isEmpty()) {
            SumberCari.Jenis dibuka = jenis == null ? hasil.keySet().iterator().next() : jenis;
            List<SumberCari.Hasil> h = hasil.getOrDefault(dibuka, List.of());
            model.addAttribute("jenis", dibuka);
            model.addAttribute("lebih", h.size() > BATAS);
            model.addAttribute("daftar", Halaman.dari(h.stream().limit(BATAS).toList(), hal));
        }
        return "cari";
    }
}
