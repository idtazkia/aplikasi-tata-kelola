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
        "disetujui", "Disetujui, menunggu keputusan",
        "diberlakukan", "Diberlakukan",
        "ditolak", "Ditolak",
        "ditarik", "Ditarik");

    static final Map<String, String> STATUS_PEMEGANG = Map.of(
        "definitif", "Definitif",
        "plt", "Plt.",
        "plh", "Plh.");

    /** Kinds of the report of facts without a decree. */
    static final Map<String, String> FAKTA = Map.of(
        "unit", "Unit",
        "jabatan", "Jabatan",
        "pemegang", "Pemegang jabatan");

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

    static final Map<String, String> STATUS_NOMOR = Map.of(
        "dicadangkan", "Dicadangkan",
        "ditetapkan", "Ditetapkan",
        "dicabut", "Dicabut",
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
        "ditelaah", "Sedang ditelaah",
        "disetujui", "Selesai ditelaah",
        "menunggu_tanda_tangan", "Menunggu tanda tangan",
        "ditetapkan", "Ditetapkan",
        "dicatat", "Dicatat");

    private static final Map<String, String> KEADAAN_KEPUTUSAN = Map.of(
        "belum_berlaku", "Belum berlaku",
        "berakhir", "Berakhir",
        "dicabut", "Dicabut",
        "diubah", "Diubah sebagian");

    private static final Map<String, String> PERAN_TELAAH = Map.of(
        "telaah", "Telaah",
        "pertimbangan", "Pertimbangan");

    private static final Map<String, String> HASIL_TELAAH = Map.of(
        "setuju", "Disetujui",
        "kembalikan", "Dikembalikan");

    private static final Map<String, String> ASAL_KEPUTUSAN = Map.of(
        "diterbitkan", "Diterbitkan di sini",
        "eksternal", "Pihak luar",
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
        "kode_tidak_cocok", "Kode jabatan berbeda");

    private static final Map<String, String> PEMEGANG_TAWQI = Map.<String, String>ofEntries(
        Map.entry("belum_lengkap", "Belum lengkap"), Map.entry("menunggu", "Menunggu pendahulu"),
        Map.entry("siap", "Siap dikirim"), Map.entry("ditolak", "Ditolak Tawqi"), Map.entry("terkirim", "Terkirim"),
        Map.entry("akan_diakhiri", "Akan diakhiri"), Map.entry("koreksi", "Akan dikoreksi"),
        // Tawqi's words for changes made on its admin pages.
        Map.entry("appoint", "Mengangkat"), Map.entry("end", "Mengakhiri"), Map.entry("rename", "Mengganti nama"),
        Map.entry("identifiers", "Mengoreksi NIP atau NIDN"));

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

    /** The fields of an activity that are corrected once it has started (ACT-05). */
    static final Map<String, String> KOLOM_KEGIATAN = Map.of(
        "unit_id", "Unit",
        "jenis", "Jenis",
        "mulai", "Tanggal mulai",
        "selesai", "Tanggal selesai");

    static final Map<String, String> STATUS_NASKAH = Map.of(
        "draf", "Draf",
        "menunggu_tanda_tangan", "Menunggu tanda tangan",
        "ditandatangani", "Ditandatangani",
        "dicabut", "Dicabut");

    static final Map<String, String> STATUS_SURAT = Map.of(
        "draf", "Draf",
        "diajukan", "Menunggu penanda tangan",
        "menunggu_tanda_tangan", "Menunggu tanda tangan",
        "ditandatangani", "Ditandatangani",
        "dicabut", "Dicabut");

    /** A document another application asked for (Module 11 design section 2). */
    static final Map<String, String> STATUS_PERMINTAAN = Map.of(
        "diterima", "Diterima, belum terbit",
        "diperiksa", "Draf keputusan diperiksa",
        "menunggu_tanda_tangan", "Menunggu tanda tangan",
        "ditandatangani", "Ditandatangani",
        "ditolak", "Ditolak",
        "ditarik", "Ditarik",
        "dicabut", "Dicabut");

    static final Map<String, String> STATUS_PERISTIWA = Map.of(
        "menunggu", "Menunggu dikirim",
        "terkirim", "Terkirim",
        "gagal", "Gagal");

    static final Map<String, String> PERISTIWA = Map.of(
        "naskah.ditandatangani", "Naskah ditandatangani",
        "naskah.ditolak", "Naskah ditolak",
        "naskah.dicabut", "Naskah dicabut",
        "organisasi.berubah", "Data organisasi berubah",
        "bahan-wawancara.terbit", "Bahan wawancara terbit",
        "bahan-wawancara.diganti", "Bahan wawancara diganti",
        "bahan-wawancara.ditarik", "Bahan wawancara ditarik");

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
        "terbuka", "Belum selesai",
        "menunggu_verifikasi", "Menunggu verifikasi",
        "selesai", "Selesai");

    static final Map<String, String> RIWAYAT_TINDAK_LANJUT = Map.of(
        "tutup", "Diselesaikan",
        "buka", "Dibuka kembali",
        "ajukan_tutup", "Diajukan untuk diverifikasi",
        "terima", "Penyelesaian diterima",
        "kembalikan", "Penyelesaian dikembalikan",
        "perpanjang", "Tenggat diperpanjang");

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

    public String kolomKegiatan(String kode) {
        return dari(KOLOM_KEGIATAN, kode, "kolom kegiatan");
    }

    public String statusNaskah(String kode) {
        return dari(STATUS_NASKAH, kode, "status naskah");
    }

    public Map<String, String> daftarStatusSurat() {
        return STATUS_SURAT;
    }

    public String statusSurat(String kode) {
        return dari(STATUS_SURAT, kode, "status surat");
    }

    public Map<String, String> daftarStatusPermintaan() {
        return STATUS_PERMINTAAN;
    }

    public String statusPermintaan(String kode) {
        return dari(STATUS_PERMINTAAN, kode, "status permintaan naskah");
    }

    public String statusPeristiwa(String kode) {
        return dari(STATUS_PERISTIWA, kode, "status peristiwa");
    }

    public String peristiwa(String kode) {
        return dari(PERISTIWA, kode, "peristiwa");
    }

    public String moda(String kode) {
        return dari(MODA, kode, "moda");
    }

    public String jenisLuar(String kode) {
        return dari(JENIS_LUAR, kode, "jenis dasar");
    }

    public String riwayatTindakLanjut(String kode) {
        return dari(RIWAYAT_TINDAK_LANJUT, kode, "riwayat tindak lanjut");
    }

    public String statusTindakLanjut(String kode) {
        return dari(STATUS_TINDAK_LANJUT, kode, "status tindak lanjut");
    }

    public String statusKeputusan(String kode) {
        return dari(STATUS_KEPUTUSAN, kode, "status keputusan");
    }

    public String keadaanKeputusan(String kode) {
        return dari(KEADAAN_KEPUTUSAN, kode, "keadaan keputusan");
    }

    public String peranTelaah(String kode) {
        return dari(PERAN_TELAAH, kode, "peran telaah");
    }

    public String hasilTelaah(String kode) {
        return dari(HASIL_TELAAH, kode, "hasil telaah");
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

    public String pemegangTawqi(String kode) {
        return dari(PEMEGANG_TAWQI, kode, "keadaan pemegang di Tawqi");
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

    public String statusPemegang(String kode) {
        return dari(STATUS_PEMEGANG, kode, "status pemegang jabatan");
    }

    public String fakta(String kode) {
        return dari(FAKTA, kode, "fakta");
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
        return Peran.dari(kode).nama();
    }

    /** Codes of the Strategy module (Module 8): plan and statement kinds, statuses, findings, methods. */
    static final Map<String, String> STRATEGI = Map.<String, String>ofEntries(
        Map.entry("vmts", "VMTS"), Map.entry("rip", "Rencana Induk Pengembangan"), Map.entry("renstra", "Rencana Strategis"),
        Map.entry("renop", "Rencana Operasional"), Map.entry("standar", "Standar"),
        Map.entry("butir_standar", "Pernyataan standar"), Map.entry("butir_tanpa_indikator", "Pernyataan tanpa indikator"),
        Map.entry("standar_tanpa_butir_periksa", "Standar tanpa butir periksa"),
        Map.entry("indikator_tanpa_capaian_tahun", "Indikator tanpa capaian tahun lalu"),
        Map.entry("draf", "Draf"), Map.entry("diajukan", "Diajukan"), Map.entry("berlaku", "Berlaku"),
        Map.entry("digantikan", "Digantikan"), Map.entry("batal", "Batal"),
        Map.entry("visi", "Visi"), Map.entry("misi", "Misi"), Map.entry("tujuan", "Tujuan"), Map.entry("nilai", "Tata nilai"),
        Map.entry("fokus", "Fokus pengembangan"), Map.entry("fase", "Tahap"), Map.entry("sasaran", "Sasaran strategis"),
        Map.entry("program", "Program"), Map.entry("butir", "Butir rencana operasional"),
        Map.entry("tanpa_induk", "Tanpa induk"), Map.entry("turunan_basi", "Turunan perlu dikonfirmasi ulang"),
        Map.entry("tanpa_turunan", "Belum diturunkan"), Map.entry("program_tanpa_butir", "Program tanpa butir"),
        Map.entry("di_luar_periode", "Di luar periode"), Map.entry("target_bentrok", "Target bentrok"),
        Map.entry("target_agregasi", "Target tidak tercapai dari unit di bawahnya"),
        Map.entry("target_berlawanan_arah", "Target berlawanan arah"), Map.entry("indikator_tidak_ada", "Indikator tidak ada"),
        Map.entry("indikator_tanpa_metode", "Indikator tanpa metode"), Map.entry("capaian_kosong", "Belum ada capaian"),
        Map.entry("capaian_di_bawah_target", "Di bawah target"), Map.entry("butir_tanpa_kegiatan", "Butir tanpa kegiatan"),
        Map.entry("duplikat", "Duplikat"), Map.entry("kontradiksi", "Kontradiksi"), Map.entry("tidak_sesuai", "Tidak sesuai"),
        Map.entry("kontribusi_kosong", "Kontribusi kosong atau disalin"), Map.entry("teks_berbeda", "Teks berbeda"),
        Map.entry("terbuka", "Terbuka"), Map.entry("diterima", "Diterima"), Map.entry("ditolak", "Ditolak"),
        Map.entry("kemiripan", "Pemeriksaan kemiripan"), Map.entry("agen", "Agen"), Map.entry("orang", "Orang"),
        Map.entry("hitung", "Dihitung aplikasi"), Map.entry("lapor", "Dilaporkan"), Map.entry("aplikasi_lain", "Dari aplikasi lain"),
        Map.entry("baseline", "Nilai awal"), Map.entry("hitung_beku", "Dihitung, periode ditutup"),
        Map.entry("agregasi", "Dari unit di bawahnya"),
        Map.entry("jumlah", "Jumlah"), Map.entry("rata_tertimbang", "Rata-rata tertimbang"), Map.entry("minimum", "Minimum"),
        Map.entry("tidak_ada", "Tidak diagregasi"),
        Map.entry("persen", "Persen"), Map.entry("skor", "Skor"), Map.entry("peringkat", "Peringkat"),
        Map.entry("naik", "Makin tinggi makin baik"), Map.entry("turun", "Makin rendah makin baik"),
        Map.entry("tahun", "Tahun"), Map.entry("tahun_akademik", "Tahun akademik"), Map.entry("semester", "Semester"),
        Map.entry("iku", "IKU"), Map.entry("ikt", "IKT"),
        Map.entry("pddikti", "PDDikti"), Map.entry("sister", "SISTER"), Map.entry("silincah", "SILINCAH"), Map.entry("hris", "HRIS"));

    /** What closes a gap of a plan, for the kinds of {@code KueriStrategi.temuan}. */
    static final Map<String, String> TEMUAN_RENCANA = Map.ofEntries(
        Map.entry("tanpa_induk", "Tautkan pernyataan ke pernyataan rencana di atasnya."),
        Map.entry("turunan_basi", "Teks pernyataan di atasnya berubah. Periksa kontribusinya, lalu konfirmasi ulang."),
        Map.entry("tanpa_turunan", "Tautkan pernyataan rencana di bawahnya ke pernyataan ini."),
        Map.entry("program_tanpa_butir", "Tambahkan butir rencana operasional untuk tahun yang disebut."),
        Map.entry("di_luar_periode", "Sesuaikan tanggal atau periode target dengan periode rencana."),
        Map.entry("target_bentrok", "Samakan target dengan rencana di atasnya, atau revisi rencana itu."),
        Map.entry("target_agregasi", "Naikkan target unit di bawahnya, atau turunkan target unit induk."),
        Map.entry("target_berlawanan_arah", "Periksa target tahun yang disebut. Nilainya mundur dari tahun sebelumnya."),
        Map.entry("indikator_tidak_ada", "Tambahkan indikator, atau lepaskan kutipannya."),
        Map.entry("indikator_tanpa_metode", "Tetapkan metode di halaman indikator."),
        Map.entry("capaian_kosong", "Laporkan capaian periode yang disebut di halaman indikator."),
        Map.entry("capaian_di_bawah_target", "Bahas penyebabnya, lalu catat tindak lanjutnya."),
        Map.entry("butir_tanpa_kegiatan", "Daftarkan kegiatan yang melaksanakan butir itu."),
        Map.entry("butir_tanpa_indikator", "Kutip indikator yang mengukur pernyataan itu."),
        Map.entry("standar_tanpa_butir_periksa", "Tambahkan butir periksa pada audit tahun yang disebut."),
        Map.entry("indikator_tanpa_capaian_tahun", "Laporkan capaian tahun yang disebut."));

    public String temuanRencana(String kode) {
        return dari(TEMUAN_RENCANA, kode, "temuan rencana");
    }

    /** Codes of the Quality cycle module (Module 9). */
    static final Map<String, String> MUTU = Map.<String, String>ofEntries(
        Map.entry("draf", "Draf"), Map.entry("diajukan", "Diajukan"), Map.entry("disetujui", "Disetujui"),
        Map.entry("ketua", "Ketua auditor"), Map.entry("anggota", "Anggota"),
        Map.entry("aplikasi", "Catatan di aplikasi ini"), Map.entry("unggah", "File unggahan"),
        Map.entry("melampaui", "Melampaui"), Map.entry("mencapai", "Mencapai"), Map.entry("belum_mencapai", "Belum mencapai"),
        Map.entry("menyimpang", "Menyimpang"),
        Map.entry("kts_mayor", "KTS mayor"), Map.entry("kts_minor", "KTS minor"), Map.entry("observasi", "Observasi"),
        Map.entry("praktik_baik", "Praktik baik"),
        Map.entry("diusulkan", "Diusulkan"), Map.entry("diterima", "Diterima"), Map.entry("disanggah", "Disanggah"),
        Map.entry("diputuskan", "Diputuskan"),
        Map.entry("terima_rtl", "RTL diterima"), Map.entry("perpanjang", "Tenggat diperpanjang"), Map.entry("eskalasi", "Eskalasi"),
        Map.entry("mahasiswa", "Mahasiswa"), Map.entry("dosen", "Dosen"), Map.entry("tendik", "Tenaga kependidikan"),
        Map.entry("alumni", "Alumni"), Map.entry("pengguna", "Pengguna lulusan"), Map.entry("mitra", "Mitra"),
        Map.entry("sn_dikti", "SN Dikti"), Map.entry("melampaui_sn", "Melampaui SN Dikti"),
        Map.entry("penetapan", "Penetapan"), Map.entry("pelaksanaan", "Pelaksanaan"), Map.entry("evaluasi", "Evaluasi"),
        Map.entry("pengendalian", "Pengendalian"), Map.entry("peningkatan", "Peningkatan"),
        Map.entry("luring", "Luring"), Map.entry("daring", "Daring"), Map.entry("hibrida", "Hibrida"),
        Map.entry("kegiatan_lengkap", "Kegiatan dengan bukti lengkap"), Map.entry("keputusan_berlaku", "Keputusan yang berlaku"),
        Map.entry("dokumen_revisi_terkini", "Dokumen terkendali"), Map.entry("data_rujukan", "Data rujukan"),
        Map.entry("tindak_lanjut_audit_lalu_selesai", "Tindak lanjut audit sebelumnya yang selesai"),
        Map.entry("rtl_ajukan_tutup", "Penutupan diajukan"), Map.entry("rtl_tutup", "Ditutup"), Map.entry("rtl_terima", "Penutupan diterima"),
        Map.entry("rtl_kembalikan", "Penutupan dikembalikan"), Map.entry("rtl_perpanjang", "Tenggat diubah"),
        Map.entry("rtl_buka", "Dibuka kembali"));

    static final Map<String, String> AKREDITASI = Map.<String, String>ofEntries(
        Map.entry("tanpa_bukti", "Belum ada bukti"), Map.entry("belum_final", "Bukti belum final"),
        Map.entry("ditinjau", "Menunggu penilaian"), Map.entry("diterima", "Diterima"), Map.entry("dikembalikan", "Dikembalikan"),
        Map.entry("absen", "Absen struktural"),
        Map.entry("institusi", "Institusi"), Map.entry("prodi", "Program studi"),
        Map.entry("aplikasi", "Catatan di aplikasi ini"), Map.entry("luar", "Dokumen dari luar aplikasi"),
        Map.entry("pita", "Rentang angka"), Map.entry("terpenuhi", "Terpenuhi atau tidak"), Map.entry("rubrik", "Rubrik"),
        Map.entry("pendaftaran", "Pendaftaran"), Map.entry("penyerahan", "Penyerahan dokumen"),
        Map.entry("asesmen_kecukupan", "Asesmen kecukupan"), Map.entry("asesmen_lapangan", "Asesmen lapangan"),
        Map.entry("publik", "Publik"), Map.entry("terbatas", "Terbatas"));

    /** States of a sheet of reference data and of a request for one (Module 14 design E2, E7). */
    static final Map<String, String> LEMBAR = Map.of(
        "belum_ada", "Belum ada",
        "draf", "Draf",
        "menunggu_tanda_tangan", "Menunggu tanda tangan",
        "terbit", "Terbit",
        "sumber_gugur", "Sumber tidak berlaku lagi");

    static final Map<String, String> KELOMPOK_BAHAN = Map.of(
        "tendik", "Tenaga kependidikan",
        "dosen", "Dosen",
        "mahasiswa", "Mahasiswa");

    static final Map<String, String> BUTIR_BAHAN = Map.of(
        "lembar", "Data rujukan",
        "vmts", "Visi dan misi",
        "indikator", "Indikator",
        "survei", "Survei",
        "dokumen", "Dokumen terkendali",
        "temuan", "Temuan",
        "teks", "Teks");

    public String kelompokBahan(String kode) {
        return dari(KELOMPOK_BAHAN, kode, "kelompok bahan");
    }

    public String butirBahan(String kode) {
        return dari(BUTIR_BAHAN, kode, "butir bahan");
    }

    public String lembar(String kode) {
        return dari(LEMBAR, kode, "keadaan data rujukan");
    }

    public String akreditasi(String kode) {
        return dari(AKREDITASI, kode, "akreditasi");
    }

    public String mutu(String kode) {
        return dari(MUTU, kode, "mutu");
    }

    public String strategi(String kode) {
        return dari(STRATEGI, kode, "strategi");
    }

    private static String dari(Map<String, String> label, String kode, String apa) {
        String s = label.get(kode);
        if (s == null) {
            throw new IllegalArgumentException("Tidak ada label " + apa + " untuk kode " + kode);
        }
        return s;
    }
}
