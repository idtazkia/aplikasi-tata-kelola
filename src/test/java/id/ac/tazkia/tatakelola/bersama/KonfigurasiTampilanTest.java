package id.ac.tazkia.tatakelola.bersama;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** TU-76. */
class KonfigurasiTampilanTest {

    @Test
    void temaTanpaBerkasnyaDitolak(@TempDir Path kosong) {
        assertThatThrownBy(() -> new KonfigurasiTampilan(new PengaturanTampilan("Institusi Contoh", kosong.toString(), "https://panduan.invalid/"), null))
            .isInstanceOf(IllegalStateException.class).hasMessageContaining(kosong.toString());
    }

    @Test
    void temaTanpaIkonDitolak(@TempDir Path tema) throws java.io.IOException {
        java.nio.file.Files.writeString(tema.resolve("tema.css"), "");
        assertThatThrownBy(() -> new KonfigurasiTampilan(new PengaturanTampilan("Institusi Contoh", tema.toString(), "https://panduan.invalid/"), null))
            .isInstanceOf(IllegalStateException.class).hasMessageContaining("ikon.svg");
    }
}
