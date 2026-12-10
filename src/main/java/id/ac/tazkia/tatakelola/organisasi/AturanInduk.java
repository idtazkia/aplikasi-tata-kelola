package id.ac.tazkia.tatakelola.organisasi;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/**
 * Allowed parent type for a unit type (ORG-02). A unit type with no rows here is a root type
 * (such as the Foundation).
 */
@Entity
@Table(name = "aturan_induk")
public class AturanInduk {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "jenis_unit_id", nullable = false)
    private JenisUnit jenisUnit;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "jenis_induk_id", nullable = false)
    private JenisUnit jenisInduk;

    protected AturanInduk() {
        // for JPA
    }

    public AturanInduk(JenisUnit jenisUnit, JenisUnit jenisInduk) {
        this.jenisUnit = jenisUnit;
        this.jenisInduk = jenisInduk;
    }

    public UUID getId() {
        return id;
    }

    public JenisUnit getJenisUnit() {
        return jenisUnit;
    }

    public JenisUnit getJenisInduk() {
        return jenisInduk;
    }
}
