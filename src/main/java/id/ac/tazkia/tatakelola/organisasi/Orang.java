package id.ac.tazkia.tatakelola.organisasi;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/**
 * Minimal person record (ORG-10, ORG-10a): either an employee ({@code pegawai}, with NIP and optional
 * NIDN) or an external person ({@code eksternal}, such as Foundation personnel, without NIP/NIDN).
 * Identity details are corrected in place with a {@link Koreksi} log; academic titles are
 * versioned separately in {@code orang_gelar}.
 */
@Entity
@Table(name = "orang")
public class Orang {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @NotBlank
    @Pattern(regexp = "pegawai|eksternal")
    private String jenis;

    @NotBlank
    @Size(max = 200)
    private String nama;

    @NotBlank
    @Email
    @Size(max = 254)
    private String email;

    @NotBlank
    @Size(max = 20)
    private String ponsel;

    @Size(max = 30)
    private String nip;

    @Pattern(regexp = "^[0-9]{10}$")
    private String nidn;

    protected Orang() {
        // for JPA
    }

    public Orang(String jenis, String nama, String email, String ponsel, String nip, String nidn) {
        this.jenis = jenis;
        this.nama = nama.trim();
        this.email = normalisasiEmail(email);
        this.ponsel = ponsel.trim();
        this.nip = normalisasiOpsional(nip);
        this.nidn = normalisasiOpsional(nidn);
    }

    public UUID getId() {
        return id;
    }

    public String getJenis() {
        return jenis;
    }

    public String getNama() {
        return nama;
    }

    public String getEmail() {
        return email;
    }

    public String getPonsel() {
        return ponsel;
    }

    public String getNip() {
        return nip;
    }

    public String getNidn() {
        return nidn;
    }

    public void koreksi(String jenis, String nama, String email, String ponsel, String nip, String nidn) {
        this.jenis = jenis;
        this.nama = nama.trim();
        this.email = normalisasiEmail(email);
        this.ponsel = ponsel.trim();
        this.nip = normalisasiOpsional(nip);
        this.nidn = normalisasiOpsional(nidn);
    }

    static String normalisasiEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    static String normalisasiOpsional(String nilai) {
        if (nilai == null) {
            return null;
        }
        String bersih = nilai.trim();
        return bersih.isEmpty() ? null : bersih;
    }
}
