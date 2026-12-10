package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.TanggalBerpresisi;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Turns a refusal into a sentence for the user: what the rule means, then the database's message
 * with every id replaced by the name it had on the change's date. A rule without a description
 * here is shown by its name, so a missing description is visible rather than hidden.
 */
@Component
public class PenjelasPenolakan {

    private static final Pattern UUID_TEKS =
        Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private static final Map<String, String> ATURAN = Map.ofEntries(
        Map.entry("unit_akar_tunggal", "Hanya boleh ada satu unit puncak (yayasan) pada satu waktu."),
        Map.entry("unit_akar_berinduk", "Unit puncak tidak boleh berinduk."),
        Map.entry("unit_induk_jenis", "Jenis unit ini tidak boleh berada di bawah jenis unit induknya."),
        Map.entry("unit_induk_siklus", "Struktur unit tidak boleh melingkar."),
        Map.entry("unit_induk_di_luar_masa", "Unit hanya dapat berinduk selama unit itu ada."),
        Map.entry("unit_anak_di_luar_masa", "Unit tidak dapat dibubarkan selama masih memiliki unit di bawahnya."),
        Map.entry("unit_induk_menutup_unit", "Unit selain unit puncak harus berinduk sepanjang masanya."),
        Map.entry("unit_nama_di_luar_unit", "Nama unit hanya berlaku selama unit itu ada."),
        Map.entry("unit_nama_menutup_unit", "Unit harus bernama sepanjang masanya."),
        Map.entry("unit_nama_kode_unik", "Kode unit sudah dipakai unit lain pada tanggal yang sama."),
        Map.entry("jabatan_nama_kode_unik", "Kode jabatan sudah dipakai jabatan lain pada tanggal yang sama."),
        Map.entry("jabatan_unit_di_luar_unit", "Jabatan masih berada di unit yang dibubarkan atau belum ada. Pindahkan atau hapus jabatannya lebih dahulu."),
        Map.entry("jabatan_unit_menutup_jabatan", "Jabatan harus berada di sebuah unit sepanjang masanya."),
        Map.entry("garis_lapor_siklus", "Garis lapor tidak boleh melingkar."),
        Map.entry("garis_lapor_di_luar_masa", "Garis lapor hanya berlaku selama kedua jabatan ada."),
        Map.entry("pemegang_di_luar_jabatan", "Jabatan masih memiliki pemegang. Akhiri masa pemegangnya lebih dahulu."),
        Map.entry("pemegang_definitif_tunggal", "Jabatan sudah dipegang pejabat definitif atau Plt pada tanggal itu."),
        Map.entry("pemegang_plh_tunggal", "Jabatan sudah memiliki Plh pada tanggal itu."),
        Map.entry("pemegang_tawqi_bukan_pegawai", "Jabatan penanda tangan hanya dapat dipegang pegawai."),
        Map.entry("plh_tanpa_ketidakhadiran", "Plh hanya berlaku selama pemegang jabatan berhalangan. Catat ketidakhadirannya lebih dahulu."),
        Map.entry("ketidakhadiran_di_luar_pemegang", "Ketidakhadiran hanya dapat dicatat selama orang itu memegang jabatannya."),
        Map.entry("item_tanpa_pemegang", "Orang itu tidak memegang jabatan tersebut pada tanggal berlaku."),
        Map.entry("orang_pegawai_nip", "Pegawai wajib memiliki NIP."),
        Map.entry("orang_eksternal_tanpa_nip", "Pihak luar tidak memiliki NIP atau NIDN."),
        Map.entry("orang_email_unik", "Surel sudah dipakai orang lain."),
        Map.entry("orang_email_huruf_kecil", "Surel ditulis dengan huruf kecil."),
        Map.entry("orang_nip_unik", "NIP sudah dipakai orang lain."),
        Map.entry("orang_nidn_unik", "NIDN sudah dipakai orang lain."),
        Map.entry("orang_nidn_format", "NIDN terdiri atas 10 angka."),
        Map.entry("jabatan_kode_tawqi_unik", "Kode Tawqi sudah dipakai jabatan lain."),
        Map.entry("perubahan_keterangan_dasar_isi", "Keterangan dasar perubahan wajib diisi."),
        Map.entry("perubahan_bukan_draf", "Perubahan ini bukan draf lagi."),
        Map.entry("koreksi_alasan_isi", "Alasan koreksi wajib diisi."),
        Map.entry("koreksi_kolom_tidak_sah", "Data ini tidak dapat dikoreksi; perubahan menurut waktu dilakukan melalui perubahan organisasi."),
        Map.entry("jenis_unit_tidak_ada", "Jenis unit tidak ada."),
        Map.entry("jenis_unit_kode_unik", "Kode jenis unit sudah ada."),
        Map.entry("impor_hanya_ke_data_kosong", "Impor sejarah hanya untuk aplikasi yang belum memiliki perubahan organisasi."),
        Map.entry("pemegang_jabatan_orang_id_fkey", "Orang ini memiliki riwayat jabatan dan tidak dapat dihapus. Akhiri masa jabatannya."),
        Map.entry("unit_jenis_unit_id_fkey", "Jenis unit ini dipakai unit dan tidak dapat dihapus."),
        // Access module (design, section 4).
        Map.entry("rute_tidak_ada", "Belum ada rute persetujuan untuk salah satu jenis butir. Tetapkan rutenya lebih dahulu melalui perubahan dengan butir Tetapkan rute persetujuan."),
        Map.entry("rute_tanpa_persetujuan", "Hanya perubahan pada rute persetujuan yang diajukan."),
        Map.entry("perubahan_kosong", "Perubahan tanpa butir tidak dapat diajukan."),
        Map.entry("perlu_persetujuan", "Perubahan pada rute persetujuan diberlakukan oleh putusan terakhir, bukan langsung."),
        Map.entry("catat_saja_bukan_yayasan", "Rute catat saja hanya untuk fakta yayasan: unit yayasan, jabatannya, pemegangnya, dan orang yang dicatat untuknya."),
        Map.entry("perubahan_tidak_dalam_persetujuan", "Perubahan ini tidak sedang dalam persetujuan."),
        Map.entry("bukan_giliran", "Langkah yang menunggu bukan untuk jabatan yang dijalankan hari ini."),
        Map.entry("pengaju_tidak_memutuskan", "Pengaju tidak dapat memutuskan langkah persetujuan perubahannya sendiri."),
        Map.entry("hanya_pengaju_menarik", "Hanya pengaju yang dapat menarik pengajuan."),
        Map.entry("catatan_wajib", "Isi catatan untuk mengembalikan atau menolak perubahan."),
        Map.entry("rujukan_wajib", "Isi rujukan dokumen: notulen rapat Senat, atau dokumen putusan yang dicatat atas nama pemegang jabatan."),
        Map.entry("jabatan_tanpa_pelaksana", "Tidak ada yang menjalankan jabatan pada langkah berikutnya hari ini, sehingga perubahan belum dapat diajukan."),
        Map.entry("jabatan_tidak_berlaku", "Jabatan pada rute persetujuan tidak berlaku pada tanggal tersebut."),
        Map.entry("rute_jenis_item_tidak_dikenal", "Jenis butir pada rute tidak dikenal."),
        Map.entry("rute_persetujuan_tumpang_tindih", "Rute untuk jenis butir dan jabatan yang sama sudah ada pada tanggal ini."),
        Map.entry("langkah_keputusan_sah", "Keputusan langkah tidak dikenal."),
        Map.entry("register_dikelola_silincah", "Register ini masih dikelola SILINCAH: nomornya dicatat, tidak dialokasikan di sini."),
        Map.entry("register_dikelola_aplikasi", "Register ini dikelola aplikasi ini: nomornya dialokasikan, tidak dicatat."),
        Map.entry("pengelola_tidak_ditetapkan", "Pengelola register ini belum ditetapkan."),
        Map.entry("register_tidak_ada", "Register untuk tahun itu tidak ada."),
        Map.entry("tanggal_masa_depan", "Nomor diberikan pada hari penandatanganan, tidak untuk tanggal yang belum tiba."),
        Map.entry("tanggal_mundur", "Tanggal naskah tidak boleh lebih awal dari nomor terakhir register yang sama; gunakan nomor sisipan bila perlu."),
        Map.entry("penerbit_tanpa_pelaksana", "Tidak ada yang menjalankan jabatan penerbit pada tanggal itu."),
        Map.entry("penerbit_tidak_berwenang", "Penerbit ini tidak berwenang menerbitkan jenis naskah tersebut."),
        Map.entry("kode_tidak_dikenal", "Kode tidak dikenal."),
        Map.entry("kode_tidak_berlaku", "Kode tidak berlaku pada tanggal itu."),
        Map.entry("kode_wajib", "Isian wajib belum diisi."),
        Map.entry("kode_tidak_terbuka", "Kode tidak ada atau sudah ditutup."),
        Map.entry("subjenis_hanya_surat", "Subjenis hanya untuk surat dinas."),
        Map.entry("subjenis_wajib", "Pilih subjenis surat dinas."),
        Map.entry("perihal_wajib", "Isi perihal naskah."),
        Map.entry("tanggal_wajib", "Isi tanggal."),
        Map.entry("urut_wajib", "Isi nomor urut."),
        Map.entry("sisipan_tanpa_alasan", "Nomor sisipan wajib disertai alasan."),
        Map.entry("sisipan_tanpa_pengganti", "Belum ada nomor sesudahnya; gunakan nomor biasa."),
        Map.entry("sisipan_di_luar_tanggal", "Tanggal nomor sisipan harus di antara tanggal kedua nomor yang mengapitnya."),
        Map.entry("sisipan_setelah_sisipan", "Nomor sisipan diberikan sesudah nomor biasa."),
        Map.entry("sisipan_habis", "Huruf sisipan sudah habis."),
        Map.entry("nomor_unik", "Nomor ini sudah ada di register."),
        Map.entry("nomor_tetap", "Isi nomor yang sudah diberikan tidak dapat diubah."),
        Map.entry("nomor_status_final", "Nomor ini sudah ditetapkan atau dibatalkan."),
        Map.entry("nomor_berkas_tetap", "Berkas nomor ini sudah tersimpan."),
        Map.entry("nomor_tidak_dihapus", "Nomor tidak dapat dihapus; batalkan dengan alasan."),
        Map.entry("nomor_tidak_ada", "Nomor tidak ada di register."),
        Map.entry("nomor_tanpa_berkas", "Nomor ini belum memiliki berkas."),
        Map.entry("alasan_batal_wajib", "Isi alasan pembatalan."),
        Map.entry("berkas_bukan_pdf", "Berkas harus PDF."),
        Map.entry("jabatan_tidak_ada", "Jabatan dengan kode itu tidak ada pada tanggal tersebut."),
        Map.entry("arsip_sudah_diimpor", "Arsip nomor lama sudah diimpor."),
        Map.entry("impor_nomor_celah", "Nomor dalam berkas impor tidak berurutan."),
        Map.entry("impor_tahun_beda", "Tanggal nomor di luar tahun registernya."),
        Map.entry("impor_sisipan_tanpa_dasar", "Nomor sisipan sesudah nomor yang belum ada."),
        Map.entry("impor_status_sah", "Status nomor impor hanya dicadangkan atau batal."),
        Map.entry("pengirim_wajib", "Isi pengirim naskah."),
        Map.entry("judul_wajib", "Isi judul dokumen."),
        Map.entry("revisi_bukan_keputusan", "Dokumen terkendali diberlakukan dengan keputusan (SK)."),
        Map.entry("revisi_keputusan_batal", "Nomor keputusan itu batal."),
        Map.entry("jenis_naskah_pkey", "Kode jenis naskah sudah ada; kode tidak dipakai ulang."),
        Map.entry("klasifikasi_pkey", "Kode klasifikasi sudah ada; kode tidak dipakai ulang."),
        Map.entry("subjenis_surat_pkey", "Kode subjenis sudah ada; kode tidak dipakai ulang."),
        Map.entry("jenis_dokumen_pkey", "Kode jenis dokumen sudah ada; kode tidak dipakai ulang."),
        Map.entry("penerbit_pkey", "Kode penerbit sudah ada; kode tidak dipakai ulang."),
        Map.entry("izin_penerbit_pkey", "Izin itu sudah ada."),
        Map.entry("pengelola_register_tumpang_tindih", "Pengelola register itu bertumpang tindih dengan yang sudah ada."),
        Map.entry("akun_orang_id_fkey", "Orang ini pernah masuk ke aplikasi, jadi datanya bukan salah input dan tidak dapat dihapus."),
        Map.entry("pelaku_tidak_diketahui", "Penulisan ditolak karena pelakunya tidak diketahui."),
        Map.entry("jejak_tidak_diubah", "Jejak audit tidak dapat diubah atau dihapus."),
        Map.entry("peran_aktif_tunggal", "Orang ini sudah memegang peran tersebut."),
        Map.entry("peran_alasan_isi", "Alasan pemberian peran wajib diisi."),
        Map.entry("peran_dicabut_lengkap", "Alasan pencabutan peran wajib diisi."),
        Map.entry("peran_sah", "Peran tidak dikenal."),
        Map.entry("peran_bukan_pegawai", "Peran hanya dapat diberikan kepada pegawai."),
        Map.entry("peran_sudah_dicabut", "Peran ini sudah dicabut."),
        Map.entry("blokir_aktif_tunggal", "Orang ini sudah diblokir."),
        Map.entry("blokir_alasan_isi", "Alasan pemblokiran wajib diisi."),
        Map.entry("blokir_dibuka_lengkap", "Alasan membuka blokir wajib diisi."),
        Map.entry("blokir_bukan_pegawai", "Hanya pegawai yang dapat diblokir."),
        Map.entry("blokir_sudah_dibuka", "Blokir ini sudah dibuka."));

