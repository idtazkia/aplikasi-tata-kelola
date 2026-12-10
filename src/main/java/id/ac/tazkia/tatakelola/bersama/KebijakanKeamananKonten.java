package id.ac.tazkia.tatakelola.bersama;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Content Security Policy on every response (ADR-0006): scripts, styles and requests only from
 * this application, no inline code, no eval. Pages therefore carry no inline script, style or
 * event handler; behaviour lives in vendored HTMX, the CSP build of Alpine, and js/komponen.js.
 * Moves into the security configuration when the Access module adds Spring Security.
 */
@Component
class KebijakanKeamananKonten extends OncePerRequestFilter {

    static final String KEBIJAKAN = String.join("; ",
        "default-src 'self'",
        "script-src 'self'",
        "style-src 'self'",
        "img-src 'self' data:",
        "connect-src 'self'",
        "form-action 'self'",
        "frame-ancestors 'none'",
        "base-uri 'none'",
        "object-src 'none'");

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        res.setHeader("Content-Security-Policy", KEBIJAKAN);
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("Referrer-Policy", "same-origin");
        chain.doFilter(req, res);
    }
}
