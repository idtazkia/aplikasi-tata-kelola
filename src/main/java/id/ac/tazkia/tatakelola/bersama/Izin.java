package id.ac.tazkia.tatakelola.bersama;

/**
 * What the code checks (Module 13, UI-01; design section 2). Which role has which permission is in
 * the table {@code peran_izin}; a new constant needs a migration that gives it to a role, or the
 * application does not start ({@link PemeriksaIzin}).
 *
 * <p>A permission says that a person may do something at all. On which records, the module decides.
 */
public enum Izin {
    BERANDA(Kelompok.UMUM, "Beranda", "/", GrupMenu.ATAS),
    LIHAT_RINGKASAN(Kelompok.UMUM, "Ringkasan kinerja", "/ringkasan", GrupMenu.ATAS),
    LIHAT_PEMBERITAHUAN(Kelompok.UMUM, "Pemberitahuan"),
    BUAT_TOKEN(Kelompok.UMUM, "Token API", "/akun/token", GrupMenu.PENGATURAN),

    LIHAT_ORANG(Kelompok.ORGANISASI, "Orang", "/organisasi/orang", GrupMenu.CARI),
    LIHAT_STRUKTUR(Kelompok.ORGANISASI, "Struktur organisasi", "/organisasi", GrupMenu.CARI),
    LIHAT_DATA_PRIBADI(Kelompok.ORGANISASI, "Data pribadi pegawai lain"),
    KELOLA_MASALAH(Kelompok.ORGANISASI, "Perlu dibereskan", "/masalah", GrupMenu.SEKRETARIAT),
    LIHAT_FAKTA_TANPA_SK(Kelompok.ORGANISASI, "Fakta tanpa SK", "/organisasi/fakta-tanpa-sk", GrupMenu.SEKRETARIAT),
    LIHAT_TUGAS_PERSETUJUAN(Kelompok.ORGANISASI, "Tugas persetujuan", "/persetujuan", GrupMenu.KERJA),
    PUTUSKAN_PERUBAHAN(Kelompok.ORGANISASI, "Memutuskan langkah perubahan organisasi"),
    KELOLA_PERUBAHAN(Kelompok.ORGANISASI, "Perubahan organisasi", "/perubahan", GrupMenu.SEKRETARIAT),
    KOREKSI_ORGANISASI(Kelompok.ORGANISASI, "Mengoreksi data organisasi"),
    KELOLA_JENIS_UNIT(Kelompok.ORGANISASI, "Jenis unit", "/jenis-unit", GrupMenu.PENGATURAN),
    IMPOR_SEJARAH(Kelompok.ORGANISASI, "Impor sejarah", "/impor", GrupMenu.MUAT),

    LIHAT_NOMOR(Kelompok.REGISTER, "Nomor naskah", "/register", GrupMenu.CARI),
    LIHAT_NOMOR_TERTUTUP(Kelompok.REGISTER, "Perihal dan file nomor tertutup"),
    LIHAT_DOKUMEN_TERKENDALI(Kelompok.REGISTER, "Dokumen terkendali", "/register/dokumen", GrupMenu.CARI),
    KELOLA_DOKUMEN_TERKENDALI(Kelompok.REGISTER, "Mencatat dokumen terkendali"),
    KELOLA_NOMOR(Kelompok.REGISTER, "Alokasikan nomor", "/register/alokasi", GrupMenu.SEKRETARIAT),
    KELOLA_NASKAH_MASUK(Kelompok.REGISTER, "Surat masuk", "/register/masuk", GrupMenu.SEKRETARIAT),
    KELOLA_KODE_REGISTER(Kelompok.REGISTER, "Kode register", "/register/kode", GrupMenu.PENGATURAN),
    IMPOR_REGISTER(Kelompok.REGISTER, "Impor register", "/register/impor", GrupMenu.MUAT),

