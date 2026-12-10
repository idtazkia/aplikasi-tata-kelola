package id.ac.tazkia.tatakelola;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * The application's clock in tests: a fixed moment, 10 December 2026 09:00 in Jakarta, so that
 * who exercises a position "today" (approval steps, Akses Saya) does not depend on the day the
 * build runs. A test moves it with {@link #pada}; {@link DataUji#kosongkan} puts it back.
 */
public final class JamUji extends Clock {

    static final ZoneId ZONA = ZoneId.of("Asia/Jakarta");
    static final LocalDateTime AWAL = LocalDateTime.of(2026, 12, 10, 9, 0);

    public static final JamUji JAM = new JamUji();

    private volatile Instant saatIni = AWAL.atZone(ZONA).toInstant();

    private JamUji() {
    }

    public static void pada(LocalDateTime waktu) {
        JAM.saatIni = waktu.atZone(ZONA).toInstant();
    }

    public static void reset() {
        pada(AWAL);
    }

    @Override
    public ZoneId getZone() {
        return ZONA;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        throw new UnsupportedOperationException("jam uji hanya untuk zona " + ZONA);
    }

    @Override
    public Instant instant() {
        return saatIni;
    }
}
