package id.ac.tazkia.tatakelola.integrasi;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Requests an application would send, with invented names. */
public final class PermintaanUji {

    private PermintaanUji() {
    }

    public static Map<String, Object> peta(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private static Map<String, Object> dasar(String referensi, String jenis, String penerbit, String bentuk, String perihal,
                                             boolean tertutup) {
        return peta("referensi", referensi, "jenis", jenis, "penerbit", penerbit, "klas", "AK", "bentuk", bentuk,
            "perihal", perihal, "tempat", "Kota Contoh", "tembusan", List.of(), "lampiran", List.of(),
            "dimintaOleh", "petugas@contoh.invalid", "tertutup", tertutup);
    }

    /** A closed statement about a student, signed by the vice chair for academic affairs. */
    public static Map<String, Object> keterangan(String referensi) {
        Map<String, Object> p = dasar(referensi, "S", "WK1", "keterangan", "Keterangan aktif kuliah Putri Contoh", true);
        p.put("subjenis", "keterangan");
        p.put("judul", "Surat Keterangan Aktif Kuliah");
        p.put("blok", List.of(
            peta("tipe", "paragraf", "teks", "Yang bertanda tangan di bawah ini menerangkan bahwa:"),
            peta("tipe", "rincian", "baris", List.of(peta("label", "Nama", "nilai", "Putri Contoh"),
                peta("label", "Program studi", "nilai", "Sistem Informasi"))),
            peta("tipe", "paragraf", "teks", "adalah mahasiswa aktif.")));
        return p;
    }

    /** An open letter with addressees. */
    public static Map<String, Object> surat(String referensi) {
        Map<String, Object> p = dasar(referensi, "S", "WK1", "surat", "Permohonan izin kunjungan", false);
        p.put("subjenis", "permohonan");
        p.put("kepada", List.of("Pimpinan PT Mitra Contoh", "di Kota Contoh"));
        p.put("blok", List.of(peta("tipe", "paragraf", "teks", "Kami memohon izin kunjungan mahasiswa.")));
        return p;
    }

    /** The academic calendar as a decree with one attachment. */
    public static Map<String, Object> kalender(String referensi) {
        Map<String, Object> p = dasar(referensi, "SK", "KET", "keputusan", "Kalender Akademik 2027/2028", false);
        p.put("tembusan", List.of("Wakil Ketua I"));
        p.put("lampiran", List.of(peta("judul", "Kalender Akademik 2027/2028", "blok", List.of(
            peta("tipe", "tabel", "kolom", List.of(peta("judul", "Kegiatan", "lebar", 3, "rata", "kiri"),
                peta("judul", "Tanggal", "lebar", 2, "rata", "kanan")),
                "baris", List.of(List.of("Awal kuliah", "13 September 2027")))))));
        p.put("keputusan", peta("menimbang", List.of("bahwa perlu ditetapkan kalender akademik"),
            "mengingat", List.of("Statuta STMIK Contoh"), "memperhatikan", List.of(),
            "diktum", List.of("Menetapkan Kalender Akademik 2027/2028.", "Keputusan ini berlaku sejak ditetapkan."),
            "tanggalBerlaku", "2027-01-11"));
        return p;
    }
}
