package id.ac.tazkia.tatakelola.kewajiban;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Settings of the Obligations module, with no defaults. {@code jadwalPeriksa}: cron of the daily job, "-" turns it off. */
@Validated
@ConfigurationProperties("tatakelola.kewajiban")
public record PengaturanKewajiban(@NotBlank String jadwalPeriksa) {
}