    LIHAT_KEPUTUSAN(Kelompok.KEPUTUSAN, "Keputusan", "/keputusan", GrupMenu.CARI),
    LIHAT_KEPUTUSAN_SEMUA(Kelompok.KEPUTUSAN, "Membaca semua keputusan dan draf"),
    SUSUN_KEPUTUSAN(Kelompok.KEPUTUSAN, "Susun keputusan", "/keputusan/baru", GrupMenu.KERJA),
    TELAAH_KEPUTUSAN(Kelompok.KEPUTUSAN, "Menelaah draf keputusan"),
    KELOLA_KEPUTUSAN_SEMUA(Kelompok.KEPUTUSAN, "Mengajukan dan mengelola semua keputusan"),
    CATAT_KEPUTUSAN_LUAR(Kelompok.KEPUTUSAN, "Catat keputusan pihak luar", "/keputusan/eksternal", GrupMenu.SEKRETARIAT),
    KELOLA_PEMEGANG_TAWQI(Kelompok.KEPUTUSAN, "Pemeriksaan Tawqi", "/keputusan/tawqi", GrupMenu.SEKRETARIAT),
    IMPOR_KEPUTUSAN(Kelompok.KEPUTUSAN, "Impor arsip keputusan", "/keputusan/impor", GrupMenu.MUAT),
    TAUTKAN_KEPUTUSAN(Kelompok.KEPUTUSAN, "Tautan arsip", "/keputusan/tautan", GrupMenu.MUAT),

    LIHAT_SURAT(Kelompok.SURAT, "Surat untuk saya", "/surat/masuk", GrupMenu.ATAS),
    TULIS_SURAT(Kelompok.SURAT, "Surat dan memo", "/surat", GrupMenu.KERJA),
    KELOLA_SURAT_SEMUA(Kelompok.SURAT, "Membaca dan menyusun surat semua unit"),

    LIHAT_KEGIATAN(Kelompok.KEGIATAN, "Kegiatan", "/kegiatan", GrupMenu.CARI),
    CATAT_KEGIATAN(Kelompok.KEGIATAN, "Daftarkan kegiatan", "/kegiatan/baru", GrupMenu.KERJA),
    UBAH_KEGIATAN(Kelompok.KEGIATAN, "Mengubah kegiatan, bukti, dan naskahnya"),
    CATAT_KEGIATAN_SEMUA(Kelompok.KEGIATAN, "Mencatat kegiatan semua unit dan kegiatan arsip"),
    LIHAT_TINDAK_LANJUT(Kelompok.KEGIATAN, "Tindak lanjut", "/tindak-lanjut", GrupMenu.KERJA),
    TUTUP_TINDAK_LANJUT(Kelompok.KEGIATAN, "Menutup tindak lanjut"),
    TUTUP_TINDAK_LANJUT_SEMUA(Kelompok.KEGIATAN, "Menutup tindak lanjut jabatan lain"),
    LIHAT_LAPORAN_KEGIATAN(Kelompok.KEGIATAN, "Laporan kegiatan", "/kegiatan/laporan", GrupMenu.LAPORAN),
    KELOLA_JENIS_KEGIATAN(Kelompok.KEGIATAN, "Jenis kegiatan", "/kegiatan/jenis", GrupMenu.PENGATURAN),

    LIHAT_PRODI(Kelompok.PRODI, "Program studi", "/prodi", GrupMenu.MUTU),
    KELOLA_PRODI(Kelompok.PRODI, "Mencatat tahap dan akreditasi program studi"),
    CATAT_USULAN_PRODI(Kelompok.PRODI, "Catat usulan", "/prodi/baru", GrupMenu.SEKRETARIAT),
    LIHAT_AKREDITASI_INSTITUSI(Kelompok.PRODI, "Akreditasi institusi", "/akreditasi-institusi", GrupMenu.MUTU),
    LIHAT_LAPORAN_PRODI(Kelompok.PRODI, "Laporan program studi", "/prodi/laporan", GrupMenu.LAPORAN),

