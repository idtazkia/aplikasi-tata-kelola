package id.ac.tazkia.tatakelola.register;

import java.time.LocalDate;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Composes a number's text from its register's format and its segments (REG-01). */
final class FormatNomor {

    private static final String[] ROMAWI = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};
    private static final Pattern TEMPAT = Pattern.compile("\\{([A-Z]+)}");

    private FormatNomor() {
    }

    /** Every placeholder must have a value; a missing segment is an error, never left blank. */
    static String susun(String format, int urut, String sisipan, String jenis, String penerbit, String klas,
                        LocalDate tanggal) {
        Map<String, String> nilai = new java.util.HashMap<>();
        nilai.put("URUT", "%03d%s".formatted(urut, sisipan == null ? "" : sisipan));
        nilai.put("JENIS", jenis);
        nilai.put("PENERBIT", penerbit);
        nilai.put("TAHUN", String.valueOf(tanggal.getYear()));
        nilai.put("BULAN", ROMAWI[tanggal.getMonthValue() - 1]);
        if (klas != null) {
            nilai.put("KLAS", klas);
        }
        Matcher m = TEMPAT.matcher(format);
        StringBuilder hasil = new StringBuilder();
        while (m.find()) {
            String isi = nilai.get(m.group(1));
            if (isi == null) {
                throw new IllegalArgumentException("Segmen {" + m.group(1) + "} tidak ada nilainya untuk format " + format);
            }
            m.appendReplacement(hasil, Matcher.quoteReplacement(isi));
        }
        m.appendTail(hasil);
        return hasil.toString();
    }

    static boolean memuatKlas(String format) {
        return format.contains("{KLAS}");
    }
}
