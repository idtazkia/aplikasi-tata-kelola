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
        Map.entry("judul_wajib", "Isi judul."),
        Map.entry("revisi_bukan_keputusan", "Dokumen terkendali diberlakukan dengan keputusan (SK)."),
        Map.entry("revisi_keputusan_batal", "Nomor keputusan itu batal."),
        Map.entry("jenis_naskah_pkey", "Kode jenis naskah sudah ada; kode tidak dipakai ulang."),
        Map.entry("klasifikasi_pkey", "Kode klasifikasi sudah ada; kode tidak dipakai ulang."),
        Map.entry("subjenis_surat_pkey", "Kode subjenis sudah ada; kode tidak dipakai ulang."),
        Map.entry("jenis_dokumen_pkey", "Kode jenis dokumen sudah ada; kode tidak dipakai ulang."),
        Map.entry("penerbit_pkey", "Kode penerbit sudah ada; kode tidak dipakai ulang."),
        Map.entry("izin_penerbit_pkey", "Izin itu sudah ada."),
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
        Map.entry("blokir_sudah_dibuka", "Blokir ini sudah dibuka."),
        // Decrees (Module 4)
        Map.entry("penerbit_wajib", "Pilih penerbit."),
        Map.entry("tentang_wajib", "Isi tentang apa keputusan ini."),
        Map.entry("tempat_wajib", "Isi tempat penetapan."),
        Map.entry("tanggal_berlaku_wajib", "Isi tanggal mulai berlaku."),
        Map.entry("nomor_wajib", "Isi nomor keputusan sebagaimana tercetak."),
        Map.entry("diktum_wajib", "Keputusan belum memiliki diktum."),
        Map.entry("diktum_terlalu_banyak", "Diktum terlalu banyak."),
        Map.entry("pembaca_wajib", "Pilih siapa yang dapat membaca keputusan ini."),
        Map.entry("pembaca_jenis_sah", "Pilih pembaca."),
        Map.entry("pembaca_tidak_dikurangi", "Pembaca keputusan yang sudah diajukan tidak dapat dikurangi."),
        Map.entry("pembaca_unik", "Pembaca itu sudah ada."),
        Map.entry("alasan_pembaca_wajib", "Isi alasan menambah pembaca."),
        Map.entry("keputusan_masih_draf", "Pembaca draf diatur pada halaman draf."),
        Map.entry("keputusan_bukan_draf", "Keputusan ini sudah diajukan; isinya tidak dapat diubah."),
        Map.entry("keputusan_tetap", "Keputusan yang sudah diajukan atau ditetapkan tidak dapat diubah."),
        Map.entry("keputusan_tidak_dihapus", "Keputusan yang sudah diajukan tidak dapat dihapus."),
        Map.entry("keputusan_tidak_ada", "Keputusan tidak ada."),
        Map.entry("keputusan_tanpa_berkas", "Keputusan ini belum ditandatangani."),
        Map.entry("keputusan_bukan_terbitan", "Keputusan pihak luar dicatat, tidak diajukan."),
        Map.entry("keputusan_sudah_berperubahan", "Keputusan ini sudah membawa perubahan."),
        Map.entry("lampiran_tidak_ada", "Lampiran tidak ada."),
        Map.entry("rute_bukan_persetujuan", "Perubahan yang dibawa keputusan harus melalui rute persetujuan."),
        Map.entry("rute_bukan_catat_saja", "Perubahan dari keputusan pihak luar dicatat melalui rute catat saja."),
        Map.entry("tanggal_berlaku_beda", "Tanggal berlaku keputusan dan perubahan yang dibawanya harus sama."),
        Map.entry("relasi_bukan_diri", "Keputusan tidak dapat mengubah atau mencabut dirinya."),
        Map.entry("relasi_ke_keputusan_belum_ditetapkan",
            "Keputusan yang diubah atau dicabut harus sudah ditetapkan dan tidak bertanggal sesudah keputusan ini."),
        Map.entry("relasi_unik", "Relasi itu sudah ada."),
        Map.entry("perubahan_belum_disetujui", "Perubahan yang dibawa keputusan ini belum disetujui pada rute persetujuannya."),
        Map.entry("penerbit_tanpa_kode_tawqi", "Jabatan penerbit belum memiliki kode Tawqi; keputusannya tidak dapat ditandatangani."),
        Map.entry("plh_tidak_menandatangani_keputusan", "Plh tidak menandatangani keputusan."),
        Map.entry("tawqi_tanpa_pemegang", "Tawqi tidak mencatat pemegang jabatan penerbit hari ini."),
        Map.entry("tawqi_pemegang_beda", "Pemegang jabatan di Tawqi berbeda dengan di aplikasi ini."),
        Map.entry("tawqi_belum_aktivasi", "Penanda tangan belum mengaktifkan tanda tangan di Tawqi."),
        Map.entry("tawqi_gagal", "Tawqi tidak dapat diperiksa."),
        Map.entry("tidak_ada_kiriman_gagal", "Tidak ada pengiriman ke Tawqi yang gagal."),
        Map.entry("pengajuan_sudah_dikirim", "Pengajuan ini sudah dikirim."),
        Map.entry("langkah_lewat_tanda_tangan", "Langkah ini diputuskan dengan menandatangani keputusannya di Tawqi."),
        Map.entry("perubahan_belum_siap_ditandatangani", "Perubahan ini belum siap ditandatangani."),
        Map.entry("penandatangan_bukan_pelaksana", "Penanda tangan tidak menjalankan jabatan itu hari ini."),
        Map.entry("arsip_satu_yaml", "Arsip harus memuat tepat satu berkas YAML."),
        Map.entry("arsip_pindaian_tidak_ada", "Pindaian yang disebut tidak ada dalam arsip."),
        Map.entry("arsip_nomor_tidak_cocok", "Nomor tidak cocok dengan arsip register."),
        Map.entry("arsip_rujukan_tidak_ada", "Rujukan dalam arsip tidak ditemukan."),
        Map.entry("arsip_nama_ganda", "Nama berkas muncul dua kali dalam arsip."),
        Map.entry("arsip_bukan_zip", "Berkas bukan arsip zip, atau kosong."),
        Map.entry("arsip_kolom_wajib", "Kolom wajib dalam arsip belum diisi."),
        Map.entry("arsip_tanggal_sah", "Tanggal dalam arsip tidak sah."),
        Map.entry("tautan_bukan_calon", "Pasangan ini bukan calon tautan."),
        Map.entry("badan_peran_terlarang", "Jabatan atau orang ini tidak boleh menjadi ketua atau sekretaris badan tersebut."),
        Map.entry("badan_ketua_wajib", "Badan ini harus memiliki ketua sepanjang masanya."),
        Map.entry("badan_sekretaris_wajib", "Badan ini harus memiliki sekretaris sepanjang masanya."),
        Map.entry("badan_anggota_minimum", "Badan ini beranggota kurang dari jumlah paling sedikit."),
        Map.entry("anggota_di_luar_badan", "Keanggotaan berlaku di luar masa badannya."),
        Map.entry("anggota_satu_cara", "Anggota duduk karena jabatan atau secara pribadi, salah satu."),
        Map.entry("anggota_ketua_tunggal", "Badan sudah memiliki ketua pada tanggal itu."),
        Map.entry("anggota_sekretaris_tunggal", "Badan sudah memiliki sekretaris pada tanggal itu."),
        Map.entry("anggota_jabatan_tunggal", "Jabatan itu sudah menjadi anggota badan pada tanggal itu."),
        Map.entry("anggota_orang_tunggal", "Orang itu sudah menjadi anggota badan pada tanggal itu."),
        Map.entry("anggota_tidak_ada", "Bukan anggota badan pada tanggal itu."),
        Map.entry("penugasan_satu_pembawa", "Fungsi ditugaskan kepada satu unit, jabatan, atau badan."),
        Map.entry("penugasan_tunggal", "Fungsi itu sudah ditugaskan untuk cakupan yang sama pada tanggal itu."),
        Map.entry("penugasan_tidak_ada", "Fungsi itu tidak ditugaskan untuk cakupan itu pada tanggal itu."),
        Map.entry("penugasan_di_luar_cakupan", "Penugasan berlaku di luar masa unit cakupannya."),
        Map.entry("penugasan_di_luar_pembawa", "Penugasan berlaku di luar masa pembawanya."),
        Map.entry("tahap_urutan", "Tahap program studi tidak mengikuti urutan usulan, diajukan, beroperasi atau ditolak, penutupan, ditutup."),
        Map.entry("tahap_tanggal_mundur", "Tahap baru tidak boleh lebih awal dari tahap terakhir."),
        Map.entry("tahap_tanggal_keputusan", "Tahap ini mulai pada tanggal berlaku keputusannya."),
        Map.entry("tahap_dokumen", "Setiap tahap bersandar pada dokumennya: pengajuan, surat penolakan, atau keputusan."),
        Map.entry("tahap_tidak_diubah", "Riwayat tahap tidak diubah atau dihapus."),
        Map.entry("tahap_pengajuan_lain", "Pengajuan itu milik program studi lain."),
        Map.entry("program_tanpa_unit", "Program studi beroperasi atau ditutup harus memiliki unitnya."),
        Map.entry("program_unit_bukan_prodi", "Unit itu bukan program studi."),
        Map.entry("program_unit_tanggal_izin", "Unit program studi didirikan pada tanggal berlaku izinnya."),
        Map.entry("program_unit_belum_bubar", "Unit program studi belum dibubarkan pada tanggal itu."),
        Map.entry("program_unit_unik", "Unit itu sudah menjadi unit program studi lain."),
        Map.entry("program_kode_pddikti_unik", "Kode PDDikti itu sudah dipakai program studi lain."),
        Map.entry("pengajuan_prodi_portal_unik", "Id portal itu sudah dipakai pengajuan lain."),
        Map.entry("akreditasi_bukan_prodi_atau_institusi", "Hanya program studi yang memiliki unit, atau institusi, yang diakreditasi."),
        Map.entry("akreditasi_menggantikan_lain", "Keputusan yang digantikan milik unit lain."),
        Map.entry("akreditasi_menggantikan_unik", "Keputusan itu sudah digantikan keputusan lain."),
        Map.entry("akreditasi_nomor_unik", "Nomor keputusan akreditasi itu sudah dicatat."),
        Map.entry("prodi_masih_bermahasiswa", "Unit program studi dibubarkan setelah mahasiswa terakhir selesai."),
        Map.entry("revisi_sudah_dijawab", "Permintaan revisi ini sudah dijawab."),
        Map.entry("penanggung_tunggal", "Lembaga akreditasi untuk program studi itu sudah tercatat pada tanggal yang sama."),
        Map.entry("kepala_unit_tunggal", "Unit sudah memiliki kepala pada tanggal itu."),
        Map.entry("kepala_unit_di_luar_masa", "Kepala unit hanya ditetapkan selama unit dan jabatannya ada."),
        Map.entry("kepala_unit_jabatan_lain", "Jabatan kepala unit harus berada di unit itu sendiri."),
        Map.entry("bukan_akun_sistem", "Hanya akun sistem yang melakukan ini."),
        Map.entry("bukan_pembawa_kalender", "Kalender akademik disusun oleh pembawa fungsi penyusunan kalender akademik."),
        Map.entry("bukan_pengelola_kewajiban", "Kewajiban dikelola administrator data organisasi atau pembawa fungsi penjaminan mutu institusi."),
        Map.entry("bukti_final_bertanggal", "Bukti final wajib memiliki tanggal finalnya."),
        Map.entry("hari_libur_keterangan_isi", "Keterangan hari libur wajib diisi."),
        Map.entry("tahun_libur_dasar_isi", "Dasar penetapan hari libur wajib diisi."),
        Map.entry("tahun_libur_sah", "Tahun hari libur tidak sah."),
        Map.entry("libur_dasar_wajib", "Dasar penetapan hari libur wajib diisi."),
        Map.entry("libur_tahun_lain", "Tanggal hari libur di luar tahun yang ditetapkan."),
        Map.entry("impor_jabatan_tidak_ada", "Jabatan pada berkas impor tidak ada."),
        Map.entry("impor_unit_tidak_ada", "Unit pada berkas impor tidak ada."),
        Map.entry("impor_jenis_unit_tidak_ada", "Jenis unit pada berkas impor tidak ada."),
        Map.entry("jatuh_tempo_asal_sah", "Asal jatuh tempo tidak dikenal."),
        Map.entry("jatuh_tempo_kegiatan_tidak_cocok", "Kegiatan harus berjenis dan diselenggarakan unit sesuai jatuh temponya."),
        Map.entry("jatuh_tempo_kegiatan_unik", "Kegiatan itu sudah memenuhi jatuh tempo lain."),
        Map.entry("jatuh_tempo_sudah_bertaut", "Jatuh tempo ini sudah ditautkan dengan kegiatan lain."),
        Map.entry("jatuh_tempo_sudah_ditutup", "Jatuh tempo ini sudah ditutup."),
        Map.entry("jatuh_tempo_tutup_beralasan", "Penutupan jatuh tempo wajib disertai alasan."),
        Map.entry("jatuh_tempo_unik", "Jatuh tempo kewajiban itu untuk unit dan periode yang sama sudah ada."),
        Map.entry("jatuh_tempo_periode_wajib", "Periode jatuh tempo wajib diisi."),
        Map.entry("jatuh_tempo_tanggal_wajib", "Tanggal jatuh tempo wajib diisi."),
        Map.entry("kalender_akhir_sebelum_uas", "Semester tidak boleh berakhir sebelum ujian akhir semester."),
        Map.entry("kalender_dua_semester", "Kalender akademik memuat semester ganjil lalu genap."),
        Map.entry("kalender_kuliah_sebelum_semester", "Perkuliahan tidak boleh dimulai sebelum semesternya dimulai."),
        Map.entry("kalender_naskah_unik", "Naskah kalender itu sudah dicatat."),
        Map.entry("kalender_semester_tumpang", "Semester genap dimulai sesudah semester ganjil berakhir."),
        Map.entry("kalender_tahun_sah", "Tahun akademik ditulis seperti 2027/2028."),
        Map.entry("kalender_tanggal_sah", "Tanggal kalender akademik tidak sah."),
        Map.entry("kalender_tanggal_wajib", "Semua tanggal kalender akademik wajib diisi."),
        Map.entry("kalender_tanggal_tanda_tangan", "Tanggal kalender ditandatangani wajib diisi."),
        Map.entry("kalender_ujian_urut", "Ujian tengah semester sesudah perkuliahan dimulai dan sebelum ujian akhir semester."),
        Map.entry("tanggal_kalender_acuan_sah", "Acuan tanggal kalender tidak dikenal."),
        Map.entry("tanggal_kalender_semester_sah", "Semester harus ganjil atau genap."),
        Map.entry("kewajiban_acuan_sah", "Acuan kalender akademik tidak dikenal."),
        Map.entry("kewajiban_berlaku_sah", "Masa berlaku kewajiban tidak sah."),
        Map.entry("kewajiban_berputar", "Kewajiban tidak boleh saling menunggu."),
        Map.entry("kewajiban_bulan_interval_sah", "Selang bulan harus lebih dari nol."),
        Map.entry("kewajiban_cakupan_satu", "Kewajiban berlaku untuk satu unit atau untuk setiap unit satu jenis, salah satu."),
        Map.entry("kewajiban_geser", "Jadwal menurut kalender akademik atau sesudah kewajiban lain wajib menyebut jumlah harinya."),
        Map.entry("kewajiban_hari_bulan", "Tanggal jatuh tempo harus ada di setiap periode: bulan 1 sampai 12 untuk tahunan, hari paling lambat 28 untuk semesteran, triwulanan, dan bulanan."),
        Map.entry("kewajiban_hari_ingat_sah", "Jumlah hari pengingat tidak boleh negatif."),
        Map.entry("kewajiban_hari_ingat_wajib", "Berapa hari sebelum jatuh tempo pemilik diingatkan wajib diisi."),
        Map.entry("kewajiban_hari_sebelum_sah", "Jumlah hari pendaftaran kegiatan tidak boleh negatif."),
        Map.entry("kewajiban_hari_sebelum_wajib", "Berapa hari sebelum jatuh tempo kegiatannya didaftarkan wajib diisi."),
        Map.entry("kewajiban_dijadwalkan_sejak_wajib", "Tanggal mulai dijadwalkan wajib diisi."),
        Map.entry("kewajiban_jadwal_akademik", "Jadwal menurut kalender akademik wajib menyebut acuannya."),
        Map.entry("kewajiban_jadwal_interval", "Jadwal berselang wajib menyebut selang bulan dan jatuh tempo pertamanya."),
        Map.entry("kewajiban_jadwal_kalender", "Jadwal kalender wajib menyebut periode, bulan, dan harinya."),
        Map.entry("kewajiban_jadwal_sah", "Jenis jadwal harus kalender, akademik, interval, atau sesudah."),
        Map.entry("kewajiban_jadwal_sesudah", "Jadwal sesudah kewajiban lain wajib menyebut kewajiban itu dan apakah dihitung dalam hari kerja."),
        Map.entry("kewajiban_jenis_kegiatan_tidak_ada", "Jenis kegiatan pemenuhnya tidak ada."),
        Map.entry("kewajiban_judul_isi", "Judul kewajiban wajib diisi."),
        Map.entry("kewajiban_kode_ada", "Kode kewajiban sudah dipakai."),
        Map.entry("kewajiban_kode_sah", "Kode kewajiban hanya huruf kecil, angka, dan garis bawah."),
        Map.entry("kewajiban_kode_tetap", "Kode kewajiban tidak berubah antarversi."),
        Map.entry("kewajiban_kode_wajib", "Kode kewajiban wajib diisi."),
        Map.entry("kewajiban_moda_sah", "Moda kegiatan harus luring, daring, atau hibrida."),
        Map.entry("kewajiban_mulai_wajib", "Tanggal mulai berlaku wajib diisi."),
        Map.entry("kewajiban_pemilik_sah", "Pemilik kewajiban harus jabatan, fungsi, atau kepala unit."),
        Map.entry("kewajiban_pemilik_satu", "Pemilik kewajiban satu saja: jabatan, fungsi, atau kepala unit."),
        Map.entry("kewajiban_periode_sah", "Periode harus tahun, semester, kuartal, atau bulan."),
        Map.entry("kewajiban_sebelum_tidak_ada", "Kewajiban yang ditunggu tidak ada."),
        Map.entry("kewajiban_sesudah_maju", "Kewajiban sesudah kewajiban lain jatuh tempo sedikitnya satu hari sesudahnya."),
        Map.entry("kewajiban_sumber_isi", "Sumber kewajiban (dokumen dan butirnya) wajib diisi."),
        Map.entry("kewajiban_tempat_isi", "Tempat kegiatan yang didaftarkan wajib diisi."),
        Map.entry("kewajiban_tidak_berlaku", "Kewajiban itu tidak berlaku pada tanggal tersebut."),
        Map.entry("kewajiban_tutup_beralasan", "Penutupan kewajiban wajib disertai alasan."),
        Map.entry("kewajiban_tutup_tanggal", "Tanggal penutupan wajib diisi."),
        Map.entry("kewajiban_ubah_sesudah_mulai", "Perubahan berlaku sesudah versi yang berlaku dimulai."),
        Map.entry("kewajiban_versi_sesudah", "Kewajiban itu sudah memiliki versi sesudah tanggal tersebut."),
        Map.entry("kewajiban_versi_tunggal", "Masa berlaku versi kewajiban yang sama tidak boleh tumpang tindih."),
        Map.entry("pemberitahuan_jatuh_tempo_jenis_sah", "Jenis pemberitahuan jatuh tempo tidak dikenal."),
        Map.entry("bukan_perekam_unit", "Anda tidak berhak mencatat kegiatan unit ini."),
        Map.entry("bukan_admin_organisasi", "Hanya administrator data organisasi yang boleh melakukan ini."),
        Map.entry("bukan_admin_sistem", "Hanya administrator sistem yang boleh melakukan ini."),
        Map.entry("bukan_pemilik_tindak_lanjut", "Tindak lanjut ditutup atau dibuka kembali oleh yang menjalankan jabatan pemiliknya atau administrator."),
        Map.entry("arsip_hanya_admin", "Kegiatan arsip dicatat administrator data organisasi."),
        Map.entry("kegiatan_lengkap", "Data kegiatan belum lengkap."),
        Map.entry("kegiatan_asal_sah", "Asal kegiatan tidak dikenal."),
        Map.entry("kegiatan_judul_isi", "Judul kegiatan wajib diisi."),
        Map.entry("kegiatan_tempat_isi", "Tempat kegiatan wajib diisi."),
        Map.entry("kegiatan_moda_sah", "Moda kegiatan harus luring, daring, atau hibrida."),
        Map.entry("kegiatan_tanggal_urut", "Tanggal selesai tidak boleh sebelum tanggal mulai."),
        Map.entry("kegiatan_terlambat_beralasan", "Kegiatan yang didaftarkan sesudah dimulai wajib disertai alasan keterlambatan."),
        Map.entry("kegiatan_rekonstruksi_arsip", "Hanya kegiatan arsip yang dapat ditandai sebagai rekonstruksi."),
        Map.entry("kegiatan_batal_lengkap", "Pembatalan wajib disertai alasan."),
        Map.entry("kegiatan_sudah_batal", "Kegiatan ini sudah dibatalkan."),
        Map.entry("kegiatan_sudah_mulai", "Kegiatan yang sudah dimulai hanya dikoreksi dengan alasan."),
        Map.entry("kegiatan_belum_mulai", "Kegiatan yang belum dimulai diubah langsung, tanpa koreksi."),
        Map.entry("kegiatan_jenis_berbukti", "Jenis kegiatan yang sudah memiliki bukti diubah lewat koreksi."),
        Map.entry("kegiatan_tidak_ada", "Kegiatan tidak ada."),
        Map.entry("jenis_kegiatan_tidak_berlaku", "Jenis kegiatan tidak berlaku pada tanggal mulai kegiatan."),
        Map.entry("koreksi_alasan_wajib", "Alasan koreksi wajib diisi."),
        Map.entry("koreksi_kegiatan_alasan_isi", "Alasan koreksi wajib diisi."),
        Map.entry("koreksi_kolom_tidak_dikenal", "Hanya unit, jenis, tanggal mulai, dan tanggal selesai yang dikoreksi."),
        Map.entry("koreksi_kegiatan_kolom_sah", "Hanya unit, jenis, tanggal mulai, dan tanggal selesai yang dikoreksi."),
        Map.entry("batal_alasan_wajib", "Alasan pembatalan wajib diisi."),
        Map.entry("dasar_kegiatan_keterangan_isi", "Keterangan dasar kegiatan wajib diisi."),
        Map.entry("dasar_kegiatan_jenis_luar_sah", "Jenis dasar dari luar tidak dikenal."),
        Map.entry("dasar_kegiatan_jenis_sah", "Jenis dasar tidak dikenal."),
        Map.entry("dasar_kegiatan_eksternal", "Dasar dari luar wajib menyebut jenisnya."),
        Map.entry("berkas_kosong", "Pilih berkas yang dilampirkan."),
        Map.entry("berkas_jenis_ditolak", "Jenis berkas ini tidak diterima sebagai bukti."),
        Map.entry("jenis_artefak_tidak_ada", "Jenis artefak tidak ada."),
        Map.entry("bukti_bukan_draf", "Hanya berkas berstatus draf yang ditandai final."),
        Map.entry("bukti_sumber_tidak_dikenal", "Sumber bukti tidak dikenal."),
        Map.entry("bukti_menggantikan_unik", "Bukti itu sudah digantikan bukti lain."),
        Map.entry("bukti_bukan_diri", "Bukti tidak dapat menggantikan dirinya sendiri."),
        Map.entry("bukti_naskah_unik", "Naskah ini sudah menjadi bukti."),
        Map.entry("bukti_status_sah", "Status bukti tidak dikenal."),
        Map.entry("bukti_sumber_sah", "Sumber bukti tidak dikenal."),
        Map.entry("bukti_sumber_berkas", "Bukti berkas wajib memuat berkasnya dan tidak merujuk catatan lain."),
        Map.entry("bukti_sumber_nomor", "Bukti nomor wajib merujuk satu nomor register."),
        Map.entry("bukti_sumber_keputusan", "Bukti keputusan wajib merujuk satu keputusan."),
        Map.entry("bukti_sumber_agenda", "Bukti agenda wajib merujuk satu naskah masuk."),
        Map.entry("bukti_sumber_naskah", "Bukti naskah wajib merujuk satu naskah kegiatan."),
        Map.entry("bukti_berkas_sha", "Hash SHA-256 berkas bukti tidak sah."),
        Map.entry("bukti_dicabut_naskah", "Hanya bukti dari naskah yang dicabut lewat pencabutan naskahnya."),
        Map.entry("tindak_lanjut_lengkap", "Pemilik dan tenggat tindak lanjut wajib diisi."),
        Map.entry("tindak_lanjut_uraian_wajib", "Uraian tindak lanjut wajib diisi."),
        Map.entry("tindak_lanjut_uraian_isi", "Uraian tindak lanjut wajib diisi."),
        Map.entry("tindak_lanjut_catatan_wajib", "Catatan penutupan wajib diisi."),
        Map.entry("tindak_lanjut_rujukan_wajib", "Sebutkan kegiatan, keputusan, atau revisi dokumen yang menjalankan tindak lanjut ini."),
        Map.entry("tindak_lanjut_alasan_buka", "Alasan membuka kembali wajib diisi."),
        Map.entry("tindak_lanjut_sudah_selesai", "Tindak lanjut ini sudah ditutup."),
        Map.entry("tindak_lanjut_masih_terbuka", "Tindak lanjut ini masih terbuka."),
        Map.entry("tindak_lanjut_tutup_lengkap", "Tindak lanjut yang ditutup wajib memuat waktu, catatan, dan rujukannya."),
        Map.entry("tindak_lanjut_status_sah", "Status tindak lanjut tidak dikenal."),
        Map.entry("riwayat_tl_catatan_isi", "Catatan riwayat tindak lanjut wajib diisi."),
        Map.entry("riwayat_tl_aksi_sah", "Aksi riwayat tindak lanjut tidak dikenal."),
        Map.entry("rujukan_tidak_dikenal", "Rujukan tidak dikenal. Bentuknya jenis:id, misalnya kegiatan:<id> atau keputusan:<id>."),
        Map.entry("perekam_alasan_wajib", "Alasan pemberian wajib diisi."),
        Map.entry("perekam_alasan_isi", "Alasan pemberian wajib diisi."),
        Map.entry("perekam_alasan_cabut_wajib", "Alasan pencabutan wajib diisi."),
        Map.entry("perekam_dicabut_lengkap", "Pencabutan wajib memuat waktu, pelaku, dan alasannya."),
        Map.entry("perekam_tidak_aktif", "Hak perekam ini tidak aktif."),
        Map.entry("perekam_unik", "Pegawai ini sudah menjadi perekam unit itu."),
        Map.entry("kode_pernah_dipakai", "Kode ini sudah pernah dipakai dan tidak dipakai ulang."),
        Map.entry("impor_medan_wajib", "Berkas impor tidak lengkap."),
        Map.entry("jenis_artefak_kode_sah", "Kode jenis artefak hanya huruf kecil, angka, dan garis bawah."),
        Map.entry("jenis_kegiatan_kode_sah", "Kode jenis kegiatan hanya huruf kecil, angka, dan garis bawah."),
        Map.entry("jenis_artefak_berkas_sah", "Berkas artefak harus dokumen, foto, atau rekaman."),
        Map.entry("jenis_artefak_naskah_sah", "Templat naskah tidak dikenal."),
        Map.entry("jenis_artefak_naskah_dokumen", "Hanya artefak dokumen yang disusun dari templat."),
        Map.entry("jenis_artefak_subjenis_bernomor", "Subjenis hanya untuk artefak bernomor jenis surat."),
        Map.entry("jenis_artefak_berlaku_sah", "Masa berlaku jenis artefak tidak sah."),
        Map.entry("jenis_kegiatan_berlaku_sah", "Masa berlaku jenis kegiatan tidak sah."),
        Map.entry("jenis_kegiatan_hari_positif", "Batas lengkap tidak boleh negatif."),
        Map.entry("artefak_jenis_berlaku_sah", "Masa berlaku susunan artefak tidak sah."),
        Map.entry("artefak_jenis_tumpang_tindih", "Artefak ini sudah ada pada susunan jenis kegiatan itu pada tanggal yang sama."),
        Map.entry("artefak_tanpa_templat", "Artefak ini tidak disusun di aplikasi; unggah berkasnya."),
        Map.entry("naskah_tidak_ada", "Naskah tidak ada."),
        Map.entry("naskah_bukan_draf", "Naskah ini sudah diajukan; isinya tidak dapat diubah."),
        Map.entry("naskah_jenis_tetap", "Jenis naskah tidak dapat diubah; susun naskah baru."),
        Map.entry("naskah_isi_wajib", "Isian naskah belum lengkap."),
        Map.entry("naskah_orang_tidak_dikenal", "Naskah memuat orang yang tidak dikenal sebagai pegawai."),
        Map.entry("naskah_bernomor_lengkap", "Naskah bernomor wajib memilih penerbit dan klasifikasi."),
        Map.entry("naskah_tanpa_penanda", "Pilih jabatan penanda tangan naskah ini."),
        Map.entry("naskah_tanpa_berkas", "Naskah ini belum memiliki berkas."),
        Map.entry("naskah_belum_ditandatangani", "Hanya naskah yang sudah ditandatangani yang dicabut."),
        Map.entry("naskah_menunggu_tidak_ditarik", "Naskah yang sudah diterima Tawqi tidak dapat ditarik; naskah berakhir dengan tanda tangan atau penolakan."),
        Map.entry("naskah_kegiatan_status_sah", "Status naskah tidak dikenal."),
        Map.entry("naskah_kegiatan_nomor_unik", "Nomor ini sudah dipakai naskah lain."),
        Map.entry("naskah_kegiatan_diajukan_lengkap", "Naskah yang diajukan wajib memuat tanggal dan berkas drafnya."),
        Map.entry("naskah_kegiatan_tertanda_berberkas", "Naskah yang ditandatangani wajib memuat berkas bertanda tangan."),
        Map.entry("naskah_kegiatan_cabut_beralasan", "Pencabutan naskah wajib disertai alasan."),
        Map.entry("cabut_alasan_wajib", "Alasan pencabutan wajib diisi."),
        Map.entry("penanda_naskah_jabatan_unik", "Satu jabatan hanya sekali menjadi penanda tangan naskah yang sama."),
        Map.entry("penanda_naskah_urutan_positif", "Urutan penanda tangan dimulai dari 1."),
        Map.entry("penanda_pengajuan_kode_unik", "Satu jabatan hanya sekali menjadi penanda tangan pengajuan yang sama."),
        Map.entry("penanda_pengajuan_urutan_positif", "Urutan penanda tangan dimulai dari 1."),
        Map.entry("pengajuan_pemilik_tunggal", "Pengajuan ke Tawqi milik tepat satu keputusan atau naskah."),
        Map.entry("pengajuan_naskah_putaran_unik", "Putaran pengajuan naskah ini sudah ada."),
        Map.entry("plh_tidak_menandatangani", "Plh tidak menandatangani naskah kegiatan; tunggu pejabat definitif kembali atau pilih penanda tangan lain."),
        Map.entry("peringatan_kegiatan_unik", "Peringatan ini sudah dikirim."),
        Map.entry("peringatan_tl_unik", "Peringatan ini sudah dikirim."),
        Map.entry("peringatan_sasaran", "Peringatan merujuk tepat satu kegiatan atau tindak lanjut."),
        Map.entry("peringatan_jenis_sah", "Jenis peringatan tidak dikenal."),
        Map.entry("token_nama_wajib", "Nama token wajib diisi."),
        Map.entry("token_api_nama_isi", "Nama token wajib diisi."),
        Map.entry("token_api_nama_unik", "Anda sudah memiliki token dengan nama ini."),
        Map.entry("token_api_hash_unik", "Token bentrok; buat ulang."),
        Map.entry("token_berakhir_sah", "Tanggal berakhir token wajib diisi, sesudah hari ini, dan tidak melewati batas."),
        Map.entry("token_tanpa_orang", "Token API hanya dibuat oleh pegawai, untuk dirinya sendiri."),
        Map.entry("token_tidak_aktif", "Token ini tidak ada atau sudah dicabut."));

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
