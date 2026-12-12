package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Peran;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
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
            .authorizeHttpRequests(a -> a.anyRequest().permitAll())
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
        http.authorizeHttpRequests(a -> a
                .requestMatchers("/masuk", "/error", "/css/**", "/js/**", "/vendor/**", "/favicon.ico",
                    "/actuator/health").permitAll()
                // An approver sees a change set and decides its step without the organization data role;
                // the controller and LayananPersetujuan check that they are involved (design, section 4).
                // Register: every employee searches and reads numbers and controlled documents (REG-40);
                // everything else under /register is the organization data administrator's (review R3).
                .requestMatchers(HttpMethod.GET, "/register", "/register/nomor/*", "/register/nomor/*/berkas",
                    "/register/dokumen").authenticated()
                .requestMatchers("/register/**").hasAuthority(Peran.ADMIN_ORGANISASI)
                .requestMatchers(HttpMethod.GET, "/perubahan/baru").hasAuthority(Peran.ADMIN_ORGANISASI)
                .requestMatchers(HttpMethod.GET, "/perubahan/*").authenticated()
                .requestMatchers(HttpMethod.POST, "/perubahan/*/langkah").authenticated()
                .requestMatchers("/perubahan/**", "/impor/**", "/jenis-unit/**", "/organisasi/unit/*/koreksi-nama",
                    "/organisasi/orang/*/koreksi", "/organisasi/orang/*/hapus").hasAuthority(Peran.ADMIN_ORGANISASI)
                // Decrees: every signed-in person lists and reads what they may read; the controller answers
                // 404 for the rest (Module 4 design section 6). A drafting unit writes its drafts and a
                // reviewer decides a step, both checked by the controller and LayananTelaah (section 10).
                // Every other path that writes is the administrator's.
                .requestMatchers("/keputusan/eksternal", "/keputusan/impor", "/keputusan/tautan",
                    "/keputusan/tawqi", "/keputusan/tawqi/**").hasAuthority(Peran.ADMIN_ORGANISASI)
                .requestMatchers(HttpMethod.GET, "/keputusan", "/keputusan/*", "/keputusan/*/berkas",
                    "/keputusan/*/lampiran/*",
                    "/keputusan/*/pratinjau").authenticated()
                .requestMatchers("/keputusan/baru", "/keputusan/*/ubah", "/keputusan/*/bagian/*", "/keputusan/*/mengingat",
                    "/keputusan/*/diktum", "/keputusan/*/lampiran", "/keputusan/*/lampiran/*/hapus", "/keputusan/*/relasi",
                    "/keputusan/*/relasi/*/hapus", "/keputusan/*/dokumen", "/keputusan/*/pembaca/tambah",
                    "/keputusan/*/pembaca/*/hapus", "/keputusan/*/penelaah", "/keputusan/*/penelaah/*/hapus",
                    "/keputusan/*/telaah", "/keputusan/*/telaah/*", "/keputusan/*/buka").authenticated()
                .requestMatchers("/keputusan/**").hasAuthority(Peran.ADMIN_ORGANISASI)
                // Activities: the services check the recorder rule (Module 5 design section 3); the type lists
                // are the administrator's.
                .requestMatchers("/kegiatan/jenis", "/kegiatan/jenis/**").hasAuthority(Peran.ADMIN_ORGANISASI)
                // Requests of other applications (Module 11): the signer of one opens it, and the controller
                // answers 404 to anyone else; the rest is the administrator's.
                .requestMatchers(HttpMethod.GET, "/permintaan/*", "/permintaan/*/berkas").authenticated()
                .requestMatchers("/permintaan", "/permintaan/**").hasAuthority(Peran.ADMIN_ORGANISASI)
                .requestMatchers("/akses/**").hasAuthority(Peran.ADMIN_SISTEM)
                .anyRequest().authenticated())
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
                .contentSecurityPolicy(c -> c.policyDirectives(KEBIJAKAN))
                .referrerPolicy(r -> r.policy(ReferrerPolicy.SAME_ORIGIN)));
        return http.build();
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
