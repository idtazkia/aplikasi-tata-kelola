package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/**
 * Type of an organizational unit (institusi, fakultas, prodi, ...).
 *
 * <p>Identity is a UUIDv7 generated when the row is first saved (ADR-0004); the code is an
 * ordinary attribute that can be corrected later without breaking references.
 */
@Entity
@Table(name = "jenis_unit")
public class JenisUnit {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @NotBlank
    @Size(max = 20)
    @Pattern(regexp = "[a-z][a-z0-9_]*")
    private String kode;

    @NotBlank
    @Size(max = 100)
    private String nama;

    /** Who last changed the row (ACC-20); the creator comes from the column default. */
    @Column(name = "diubah_oleh")
    private UUID diubahOleh;

    @Column(name = "diubah_pada")
    private OffsetDateTime diubahPada;

    protected JenisUnit() {
        // for JPA
    }

    public JenisUnit(String kode, String nama) {
        this.kode = kode;
        this.nama = nama;
    }

    public UUID getId() {
        return id;
    }

    public String getKode() {
        return kode;
    }

    public String getNama() {
        return nama;
    }

    public void ubah(String kode, String nama) {
        this.kode = kode;
        this.nama = nama;
    }

    @PreUpdate
    void catatPengubah() {
        diubahOleh = Pelaku.wajib();
        diubahPada = OffsetDateTime.now();
    }
}
