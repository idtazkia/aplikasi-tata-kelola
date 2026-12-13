package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Puts the signed-in user and their menu into every page's model; both are absent before sign-in. */
@ControllerAdvice
class ModelPengguna {

    private final MenuPengguna menu;
    private final Pemberitahuan pemberitahuan;

    ModelPengguna(MenuPengguna menu, Pemberitahuan pemberitahuan) {
        this.menu = menu;
        this.pemberitahuan = pemberitahuan;
    }

    @ModelAttribute(Pengguna.ATRIBUT)
    Pengguna pengguna(HttpServletRequest req) {
        return (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
    }

    @ModelAttribute("menu")
    List<MenuPengguna.Grup> menu(HttpServletRequest req) {
        Pengguna p = pengguna(req);
        return p == null ? List.of()
            : menu.untuk(p, req.getRequestURI().substring(req.getContextPath().length()), req.getParameter("jenis"));
    }

    @ModelAttribute("jumlahPemberitahuan")
    Integer jumlahPemberitahuan(HttpServletRequest req) {
        Pengguna p = pengguna(req);
        return p == null || p.orangId() == null ? 0 : pemberitahuan.belumDibaca(p.orangId());
    }

    /** The permission a refused page needs, by its name; only on the error page (UI-09). */
    @ModelAttribute(PenolakanIzin.IZIN_KURANG)
    String izinKurang(HttpServletRequest req) {
        return (String) req.getAttribute(PenolakanIzin.IZIN_KURANG);
    }
}
