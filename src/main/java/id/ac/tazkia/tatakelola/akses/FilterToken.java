package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates an API request by its personal token (ACT-81; Module 5 design section 12). The
 * person's rights are loaded per request as for the pages (ACC-10): a blocked person or a revoked
 * role is refused at once. A missing, unknown, revoked or expired token answers 401.
 */
class FilterToken extends OncePerRequestFilter {

    private final LayananToken token;
    private final KueriAkses kueri;

    FilterToken(LayananToken token, KueriAkses kueri) {
        this.token = token;
        this.kueri = kueri;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String h = req.getHeader("Authorization");
        Optional<LayananToken.Pemakai> p = h != null && h.startsWith("Bearer ")
            ? token.pemakai(h.substring(7).strip()) : Optional.empty();
        if (p.isEmpty()) {
            tolak(res, "token_tidak_sah", "Token API tidak ada, tidak dikenal, sudah dicabut, atau sudah berakhir.");
            return;
        }
        Pengguna pengguna;
        try {
            pengguna = kueri.muat(p.get().akunId());
        } catch (MasukDitolak d) {
            tolak(res, d.kode, "Pemilik token tidak dapat bertindak (" + d.kode + ").");
            return;
        }
        SecurityContext konteks = SecurityContextHolder.createEmptyContext();
        konteks.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(pengguna.email(), null,
            pengguna.izin().stream().map(i -> new SimpleGrantedAuthority(i.name())).toList()));
        SecurityContextHolder.setContext(konteks);
        req.setAttribute(Pengguna.ATRIBUT, pengguna);
        Pelaku.tetapkan(pengguna.akunId());
        Pelaku.melaluiToken(p.get().nama());
        try {
            chain.doFilter(req, res);
        } finally {
            Pelaku.hapus();
            SecurityContextHolder.clearContext();
        }
    }

    private static void tolak(HttpServletResponse res, String aturan, String pesan) throws IOException {
        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"aturan\":\"%s\",\"pesan\":\"%s\"}".formatted(aturan, pesan.replace("\"", "'")));
    }
}
