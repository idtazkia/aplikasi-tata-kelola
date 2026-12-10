package id.ac.tazkia.tatakelola.register;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Installation settings of the Register (design, configuration). All required.
 *
 * @param format             number format copied into each new register: {@code {URUT}},
 *                           {@code {JENIS}}, {@code {PENERBIT}}, {@code {KLAS}}, {@code {TAHUN}},
 *                           {@code {BULAN}} (Roman month)
 * @param tahunAwal          first year whose registers use {@code format}; registers of earlier
 *                           years exist only by import (REG-52)
 * @param batasCadanganHari  days after which a reserved number without a file is listed (REG-22)
 */
@ConfigurationProperties("tatakelola.register")
@Validated
public record PengaturanRegister(@NotBlank String format, @NotNull Integer tahunAwal,
                                 @NotNull @Min(1) Integer batasCadanganHari) {
}
