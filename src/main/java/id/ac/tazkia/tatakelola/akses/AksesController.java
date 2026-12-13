package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The system administrator's pages: roles and blocks per employee, and the audit trail. */
@Controller
@RequestMapping("/akses")
class AksesController {

    static final Map<String, String> NAMA_AKSI = Map.<String, String>ofEntries(
        Map.entry("masuk", "Masuk"),
        Map.entry("masuk_ditolak", "Masuk ditolak"),
        Map.entry("keluar", "Keluar"),
        Map.entry("sesi_diakhiri", "Sesi diakhiri"),
        Map.entry("beri_peran", "Memberi peran"),
        Map.entry("cabut_peran", "Mencabut peran"),
        Map.entry("blokir", "Memblokir"),
        Map.entry("buka_blokir", "Membuka blokir"),
        Map.entry("berlakukan", "Memberlakukan perubahan"),
        Map.entry("tarik", "Menarik draf"),
        Map.entry("impor", "Mengimpor sejarah"),
        Map.entry("koreksi", "Mengoreksi"),
        Map.entry("hapus_orang", "Menghapus orang"),
        Map.entry("hapus_jenis_unit", "Menghapus jenis unit"),
        Map.entry("lihat_data_pribadi", "Melihat data pribadi"),
        Map.entry("ajukan", "Mengajukan perubahan"),
        Map.entry("setujui", "Menyetujui"),
        Map.entry("kembalikan", "Mengembalikan"),
        Map.entry("tolak", "Menolak"),
        Map.entry("alokasi_nomor", "Mengalokasikan nomor"),
        Map.entry("lampirkan_berkas", "Melampirkan berkas"),
        Map.entry("batalkan_nomor", "Membatalkan nomor"),
        Map.entry("impor_register", "Mengimpor register"),
        Map.entry("ubah_kode_register", "Mengubah kode register"),
        Map.entry("catat_naskah_masuk", "Mencatat naskah masuk"),
        Map.entry("dokumen_terkendali_baru", "Mencatat dokumen terkendali"),
        Map.entry("revisi_dokumen", "Merevisi dokumen terkendali"),
        Map.entry("draf_keputusan", "Menyusun draf keputusan"),
        Map.entry("ubah_draf_keputusan", "Mengubah draf keputusan"),
        Map.entry("tautkan_perubahan", "Melampirkan perubahan pada keputusan"),
        Map.entry("ajukan_keputusan", "Menetapkan keputusan"),
        Map.entry("kirim_tawqi", "Mengirim keputusan ke Tawqi"),
        Map.entry("kirim_tawqi_gagal", "Pengiriman ke Tawqi gagal"),
        Map.entry("dokumen_pengangkatan", "Mencatat surat pengangkatan untuk Tawqi"),
        Map.entry("konfirmasi_surel_sk", "Mengonfirmasi surel pada dokumen pengangkatan"),
        Map.entry("angkat_tawqi", "Mengirim pemegang jabatan ke Tawqi"),
        Map.entry("akhiri_tawqi", "Mengakhiri pemegang jabatan di Tawqi"),
        Map.entry("koreksi_tawqi", "Mengoreksi NIP atau NIDN di Tawqi"),
        Map.entry("pemegang_tawqi_ditolak", "Tawqi menolak pemegang jabatan"),
        Map.entry("tarik_keputusan", "Menarik keputusan"),
        Map.entry("keputusan_ditetapkan", "Keputusan ditandatangani"),
        Map.entry("keputusan_ditolak", "Keputusan ditolak penanda tangan"),
        Map.entry("ajukan_ulang_keputusan", "Mengajukan ulang keputusan"),
        Map.entry("perlebar_pembaca", "Menambah pembaca keputusan"),
        Map.entry("catat_keputusan_eksternal", "Mencatat keputusan pihak luar"),
        Map.entry("impor_keputusan", "Mengimpor arsip keputusan"),
        Map.entry("tautkan_dasar", "Menautkan dasar perubahan ke keputusan"),
        Map.entry("tolak_tautan", "Menolak calon tautan keputusan"),
        Map.entry("cabut_dokumen_tawqi", "Mencabut dokumen di Tawqi"),
        Map.entry("daftarkan_aplikasi", "Mendaftarkan aplikasi"),
        Map.entry("ubah_aplikasi", "Mengubah aplikasi"),
        Map.entry("nonaktifkan_aplikasi", "Menonaktifkan aplikasi"),
        Map.entry("buat_kunci_aplikasi", "Membuat kunci aplikasi"),
        Map.entry("cabut_kunci_aplikasi", "Mencabut kunci aplikasi"),
        Map.entry("beri_izin_aplikasi", "Memberi izin aplikasi"),
        Map.entry("cabut_izin_aplikasi", "Mencabut izin aplikasi"),
        Map.entry("ganti_rahasia_aplikasi", "Mengganti rahasia callback"),
        Map.entry("terima_permintaan", "Menerima permintaan naskah"),
        Map.entry("terbitkan_permintaan", "Menerbitkan naskah aplikasi lain"),
        Map.entry("tarik_permintaan", "Menarik permintaan naskah"),
        Map.entry("cabut_permintaan", "Mencabut naskah aplikasi lain"),
        Map.entry("tolak_permintaan", "Menolak permintaan naskah"),
        Map.entry("permintaan_ditandatangani", "Naskah aplikasi lain ditandatangani"),
        Map.entry("permintaan_ditolak", "Naskah aplikasi lain ditolak penanda tangan"),
        Map.entry("permintaan_menunggu_penanda", "Naskah aplikasi lain menunggu penanda tangan baru"),
        Map.entry("ajukan_ulang_permintaan", "Mengajukan ulang naskah aplikasi lain"),
        Map.entry("draf_surat", "Menyusun surat atau memo"),
        Map.entry("ubah_surat", "Mengubah draf surat atau memo"),
        Map.entry("hapus_surat", "Menghapus draf surat atau memo"),
        Map.entry("ajukan_surat", "Mengajukan surat atau memo"),
        Map.entry("terbitkan_surat", "Memberi nomor surat atau memo"),
        Map.entry("tarik_surat", "Menarik surat atau memo"),
        Map.entry("cabut_surat", "Mencabut surat atau memo"),
        Map.entry("surat_ditandatangani", "Surat atau memo ditandatangani"),
        Map.entry("surat_ditolak", "Surat atau memo ditolak penanda tangan"),
        Map.entry("surat_menunggu_penanda", "Surat atau memo menunggu penanda tangan baru"),
        Map.entry("ajukan_ulang_surat", "Mengajukan ulang surat atau memo"),
        Map.entry("cabut_nomor", "Mencatat pencabutan naskah bernomor"),
        Map.entry("kirim_ulang_peristiwa", "Mengirim ulang peristiwa"),
        Map.entry("ubah_izin_peran", "Mengubah izin peran"),
        Map.entry("cabut_dokumen_tawqi_gagal", "Pencabutan dokumen di Tawqi gagal"));

