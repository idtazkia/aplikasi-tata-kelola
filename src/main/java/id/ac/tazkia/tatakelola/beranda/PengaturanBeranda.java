package id.ac.tazkia.tatakelola.beranda;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Settings of the home page, with no defaults. {@code hariTugas}: how many days ahead dated work is listed. */
@Validated
@ConfigurationProperties("tatakelola.beranda")
record PengaturanBeranda(@NotNull @Min(1) Integer hariTugas) {
}
