package id.ac.tazkia.tatakelola.prodi;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings of the Study programs module, with no defaults. {@code pengingatBulan}: months before an
 * accreditation ends when its unit's head and whoever carries quality assurance are told (R3);
 * {@code jadwalPeriksa}: cron of the daily check, "-" turns it off.
 */
@Validated
@ConfigurationProperties("tatakelola.prodi")
public record PengaturanProdi(@NotEmpty List<Integer> pengingatBulan, @NotBlank String jadwalPeriksa) {
}
