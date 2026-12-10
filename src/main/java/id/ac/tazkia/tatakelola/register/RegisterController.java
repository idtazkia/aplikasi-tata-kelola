package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tools.jackson.core.JacksonException;

/**
 * Register pages (design, pages). Searching and reading are for every employee; everything that
 * writes is for the administrator of organization data (security configuration).
 */
@Controller
@RequestMapping("/register")
class RegisterController {

    /** The allocation form; {@code merujuk} is the text of the number an erratum refers to. */
    record FormAlokasi(String jenis, String penerbit, String klas, String subjenis,
                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal, String perihal,
                       String rujukanDokumen, String merujuk) {
    }

    record FormSisipan(@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal, String klas, String subjenis,
                       String perihal, String rujukanDokumen, String alasan) {
    }

    record FormCatat(String jenis, String penerbit, String klas, String subjenis, Integer urut, String sisipan,
                     @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal, String perihal,
                     String rujukanDokumen) {
    }

    private final LayananRegister layanan;
    private final KueriRegister kueri;
    private final ImporRegister impor;
    private final PenjelasPenolakan penjelas;
    private final JdbcClient db;
    private final Clock jam;

    RegisterController(LayananRegister layanan, KueriRegister kueri, ImporRegister impor, PenjelasPenolakan penjelas,
                       JdbcClient db, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.impor = impor;
        this.penjelas = penjelas;
        this.db = db;
        this.jam = jam;
    }

    @GetMapping
    String cari(@ModelAttribute("filter") KueriRegister.Filter filter, @RequestParam(required = false) String cari,
                @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        boolean dicari = cari != null;
        model.addAttribute("dicari", dicari);
        model.addAttribute("hasil", dicari ? kueri.cari(filter) : java.util.List.of());
        model.addAttribute("arsip", dicari ? kueri.cariArsip(filter.teks()) : java.util.List.of());
        model.addAttribute("admin", pengguna.boleh(Peran.ADMIN_ORGANISASI));
        if (pengguna.boleh(Peran.ADMIN_ORGANISASI)) {
            model.addAttribute("terlambat", kueri.cadanganTerlambat());
        }
        pilihan(model);
        return "register/cari";
    }

    @GetMapping("/alokasi")
    String formAlokasi(Model model) {
        model.addAttribute("form", new FormAlokasi(null, null, null, null, LocalDate.now(jam), null, null, null));
        pilihan(model);
        return "register/alokasi";
    }

    /** {@code aksi=pratinjau} shows the number and signer without allocating (design, pages). */
    @PostMapping("/alokasi")
    String alokasi(@ModelAttribute("form") FormAlokasi form, @RequestParam String aksi, Model model,
                   RedirectAttributes redirect) {
        try {
            LayananRegister.Permintaan p = new LayananRegister.Permintaan(kosong(form.jenis()), kosong(form.penerbit()),
                kosong(form.klas()), kosong(form.subjenis()), form.tanggal(), form.perihal(), form.rujukanDokumen(),
                nomorDariTeks(form.merujuk()));
            if (aksi.equals("pratinjau")) {
                model.addAttribute("pratinjau", layanan.pratinjau(p));
            } else {
                UUID id = layanan.alokasi(p);
                redirect.addFlashAttribute("pesan", "Nomor " + layanan.nomor(id).teks() + " dialokasikan.");
                return "redirect:/register/nomor/" + id;
            }
        } catch (PerubahanDitolak e) {
            model.addAttribute("galat", jelaskan(e, form.tanggal()));
        }
        pilihan(model);
        return "register/alokasi";
    }

    @GetMapping("/nomor/{id}")
    String nomor(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        Nomor n = layanan.nomor(id);
        model.addAttribute("n", n);
        model.addAttribute("merujuk", n.merujukNomorId() == null ? null : layanan.nomor(n.merujukNomorId()));
        model.addAttribute("dirujukOleh", kueri.dirujukOleh(id));
        model.addAttribute("koreksi", kueri.koreksi(id));
        model.addAttribute("admin", pengguna.boleh(Peran.ADMIN_ORGANISASI));
        pilihan(model);
        return "register/nomor";
    }

