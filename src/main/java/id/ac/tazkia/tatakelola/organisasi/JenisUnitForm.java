package id.ac.tazkia.tatakelola.organisasi;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * What the unit type form submits. Kept apart from the entity so that the page can bind only the
 * fields a user may set: binding a request straight into an entity lets a crafted request set
 * fields the form never showed.
 */
public record JenisUnitForm(
    @NotBlank(message = "wajib diisi")
    @Size(max = 20, message = "paling banyak 20 karakter")
    @Pattern(regexp = "[a-z][a-z0-9_]*", message = "huruf kecil, angka, atau garis bawah, diawali huruf")
    String kode,

    @NotBlank(message = "wajib diisi")
    @Size(max = 100, message = "paling banyak 100 karakter")
    String nama) {

    static JenisUnitForm kosong() {
        return new JenisUnitForm("", "");
    }

    static JenisUnitForm dari(JenisUnit jenis) {
        return new JenisUnitForm(jenis.getKode(), jenis.getNama());
    }
}
