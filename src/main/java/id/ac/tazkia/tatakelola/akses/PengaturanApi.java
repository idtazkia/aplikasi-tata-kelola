package id.ac.tazkia.tatakelola.akses;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings of personal API tokens (Module 5 design section 12), with no default value.
 *
 * @param tokenMaksHari the longest validity of a token, in days from its creation
 */
@ConfigurationProperties("tatakelola.api")
@Validated
public record PengaturanApi(@Positive int tokenMaksHari) {
}
