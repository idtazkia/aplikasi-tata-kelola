package id.ac.tazkia.tatakelola.organisasi;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/**
 * Audit entry for an in-place correction (ORG-27). Every correction records the table, row,
 * column, old and new values, reason, and timestamp.
 */
@Entity
@Table(name = "koreksi")
public class Koreksi {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @NotBlank
    @Size(max = 63)
    private String tabel;

    @NotNull
    private UUID barisId;

    @NotBlank
    @Size(max = 63)
    private String kolom;

    private String nilaiLama;

    private String nilaiBaru;

    @NotBlank
    private String alasan;

    @NotNull
    private OffsetDateTime waktu;

    protected Koreksi() {
        // for JPA
    }

    public Koreksi(String tabel, UUID barisId, String kolom, String nilaiLama, String nilaiBaru,
                   String alasan, OffsetDateTime waktu) {
        this.tabel = tabel;
        this.barisId = barisId;
        this.kolom = kolom;
        this.nilaiLama = nilaiLama;
        this.nilaiBaru = nilaiBaru;
        this.alasan = alasan.trim();
        this.waktu = waktu;
    }

    public UUID getId() {
        return id;
    }

    public String getTabel() {
        return tabel;
    }

    public UUID getBarisId() {
        return barisId;
    }

    public String getKolom() {
        return kolom;
    }

    public String getNilaiLama() {
        return nilaiLama;
    }

    public String getNilaiBaru() {
        return nilaiBaru;
    }

    public String getAlasan() {
        return alasan;
    }

    public OffsetDateTime getWaktu() {
        return waktu;
    }
}