    /** A capacity is a role, or one of these. */
    static final Map<String, String> NAMA_KAPASITAS = new java.util.HashMap<>(Map.of(
        "konfigurasi", "Konfigurasi instalasi",
        "jabatan", "Pemegang jabatan",
        "penyusun", "Penyusun unit",
        "kepala_unit_induk", "Kepala unit induk",
        "aplikasi", "Aplikasi lain",
        "tawqi", "Tawqi"));

    static {
        for (Peran p : Peran.values()) {
            NAMA_KAPASITAS.put(p.kode(), p.nama());
        }
    }

    private final KueriAkses kueri;
    private final LayananAkses layanan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    AksesController(KueriAkses kueri, LayananAkses layanan, PenjelasPenolakan penjelas, Clock jam) {
        this.kueri = kueri;
        this.layanan = layanan;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    @GetMapping
    String daftar(Model model) {
        model.addAttribute("daftar", kueri.pegawai());
        return "akses/daftar";
    }

    @GetMapping("/orang/{id}")
    String orang(@PathVariable UUID id, Model model) {
        model.addAttribute("orang", kueri.orang(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "orang " + id + " tidak ada")));
        model.addAttribute("hibah", kueri.hibah(id));
        model.addAttribute("blokir", kueri.blokir(id));
        return "akses/orang";
    }

    @PostMapping("/orang/{id}/peran")
    String beriPeran(@PathVariable UUID id, @RequestParam String peran, @RequestParam String alasan,
                     RedirectAttributes redirect) {
        return lakukan(id, redirect, "Peran diberikan.", () -> layanan.beriPeran(id, Peran.dari(peran), alasan));
    }

    @PostMapping("/orang/{id}/peran/{hibah}/cabut")
    String cabutPeran(@PathVariable UUID id, @PathVariable UUID hibah, @RequestParam String alasan,
                      RedirectAttributes redirect) {
        return lakukan(id, redirect, "Peran dicabut.", () -> layanan.cabutPeran(hibah, alasan));
    }

    @PostMapping("/orang/{id}/blokir")
    String blokir(@PathVariable UUID id, @RequestParam String alasan, RedirectAttributes redirect) {
        return lakukan(id, redirect, "Akses masuk diblokir.", () -> layanan.blokir(id, alasan));
    }

    @PostMapping("/orang/{id}/blokir/{blokir}/buka")
    String bukaBlokir(@PathVariable UUID id, @PathVariable UUID blokir, @RequestParam String alasan,
                      RedirectAttributes redirect) {
        return lakukan(id, redirect, "Blokir dibuka.", () -> layanan.bukaBlokir(blokir, alasan));
    }

    @GetMapping("/jejak")
    String jejak(@RequestParam(required = false) String aksi, Model model) {
        String dipilih = aksi == null || aksi.isBlank() ? null : aksi;
        model.addAttribute("aksi", dipilih);
        model.addAttribute("namaAksi", NAMA_AKSI);
        model.addAttribute("namaKapasitas", NAMA_KAPASITAS);
        model.addAttribute("daftar", kueri.jejak(dipilih, 200));
        return "akses/jejak";
    }

    private String lakukan(UUID orang, RedirectAttributes redirect, String berhasil, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", berhasil);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/akses/orang/" + orang;
    }
}
