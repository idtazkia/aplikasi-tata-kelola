package id.ac.tazkia.tatakelola.prodi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.keputusan.KueriKeputusan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.LayananAgenda;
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
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Study program pages (design, pages). Every employee reads the list and a program's record;
 * recording is the administrator's, checked by the service (R1).
 */
@Controller
class ProdiController {

    private final LayananProdi layanan;
    private final KueriProdi kueri;
    private final KueriOrganisasi organisasi;
    private final KueriKeputusan keputusan;
    private final LayananAgenda agenda;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    ProdiController(LayananProdi layanan, KueriProdi kueri, KueriOrganisasi organisasi, KueriKeputusan keputusan,
                    LayananAgenda agenda, PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.organisasi = organisasi;
        this.keputusan = keputusan;
        this.agenda = agenda;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    @GetMapping("/prodi")
    String daftar(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        LocalDate t = tanggal == null ? hariIni() : tanggal;
        model.addAttribute("tanggal", t);
        model.addAttribute("daftar", kueri.daftar(t));
        model.addAttribute("admin", pengguna.boleh(Izin.KELOLA_PRODI));
        model.addAttribute("daftarLembaga", kueri.lembaga());
        return "prodi/daftar";
    }

    @GetMapping("/prodi/{id}")
    String detail(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriProdi.Detail d;
        try {
            d = kueri.detail(id);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("d", d);
        boolean admin = pengguna.boleh(Izin.KELOLA_PRODI);
        model.addAttribute("admin", admin);
        if (admin) {
            pilihan(pengguna, model);
        }
        return "prodi/detail";
    }

    @GetMapping("/prodi/baru")
    String baru(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        pilihan(pengguna, model);
        return "prodi/baru";
    }

    @PostMapping("/prodi/baru")
    String usulkan(@RequestParam String jenjang, @RequestParam String nama, @RequestParam String gelar,
                   @RequestParam String rumpun, @RequestParam(required = false) String rencanaInduk,
                   @RequestParam UUID unitInduk, @RequestParam UUID penanggungJawab,
                   @RequestParam(required = false) List<UUID> tim,
                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal, RedirectAttributes redirect) {
        try {
            UUID id = layanan.usulkan(new LayananProdi.Usulan(jenjang, nama, gelar, rumpun, rencanaInduk, unitInduk,
                penanggungJawab, tim == null ? List.of() : tim, tanggal));
            redirect.addFlashAttribute("pesan", "Usulan program studi dicatat.");
            return "redirect:/prodi/" + id;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/prodi/baru";
        }
    }

    @PostMapping("/prodi/{id}/putuskan")
    String putuskan(@PathVariable UUID id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                    @RequestParam String dasar, RedirectAttributes redirect) {
        return aksi(id, redirect, "Keputusan mengajukan dicatat.", () -> layanan.putuskanMengajukan(id, tanggal, dasar));
    }

    @PostMapping("/prodi/{id}/pengajuan")
    String ajukan(@PathVariable UUID id, @RequestParam String portal, @RequestParam String idPortal,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal, RedirectAttributes redirect) {
        return aksi(id, redirect, "Pengajuan dicatat.", () -> layanan.ajukan(id, portal, idPortal, tanggal));
    }

    @PostMapping("/prodi/{id}/revisi")
    String revisi(@PathVariable UUID id, @RequestParam UUID pengajuan,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate diterima, @RequestParam String permintaan,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat, RedirectAttributes redirect) {
        return aksi(id, redirect, "Permintaan revisi dicatat.", () -> layanan.mintaRevisi(pengajuan, diterima, permintaan, tenggat));
    }

    @PostMapping("/prodi/{id}/revisi/{revisi}/jawab")
    String jawab(@PathVariable UUID id, @PathVariable UUID revisi,
                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dijawab, @RequestParam String jawaban,
                 RedirectAttributes redirect) {
        return aksi(id, redirect, "Jawaban revisi dicatat.", () -> layanan.jawabRevisi(revisi, dijawab, jawaban));
    }

    @PostMapping("/prodi/{id}/ditolak")
    String ditolak(@PathVariable UUID id, @RequestParam UUID naskahMasuk,
                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate diterima, RedirectAttributes redirect) {
        return aksi(id, redirect, "Penolakan dicatat.", () -> layanan.ditolak(id, naskahMasuk, diterima));
    }

    @PostMapping("/prodi/{id}/beroperasi")
    String beroperasi(@PathVariable UUID id, @RequestParam UUID unit, @RequestParam UUID keputusanIzin,
                      RedirectAttributes redirect) {
        return aksi(id, redirect, "Program studi beroperasi.", () -> layanan.beroperasi(id, unit, keputusanIzin));
    }

    @PostMapping("/prodi/{id}/kode-pddikti")
    String kode(@PathVariable UUID id, @RequestParam String kode, RedirectAttributes redirect) {
        return aksi(id, redirect, "Kode PDDikti dicatat.", () -> layanan.kodePddikti(id, kode));
    }

    @PostMapping("/prodi/{id}/akreditasi")
    String akreditasi(@PathVariable UUID id, @RequestParam String lembaga, @RequestParam String nomor,
                      @RequestParam String peringkat,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                      @RequestParam UUID keputusanId, @RequestParam(required = false) UUID menggantikan,
                      RedirectAttributes redirect) {
        UUID unit = kueri.detail(id).ringkas().unitId();
        return aksi(id, redirect, "Keputusan akreditasi dicatat.", () -> layanan.catatAkreditasi(
            new LayananProdi.Akreditasi(unit, lembaga, nomor, peringkat, mulai, sampai, keputusanId, menggantikan)));
    }

    @PostMapping("/prodi/{id}/penanggung")
    String penanggung(@PathVariable UUID id, @RequestParam String lembaga,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai, RedirectAttributes redirect) {
        return aksi(id, redirect, "Lembaga akreditasi dicatat.", () -> layanan.tetapkanPenanggung(id, lembaga, mulai));
    }

    @PostMapping("/prodi/{id}/penutupan")
    String tutup(@PathVariable UUID id, @RequestParam UUID keputusanId,
                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate berhentiMenerima,
                 @RequestParam String rencana,
                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate perkiraanSelesai,
                 RedirectAttributes redirect) {
        return aksi(id, redirect, "Penutupan dicatat.", () -> layanan.tutup(id,
            new LayananProdi.Penutupan(keputusanId, berhentiMenerima, rencana, perkiraanSelesai)));
    }

    @PostMapping("/prodi/{id}/sisa")
    String sisa(@PathVariable UUID id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                @RequestParam int jumlah, RedirectAttributes redirect) {
        return aksi(id, redirect, "Jumlah mahasiswa dicatat.", () -> layanan.sisaMahasiswa(id, tanggal, jumlah));
    }

    @PostMapping("/prodi/{id}/ditutup")
    String ditutup(@PathVariable UUID id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                   RedirectAttributes redirect) {
        return aksi(id, redirect, "Program studi ditutup.", () -> layanan.ditutup(id, tanggal));
    }

    // --- The institution's accreditation (PRG-34)

    @PostMapping("/prodi/lembaga-akreditasi")
    String lembagaBaru(@RequestParam String kode, @RequestParam String nama,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                       RedirectAttributes redirect) {
        try {
            layanan.tambahLembaga(kode, nama, mulai);
            redirect.addFlashAttribute("pesan", "Lembaga akreditasi " + nama.strip() + " dicatat.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/prodi";
    }

    @GetMapping("/akreditasi-institusi")
    String institusi(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        UUID unit = kueri.institusi(hariIni());
        model.addAttribute("akreditasi", kueri.akreditasiUnit(unit, hariIni()));
        model.addAttribute("admin", pengguna.boleh(Izin.KELOLA_PRODI));
        pilihan(pengguna, model);
        return "prodi/institusi";
    }

    @PostMapping("/akreditasi-institusi")
    String akreditasiInstitusi(@RequestParam String lembaga, @RequestParam String nomor, @RequestParam String peringkat,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                               @RequestParam UUID keputusanId, @RequestParam(required = false) UUID menggantikan,
                               RedirectAttributes redirect) {
        try {
            layanan.catatAkreditasi(new LayananProdi.Akreditasi(kueri.institusi(hariIni()), lembaga, nomor, peringkat, mulai,
                sampai, keputusanId, menggantikan));
            redirect.addFlashAttribute("pesan", "Keputusan akreditasi institusi dicatat.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/akreditasi-institusi";
    }

    @GetMapping("/prodi/laporan")
    String laporan(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dari,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                   Model model) {
        model.addAttribute("dari", dari);
        model.addAttribute("sampai", sampai);
        if (dari != null && sampai != null) {
            model.addAttribute("l", kueri.laporan(dari, sampai));
        }
        return "prodi/laporan";
    }

    // --- Helpers

    private void pilihan(Pengguna pengguna, Model model) {
        LocalDate t = hariIni();
        model.addAttribute("daftarUnit", organisasi.struktur(t));
        model.addAttribute("daftarOrang", organisasi.orang().stream().filter(o -> o.jenis().equals("pegawai")).toList());
        model.addAttribute("daftarKeputusan", keputusan.pilihan(pengguna));
        model.addAttribute("daftarMasuk", agenda.masuk(t.getYear()));
        model.addAttribute("daftarLembaga", kueri.lembaga());
        model.addAttribute("daftarJenjang", List.of("D3", "D4", "S1", "S2", "S3", "profesi"));
    }

    private String aksi(UUID id, RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/prodi/" + id;
    }

    private String jelaskan(PerubahanDitolak e) {
        return penjelas.jelaskan(e, hariIni());
    }
}
