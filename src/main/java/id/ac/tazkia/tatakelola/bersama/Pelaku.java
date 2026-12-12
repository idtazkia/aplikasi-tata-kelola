package id.ac.tazkia.tatakelola.bersama;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The account acting on this thread (design, section 3). The authority filter sets it for each
 * request; background work and tests name their actor with {@link #sebagai}. Every connection
 * taken from the pool carries it to the database ({@link SumberDataBerpelaku}), where the default of
 * {@code dibuat_oleh} reads it on insert and {@link #UBAH} on update. There is no default actor: a
 * write without one is refused by the database.
 */
public final class Pelaku {

    /**
     * The author of an update (ACC-20), the first assignment of every {@code UPDATE} on a table with
     * author columns. SQL has no default for an update, so each statement names it;
     * {@code TanpaPemicuTest} fails on one that does not.
     */
    public static final String UBAH = "diubah_oleh = current_setting('tatakelola.akun')::uuid, diubah_pada = now()";

    private static final ThreadLocal<UUID> AKUN = new ThreadLocal<>();
    private static final ThreadLocal<String> TOKEN = new ThreadLocal<>();

    private Pelaku() {
    }

    public static Optional<UUID> saatIni() {
        return Optional.ofNullable(AKUN.get());
    }

    public static UUID wajib() {
        UUID akun = AKUN.get();
        if (akun == null) {
            throw new IllegalStateException("tidak ada akun pelaku pada thread ini");
        }
        return akun;
    }

    public static void tetapkan(UUID akun) {
        AKUN.set(akun);
    }

    public static void hapus() {
        AKUN.remove();
        TOKEN.remove();
    }

    /** The personal API token the request came through (ACT-81); recorded in the audit trail. */
    public static void melaluiToken(String nama) {
        TOKEN.set(nama);
    }

    public static Optional<String> token() {
        return Optional.ofNullable(TOKEN.get());
    }

    /** Runs {@code kerja} as {@code akun}, then restores the previous actor. */
    public static <T> T sebagai(UUID akun, Supplier<T> kerja) {
        UUID sebelumnya = AKUN.get();
        AKUN.set(akun);
        try {
            return kerja.get();
        } finally {
            if (sebelumnya == null) {
                AKUN.remove();
            } else {
                AKUN.set(sebelumnya);
            }
        }
    }
}
