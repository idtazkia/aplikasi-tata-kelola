package id.ac.tazkia.tatakelola.organisasi;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/**
 * Generates RFC 9562 UUIDv7 values in the application (ADR-0004) for JDBC writes that bypass JPA.
 */
final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7() {
    }

    static UUID buat() {
        long millis = Instant.now().toEpochMilli();
        long randA = RANDOM.nextInt(1 << 12);
        long msb = (millis << 16) | (0x7L << 12) | randA;
        long randB = RANDOM.nextLong() & 0x3FFFFFFFFFFFFFFFL;
        long lsb = (0x2L << 62) | randB;
        return new UUID(msb, lsb);
    }
}
