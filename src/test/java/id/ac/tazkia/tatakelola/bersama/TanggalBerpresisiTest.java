package id.ac.tazkia.tatakelola.bersama;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** A date shown as precisely as it is known (ORG-11b); no Spring, no database. */
class TanggalBerpresisiTest {

    @Test
    void ditampilkanSesuaiPresisi() {
        LocalDate d = LocalDate.of(2024, 2, 1);
        assertThat(TanggalBerpresisi.format(d, "hari")).isEqualTo("1 Februari 2024");
        assertThat(TanggalBerpresisi.format(d, "bulan")).isEqualTo("Februari 2024");
        assertThat(TanggalBerpresisi.format(d, "tahun")).isEqualTo("2024");
    }

    @Test
    void presisiTidakDikenalDitolak() {
        assertThatThrownBy(() -> TanggalBerpresisi.format(LocalDate.of(2024, 2, 1), "minggu"))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("minggu");
    }
}
