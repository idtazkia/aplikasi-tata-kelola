package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.core.annotation.Order;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/**
 * Who may open which page (design, section 2), sign-in through Google only (ACC-01, ACC-33),
 * sign-out, the anti-forgery token on every form (Spring Security's default, ACC-31), and the
 * response headers of ADR-0006 (ACC-32).
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties({PengaturanAkses.class, PengaturanApi.class})
class KonfigurasiKeamanan {

    /**
     * Content Security Policy (ADR-0006): scripts, styles and requests only from this application,
     * no inline code, no eval. Pages therefore carry no inline script, style or event handler.
     */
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

    /** For a PDF only: shown inside the page of its record, which is the same application. */
    private static final String KEBIJAKAN_PDF = KEBIJAKAN.replace("frame-ancestors 'none'", "frame-ancestors 'self'");

    /**
     * Who may show a response inside a page of theirs: nobody, except this application its own PDF
     * files (UI-42). Decided by the content type when the headers are written, so an error page at
     * the address of a file keeps the strict policy.
     */
    private static void bingkai(HttpServletRequest req, HttpServletResponse res) {
        boolean pdf = res.getContentType() != null && res.getContentType().startsWith(MediaType.APPLICATION_PDF_VALUE);
        res.setHeader("Content-Security-Policy", pdf ? KEBIJAKAN_PDF : KEBIJAKAN);
        res.setHeader("X-Frame-Options", pdf ? "SAMEORIGIN" : "DENY");
    }

    /**
     * Tawqi's webhook (Module 4 design section 2): no session, no sign-in, no CSRF; the controller
     * accepts only a body signed with the webhook secret.
     */
    @Bean
    @Order(1)
    SecurityFilterChain rantaiTawqi(HttpSecurity http) throws Exception {
        http.securityMatcher("/tawqi/webhook")
            .authorizeHttpRequests(a -> a.anyRequest().permitAll())
            .csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(r -> r.disable())
            .securityContext(c -> c.disable());
        return http.build();
    }

    /**
     * The agent API (Module 5 design section 12): a personal token on every request, no session, no
     * cookie and therefore no CSRF.
     */
    @Bean
    @Order(2)
    SecurityFilterChain rantaiApi(HttpSecurity http, LayananToken token, KueriAkses kueri) throws Exception {
        http.securityMatcher("/api/**")
            .authorizeHttpRequests(a -> pasang(a, AturanHalaman.api()))
            .exceptionHandling(x -> x.accessDeniedHandler(new PenolakanIzin(AturanHalaman.api(), true)))
            .csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(r -> r.disable())
            .securityContext(c -> c.disable())
            .addFilterBefore(new FilterToken(token, kueri), AuthorizationFilter.class);
        return http.build();
    }

    @Bean
    @Order(3)
    SecurityFilterChain rantai(HttpSecurity http, LayananMasuk masuk, KueriAkses kueri, Jejak jejak, Clock jam)
            throws Exception {
        http.authorizeHttpRequests(a -> {
            a.requestMatchers("/masuk", "/error", "/css/**", "/js/**", "/vendor/**", "/tema/**", "/favicon.ico",
                    "/actuator/health").permitAll()
                // One's own access, whatever it is.
                .requestMatchers(HttpMethod.GET, "/saya").authenticated();
            pasang(a, AturanHalaman.halaman());
        })
            .exceptionHandling(x -> x.accessDeniedHandler(new PenolakanIzin(AturanHalaman.halaman(), false)))
            .oauth2Login(o -> o
                .loginPage("/masuk")
                .userInfoEndpoint(u -> u.oidcUserService(new LayananPenggunaOidc(masuk)))
                .successHandler(new BerhasilMasuk(jam))
                .failureHandler((req, res, ex) -> {
                    String kode = ex instanceof OAuth2AuthenticationException e ? e.getError().getErrorCode() : "masuk_gagal";
                    res.sendRedirect(req.getContextPath() + "/masuk?ditolak=" + URLEncoder.encode(kode, StandardCharsets.UTF_8));
                }))
            .logout(l -> l
                .logoutUrl("/keluar")
                .addLogoutHandler((req, res, auth) -> {
                    if (auth != null && auth.getPrincipal() instanceof PenggunaOidc p) {
                        jejak.catatOleh(p.akunId(), "keluar", "Keluar");
                    }
                })
                .logoutSuccessUrl("/masuk?keluar"))
            .addFilterBefore(new FilterPengguna(kueri, jejak, jam), AuthorizationFilter.class)
            .headers(h -> h
                .frameOptions(f -> f.disable())
                .addHeaderWriter(KonfigurasiKeamanan::bingkai)
                .referrerPolicy(r -> r.policy(ReferrerPolicy.SAME_ORIGIN)));
        return http.build();
    }

    /** The rules in their order; an address without one is refused (UI-09). */
    private static void pasang(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry a,
                               List<AturanHalaman.Aturan> aturan) {
        for (AturanHalaman.Aturan x : aturan) {
            a.requestMatchers(x.alamat()).hasAnyAuthority(x.izin().stream().map(Izin::name).toArray(String[]::new));
        }
        a.anyRequest().denyAll();
    }

    /** Records when the session signed in, for the 12-hour limit (ACC-06), then returns to the page first asked for. */
    static final class BerhasilMasuk extends SavedRequestAwareAuthenticationSuccessHandler {

        private final Clock jam;

        BerhasilMasuk(Clock jam) {
            this.jam = jam;
        }

        @Override
        public void onAuthenticationSuccess(HttpServletRequest req, HttpServletResponse res, Authentication auth)
                throws IOException, jakarta.servlet.ServletException {
            req.getSession().setAttribute(FilterPengguna.MASUK_PADA, Instant.now(jam));
            super.onAuthenticationSuccess(req, res, auth);
        }
    }
}
