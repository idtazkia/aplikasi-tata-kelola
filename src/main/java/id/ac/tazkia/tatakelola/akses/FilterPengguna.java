package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Loads the user on every request, before Spring's authorization filter (ACC-05, ACC-06, ACC-10;
 * design, section 2). Ends the session when the account may no longer act or the session is older
 * than 12 hours. Otherwise replaces the request's authentication with one carrying the permissions
 * held now, without saving it to the session, so a revoked role is gone on the next request. Sets the
 * acting account ({@link Pelaku}) for the database and the user ({@link Pengguna}) for the pages.
 */
class FilterPengguna extends OncePerRequestFilter {

    static final String MASUK_PADA = "masuk_pada";
    static final Duration BATAS_SESI = Duration.ofHours(12);

    private final KueriAkses kueri;
    private final Jejak jejak;
    private final Clock jam;

    FilterPengguna(KueriAkses kueri, Jejak jejak, Clock jam) {
        this.kueri = kueri;
        this.jejak = jejak;
        this.jam = jam;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        String path = req.getRequestURI().substring(req.getContextPath().length());
        return path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/vendor/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (!(a instanceof OAuth2AuthenticationToken token) || !(token.getPrincipal() instanceof PenggunaOidc p)) {
            chain.doFilter(req, res);
            return;
        }
        HttpSession sesi = req.getSession(false);
        Instant masukPada = sesi == null ? null : (Instant) sesi.getAttribute(MASUK_PADA);
        if (masukPada == null || !Instant.now(jam).isBefore(masukPada.plus(BATAS_SESI))) {
            akhiri(req, res, p, "habis");
            return;
        }
        Pengguna pengguna;
        try {
            pengguna = kueri.muat(p.akunId());
        } catch (MasukDitolak d) {
            akhiri(req, res, p, d.kode);
            return;
        }
        SecurityContext konteks = SecurityContextHolder.createEmptyContext();
        konteks.setAuthentication(new OAuth2AuthenticationToken(p,
            pengguna.izin().stream().map(i -> new SimpleGrantedAuthority(i.name())).toList(),
            token.getAuthorizedClientRegistrationId()));
        SecurityContextHolder.setContext(konteks);
        req.setAttribute(Pengguna.ATRIBUT, pengguna);
        Pelaku.tetapkan(pengguna.akunId());
        try {
            chain.doFilter(req, res);
        } finally {
            Pelaku.hapus();
        }
    }

    private void akhiri(HttpServletRequest req, HttpServletResponse res, PenggunaOidc p, String kode)
            throws IOException {
        if (!kode.equals("akun_tidak_ada")) {
            jejak.catatOleh(p.akunId(), "sesi_diakhiri", "Sesi diakhiri (" + kode + ")");
        }
        HttpSession sesi = req.getSession(false);
        if (sesi != null) {
            sesi.invalidate();
        }
        SecurityContextHolder.clearContext();
        String tujuan = req.getContextPath() + (kode.equals("habis") ? "/masuk?habis" : "/masuk?ditolak=" + kode);
        if ("true".equals(req.getHeader("HX-Request"))) {
            // HTMX follows a redirect inside the page; this header makes it load the sign-in page instead.
            res.setHeader("HX-Redirect", tujuan);
            res.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } else {
            res.sendRedirect(tujuan);
        }
    }
}
