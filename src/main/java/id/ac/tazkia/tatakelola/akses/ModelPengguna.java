package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Puts the signed-in user into every page's model (absent on the sign-in and error pages before
 * sign-in), and the menu entry of the current page, which the sidebar marks.
 */
@ControllerAdvice
class ModelPengguna {

    private final LayananPersetujuan persetujuan;
    private final Pemberitahuan pemberitahuan;

    ModelPengguna(LayananPersetujuan persetujuan, Pemberitahuan pemberitahuan) {
        this.persetujuan = persetujuan;
        this.pemberitahuan = pemberitahuan;
    }

    /** Counts shown beside the approval entries of the menu; null before sign-in. */
    @ModelAttribute("jumlahTugas")
    Integer jumlahTugas(HttpServletRequest req) {
        Pengguna p = (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
        return p == null ? null : persetujuan.tugas(p).size();
    }

    @ModelAttribute("jumlahPemberitahuan")
    Integer jumlahPemberitahuan(HttpServletRequest req) {
        Pengguna p = (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
        return p == null || p.orangId() == null ? 0 : pemberitahuan.belumDibaca(p.orangId());
    }

    @ModelAttribute(Pengguna.ATRIBUT)
    Pengguna pengguna(HttpServletRequest req) {
        return (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
    }

    /** Path prefix → menu entry; the longest matching prefix wins, so /akses/jejak is not Akses. */
    private static final List<Map.Entry<String, String>> MENU = List.of(
        Map.entry("/organisasi/fakta-tanpa-sk", "fakta"),
        Map.entry("/organisasi/orang", "orang"),
        Map.entry("/organisasi", "struktur"),
        Map.entry("/perubahan", "perubahan"),
        Map.entry("/impor", "impor"),
        Map.entry("/jenis-unit", "jenis-unit"),
        Map.entry("/akses/jejak", "jejak"),
        Map.entry("/akses", "akses"),
        Map.entry("/persetujuan", "tugas"),
        Map.entry("/pemberitahuan", "pemberitahuan"));

    @ModelAttribute("halaman")
    String halaman(HttpServletRequest req) {
        String jalur = req.getRequestURI().substring(req.getContextPath().length());
        return MENU.stream().filter(m -> jalur.equals(m.getKey()) || jalur.startsWith(m.getKey() + "/"))
            .map(Map.Entry::getValue).findFirst().orElse(null);
    }
}
