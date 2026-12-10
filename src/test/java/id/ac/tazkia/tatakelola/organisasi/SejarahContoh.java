package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.DataUji;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The fabricated history ({@code organisasi/sejarah-contoh.yaml}) as the starting point of the
 * scenario tests. The services commit, so tests do not roll back: each starts from emptied tables
 * and leaves them empty for the other test classes sharing the database.
 */
final class SejarahContoh {

    static final String BERKAS = "/organisasi/sejarah-contoh.yaml";

    private SejarahContoh() {
    }

    /** Empties every table and acts as the installation account, which every write needs. */
    static void kosongkan(JdbcClient db) {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
    }

    static ImporSejarah.Hasil impor(ImporSejarah impor) {
        try (InputStream in = SejarahContoh.class.getResourceAsStream(BERKAS)) {
            return impor.impor(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static LocalDate t(String iso) {
        return LocalDate.parse(iso);
    }

}
