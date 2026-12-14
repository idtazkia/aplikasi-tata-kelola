package id.ac.tazkia.tatakelola.masalah;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberMasalah.Jenis;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.masalah.LayananMasalah.Baris;
import id.ac.tazkia.tatakelola.masalah.LayananMasalah.Rinci;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;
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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/** The page Perlu dibereskan. A problem is addressed by its key, since most have no row of their own. */
@Controller
@RequestMapping("/masalah")
class MasalahController {

    private static final String BELUM = "belum";

    private final LayananMasalah layanan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    MasalahController(LayananMasalah layanan, PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    static String alamat(String kunci) {
        return UriComponentsBuilder.fromPath("/masalah/rinci").queryParam("kunci", "{kunci}").encode().buildAndExpand(kunci).toUriString();
    }

    /** {@code penanggung}: {@code belum}, or the id of a person. */
    @GetMapping
    String daftar(@RequestParam(defaultValue = "false") boolean ditutup, @RequestParam(required = false) Jenis jenis,
                  @RequestParam(required = false) String penanggung, @RequestParam(required = false) Integer hal, Model model) {
        List<Baris> terbuka = layanan.terbuka();
        List<Baris> selesai = layanan.ditutup();
        List<Baris> semua = ditutup ? selesai : terbuka;
        Map<Jenis, Long> jumlah = new EnumMap<>(Jenis.class);
        semua.forEach(b -> jumlah.merge(b.masalah().jenis(), 1L, Long::sum));
        Map<String, UUID> orang = new TreeMap<>();
        semua.stream().filter(Baris::ditugaskan).forEach(b -> orang.put(b.penanganan().penanggungJawab(), b.penanganan().penanggungJawabId()));
        model.addAttribute("ditutup", ditutup);
        model.addAttribute("jumlahTerbuka", terbuka.size());
        model.addAttribute("jumlahDitutup", selesai.size());
        model.addAttribute("perJenis", jumlah);
        model.addAttribute("pilihanPenanggung", orang);
        model.addAttribute("jenis", jenis);
        model.addAttribute("penanggung", penanggung);
        model.addAttribute("hariIni", LocalDate.now(jam));
        model.addAttribute("daftar", Halaman.dari(semua.stream().filter(b -> jenis == null || b.masalah().jenis() == jenis)
            .filter(b -> cocok(b, penanggung)).toList(), hal));
        return "masalah/daftar";
    }

    private static boolean cocok(Baris b, String penanggung) {
        if (penanggung == null || penanggung.isBlank()) {
            return true;
        }
        return penanggung.equals(BELUM) ? !b.ditugaskan()
            : b.ditugaskan() && b.penanganan().penanggungJawabId().toString().equals(penanggung);
    }

    /** From a notification, which names a record by its id. */
    @GetMapping("/{id}")
    String dariId(@PathVariable UUID id) {
        return "redirect:" + alamat(layanan.kunci(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }

    @GetMapping("/rinci")
    @Tindakan(value = "tugaskan", bila = "bolehTugaskan")
    @Tindakan(value = "tutup", bila = "bolehTutup")
    @Tindakan(value = "buka", bila = "bolehBuka")
    String rinci(@RequestParam String kunci, @RequestParam(required = false) String aksi,
                 @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        Rinci r = layanan.rinci(pengguna, kunci).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean pengelola = pengguna.boleh(Izin.KELOLA_MASALAH);
        model.addAttribute("r", r);
        model.addAttribute("m", r.baris().masalah());
        model.addAttribute("p", r.baris().penanganan());
        model.addAttribute("pengelola", pengelola);
        model.addAttribute("bolehTugaskan", pengelola && r.terbuka());
        model.addAttribute("bolehTutup", r.terbuka() && r.baris().masalah().jenis().dapatDitutup());
        model.addAttribute("bolehBuka", pengelola && r.baris().ditutup());
        if ("tugaskan".equals(aksi)) {
            model.addAttribute("daftarPegawai", layanan.pegawai());
            model.addAttribute("hariIni", LocalDate.now(jam));
        }
        return "masalah/rinci";
    }

    @GetMapping("/catat")
    String formCatat() {
        return "masalah/catat";
    }

    @PostMapping("/catat")
    String catat(@RequestParam String judul, @RequestParam String uraian, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                 RedirectAttributes redirect) {
        return kirim(redirect, "/masalah/catat", "Masalah dicatat.", () -> alamat(layanan.catat(pengguna, judul, uraian)));
    }

    @PostMapping("/tugaskan")
    String tugaskan(@RequestParam String kunci, @RequestParam(required = false) UUID orang,
                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat,
                    @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, RedirectAttributes redirect) {
        return kirim(redirect, alamat(kunci), "Penanggung jawab disimpan.", () -> {
            layanan.tugaskan(pengguna, kunci, orang, tenggat);
            return alamat(kunci);
        });
    }

    @PostMapping("/tutup")
    String tutup(@RequestParam String kunci, @RequestParam String alasan, @RequestParam(required = false) String dokumen,
                 @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, RedirectAttributes redirect) {
        if (layanan.rinci(pengguna, kunci).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return kirim(redirect, alamat(kunci), "Masalah ditutup.", () -> {
            layanan.tutup(pengguna, kunci, alasan, dokumen);
            return alamat(kunci);
        });
    }

    @PostMapping("/buka")
    String buka(@RequestParam String kunci, @RequestParam String alasan, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                RedirectAttributes redirect) {
        return kirim(redirect, alamat(kunci), "Masalah dibuka kembali.", () -> {
            layanan.buka(pengguna, kunci, alasan);
            return alamat(kunci);
        });
    }

    private String kirim(RedirectAttributes redirect, String gagal, String pesan, Supplier<String> kerja) {
        try {
            String tujuan = kerja.get();
            redirect.addFlashAttribute("pesan", pesan);
            return "redirect:" + tujuan;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
            return "redirect:" + gagal;
        }
    }
}
