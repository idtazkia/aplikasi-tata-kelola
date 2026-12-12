package id.ac.tazkia.tatakelola.integrasi;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

@Configuration
@EnableConfigurationProperties(PengaturanIntegrasi.class)
class KonfigurasiIntegrasi {

    /**
     * The endpoints of other applications (design section 1), ahead of the personal-token chain of
     * {@code /api/**}: only an application key opens them, and it opens nothing else (INT-04).
     */
    @Bean
    @Order(0)
    SecurityFilterChain rantaiIntegrasi(HttpSecurity http, LayananAplikasi aplikasi) throws Exception {
        http.securityMatcher("/api/v1/integrasi/**")
            .authorizeHttpRequests(a -> a.anyRequest().permitAll())
            .csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(r -> r.disable())
            .securityContext(c -> c.disable())
            .addFilterBefore(new FilterKunciAplikasi(aplikasi), AuthorizationFilter.class);
        return http.build();
    }
}
