package id.ac.tazkia.tatakelola.keputusan;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings of the Decrees module (design, configuration). All required; there are no defaults.
 * Rendering and Tawqi settings are shared with activity documents ({@code naskah.PengaturanNaskah}).
 */
final class PengaturanKeputusan {

    private PengaturanKeputusan() {
    }

    /** Days before an end date or a term's end that a decree is listed (DEC-23). */
    @Validated
    @ConfigurationProperties("tatakelola.keputusan")
    record Umum(@NotNull @Positive Integer peringatanHari) {
    }
}
