package id.ac.tazkia.tatakelola.organisasi;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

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
    String nama,

    List<UUID> indukIds) {

    public JenisUnitForm {
        indukIds = indukIds == null ? List.of() : indukIds.stream().distinct().toList();
    }

    static JenisUnitForm kosong() {
        return new JenisUnitForm("", "", List.of());
    }

    static JenisUnitForm dari(JenisUnit jenis, List<UUID> indukIds) {
        return new JenisUnitForm(jenis.getKode(), jenis.getNama(), indukIds);
    }
}