    LIHAT_VMTS(Kelompok.STRATEGI, "Visi dan misi", "/strategi/vmts", GrupMenu.CARI),
    LIHAT_RENCANA(Kelompok.STRATEGI, "Rencana", "/strategi", GrupMenu.KERJA),
    SUSUN_RENCANA_UNIT(Kelompok.STRATEGI, "Menyusun dan menyetujui rencana unit"),
    SUSUN_RENCANA_LEMBAGA(Kelompok.STRATEGI, "Menyusun rencana, indikator, dan target institusi"),
    LIHAT_INDIKATOR(Kelompok.STRATEGI, "Indikator", "/strategi/indikator", GrupMenu.KERJA),
    LAPOR_CAPAIAN(Kelompok.STRATEGI, "Melaporkan nilai indikator"),
    LAPOR_CAPAIAN_SEMUA(Kelompok.STRATEGI, "Melaporkan nilai semua indikator dan unit"),
    LIHAT_CAPAIAN(Kelompok.STRATEGI, "Laporan capaian", "/strategi/capaian", GrupMenu.LAPORAN),
    LIHAT_TEMUAN_RENCANA(Kelompok.STRATEGI, "Temuan rencana", "/strategi/temuan", GrupMenu.MUTU),
    NILAI_TEMUAN_RENCANA(Kelompok.STRATEGI, "Menilai temuan rencana"),

    LIHAT_STANDAR(Kelompok.MUTU, "Standar mutu", "/strategi?jenis=standar", GrupMenu.MUTU),
    LIHAT_MONEV(Kelompok.MUTU, "Monev", "/mutu/monev", GrupMenu.MUTU),
    LIHAT_AUDIT(Kelompok.MUTU, "Audit mutu internal", "/mutu/audit", GrupMenu.MUTU),
    LIHAT_TEMUAN_AUDIT(Kelompok.MUTU, "Temuan audit", "/mutu/temuan", GrupMenu.MUTU),
    LIHAT_SURVEI(Kelompok.MUTU, "Survei kepuasan", "/mutu/survei", GrupMenu.MUTU),
    LIHAT_RTM(Kelompok.MUTU, "Rapat tinjauan manajemen", "/mutu/rtm", GrupMenu.MUTU),
    LIHAT_SIKLUS(Kelompok.MUTU, "Laporan siklus", "/mutu/siklus", GrupMenu.LAPORAN),
    BACA_MUTU(Kelompok.MUTU, "Membaca rincian audit, monev, dan RTM unitnya"),
    BACA_MUTU_SEMUA(Kelompok.MUTU, "Membaca rincian audit, monev, dan RTM semua unit"),
    KELOLA_MUTU(Kelompok.MUTU, "Mengelola standar, monev, audit, survei, dan RTM"),
    SETUJUI_RENCANA_AUDIT(Kelompok.MUTU, "Menyetujui rencana audit"),
    JAWAB_AUDIT(Kelompok.MUTU, "Menjawab audit dan temuan unitnya"),
    PERIKSA_AUDIT(Kelompok.MUTU, "Memeriksa unit yang ditugaskan"),

    LIHAT_AKREDITASI(Kelompok.AKREDITASI, "Pengajuan akreditasi", "/akreditasi", GrupMenu.MUTU),
    LIHAT_INSTRUMEN(Kelompok.AKREDITASI, "Instrumen", "/akreditasi/instrumen", GrupMenu.MUTU),
    BACA_KESIAPAN(Kelompok.AKREDITASI, "Membaca kesiapan, perkiraan skor, dan temuan asesor"),
    BACA_PAKET(Kelompok.AKREDITASI, "Membaca isi paket semua pengajuan"),
    KUTIP_BUKTI(Kelompok.AKREDITASI, "Mengutip bukti pada butir akreditasi"),
    KELOLA_AKREDITASI(Kelompok.AKREDITASI, "Mengelola gelombang, instrumen, pengajuan, dan paket"),

    LIHAT_BAHAN(Kelompok.BAHAN, "Bahan wawancara", "/bahan", GrupMenu.ATAS),
    LIHAT_DATA_RUJUKAN(Kelompok.BAHAN, "Data rujukan", "/data-rujukan", GrupMenu.CARI),
    ISI_DATA_RUJUKAN(Kelompok.BAHAN, "Isi data rujukan", "/data-rujukan/unit", GrupMenu.KERJA),
    KELOLA_BAHAN(Kelompok.BAHAN, "Meminta data rujukan dan menyusun bahan wawancara"),

