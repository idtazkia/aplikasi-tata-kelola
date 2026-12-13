package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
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

    enum Bagian { kegiatan, bukti }

    @GetMapping
    @Tindakan(value = "tambah", bila = "boleh")
    @Tindakan(value = "tambah-bukti", bila = "boleh")
    @Tindakan(value = "tutup-bukti", bila = "menutup")
    @Tindakan(value = "impor", bila = "boleh")
    String daftar(@RequestParam(required = false) Bagian bagian, @RequestParam(required = false) String cari,
                  @RequestParam(defaultValue = "false") boolean ditutup, @RequestParam(required = false) String kode,
                  @RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        String teks = cari == null ? "" : cari.strip();
        boolean boleh = pengguna.boleh(Izin.KELOLA_JENIS_KEGIATAN);
        LocalDate t = LocalDate.now(jam);
        KueriKegiatan.Pilihan jenis = kueri.jenisArtefak(t).stream().filter(a -> a.kode().equals(kode)).findFirst().orElse(null);
        model.addAttribute("bagian", bagian == null ? Bagian.kegiatan : bagian);
        model.addAttribute("daftar", bagian == Bagian.bukti ? kueri.cariJenisArtefak(teks, ditutup, hal)
            : kueri.cariJenisKegiatan(teks, ditutup, hal));
        model.addAttribute("cari", teks);
        model.addAttribute("ditutup", ditutup);
        model.addAttribute("jenis", jenis);
        model.addAttribute("boleh", boleh);
        model.addAttribute("menutup", boleh && jenis != null);
        model.addAttribute("daftarBerkas", List.of("dokumen", "foto", "rekaman"));
        return "kegiatan/jenis";
    }

    @GetMapping("/{kode}")
    @Tindakan(value = "susunan", bila = "boleh")
    @Tindakan(value = "tutup", bila = "menutup")
    String detail(@PathVariable String kode, @RequestParam(required = false) String artefak,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriKegiatan.KegiatanJenis j = kueri.jenisKegiatan(kode).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        LocalDate t = LocalDate.now(jam);
        boolean boleh = pengguna.boleh(Izin.KELOLA_JENIS_KEGIATAN);
        model.addAttribute("j", j);
        model.addAttribute("susunan", kueri.susunan(kode));
        model.addAttribute("artefak", artefak);
        model.addAttribute("daftarJenisArtefak", kueri.jenisArtefak(t));
        model.addAttribute("hariIni", t);
        model.addAttribute("boleh", boleh);
        model.addAttribute("menutup", boleh && j.sampai() == null);
        return "kegiatan/jenis-detail";
    }

    @PostMapping("/artefak")
    String tambahArtefak(@RequestParam String kode, @RequestParam String nama, @RequestParam String berkas,
                         @RequestParam(required = false) Boolean internal,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                         RedirectAttributes redirect) {
        return aksi("?bagian=bukti", redirect, "Jenis bukti ditambahkan.", () -> layanan.tambahJenisArtefak(
            new LayananJenisKegiatan.JenisArtefak(kode.strip(), nama.strip(), berkas, null, null, null,
                Boolean.TRUE.equals(internal), mulai)));
    }

    @PostMapping("/kegiatan")
    String tambahKegiatan(@RequestParam String kode, @RequestParam String nama, @RequestParam int hariLengkap,
                          @RequestParam(required = false) Boolean butuhTindakLanjut,
                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                          RedirectAttributes redirect) {
        return aksi("/" + kode.strip(), redirect, "Jenis kegiatan ditambahkan.", () -> layanan.tambahJenisKegiatan(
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
        return aksi("/" + jenisKegiatan, redirect, "Susunan bukti diubah.", () -> layanan.ubahArtefakJenis(jenisKegiatan, jenisArtefak, w, mulai));
    }

    @PostMapping("/tutup")
    String tutup(@RequestParam String daftar, @RequestParam String kode,
                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai, RedirectAttributes redirect) {
        return aksi(daftar.equals("jenis_artefak") ? "?bagian=bukti" : "/" + kode, redirect, "Jenis ditutup.", () -> layanan.tutup(daftar, kode, mulai));
    }

    @PostMapping("/impor")
    String impor(@RequestParam MultipartFile berkas, RedirectAttributes redirect) throws IOException {
        byte[] isi = berkas.getBytes();
        return aksi("", redirect, null, () -> redirect.addFlashAttribute("pesan", layanan.impor(isi) + " jenis diimpor."));
    }

    /** {@code tujuan}: what follows the address of the list. */
    private String aksi(String tujuan, RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            if (pesan != null) {
                redirect.addFlashAttribute("pesan", pesan);
            }
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/kegiatan/jenis" + tujuan;
    }
}
