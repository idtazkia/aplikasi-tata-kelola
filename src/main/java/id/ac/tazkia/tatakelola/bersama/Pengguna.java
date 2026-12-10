package id.ac.tazkia.tatakelola.bersama;

import java.util.Set;
import java.util.UUID;

/**
 * The signed-in user of the current request, loaded on every request by the Access module's
 * filter and placed in the request attribute {@link #ATRIBUT}. Kept in this shared package so that
 * Organization pages can ask who is looking without depending on the Access module.
 *
 * @param orangId null for the installation account (design A1)
 */
public record Pengguna(UUID akunId, UUID orangId, String nama, String email, Set<String> peran) {

    public static final String ATRIBUT = "pengguna";

    public boolean boleh(String namaPeran) {
        return peran.contains(namaPeran);
    }

    public boolean adalah(UUID orang) {
        return orang.equals(orangId);
    }
}
