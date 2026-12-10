package id.ac.tazkia.tatakelola;

import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/**
 * Throwaway services in Docker for tests: PostgreSQL, the same major version as production, and
 * an OpenID Connect provider standing in for Google (Access design, section 1). Its login form
 * takes any subject and the ID token's claims as JSON, so a test chooses the email, the hosted
 * domain, and whether the email is verified. The provider is started once for all test contexts;
 * {@code @ServiceConnection} hands the database's URL and credentials to the datasource.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfig {

    public static final GenericContainer<?> OIDC = new GenericContainer<>("ghcr.io/navikt/mock-oauth2-server:2.1.10")
        .withEnv("JSON_CONFIG", "{\"interactiveLogin\":true}")
        .withExposedPorts(8080)
        .waitingFor(Wait.forHttp("/default/.well-known/openid-configuration").forStatusCode(200));

    static {
        OIDC.start();
    }

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:17");
    }

    /** Replaces the system clock (KonfigurasiWaktu): see {@link JamUji}. */
    @Bean
    @Primary
    Clock jamUji() {
        return JamUji.JAM;
    }

    @Bean
    DynamicPropertyRegistrar penerbitOidc() {
        return r -> {
            r.add("spring.security.oauth2.client.provider.google.issuer-uri",
                () -> "http://localhost:" + OIDC.getMappedPort(8080) + "/default");
            r.add("tatakelola.tawqi.url", TawqiUji::url);
        };
    }
}
