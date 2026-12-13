package id.ac.tazkia.tatakelola.integrasi;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

/**
 * Documents other applications asked for (INT-29, INT-32), for the administrator of organization
 * data; one document also for its signer. Anyone else gets 404.
 */
@Controller
@RequestMapping("/permintaan")
class PermintaanController {

    private final LayananPermintaan layanan;
    private final LayananPeristiwa peristiwa;
    private final LayananAplikasi aplikasi;
    private final KueriPermintaan kueri;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    PermintaanController(LayananPermintaan layanan, LayananPeristiwa peristiwa, LayananAplikasi aplikasi,
                         KueriPermintaan kueri, PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.peristiwa = peristiwa;
        this.aplikasi = aplikasi;
        this.kueri = kueri;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    @GetMapping
    String daftar(@RequestParam(required = false) String kelompok,
                  @RequestParam(name = "aplikasi", required = false) UUID pengirim,
                  @RequestParam(required = false) String status, @RequestParam(required = false) Integer hal, Model model) {
        String tab = kelompok == null ? "perlu" : kelompok;
        model.addAttribute("kelompok", tab);
        model.addAttribute("jumlahPerlu", kueri.perluTindakan().size());
        model.addAttribute("jumlahGagal", kueri.peristiwaGagal().size());
        model.addAttribute("daftar", switch (tab) {
            case "perlu" -> Halaman.dari(kueri.perluTindakan(), hal);
            case "gagal" -> Halaman.dari(kueri.peristiwaGagal(), hal);
            case "semua" -> kueri.cari(pengirim, status, hal);
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "kelompok " + kelompok);
        });
        model.addAttribute("daftarAplikasi", aplikasi.daftar());
        model.addAttribute("pengirim", pengirim);
        model.addAttribute("status", status);
        return "integrasi/daftar-permintaan";
    }

    @GetMapping("/{id}")
    @Tindakan(value = "tolak", bila = "bolehTolak")
    String permintaan(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        LayananPermintaan.Baris p = wajibTerbaca(id, pengguna);
        model.addAttribute("p", p);
        model.addAttribute("peristiwa", kueri.peristiwa(id));
        boolean admin = pengguna.boleh(Izin.KELOLA_PERMINTAAN);
        model.addAttribute("admin", admin);
        model.addAttribute("bolehTolak", admin && p.status().equals("diperiksa"));
        return "integrasi/permintaan";
    }

    @GetMapping("/{id}/berkas")
    ResponseEntity<byte[]> berkas(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        wajibTerbaca(id, pengguna);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(layanan.berkasTampil(id));
    }

    @PostMapping("/{id}/tolak")
    String tolak(@PathVariable UUID id, @RequestParam String alasan, RedirectAttributes redirect) {
        return lakukan("/permintaan/" + id, redirect, "Permintaan ditolak dan aplikasi pengirim diberi tahu.",
            () -> layanan.tolak(id, alasan));
    }

    @PostMapping("/peristiwa/{id}/kirim")
    String kirimUlang(@PathVariable UUID id, RedirectAttributes redirect) {
        return lakukan("/permintaan?kelompok=gagal", redirect, "Pemberitahuan akan dikirim ulang dalam beberapa saat.",
            () -> peristiwa.kirimUlang(id));
    }

    private LayananPermintaan.Baris wajibTerbaca(UUID id, Pengguna pengguna) {
        LayananPermintaan.Baris p;
        try {
            p = layanan.baris(id);
        } catch (PerubahanDitolak e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (!p.terbacaOleh(pengguna)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return p;
    }

    private String lakukan(String kembali, RedirectAttributes redirect, String berhasil, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", berhasil);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:" + kembali;
    }
}
