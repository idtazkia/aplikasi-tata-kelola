package id.ac.tazkia.tatakelola.akreditasi;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * One band of a scoring key (design C2): the figures from {@code min} to {@code maks}, either of
 * which may be open (null), with each bound written as inside or outside the band.
 */
public record Pita(int skor, BigDecimal min, Boolean minTermasuk, BigDecimal maks, Boolean maksTermasuk) {

    boolean memuat(BigDecimal nilai) {
        boolean bawah = min == null || (minTermasuk ? nilai.compareTo(min) >= 0 : nilai.compareTo(min) > 0);
        boolean atas = maks == null || (maksTermasuk ? nilai.compareTo(maks) <= 0 : nilai.compareTo(maks) < 0);
        return bawah && atas;
    }

    private boolean kosong() {
        if (min == null || maks == null) {
            return false;
        }
        int c = min.compareTo(maks);
        return c > 0 || (c == 0 && !(minTermasuk && maksTermasuk));
    }

    private boolean beririsan(Pita b) {
        // Two intervals meet when each starts before the other ends.
        return mulaiSebelumAkhir(this, b) && mulaiSebelumAkhir(b, this);
    }

    private static boolean mulaiSebelumAkhir(Pita a, Pita b) {
        if (a.min == null || b.maks == null) {
            return true;
        }
        int c = a.min.compareTo(b.maks);
        return c < 0 || (c == 0 && a.minTermasuk && b.maksTermasuk);
    }

    /** What is wrong with a key's bands, or empty: an empty band, or two that hold the same figure. */
    static Optional<String> periksa(List<Pita> pita) {
        for (int i = 0; i < pita.size(); i++) {
            if (pita.get(i).kosong()) {
                return Optional.of("pita skor " + pita.get(i).skor + " tidak memuat nilai apa pun");
            }
            for (int j = i + 1; j < pita.size(); j++) {
                if (pita.get(i).beririsan(pita.get(j))) {
                    return Optional.of("pita skor " + pita.get(i).skor + " dan " + pita.get(j).skor + " tumpang tindih");
                }
            }
        }
        return Optional.empty();
    }

    /** The band holding a figure; a key may leave gaps, and a figure in one has no score (R5). */
    static Optional<Pita> untuk(List<Pita> pita, BigDecimal nilai) {
        return pita.stream().filter(p -> p.memuat(nilai)).findFirst();
    }

    static List<Pita> urut(List<Pita> pita) {
        return pita.stream().sorted(Comparator.comparingInt(Pita::skor).reversed()).toList();
    }

    public String teks() {
        String bawah = min == null ? null : (minTermasuk ? "mulai " : "di atas ") + angka(min);
        String atas = maks == null ? null : (maksTermasuk ? "sampai " : "di bawah ") + angka(maks);
        return bawah == null ? atas : atas == null ? bawah : bawah + ", " + atas;
    }

    /** A number as the pages write it: no trailing zeros, a decimal comma. */
    static String angka(BigDecimal n) {
        return n.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
