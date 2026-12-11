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

    static final Map<String, String> STATUS_NOMOR = Map.of(
        "dicadangkan", "Dicadangkan",
        "ditetapkan", "Ditetapkan",
        "batal", "Batal");

    static final Map<String, String> ASAL_NOMOR = Map.of(
        "dialokasikan", "Dialokasikan di aplikasi ini",
        "impor", "Diimpor dari catatan di luar aplikasi");

    static final Map<String, String> DAFTAR_KODE = Map.of(
        "jenis_naskah", "Jenis naskah",
        "klasifikasi", "Klasifikasi",
        "subjenis_surat", "Subjenis surat",
        "jenis_dokumen", "Jenis dokumen terkendali");

    private static final Map<String, String> STATUS_KEPUTUSAN = Map.of(
        "draf", "Draf",
        "menunggu_tanda_tangan", "Menunggu tanda tangan",
        "ditetapkan", "Ditetapkan",
        "dicatat", "Dicatat");

    private static final Map<String, String> ASAL_KEPUTUSAN = Map.of(
        "diterbitkan", "Diterbitkan di sini",
        "eksternal", "Dari pihak luar",
        "arsip", "Arsip bertanda tangan basah");

    private static final Map<String, String> STATUS_PENGAJUAN = Map.of(
        "disiapkan", "Disiapkan",
        "gagal_kirim", "Gagal dikirim",
        "menunggu", "Menunggu tanda tangan",
        "ditandatangani", "Ditandatangani",
        "ditolak", "Ditolak penanda tangan",
        "berakhir", "Masa jabatan penanda tangan berakhir",
        "ditarik", "Ditarik");

    private static final Map<String, String> SELISIH_TAWQI = Map.of(
        "beda", "Pemegang di Tawqi harus diakhiri",
        "belum_diangkat", "Pemegang baru belum diangkat di Tawqi",
        "belum_aktivasi", "Menunggu aktivasi",
        "kode_tidak_cocok", "Kode tidak cocok");

    private static final Map<String, String> RELASI = Map.of(
        "mengubah", "Mengubah",
        "mencabut", "Mencabut");

    static final Map<String, String> STATUS_KEGIATAN = Map.of(
        "direncanakan", "Direncanakan",
        "berlangsung", "Berlangsung",
        "terlaksana", "Terlaksana",
        "batal", "Batal");

    static final Map<String, String> KELENGKAPAN = Map.of(
        "lengkap", "Lengkap",
        "belum_lengkap", "Belum lengkap",
        "terlambat", "Terlambat",
        "batal", "Batal");

    static final Map<String, String> KEADAAN_BUKTI = Map.of(
        "draf", "Draf",
        "final", "Final",
        "digantikan", "Digantikan",
        "dicabut", "Dicabut",
        "batal", "Batal",
        "tidak_berlaku", "Tidak berlaku");

    static final Map<String, String> STATUS_NASKAH = Map.of(
        "draf", "Draf",
        "menunggu_tanda_tangan", "Menunggu tanda tangan",
        "ditandatangani", "Ditandatangani",
        "dicabut", "Dicabut");

    static final Map<String, String> MODA = Map.of(
        "luring", "Luring",
        "daring", "Daring",
        "hibrida", "Hibrida");

    static final Map<String, String> JENIS_LUAR = Map.of(
        "hibah", "Hibah",
        "regulasi", "Regulasi",
        "undangan", "Undangan pihak luar",
        "permintaan_mitra", "Permintaan mitra",
        "asesmen_eksternal", "Asesmen eksternal");

    static final Map<String, String> STATUS_TINDAK_LANJUT = Map.of(
        "terbuka", "Terbuka",
        "selesai", "Selesai");

    /** A signer's status as Tawqi reports it. */
    static final Map<String, String> STATUS_PENANDA = Map.of(
        "PENDING", "Belum menandatangani",
        "SIGNED", "Sudah menandatangani",
        "REJECTED", "Menolak");

    public String statusPenanda(String kode) {
        return dari(STATUS_PENANDA, kode, "status penanda tangan");
    }

    static final Map<String, String> STATUS_JATUH_TEMPO = Map.of(
        "menunggu", "Menunggu", "berjalan", "Berjalan", "terpenuhi", "Terpenuhi", "terlambat", "Terpenuhi terlambat",
        "terlewat", "Terlewat", "ditutup", "Ditutup");

    static final Map<String, String> ACUAN_AKADEMIK = Map.of(
        "mulai_semester", "awal semester", "mulai_kuliah", "awal perkuliahan", "uts", "ujian tengah semester",
        "uas", "ujian akhir semester", "akhir_semester", "akhir semester");

    static final Map<String, String> TAHAP_PRODI = Map.of(
        "usulan", "Usulan",
        "diajukan", "Diajukan",
        "ditolak", "Ditolak",
        "beroperasi", "Beroperasi",
        "penutupan", "Penutupan",
        "ditutup", "Ditutup");

    static final Map<String, String> ASAL_PRODI = Map.of(
        "usulan", "Usulan baru",
        "terpasang", "Sudah beroperasi saat aplikasi dipasang",
        "pindahan", "Pindahan dari perguruan tinggi lain");

    public String asalProdi(String kode) {
        return dari(ASAL_PRODI, kode, "asal program studi");
    }

    public String statusJatuhTempo(String kode) {
        return dari(STATUS_JATUH_TEMPO, kode, "status jatuh tempo");
    }

    public String acuanAkademik(String kode) {
        return dari(ACUAN_AKADEMIK, kode, "acuan kalender akademik");
    }

    public String tahapProdi(String kode) {
        return dari(TAHAP_PRODI, kode, "tahap program studi");
    }

    public String statusKegiatan(String kode) {
        return dari(STATUS_KEGIATAN, kode, "status kegiatan");
    }

    public String kelengkapan(String kode) {
        return dari(KELENGKAPAN, kode, "kelengkapan");
    }

    public String keadaanBukti(String kode) {
        return dari(KEADAAN_BUKTI, kode, "keadaan bukti");
    }

    public String statusNaskah(String kode) {
        return dari(STATUS_NASKAH, kode, "status naskah");
    }

    public String moda(String kode) {
        return dari(MODA, kode, "moda");
    }

    public String jenisLuar(String kode) {
        return dari(JENIS_LUAR, kode, "jenis dasar");
    }

    public String statusTindakLanjut(String kode) {
        return dari(STATUS_TINDAK_LANJUT, kode, "status tindak lanjut");
    }

    public String statusKeputusan(String kode) {
        return dari(STATUS_KEPUTUSAN, kode, "status keputusan");
    }

    public String asalKeputusan(String kode) {
        return dari(ASAL_KEPUTUSAN, kode, "asal keputusan");
    }

    public String statusPengajuan(String kode) {
        return dari(STATUS_PENGAJUAN, kode, "status pengajuan");
    }

    public String selisihTawqi(String kode) {
        return dari(SELISIH_TAWQI, kode, "selisih Tawqi");
    }

    public String relasi(String kode) {
        return dari(RELASI, kode, "relasi keputusan");
    }

    public String statusNomor(String kode) {
        return dari(STATUS_NOMOR, kode, "status nomor");
    }

    public String asalNomor(String kode) {
        return dari(ASAL_NOMOR, kode, "asal nomor");
    }

    public String daftarKode(String kode) {
        return dari(DAFTAR_KODE, kode, "daftar kode");
    }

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
