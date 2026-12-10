package id.ac.tazkia.tatakelola.organisasi;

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

    static void kosongkan(JdbcClient db) {
        db.sql("""
            truncate koreksi, kebijakan_pelaksana, ketidakhadiran, pemegang_jabatan, urutan_plh, garis_lapor,
                     jabatan_unit, jabatan_nama, jabatan, orang_gelar, orang, unit_pendahulu, unit_induk,
                     unit_nama, unit, aturan_induk, jenis_unit, item_perubahan, perubahan""").update();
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
