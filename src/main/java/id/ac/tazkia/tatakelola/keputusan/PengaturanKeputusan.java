package id.ac.tazkia.tatakelola.keputusan;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Settings of the Decrees module (design, configuration). All required; there are no defaults. */
final class PengaturanKeputusan {

    private PengaturanKeputusan() {
    }

    /** Days before an end date or a term's end that a decree is listed (DEC-23). */
    @Validated
    @ConfigurationProperties("tatakelola.keputusan")
    record Umum(@NotNull @Positive Integer peringatanHari) {
    }

    /** Rendering (design section 3): the letterhead directory and the Typst executable. */
    @Validated
    @ConfigurationProperties("tatakelola.naskah")
    record Naskah(@NotBlank String kop, @NotBlank String typst) {
    }

    /**
     * The Tawqi client (design section 2). {@code jadwalPeriksa} is the poll's cron expression;
     * "-" turns the poll off, as tests do, which call it themselves.
     */
    @Validated
    @ConfigurationProperties("tatakelola.tawqi")
    record Tawqi(@NotBlank String url, @NotBlank String kunciApi, @NotBlank String rahasiaWebhook,
                 @NotBlank String urlCallback, @NotBlank String jenisDokumen, @NotNull Duration periksaSetelah,
                 @NotBlank String jadwalPeriksa) {
    }
}
