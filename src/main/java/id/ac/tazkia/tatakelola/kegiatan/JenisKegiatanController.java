package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Activity types and artefact kinds (ACT-10 to ACT-12), for the organization data administrator. */
@Controller
@RequestMapping("/kegiatan/jenis")
class JenisKegiatanController {

    private final LayananJenisKegiatan layanan;
    private final KueriKegiatan kueri;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    JenisKegiatanController(LayananJenisKegiatan layanan, KueriKegiatan kueri, PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    @GetMapping
    String daftar(Model model) {
        LocalDate t = LocalDate.now(jam);
        model.addAttribute("artefak", kueri.semuaJenisArtefak());
        model.addAttribute("kegiatan", kueri.semuaJenisKegiatan());
        model.addAttribute("susunan", kueri.artefakBerlaku(t));
        model.addAttribute("daftarJenisArtefak", kueri.jenisArtefak(t));
        model.addAttribute("daftarJenisKegiatan", kueri.jenisKegiatan(t));
        model.addAttribute("daftarBerkas", List.of("dokumen", "foto", "rekaman"));
        return "kegiatan/jenis";
    }

    @PostMapping("/artefak")
    String tambahArtefak(@RequestParam String kode, @RequestParam String nama, @RequestParam String berkas,
                         @RequestParam(required = false) Boolean internal,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                         RedirectAttributes redirect) {
        return aksi(redirect, "Jenis artefak ditambahkan.", () -> layanan.tambahJenisArtefak(
            new LayananJenisKegiatan.JenisArtefak(kode.strip(), nama.strip(), berkas, null, null, null,
                Boolean.TRUE.equals(internal), mulai)));
    }

    @PostMapping("/kegiatan")
    String tambahKegiatan(@RequestParam String kode, @RequestParam String nama, @RequestParam int hariLengkap,
                          @RequestParam(required = false) Boolean butuhTindakLanjut,
                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                          RedirectAttributes redirect) {
        return aksi(redirect, "Jenis kegiatan ditambahkan.", () -> layanan.tambahJenisKegiatan(
            new LayananJenisKegiatan.JenisKegiatan(kode.strip(), nama.strip(), hariLengkap,
                Boolean.TRUE.equals(butuhTindakLanjut), mulai, List.of())));
    }

    /** {@code wajib}: wajib, pilihan, or hapus. */
    @PostMapping("/susunan")
    String susunan(@RequestParam String jenisKegiatan, @RequestParam String jenisArtefak, @RequestParam String wajib,
                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                   RedirectAttributes redirect) {
        Boolean w = switch (wajib) {
            case "wajib" -> true;
            case "pilihan" -> false;
            case "hapus" -> null;
            default -> throw new IllegalArgumentException("pilihan tidak dikenal: " + wajib);
        };
        return aksi(redirect, "Susunan artefak diubah.", () -> layanan.ubahArtefakJenis(jenisKegiatan, jenisArtefak, w, mulai));
    }

    @PostMapping("/tutup")
    String tutup(@RequestParam String daftar, @RequestParam String kode,
                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai, RedirectAttributes redirect) {
        return aksi(redirect, "Kode " + kode + " ditutup.", () -> layanan.tutup(daftar, kode, mulai));
    }

    @PostMapping("/impor")
    String impor(@RequestParam MultipartFile berkas, RedirectAttributes redirect) throws IOException {
        byte[] isi = berkas.getBytes();
        return aksi(redirect, null, () -> redirect.addFlashAttribute("pesan", "Diimpor " + layanan.impor(isi) + " jenis."));
    }

    private String aksi(RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            if (pesan != null) {
                redirect.addFlashAttribute("pesan", pesan);
            }
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/kegiatan/jenis";
    }
}
