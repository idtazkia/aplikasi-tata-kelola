package id.ac.tazkia.tatakelola;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * A throwaway PostgreSQL in Docker for tests, the same major version as production.
 * {@code @ServiceConnection} hands its URL and credentials to the datasource, so tests need no
 * datasource settings of their own.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:17");
    }
}
