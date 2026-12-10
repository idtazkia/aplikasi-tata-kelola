package id.ac.tazkia.tatakelola.bersama;

import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * What a user reads for a value stored as a code: {@code ${@label.dasar(r.jenisDasar())}}. A code
 * without a label is a programming error and fails the page, rather than showing the code.
 */
@Component("label")
public class Label {

    static final Map<String, String> DASAR = Map.of(
        "sk", "SK",
        "bukti_lain", "Bukti lain",
        "tidak_terdokumentasi", "Tidak terdokumentasi");

    static final Map<String, String> RUTE = Map.of(
        "persetujuan", "Persetujuan",
        "catat_saja", "Catat saja",
        "impor", "Impor");

    static final Map<String, String> STATUS_PERUBAHAN = Map.of(
        "draf", "Draf",
        "diajukan", "Diajukan",
        "dalam_persetujuan", "Dalam persetujuan",
        "diberlakukan", "Diberlakukan",
        "ditolak", "Ditolak",
        "ditarik", "Ditarik");

    static final Map<String, String> PERAN_LANGKAH = Map.of(
        "usul", "Usulan",
        "pertimbangan", "Pertimbangan Senat",
        "putusan", "Putusan");

    static final Map<String, String> KEPUTUSAN = Map.of(
        "setuju", "Disetujui",
        "kembalikan", "Dikembalikan",
        "tolak", "Ditolak");

    static final Map<String, String> JENIS_ORANG = Map.of(
        "pegawai", "Pegawai",
        "eksternal", "Eksternal");

    /** Role names as they appear on their own (lists, tables); inside a sentence, lower case. */
    public static final Map<String, String> PERAN = Map.of(
        Peran.ADMIN_ORGANISASI, "Administrator data organisasi",
        Peran.ADMIN_SISTEM, "Administrator sistem");

    public String dasar(String kode) {
        return dari(DASAR, kode, "dasar");
    }

    public String rute(String kode) {
        return dari(RUTE, kode, "rute");
    }

    public String statusPerubahan(String kode) {
        return dari(STATUS_PERUBAHAN, kode, "status perubahan");
    }

    public String peranLangkah(String kode) {
        return dari(PERAN_LANGKAH, kode, "langkah persetujuan");
    }

    public String keputusan(String kode) {
        return dari(KEPUTUSAN, kode, "keputusan");
    }

    public String jenisOrang(String kode) {
        return dari(JENIS_ORANG, kode, "jenis orang");
    }

    public String peran(String kode) {
        return dari(PERAN, kode, "peran");
    }

    private static String dari(Map<String, String> label, String kode, String apa) {
        String s = label.get(kode);
        if (s == null) {
            throw new IllegalArgumentException("Tidak ada label " + apa + " untuk kode " + kode);
        }
        return s;
    }
}
