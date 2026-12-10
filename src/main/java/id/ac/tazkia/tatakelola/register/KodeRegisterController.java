package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Code lists, issuers, managers; incoming documents; controlled documents (design, pages). */
@Controller
@RequestMapping("/register")
class KodeRegisterController {

    private final LayananKode kode;
    private final LayananAgenda agenda;
    private final KueriRegister kueri;
    private final PenjelasPenolakan penjelas;
    private final JdbcClient db;
    private final Clock jam;

    KodeRegisterController(LayananKode kode, LayananAgenda agenda, KueriRegister kueri, PenjelasPenolakan penjelas,
                           JdbcClient db, Clock jam) {
        this.kode = kode;
        this.agenda = agenda;
        this.kueri = kueri;
        this.penjelas = penjelas;
        this.db = db;
        this.jam = jam;
    }

    @GetMapping("/kode")
    String kode(Model model) {
        // Table name → its rows, in the order the page shows them.
        java.util.Map<String, Object> daftarKode = new java.util.LinkedHashMap<>();
        for (String daftar : java.util.List.of("jenis_naskah", "klasifikasi", "subjenis_surat", "jenis_dokumen")) {
            daftarKode.put(daftar, kueri.riwayat(daftar));
        }
        model.addAttribute("daftarKode", daftarKode);
        model.addAttribute("penerbit", kueri.riwayatPenerbit());
        model.addAttribute("pengelola", kueri.riwayatPengelola());
        model.addAttribute("daftarJenis", kueri.jenis());
        model.addAttribute("daftarPenerbit", kueri.penerbit());
        return "register/kode";
    }

    @PostMapping("/kode/tambah")
    String tambahKode(@RequestParam String daftar, @RequestParam String kode, @RequestParam String nama,
                      @RequestParam(required = false) Boolean semuaPenerbit,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                      RedirectAttributes redirect) {
        Boolean semua = daftar.equals("jenis_naskah") ? Boolean.valueOf(semuaPenerbit != null && semuaPenerbit) : null;
        return jalankan(redirect, "Kode ditambahkan.", () -> this.kode.tambahKode(daftar, kode, nama, semua, mulai));
    }

    @PostMapping("/kode/tutup")
    String tutupKode(@RequestParam String daftar, @RequestParam String kode,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                     RedirectAttributes redirect) {
        return jalankan(redirect, "Kode ditutup.", () -> this.kode.tutupKode(daftar, kode, sampai));
    }

    @PostMapping("/penerbit")
    String tambahPenerbit(@RequestParam String kode, @RequestParam String jabatan,
                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                          RedirectAttributes redirect) {
        return jalankan(redirect, "Penerbit ditambahkan.", () -> this.kode.tambahPenerbit(kode, jabatan, mulai));
    }

    @PostMapping("/izin")
    String izinkan(@RequestParam String jenis, @RequestParam String penerbit, RedirectAttributes redirect) {
        return jalankan(redirect, "Izin ditambahkan.", () -> this.kode.izinkan(jenis, penerbit));
    }

    @PostMapping("/pengelola")
    String pengelola(@RequestParam String jenis, @RequestParam(required = false) String penerbit,
                     @RequestParam String pengelola,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                     @RequestParam(required = false) String keterangan, RedirectAttributes redirect) {
        String p = penerbit == null || penerbit.isBlank() ? null : penerbit;
        return jalankan(redirect, "Pengelola ditetapkan.", () -> kode.tetapkanPengelola(jenis, p, pengelola, mulai, keterangan));
    }

    @GetMapping("/masuk")
    String masuk(@RequestParam(required = false) Integer tahun, Model model) {
        int t = tahun == null ? LocalDate.now(jam).getYear() : tahun;
        model.addAttribute("tahun", t);
        model.addAttribute("daftar", agenda.masuk(t));
        model.addAttribute("hariIni", LocalDate.now(jam));
        return "register/masuk";
    }

    @PostMapping("/masuk")
    String catatMasuk(@RequestParam(required = false) String nomorAsli, @RequestParam String pengirim,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggalNaskah,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate diterima,
                      @RequestParam String perihal, @RequestParam(required = false) String rujukanDokumen,
                      RedirectAttributes redirect) {
        try {
            String no = agenda.catatMasuk(new LayananAgenda.Masuk(nomorAsli, pengirim, tanggalNaskah, diterima, perihal,
                rujukanDokumen));
            redirect.addFlashAttribute("pesan", "Naskah masuk dicatat dengan nomor agenda " + no + ".");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/register/masuk";
    }

    @GetMapping("/dokumen")
    String dokumen(Model model) {
        model.addAttribute("daftar", agenda.dokumen());
        model.addAttribute("daftarJenisDokumen", kueri.jenisDokumen());
        model.addAttribute("daftarKlas", kueri.klasifikasi());
        return "register/dokumen";
    }

    @PostMapping("/dokumen")
    String dokumenBaru(@RequestParam String jenis, @RequestParam String klas, @RequestParam String judul,
                       @RequestParam String keputusan, RedirectAttributes redirect) {
        return jalankanDokumen(redirect, () -> "Dokumen " + agenda.dokumenBaru(jenis, klas, judul, nomor(keputusan)) + " dicatat.");
    }

    @PostMapping("/dokumen/{id}/revisi")
    String revisi(@PathVariable UUID id, @RequestParam String keputusan, RedirectAttributes redirect) {
        return jalankanDokumen(redirect, () -> "Revisi " + agenda.revisi(id, nomor(keputusan)) + " dicatat.");
    }

    private UUID nomor(String teks) {
        return db.sql("select id from nomor where teks = ?").param(teks.strip()).query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("nomor_tidak_ada", "Nomor " + teks.strip() + " tidak ada di register."));
    }

    private String jalankanDokumen(RedirectAttributes redirect, java.util.function.Supplier<String> kerja) {
        try {
            redirect.addFlashAttribute("pesan", kerja.get());
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/register/dokumen";
    }

    private String jalankan(RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/register/kode";
    }
}
