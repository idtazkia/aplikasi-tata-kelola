package id.ac.tazkia.tatakelola.bersama;

import java.util.Map;
import java.util.UUID;

/**
 * References between modules (Module 5 design A7, section 9): text {@code <kind>:<uuid>}, read
 * and shown here so that pages link to the record a reference names.
 */
public final class Rujukan {

    /** Kinds of record a reference may name, with the page that shows each. */
    public static final Map<String, String> HALAMAN = Map.<String, String>ofEntries(
        Map.entry("kegiatan", "/kegiatan/"),
        Map.entry("naskah", "/kegiatan/naskah/"),
        Map.entry("permintaan", "/permintaan/"),
        Map.entry("surat", "/surat/"),
        Map.entry("prodi", "/prodi/"),
        Map.entry("kewajiban", "/kewajiban/jatuh-tempo/"),
        Map.entry("bukti", "/kegiatan/bukti/"),
        Map.entry("tindak_lanjut", "/tindak-lanjut/"),
        Map.entry("keputusan", "/keputusan/"),
        Map.entry("nomor", "/register/nomor/"),
        Map.entry("dokumen", "/register/dokumen#"),
        Map.entry("versi", "/strategi/versi/"),
        Map.entry("pernyataan", "/strategi/pernyataan/"),
        Map.entry("temuan", "/mutu/temuan/"),
        Map.entry("audit", "/mutu/audit/"),
        Map.entry("akreditasi", "/akreditasi/pengajuan/"),
        Map.entry("temuan_asesmen", "/akreditasi/temuan/"),
        Map.entry("topik", "/data-rujukan/topik/"),
        Map.entry("lembar", "/data-rujukan/lembar/"),
        Map.entry("bahan", "/bahan/"),
        Map.entry("masalah", "/masalah/"));

    public record Bagian(String jenis, UUID id) {
    }

    private Rujukan() {
    }

    /** The kind and id of a reference; a malformed one is an error, not an empty answer. */
    public static Bagian urai(String rujukan) {
        int i = rujukan == null ? -1 : rujukan.indexOf(':');
        if (i < 0 || !HALAMAN.containsKey(rujukan.substring(0, i))) {
            throw new IllegalArgumentException("rujukan tidak dikenal: " + rujukan);
        }
        try {
            return new Bagian(rujukan.substring(0, i), UUID.fromString(rujukan.substring(i + 1)));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("rujukan tidak dikenal: " + rujukan, e);
        }
    }

    public static String dari(String jenis, UUID id) {
        if (!HALAMAN.containsKey(jenis)) {
            throw new IllegalArgumentException("jenis rujukan tidak dikenal: " + jenis);
        }
        return jenis + ":" + id;
    }

    /**
     * The page of the record a reference names, for links. Static, and called from the records that
     * carry a reference: Thymeleaf's restricted mode refuses bean calls inside {@code @{...}}.
     */
    public static String halaman(String rujukan) {
        Bagian b = urai(rujukan);
        return HALAMAN.get(b.jenis()) + b.id();
    }

    /**
     * The reference a person gives by pasting the address of a record's page; a text that is
     * already a reference, or no known page, is returned as it is for the caller to check.
     */
    public static String dariAlamat(String teks) {
        String t = teks == null ? "" : teks.strip();
        for (Map.Entry<String, String> h : HALAMAN.entrySet()) {
            int i = t.indexOf(h.getValue());
            if (i < 0) {
                continue;
            }
            String id = t.substring(i + h.getValue().length()).replaceFirst("[/?#].*$", "");
            if (id.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")) {
                return h.getKey() + ":" + id;
            }
        }
        return t;
    }
}
