package id.ac.tazkia.tatakelola.kegiatan;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings of the Activities module (design, configuration). All required; there are no defaults.
 * {@code mediaDiizinkan}: media types accepted as evidence; {@code jadwalPeriksa}: cron of the daily
 * check of overdue activities and follow-ups, "-" turns it off (tests call it themselves).
 */
@Validated
@ConfigurationProperties("tatakelola.kegiatan")
public record PengaturanKegiatan(@NotEmpty List<String> mediaDiizinkan, @NotBlank String jadwalPeriksa) {
}
