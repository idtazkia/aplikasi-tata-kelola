package id.ac.tazkia.tatakelola.bersama;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * UUID version 7 (RFC 9562) for rows written with SQL rather than through Hibernate, which
 * generates the same version for entities (ADR-0004): 48 bits of Unix time in milliseconds,
 * then random bits, so keys created later sort later.
 */
public final class Uuid7 {

    private static final SecureRandom ACAK = new SecureRandom();

    private Uuid7() {
    }

    public static UUID baru() {
        long waktu = System.currentTimeMillis();
        long tinggi = (waktu << 16) | 0x7000L | (ACAK.nextInt() & 0x0FFF);
        long rendah = (ACAK.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return new UUID(tinggi, rendah);
    }
}
