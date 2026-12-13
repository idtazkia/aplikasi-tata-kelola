package id.ac.tazkia.tatakelola.naskah;

import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.util.List;

/** Checks of the content of a document; each refusal names the field. */
public final class PeriksaIsi {

    private PeriksaIsi() {
    }

    public static void wajib(String s, String medan) {
        if (s == null || s.isBlank()) {
            throw kurang(medan);
        }
    }

    public static void ada(Object o, String medan) {
        if (o == null) {
            throw kurang(medan);
        }
    }

    public static void berisi(List<?> l, String medan) {
        if (l == null || l.isEmpty() || l.stream().anyMatch(java.util.Objects::isNull)) {
            throw kurang(medan);
        }
    }

    public static void semuaBerisi(List<String> l, String medan) {
        berisi(l, medan);
        for (int i = 0; i < l.size(); i++) {
            wajib(l.get(i), medan + "[" + i + "]");
        }
    }

    public static void salahSatu(String s, List<String> boleh, String medan) {
        wajib(s, medan);
        if (!boleh.contains(s)) {
            throw salah(medan + " harus salah satu dari " + String.join(", ", boleh) + ".");
        }
    }

    public static PerubahanDitolak kurang(String medan) {
        return new PerubahanDitolak("isi_tidak_lengkap", "Medan " + medan + " wajib diisi.");
    }

    public static PerubahanDitolak salah(String pesan) {
        return new PerubahanDitolak("isi_tidak_sesuai", "Medan " + pesan);
    }
}
