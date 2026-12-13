package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Code lists, issuers, managers; incoming documents; controlled documents (design, pages). */
@Controller
@RequestMapping("/register")
class KodeRegisterController {

    private final LayananKode kode;
    private final LayananAgenda agenda;
    private final KueriRegister kueri;
    private final PenjelasPenolakan penjelas;
    private final KueriOrganisasi organisasi;
    private final JdbcClient db;
    private final Clock jam;

    KodeRegisterController(LayananKode kode, LayananAgenda agenda, KueriRegister kueri, PenjelasPenolakan penjelas,
                           KueriOrganisasi organisasi, JdbcClient db, Clock jam) {
        this.organisasi = organisasi;
        this.kode = kode;
        this.agenda = agenda;
        this.kueri = kueri;
        this.penjelas = penjelas;
        this.db = db;
        this.jam = jam;
    }

    /** {@code daftar}: one of the code lists, penerbit, or izin; {@code kode} for the code being ended. */
    @GetMapping("/kode")
    @Tindakan(value = "tambah", bila = "daftarKode")
    @Tindakan(value = "akhiri", bila = "bolehAkhiri")
    @Tindakan(value = "penerbit", bila = "pengelola")
    @Tindakan(value = "izin", bila = "pengelola")
    String kode(@RequestParam(defaultValue = "jenis_naskah") String daftar, @RequestParam(required = false) String kode,
                @RequestParam(required = false) Integer hal, Model model) {
        model.addAttribute("daftar", daftar);
        model.addAttribute("kode", kode);
        model.addAttribute("pengelola", true);
        model.addAttribute("daftarKode", LayananKode.DAFTAR.contains(daftar));
        boolean akhiri = false;
        if (LayananKode.DAFTAR.contains(daftar)) {
            List<KueriRegister.KodeRiwayat> baris = kueri.riwayat(daftar);
            akhiri = baris.stream().anyMatch(k -> k.kode().equals(kode) && k.sampai() == null);
            model.addAttribute("baris", Halaman.dari(baris, hal));
        } else if (daftar.equals("penerbit")) {
            List<KueriRegister.PenerbitRiwayat> baris = kueri.riwayatPenerbit();
            akhiri = baris.stream().anyMatch(k -> k.kode().equals(kode) && k.sampai() == null);
            model.addAttribute("baris", Halaman.dari(baris, hal));
            model.addAttribute("daftarJabatan", organisasi.jabatan(LocalDate.now(jam)));
        } else if (daftar.equals("izin")) {
            model.addAttribute("baris", Halaman.dari(kueri.izin(), hal));
            model.addAttribute("daftarPenerbit", kueri.penerbit());
        } else {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("bolehAkhiri", akhiri);
        return "register/kode";
    }

    @PostMapping("/kode/tambah")
    String tambahKode(@RequestParam String daftar, @RequestParam String kode, @RequestParam String nama,
                      @RequestParam(required = false) Boolean semuaPenerbit,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                      RedirectAttributes redirect) {
        Boolean semua = daftar.equals("jenis_naskah") ? Boolean.valueOf(semuaPenerbit != null && semuaPenerbit) : null;
        return jalankan(redirect, daftar, "Kode ditambahkan.", () -> this.kode.tambahKode(daftar, kode, nama, semua, mulai));
    }

    @PostMapping("/kode/tutup")
    String tutupKode(@RequestParam String daftar, @RequestParam String kode,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                     RedirectAttributes redirect) {
        return jalankan(redirect, daftar, "Kode diakhiri.", () -> this.kode.tutupKode(daftar, kode, sampai));
    }

    @PostMapping("/penerbit")
    String tambahPenerbit(@RequestParam String kode, @RequestParam String jabatan,
                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                          RedirectAttributes redirect) {
        return jalankan(redirect, "penerbit", "Penerbit ditambahkan.", () -> this.kode.tambahPenerbit(kode, jabatan, mulai));
    }

    @PostMapping("/izin")
    String izinkan(@RequestParam String jenis, @RequestParam String penerbit, RedirectAttributes redirect) {
        return jalankan(redirect, "izin", "Izin ditambahkan.", () -> this.kode.izinkan(jenis, penerbit));
    }

    @GetMapping("/masuk")
    @Tindakan(value = "catat", bila = "pengelola")
    String masuk(@RequestParam(required = false) Integer tahun, @RequestParam(required = false) String teks,
                 @RequestParam(required = false) Integer hal, Model model) {
        model.addAttribute("pengelola", true);
        model.addAttribute("tahun", tahun);
        model.addAttribute("teks", teks);
        model.addAttribute("daftar", agenda.masuk(teks, tahun, hal));
        model.addAttribute("pilihanTahun", agenda.tahunMasuk());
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

    /** {@code dokumen}: the one being revised. */
    @GetMapping("/dokumen")
    @Tindakan(value = "tambah", bila = "pengelola")
    @Tindakan(value = "revisi", bila = "bolehRevisi")
    String dokumen(@RequestParam(required = false) String teks, @RequestParam(required = false) String jenis,
                   @RequestParam(required = false) UUID dokumen, @RequestParam(required = false) Integer hal,
                   @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        boolean pengelola = pengguna.boleh(Izin.KELOLA_DOKUMEN_TERKENDALI);
        model.addAttribute("pengelola", pengelola);
        model.addAttribute("teks", teks);
        model.addAttribute("jenis", jenis);
        model.addAttribute("daftar", agenda.dokumen(teks, jenis, hal));
        model.addAttribute("daftarJenisDokumen", kueri.jenisDokumen());
        if (pengelola) {
            model.addAttribute("daftarKeputusan", kueri.keputusan(pengguna));
            LayananAgenda.Dokumen d = agenda.dokumen().stream().filter(x -> x.id().equals(dokumen)).findFirst().orElse(null);
            model.addAttribute("d", d);
            model.addAttribute("bolehRevisi", d != null);
        }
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

    private String jalankan(RedirectAttributes redirect, String daftar, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/register/kode?daftar=" + daftar;
    }
}
