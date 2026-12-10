package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Puts the signed-in user into every page's model; absent on the sign-in and error pages before sign-in. */
@ControllerAdvice
class ModelPengguna {

    @ModelAttribute(Pengguna.ATRIBUT)
    Pengguna pengguna(HttpServletRequest req) {
        return (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
    }
}
