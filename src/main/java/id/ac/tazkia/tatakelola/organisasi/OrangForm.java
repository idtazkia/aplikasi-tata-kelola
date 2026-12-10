package id.ac.tazkia.tatakelola.organisasi;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Form record for {@link Orang} (ORG-10, ORG-10a, ORG-27).
 */
public record OrangForm(
    @NotBlank(message = "wajib dipilih")
    @Pattern(regexp = "pegawai|eksternal", message = "harus pegawai atau eksternal")
    String jenis,

    @NotBlank(message = "wajib diisi")
    @Size(max = 200, message = "paling banyak 200 karakter")
    String nama,

    @NotBlank(message = "wajib diisi")
    @Email(message = "format email tidak sah")
    @Size(max = 254, message = "paling banyak 254 karakter")
    String email,

    @NotBlank(message = "wajib diisi")
    @Size(max = 20, message = "paling banyak 20 karakter")
    String ponsel,

    @Size(max = 30, message = "paling banyak 30 karakter")
    String nip,

    @Pattern(regexp = "^$|^[0-9]{10}$", message = "harus 10 digit angka")
    String nidn,

    String alasan) {

    public OrangForm {
        nip = nip == null ? "" : nip.trim();
        nidn = nidn == null ? "" : nidn.trim();
        alasan = alasan == null ? "" : alasan.trim();
    }

    static OrangForm kosong() {
        return new OrangForm("pegawai", "", "", "", "", "", "");
    }

    static OrangForm dari(Orang orang) {
        return new OrangForm(
            orang.getJenis(),
            orang.getNama(),
            orang.getEmail(),
            orang.getPonsel(),
            orang.getNip() == null ? "" : orang.getNip(),
            orang.getNidn() == null ? "" : orang.getNidn(),
            ""
        );
    }
}
