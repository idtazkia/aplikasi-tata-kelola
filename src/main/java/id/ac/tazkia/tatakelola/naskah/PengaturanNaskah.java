package id.ac.tazkia.tatakelola.naskah;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * Settings of the signing pipeline shared by decrees and activity documents (Module 4 design
 * sections 2 and 3, Module 5 design section 6). All required; there are no defaults.
 */
public final class PengaturanNaskah {

    private PengaturanNaskah() {
    }

    /** Rendering: the letterhead directory and the Typst executable. */
    @Validated
    @ConfigurationProperties("tatakelola.naskah")
    public record Naskah(@NotBlank String kop, @NotBlank String typst) {
    }

    /**
     * The Tawqi client. {@code jenisDokumen}: Tawqi's document type per kind of document
     * ({@code keputusan}, {@code undangan}, {@code surat_tugas}, {@code berita_acara},
     * {@code notulen}), each granted to the API key. {@code ukuranMaks}: the largest file Tawqi accepts. {@code jadwalPeriksa} is the poll's cron
     * expression; "-" turns the poll off, as tests do, which call it themselves.
     * {@code kunciPemegang}: the key of the client allowed to send position holders, on the schedule
     * {@code jadwalPemegang} (tawqi-integration.md, "Credential").
     */
    @Validated
    @ConfigurationProperties("tatakelola.tawqi")
    public record Tawqi(@NotBlank String url, @NotBlank String kunciApi, @NotBlank String rahasiaWebhook,
                        @NotBlank String urlCallback, @NotEmpty Map<String, String> jenisDokumen,
                        @NotNull Duration periksaSetelah, @NotNull DataSize ukuranMaks, @NotBlank String jadwalPeriksa,
                        @NotBlank String kunciPemegang, @NotBlank String jadwalPemegang) {

        /** Tawqi's document type for a kind; a kind without one is a configuration error. */
        public String jenisDokumen(String jenis) {
            String t = jenisDokumen.get(jenis);
            if (t == null || t.isBlank()) {
                throw new IllegalStateException("tatakelola.tawqi.jenis-dokumen." + jenis + " tidak diatur");
            }
            return t;
        }
    }
}
