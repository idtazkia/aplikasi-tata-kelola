package id.ac.tazkia.tatakelola.naskah;

import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Actions of the Tawqi page on position holders; the administrator's (security configuration). */
@Controller
@RequestMapping("/keputusan/tawqi/pemegang")
class PemegangController {

    private final LayananPemegang layanan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    PemegangController(LayananPemegang layanan, PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    @GetMapping("/{id}/dokumen")
    ResponseEntity<byte[]> dokumen(@PathVariable UUID id) {
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename("pengangkatan.pdf").build().toString())
            .contentType(MediaType.APPLICATION_PDF).body(layanan.dokumen(id));
    }

    @PostMapping("/{id}/dokumen")
    String catatDokumen(@PathVariable UUID id, @RequestParam String nomor,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                        @RequestParam MultipartFile berkas, RedirectAttributes redirect) throws IOException {
        byte[] isi = berkas.getBytes();
        return lakukan(redirect, () -> {
            layanan.catatDokumen(id, nomor, tanggal, berkas.getOriginalFilename(), isi);
            redirect.addFlashAttribute("pesan", "Surat pengangkatan dicatat.");
        });
    }

    @PostMapping("/{id}/surel")
    String konfirmasi(@PathVariable UUID id, RedirectAttributes redirect) {
        return lakukan(redirect, () -> {
            layanan.konfirmasiSurel(id);
            redirect.addFlashAttribute("pesan", "Surel pada dokumen pengangkatan dikonfirmasi.");
        });
    }

    @PostMapping("/kirim")
    String kirim(RedirectAttributes redirect) {
        return lakukan(redirect, () -> hasil(layanan.kirimSekarang(), redirect));
    }

    @PostMapping("/{id}/kirim")
    String kirimUlang(@PathVariable UUID id, RedirectAttributes redirect) {
        return lakukan(redirect, () -> hasil(layanan.kirimUlang(id), redirect));
    }

    private static void hasil(LayananPemegang.Hasil h, RedirectAttributes redirect) {
        if (h.galat() != null) {
            redirect.addFlashAttribute("galat", "Pengiriman berhenti: " + h.galat());
        } else if (h.ditolak() > 0) {
            redirect.addFlashAttribute("galat", h.ditolak() + " pemegang jabatan ditolak Tawqi; alasannya tercantum pada daftar.");
        } else {
            redirect.addFlashAttribute("pesan", h.terkirim() + " perubahan pemegang jabatan dikirim ke Tawqi.");
        }
    }

    private String lakukan(RedirectAttributes redirect, Runnable kerja) {
        try {
            kerja.run();
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        } catch (KlienTawqi.TawqiGagal e) {
            redirect.addFlashAttribute("galat", "Tawqi tidak dapat dihubungi atau menolak: " + e.getMessage());
        }
        return "redirect:/keputusan/tawqi";
    }
}