    LIHAT_KEWAJIBAN_SAYA(Kelompok.KEWAJIBAN, "Kewajiban saya", "/kewajiban/saya", GrupMenu.KERJA),
    LIHAT_JATUH_TEMPO(Kelompok.KEWAJIBAN, "Jatuh tempo", "/kewajiban/kalender", GrupMenu.MUTU),
    LIHAT_KEWAJIBAN(Kelompok.KEWAJIBAN, "Kewajiban", "/kewajiban", GrupMenu.MUTU),
    LIHAT_LAPORAN_KEWAJIBAN(Kelompok.KEWAJIBAN, "Laporan kewajiban", "/kewajiban/laporan", GrupMenu.LAPORAN),
    LIHAT_KALENDER(Kelompok.KEWAJIBAN, "Kalender dan hari libur", "/kewajiban/libur", GrupMenu.CARI),
    PENUHI_KEWAJIBAN(Kelompok.KEWAJIBAN, "Memulai kegiatan untuk kewajiban"),
    KELOLA_KEWAJIBAN(Kelompok.KEWAJIBAN, "Mengelola daftar kewajiban"),
    KELOLA_HARI_LIBUR(Kelompok.KEWAJIBAN, "Mencatat hari libur dan tanggal akademik"),

    KELOLA_PERMINTAAN(Kelompok.INTEGRASI, "Permintaan naskah", "/permintaan", GrupMenu.SEKRETARIAT),
    LIHAT_PERMINTAAN(Kelompok.INTEGRASI, "Membaca permintaan yang ditandatangani sendiri"),

    KELOLA_AKSES(Kelompok.SISTEM, "Akses", "/akses", GrupMenu.PENGATURAN),
    KELOLA_PERAN(Kelompok.SISTEM, "Peran dan izin", "/akses/peran", GrupMenu.PENGATURAN),
    KELOLA_PEREKAM(Kelompok.SISTEM, "Perekam kegiatan", "/akses/perekam", GrupMenu.PENGATURAN),
    KELOLA_APLIKASI(Kelompok.SISTEM, "Aplikasi lain", "/akses/aplikasi", GrupMenu.PENGATURAN),
    LIHAT_JEJAK(Kelompok.SISTEM, "Jejak audit", "/akses/jejak", GrupMenu.PENGATURAN);

    /** Headings of the page Peran dan izin. */
    public enum Kelompok {
        UMUM("Umum"),
        ORGANISASI("Organisasi"),
        REGISTER("Register"),
        KEPUTUSAN("Keputusan"),
        SURAT("Surat dan memo"),
        KEGIATAN("Kegiatan"),
        PRODI("Program studi"),
        STRATEGI("Strategi"),
        MUTU("Mutu"),
        AKREDITASI("Akreditasi"),
        BAHAN("Data rujukan dan bahan wawancara"),
        KEWAJIBAN("Kewajiban"),
        INTEGRASI("Integrasi"),
        SISTEM("Sistem");

        private final String nama;

        Kelompok(String nama) {
            this.nama = nama;
        }

        public String nama() {
            return nama;
        }
    }

    /** Groups of the menu, in their order (UI-10). The first has no heading. */
    public enum GrupMenu {
        ATAS(""),
        CARI("Cari"),
        KERJA("Pekerjaan unit"),
        MUTU("Mutu dan akreditasi"),
        LAPORAN("Laporan"),
        SEKRETARIAT("Sekretariat"),
        PENGATURAN("Pengaturan"),
        MUAT("Pemuatan data awal");

        private final String nama;

        GrupMenu(String nama) {
            this.nama = nama;
        }

        public String nama() {
            return nama;
        }
    }

    private final Kelompok kelompok;
    private final String nama;
    private final String alamat;
    private final GrupMenu grup;

    Izin(Kelompok kelompok, String nama) {
        this(kelompok, nama, null, null);
    }

    Izin(Kelompok kelompok, String nama, String alamat, GrupMenu grup) {
        this.kelompok = kelompok;
        this.nama = nama;
        this.alamat = alamat;
        this.grup = grup;
    }

    public Kelompok kelompok() {
        return kelompok;
    }

    public String nama() {
        return nama;
    }

    /** The page of the menu entry; null for a permission without one. */
    public String alamat() {
        return alamat;
    }

    /** Null for a permission without a menu entry. */
    public GrupMenu grup() {
        return grup;
    }
}
