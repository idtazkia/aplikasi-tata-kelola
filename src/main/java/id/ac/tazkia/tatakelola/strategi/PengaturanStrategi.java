package id.ac.tazkia.tatakelola.strategi;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings of the Strategy module (design A5). Required; there is no default. {@code ambangKemiripan}:
 * the trigram similarity (0 to 1) at which two names or texts are filed as a suspected duplicate.
 */
@Validated
@ConfigurationProperties("tatakelola.strategi")
public record PengaturanStrategi(@NotNull @DecimalMin("0.1") @DecimalMax("1.0") Double ambangKemiripan) {
}
