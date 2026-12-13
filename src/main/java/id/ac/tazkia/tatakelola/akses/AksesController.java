package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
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

    /** The roles given by hand; the others follow from facts the modules keep. */
    private static final List<Peran> DIBERIKAN = List.of(Peran.ADMIN_ORGANISASI, Peran.ADMIN_SISTEM);

    private final KueriAkses kueri;
    private final LayananAkses layanan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;
    private final NamaJejak namaJejak;

    AksesController(KueriAkses kueri, LayananAkses layanan, PenjelasPenolakan penjelas, Clock jam,
                    NamaJejak namaJejak) {
        this.kueri = kueri;
        this.layanan = layanan;
        this.penjelas = penjelas;
        this.jam = jam;
        this.namaJejak = namaJejak;
    }

    @GetMapping
    String daftar(@RequestParam(required = false) String teks, @RequestParam(required = false) String peran,
                  @RequestParam(required = false) boolean diblokir, @RequestParam(required = false) Integer hal, Model model) {
        model.addAttribute("daftar", kueri.pegawai(teks, peran, diblokir, hal));
        model.addAttribute("peranDiberikan", DIBERIKAN);
        return "akses/daftar";
    }

    @GetMapping("/orang/{id}")
    @Tindakan(value = "beri", bila = "bolehBeri")
    @Tindakan(value = "cabut", bila = "bolehCabut")
    @Tindakan(value = "blokir", bila = "bolehBlokir")
    @Tindakan(value = "buka", bila = "diblokir")
    String orang(@PathVariable UUID id, @RequestParam(required = false) UUID hibah, Model model) {
        KueriAkses.Orang orang = kueri.orang(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "orang " + id + " tidak ada"));
        List<KueriAkses.Hibah> semua = kueri.hibah(id);
        List<KueriAkses.Hibah> aktif = semua.stream().filter(h -> h.dicabutPada() == null).toList();
        List<Peran> belum = DIBERIKAN.stream().filter(p -> aktif.stream().noneMatch(h -> h.peran().equals(p.kode()))).toList();
        List<KueriAkses.Blokir> blokir = kueri.blokir(id);
        boolean pegawai = orang.jenis().equals("pegawai");
        boolean diblokir = blokir.stream().anyMatch(b -> b.sampai() == null);
        KueriAkses.Hibah dicabut = aktif.stream().filter(h -> h.id().equals(hibah)).findFirst().orElse(null);
        model.addAttribute("orang", orang);
        model.addAttribute("hibah", semua);
        model.addAttribute("belumDipegang", belum);
        model.addAttribute("bolehBeri", pegawai && !belum.isEmpty());
        model.addAttribute("dicabut", dicabut);
        model.addAttribute("bolehCabut", dicabut != null);
        model.addAttribute("blokir", blokir);
        model.addAttribute("diblokir", diblokir);
        model.addAttribute("bolehBlokir", pegawai && !diblokir);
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
    String jejak(@RequestParam(required = false) String orang, @RequestParam(required = false) String tindakan,
                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dari,
                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hingga,
                 @RequestParam(required = false) Integer hal, Model model) {
        model.addAttribute("daftar", kueri.jejak(orang, tindakan, dari, hingga, jam.getZone(), hal));
        model.addAttribute("daftarTindakan", namaJejak.pilihan(kueri.tindakanJejak()));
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
