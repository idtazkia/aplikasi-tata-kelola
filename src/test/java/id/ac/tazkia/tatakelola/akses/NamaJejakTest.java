package id.ac.tazkia.tatakelola.akses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Every action the code writes to the audit trail has a name on the page Jejak audit. */
class NamaJejakTest {

    static final Pattern CATAT = Pattern.compile("\\b(?:jejak\\.catat(?:Oleh|Konfigurasi)?\\((?:\\w+(?:\\(\\))?,)?\\s*\"([a-z_]+)\"|catat\\(\"([a-z_]+)\", p),");

    @Test
    void setiapTindakanBernama() throws IOException {
        // Composed or chosen in the code, so the pattern does not see them.
        Set<String> kode = new TreeSet<>(Set.of("tutup_jenis_artefak", "tutup_jenis_kegiatan", "setujui_telaah", "kembalikan_telaah",
            "terima_tindak_lanjut", "kembalikan_tindak_lanjut", "setujui", "kembalikan", "tolak", "masuk_ditolak"));
        try (Stream<Path> berkas = Files.walk(Path.of("src/main/java"))) {
            berkas.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
                try {
                    CATAT.matcher(Files.readString(p)).results().forEach(m -> kode.add(m.group(1) == null ? m.group(2) : m.group(1)));
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        }
        assertThat(kode).hasSizeGreaterThan(100);
        NamaJejak nama = new NamaJejak();
        assertThat(kode).allSatisfy(k -> assertThat(nama.tindakan(k)).isNotBlank());
        assertThatThrownBy(() -> nama.tindakan("tidak_ada")).hasMessageContaining("tidak_ada");
    }
}
