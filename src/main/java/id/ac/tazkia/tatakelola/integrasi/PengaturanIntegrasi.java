package id.ac.tazkia.tatakelola.integrasi;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings of the Integration module (Module 11 design section 6). All required; there are no
 * defaults.
 *
 * @param kunciInduk      key the callback secrets are derived from
 * @param skemaCallback   scheme a callback address must have: https; tests and development use http
 * @param kunciMaksHari   longest life of an application key, in days
 * @param jadwalProses    cron expression of issuing and sending; "-" turns it off
 * @param jedaCoba        wait before an unissued or unsent document is tried again
 * @param jedaKirim       intervals between the attempts of one event
 * @param batasWaktu      time limit of one callback
 */
@Validated
@ConfigurationProperties("tatakelola.integrasi")
public record PengaturanIntegrasi(@NotBlank @Size(min = 32) String kunciInduk,
                                  @NotBlank @Pattern(regexp = "https?") String skemaCallback,
                                  @NotNull @Min(1) Integer kunciMaksHari, @NotBlank String jadwalProses,
                                  @NotNull Duration jedaCoba, @NotEmpty List<Duration> jedaKirim,
                                  @NotNull Duration batasWaktu) {
}
