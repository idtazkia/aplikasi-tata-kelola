package id.ac.tazkia.tatakelola.organisasi;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Form record for creating a change set header (ORG-11a, ORG-11b, ORG-21).
 * {@code jenisDasar} has no default: the user must choose it explicitly.
 */
public record PerubahanForm(
    @NotBlank(message = "wajib diisi")
    @Size(max = 200, message = "paling banyak 200 karakter")
    String judul,

    @NotNull(message = "wajib diisi")
    LocalDate tanggalBerlaku,

    @NotBlank(message = "wajib dipilih")
    @Pattern(regexp = "hari|bulan|tahun", message = "presisi tanggal tidak sah")
    String presisiTanggal,

    @NotBlank(message = "wajib dipilih")
    @Pattern(regexp = "sk|bukti_lain|tidak_terdokumentasi", message = "jenis dasar tidak sah")
    String jenisDasar,

    @NotBlank(message = "wajib diisi")
    String keteranganDasar,

    @NotBlank(message = "wajib dipilih")
    @Pattern(regexp = "persetujuan|catat_saja|impor", message = "rute tidak sah")
    String rute) {

    static PerubahanForm kosong() {
        return new PerubahanForm("", LocalDate.now(), "hari", "", "", "impor");
    }
}
