package id.ac.tazkia.tatakelola.mutu;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings of the Quality cycle module (design B8). Required; there is no default.
 * {@code jenisKegiatan}: the activity type codes of Module 5 used for an auditee's audit, an RTM, a
 * monitoring report, a satisfaction survey, and a benchmarking. {@code hariRtl}: working days after
 * an auditee's report within which its RTL is due (SOP/TAZ/009). {@code hariPemberitahuan}: days of
 * notice an auditee gets before its visit. {@code jadwalPeriksa}: cron of the daily check.
 */
@Validated
@ConfigurationProperties("tatakelola.mutu")
public record PengaturanMutu(@NotNull @Valid JenisKegiatan jenisKegiatan, @NotNull @Min(1) Integer hariRtl,
                             @NotNull @Min(1) Integer hariPemberitahuan, @NotBlank String jadwalPeriksa) {

    public record JenisKegiatan(@NotBlank String ami, @NotBlank String rtm, @NotBlank String monev, @NotBlank String survei,
                                @NotBlank String benchmarking) {
    }
}
