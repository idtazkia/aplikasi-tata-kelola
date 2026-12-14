package id.ac.tazkia.tatakelola.bersama;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * What an installation shows as its own (ADR-0008), all required. {@code institusi}: the name beside
 * the application's; {@code tema}: the directory with {@code tema.css}, the files it names and
 * {@code ikon.svg}; {@code panduan}: the address of the user manual, linked from every page. The
 * application ships an example theme, which an installation does not use.
 */
@Validated
@ConfigurationProperties("tatakelola.tampilan")
public record PengaturanTampilan(@NotBlank String institusi, @NotBlank String tema, @NotBlank String panduan) {
}
