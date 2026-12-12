package id.ac.tazkia.tatakelola.integrasi;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates a request of another application by its key (INT-01, INT-02). The application is
 * the request's actor: the author columns and the audit trail name its account. A missing,
 * unknown, revoked or expired key, or one of a deactivated application, answers 401.
 */
class FilterKunciAplikasi extends OncePerRequestFilter {

    private final LayananAplikasi aplikasi;

    FilterKunciAplikasi(LayananAplikasi aplikasi) {
        this.aplikasi = aplikasi;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String h = req.getHeader("Authorization");
        Optional<LayananAplikasi.Pemakai> p = h != null && h.startsWith("Bearer ")
            ? aplikasi.pemakai(h.substring(7).strip()) : Optional.empty();
        if (p.isEmpty()) {
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"aturan\":\"kunci_tidak_sah\",\"pesan\":\"Kunci aplikasi tidak ada, tidak dikenal, "
                + "sudah dicabut, atau sudah berakhir.\"}");
            return;
        }
        req.setAttribute(LayananAplikasi.Pemakai.ATRIBUT, p.get());
        Pelaku.tetapkan(p.get().akunId());
        Pelaku.melaluiToken(p.get().namaKunci());
        try {
            chain.doFilter(req, res);
        } finally {
            Pelaku.hapus();
        }
    }
}
