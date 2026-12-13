package id.ac.tazkia.tatakelola.bahan;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings of the Reference data module, with no defaults. {@code jenisKegiatan}: the activity type
 * a sheet registers for its memo when no obligation started one. {@code jadwalPeriksa}: cron of the
 * daily comparison of published material with its sources, {@code -} turns it off.
 */
@Validated
@ConfigurationProperties("tatakelola.bahan")
public record PengaturanBahan(@NotBlank String jenisKegiatan, @NotBlank String jadwalPeriksa) {
}
