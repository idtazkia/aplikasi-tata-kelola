package id.ac.tazkia.tatakelola.bersama;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** UUIDv7 for rows written with SQL (ADR-0004): version, variant, and time order. */
class Uuid7Test {

    @Test
    void versi7VarianRfc() {
        UUID id = Uuid7.baru();
        assertThat(id.version()).isEqualTo(7);
        assertThat(id.variant()).isEqualTo(2);
    }

    @Test
    void yangDibuatKemudianTidakLebihKecilWaktunya() throws InterruptedException {
        UUID a = Uuid7.baru();
        Thread.sleep(2);
        UUID b = Uuid7.baru();
        // The first 48 bits are Unix time in milliseconds.
        assertThat(b.getMostSignificantBits() >>> 16).isGreaterThan(a.getMostSignificantBits() >>> 16);
        assertThat(b.toString()).isGreaterThan(a.toString());
    }
}