    private final KueriOrganisasi kueri;

    PenjelasPenolakan(KueriOrganisasi kueri) {
        this.kueri = kueri;
    }

    public String jelaskan(PerubahanDitolak e, LocalDate tanggal) {
        String aturan = ATURAN.getOrDefault(e.getAturan(), "Ditolak oleh aturan " + e.getAturan() + ".");
        if (e.isPesanSendiri()) {
            String rincian = denganNama(e.getMessage(), tanggal);
            // A detail that only repeats the rule adds nothing.
            return rincian.equals(aturan) ? aturan : aturan + " Rincian: " + rincian;
        }
        String bentrok = bentrok(e, tanggal);
        return bentrok == null ? aturan : aturan + " " + bentrok;
    }

    /**
     * For an exclusion constraint, the existing row it conflicts with, from PostgreSQL's detail:
     * "... conflicts with existing key (jabatan_id, berlaku)=(&lt;id&gt;, [2025-04-01,2030-04-01))."
     * A holding is described by its holder and term; anything else by the name of its owner and
     * the period. Null when the detail names no existing row.
     */
    private String bentrok(PerubahanDitolak e, LocalDate tanggal) {
        if (e.getRincian() == null) {
            return null;
        }
        Matcher m = KUNCI_ADA.matcher(e.getRincian());
        if (!m.find()) {
            return null;
        }
        Matcher id = UUID_TEKS.matcher(m.group(1));
        Matcher masa = MASA.matcher(m.group(1));
        if (!id.find() || !masa.find()) {
            return null;
        }
        UUID pemilik = UUID.fromString(id.group());
        String periode = periode(masa.group(1), masa.group(2));
        if (e.getAturan().startsWith("pemegang_")) {
            return kueri.pemegangDalamMasa(pemilik, masa.group(0))
                .map(p -> "Bentrok dengan %s (%s), %s.".formatted(p.namaLengkap(), p.status(), periode))
                .orElse(null);
        }
        return "Bentrok dengan %s, %s.".formatted(
            kueri.namaPada(pemilik, tanggal).orElse(pemilik.toString()), periode);
    }

