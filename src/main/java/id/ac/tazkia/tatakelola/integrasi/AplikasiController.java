package id.ac.tazkia.tatakelola.integrasi;

import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Registration of other applications (INT-01 to INT-03), for the system administrator (security
 * configuration, /akses/**). A key and a callback secret are shown once, after they are made.
 */
@Controller
@RequestMapping("/akses/aplikasi")
class AplikasiController {

    /** {@code bacaOrganisasi}, {@code bacaBahan}: null when the box is not ticked, which a browser does not send. */
    record Form(String kode, String nama, UUID penanggungJawab, String urlCallback, Boolean bacaOrganisasi, Boolean bacaBahan) {

        LayananAplikasi.Isian isian() {
            return new LayananAplikasi.Isian(kode, nama, penanggungJawab, urlCallback, bacaOrganisasi != null && bacaOrganisasi,
                bacaBahan != null && bacaBahan);
        }
    }

    private final LayananAplikasi layanan;
    private final KueriPermintaan kueri;
    private final KueriOrganisasi organisasi;
    private final PengaturanIntegrasi pengaturan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    AplikasiController(LayananAplikasi layanan, KueriPermintaan kueri, KueriOrganisasi organisasi,
                       PengaturanIntegrasi pengaturan, PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.organisasi = organisasi;
        this.pengaturan = pengaturan;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    @GetMapping
    String daftar(Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new Form(null, null, null, null, false, false));
        }
        model.addAttribute("daftar", layanan.daftar());
        model.addAttribute("pegawai", pegawai());
        model.addAttribute("skema", pengaturan.skemaCallback());
        return "integrasi/daftar-aplikasi";
    }

    @PostMapping
    String daftarkan(Form form, RedirectAttributes redirect) {
        try {
            UUID id = layanan.daftarkan(form.isian());
            redirect.addFlashAttribute("rahasiaCallback", layanan.rahasiaCallback(id));
            redirect.addFlashAttribute("pesan", "Aplikasi didaftarkan. Salin rahasia callback sekarang; nilainya tidak ditampilkan lagi.");
            return "redirect:/akses/aplikasi/" + id;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
            redirect.addFlashAttribute("form", form);
            return "redirect:/akses/aplikasi";
        }
    }

    @GetMapping("/{id}")
    String aplikasi(@PathVariable UUID id, Model model) {
        LayananAplikasi.Aplikasi a = layanan.aplikasi(id);
        model.addAttribute("a", a);
        model.addAttribute("aktif", a.dinonaktifkanPada() == null);
        model.addAttribute("kunci", layanan.kunci(id));
        List<LayananAplikasi.Izin> izin = layanan.izin(id);
        model.addAttribute("izin", izin);
        model.addAttribute("kode", kueri.daftarKode(izin));
        model.addAttribute("pegawai", pegawai());
        model.addAttribute("batas", LocalDate.now(jam).plusDays(pengaturan.kunciMaksHari()));
        model.addAttribute("hariIni", LocalDate.now(jam));
        return "integrasi/aplikasi";
    }

    @PostMapping("/{id}")
    String ubah(@PathVariable UUID id, Form form, RedirectAttributes redirect) {
        return lakukan(id, redirect, "Data aplikasi disimpan.", () -> layanan.ubah(id, form.isian()));
    }

    @PostMapping("/{id}/kunci")
    String buatKunci(@PathVariable UUID id, @RequestParam String nama,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate berakhir,
                     RedirectAttributes redirect) {
        return lakukan(id, redirect, "Kunci dibuat. Salin sekarang; kunci ini tidak ditampilkan lagi.",
            () -> redirect.addFlashAttribute("rahasiaKunci", layanan.buatKunci(id, nama, berakhir)));
    }

    @PostMapping("/{id}/kunci/{kunci}/cabut")
    String cabutKunci(@PathVariable UUID id, @PathVariable UUID kunci, RedirectAttributes redirect) {
        return lakukan(id, redirect, "Kunci dicabut.", () -> layanan.cabutKunci(id, kunci));
    }

    @PostMapping("/{id}/izin")
    String beriIzin(@PathVariable UUID id, @RequestParam String jenis, @RequestParam String penerbit,
                    @RequestParam String klas, RedirectAttributes redirect) {
        return lakukan(id, redirect, "Izin diberikan.", () -> layanan.beriIzin(id, jenis, penerbit, klas));
    }

    @PostMapping("/{id}/izin/{izin}/cabut")
    String cabutIzin(@PathVariable UUID id, @PathVariable UUID izin, RedirectAttributes redirect) {
        return lakukan(id, redirect, "Izin dicabut.", () -> layanan.cabutIzin(id, izin));
    }

    @PostMapping("/{id}/rahasia")
    String gantiRahasia(@PathVariable UUID id, RedirectAttributes redirect) {
        return lakukan(id, redirect, "Rahasia callback diganti. Salin sekarang; nilainya tidak ditampilkan lagi.",
            () -> redirect.addFlashAttribute("rahasiaCallback", layanan.gantiRahasia(id)));
    }

    @PostMapping("/{id}/nonaktif")
    String nonaktifkan(@PathVariable UUID id, @RequestParam String alasan, RedirectAttributes redirect) {
        return lakukan(id, redirect, "Aplikasi dinonaktifkan.", () -> layanan.nonaktifkan(id, alasan));
    }

    private List<KueriOrganisasi.Orang> pegawai() {
        return organisasi.orang().stream().filter(o -> o.jenis().equals("pegawai")).toList();
    }

    private String lakukan(UUID id, RedirectAttributes redirect, String berhasil, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", berhasil);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/akses/aplikasi/" + id;
    }
}