    @GetMapping("/nomor/{id}/berkas")
    ResponseEntity<byte[]> unduh(@PathVariable UUID id) {
        Nomor n = layanan.nomor(id);
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(n.berkasNama()).build().toString())
            .body(layanan.berkas(id));
    }

    @PostMapping("/nomor/{id}/berkas")
    String lampirkan(@PathVariable UUID id, @RequestParam MultipartFile berkas, RedirectAttributes redirect)
            throws IOException {
        byte[] isi = berkas.getBytes();
        return aksi(id, redirect, "Berkas tersimpan; nomor ditetapkan.",
            () -> layanan.lampirkan(id, berkas.getOriginalFilename(), isi));
    }

    @PostMapping("/nomor/{id}/batal")
    String batalkan(@PathVariable UUID id, @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi(id, redirect, "Nomor dibatalkan.", () -> layanan.batalkan(id, alasan));
    }

    @PostMapping("/nomor/{id}/koreksi")
    String koreksi(@PathVariable UUID id, @RequestParam String klas, @RequestParam String alasan,
                   RedirectAttributes redirect) {
        return aksi(id, redirect, "Klasifikasi dikoreksi.", () -> layanan.koreksiKlas(id, klas, alasan));
    }

    @PostMapping("/nomor/{id}/sisipan")
    String sisipkan(@PathVariable UUID id, @ModelAttribute FormSisipan form, RedirectAttributes redirect) {
        try {
            UUID baru = layanan.sisipkan(new LayananRegister.Sisipan(id, kosong(form.klas()), kosong(form.subjenis()),
                form.tanggal(), form.perihal(), form.rujukanDokumen(), form.alasan()));
            redirect.addFlashAttribute("pesan", "Nomor sisipan " + layanan.nomor(baru).teks() + " dialokasikan.");
            return "redirect:/register/nomor/" + baru;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e, form.tanggal()));
            return "redirect:/register/nomor/" + id;
        }
    }

    @GetMapping("/catat")
    String formCatat(Model model) {
        model.addAttribute("form", new FormCatat(null, null, null, null, null, null, null, null, null));
        pilihan(model);
        return "register/catat";
    }

    @PostMapping("/catat")
    String catat(@ModelAttribute("form") FormCatat form, Model model, RedirectAttributes redirect) {
        try {
            if (form.urut() == null) {
                throw new PerubahanDitolak("urut_wajib", "Isi nomor urut yang diterbitkan SILINCAH.");
            }
            UUID id = layanan.catat(new LayananRegister.Catatan(kosong(form.jenis()), kosong(form.penerbit()),
                kosong(form.klas()), kosong(form.subjenis()), form.urut(), kosong(form.sisipan()), form.tanggal(),
                form.perihal(), form.rujukanDokumen()));
            redirect.addFlashAttribute("pesan", "Nomor " + layanan.nomor(id).teks() + " dicatat.");
            return "redirect:/register/nomor/" + id;
        } catch (PerubahanDitolak e) {
            model.addAttribute("galat", jelaskan(e, form.tanggal()));
        }
        pilihan(model);
        return "register/catat";
    }

    @GetMapping("/laporan")
    String laporan(Model model) {
        model.addAttribute("laporan", kueri.laporan());
        return "register/laporan";
    }

    @GetMapping("/impor")
    String formImpor() {
        return "register/impor";
    }

    @PostMapping("/impor")
    String impor(@RequestParam MultipartFile berkas, RedirectAttributes redirect) throws IOException {
        try (InputStream in = berkas.getInputStream()) {
            redirect.addFlashAttribute("pesan", "Diimpor: " + impor.impor(in).uraian() + ".");
            return "redirect:/register";
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e, LocalDate.now(jam)));
        } catch (IllegalArgumentException | JacksonException e) {
            redirect.addFlashAttribute("galat", "Berkas tidak sesuai format: " + e.getMessage());
        }
        return "redirect:/register/impor";
    }

    private String aksi(UUID id, RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/register/nomor/" + id;
    }

    private UUID nomorDariTeks(String teks) {
        if (teks == null || teks.isBlank()) {
            return null;
        }
        return db.sql("select id from nomor where teks = ?").param(teks.strip()).query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("nomor_tidak_ada", "Nomor " + teks.strip() + " tidak ada di register."));
    }

    private String jelaskan(PerubahanDitolak e, LocalDate tanggal) {
        return penjelas.jelaskan(e, tanggal == null ? LocalDate.now(jam) : tanggal);
    }

    private void pilihan(Model model) {
        model.addAttribute("daftarJenis", kueri.jenis());
        model.addAttribute("daftarPenerbit", kueri.penerbit());
        model.addAttribute("daftarKlas", kueri.klasifikasi());
        model.addAttribute("daftarSubjenis", kueri.subjenis());
    }

    private static String kosong(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