    private static final Pattern KUNCI_ADA = Pattern.compile("existing key \\([^)]*\\)=\\((.*)\\)\\.?$");
    private static final Pattern MASA = Pattern.compile("\\[(\\d{4}-\\d{2}-\\d{2})?,(\\d{4}-\\d{2}-\\d{2})?\\)");

    /** A half-open period as people read it: first day to last day, inclusive. */
    private static String periode(String mulai, String akhir) {
        String dari = mulai == null ? "sejak awal" : TanggalBerpresisi.format(LocalDate.parse(mulai), "hari");
        String sampai = akhir == null ? "tanpa batas akhir"
            : "sampai " + TanggalBerpresisi.format(LocalDate.parse(akhir).minusDays(1), "hari");
        return dari + " " + sampai;
    }

    /** Replaces each id in a text by the name it had on the date, or the day before (for things ended on it). */
    String denganNama(String teks, LocalDate tanggal) {
        Matcher m = UUID_TEKS.matcher(teks);
        StringBuilder hasil = new StringBuilder();
        while (m.find()) {
            UUID id = UUID.fromString(m.group());
            String nama = kueri.namaPada(id, tanggal).or(() -> kueri.namaPada(id, tanggal.minusDays(1)))
                .orElse(m.group());
            m.appendReplacement(hasil, Matcher.quoteReplacement(nama));
        }
        m.appendTail(hasil);
        return hasil.toString();
    }
}
