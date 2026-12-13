package id.ac.tazkia.tatakelola.bersama;

/** Patterns for {@code ilike}: what a person types is taken literally, also {@code %} and {@code _}. */
public final class Pola {

    private Pola() {
    }

    public static String memuat(String teks) {
        return "%" + teks.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
