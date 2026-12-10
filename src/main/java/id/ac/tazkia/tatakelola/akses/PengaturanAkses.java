package id.ac.tazkia.tatakelola.akses;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Installation settings of the Access module, with no default value: startup fails when one is
 * missing.
 *
 * @param domain   domains a Google account may come from, checked against both the {@code hd}
 *                 claim and the email's domain (ACC-02, Q7)
 * @param adminAwal email of the first administrator (ACC-15, design A1)
 */
@ConfigurationProperties("tatakelola.akses")
@Validated
public record PengaturanAkses(@NotEmpty List<@NotBlank String> domain, @NotBlank @Email String adminAwal) {

    boolean domainDiizinkan(String d) {
        return d != null && domain.stream().anyMatch(izin -> izin.equalsIgnoreCase(d));
    }

    boolean adminAwal(String email) {
        return adminAwal.toLowerCase(Locale.ROOT).equals(email);
    }
}
