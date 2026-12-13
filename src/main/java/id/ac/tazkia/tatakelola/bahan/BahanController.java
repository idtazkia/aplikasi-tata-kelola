package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.mutu.KueriMutu;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.LayananAgenda;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Pages of interview material (design section 7). Material the reader may not open answers 404 (E13). */
@Controller
class BahanController {

    private final KueriBahan kueri;
    private final LayananBahan layanan;
    private final AksesBahan akses;
    private final AksesLembar aksesLembar;
    private final KueriLembar lembar;
    private final KueriStrategi strategi;
    private final KueriMutu mutu;
    private final LayananAgenda agenda;
    private final KueriOrganisasi organisasi;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    BahanController(KueriBahan kueri, LayananBahan layanan, AksesBahan akses, AksesLembar aksesLembar, KueriLembar lembar, KueriStrategi strategi,
                    KueriMutu mutu, LayananAgenda agenda, KueriOrganisasi organisasi, PenjelasPenolakan penjelas, Clock jam) {
        this.kueri = kueri;
        this.layanan = layanan;
        this.akses = akses;
        this.aksesLembar = aksesLembar;
        this.lembar = lembar;
        this.strategi = strategi;
        this.mutu = mutu;
        this.agenda = agenda;
        this.organisasi = organisasi;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    @GetMapping("/bahan")
    String daftar(@RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", Halaman.dari(kueri.terbuka(pengguna.akunId()).stream()
            .map(b -> new Baris(b, kueri.terbit(b.id()).orElseThrow())).toList(), hal));
        return "bahan/bahan-daftar";
    }

    record Baris(KueriBahan.Bahan bahan, KueriBahan.Versi versi) {
    }

    enum TampilanBahan { isi, perubahan }

    /** As its group reads it; quality assurance also sees what has changed since. */
    @GetMapping("/bahan/{id}")
    @Tindakan(value = "tarik", bila = "menarik")
    String baca(@PathVariable UUID id, @RequestParam(required = false) TampilanBahan tampilan, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriBahan.Bahan b = ada(() -> kueri.bahan(id));
        if (!akses.boleh(pengguna.akunId(), id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        boolean pengelola = aksesLembar.pengelola(pengguna.akunId());
        KueriBahan.Versi v = kueri.terbit(id).orElse(null);
        if (v == null) {
            return "redirect:/bahan/" + id + "/ubah";
        }
        model.addAttribute("b", b);
        model.addAttribute("v", v);
        model.addAttribute("bagian", kueri.isi(v.id()).bagian());
        model.addAttribute("pengelola", pengelola);
        model.addAttribute("menarik", pengelola && !b.ditarik());
        model.addAttribute("adaDraf", kueri.draf(id).isPresent());
        model.addAttribute("perubahan", pengelola && !b.ditarik() ? kueri.perubahan(v.id()) : List.of());
        model.addAttribute("tampilan", pengelola && tampilan != null ? tampilan : TampilanBahan.isi);
        model.addAttribute("keperluan", Rujukan.halaman(b.keperluan()));
        return "bahan/bahan-baca";
    }

    enum TampilanSusunan { susunan, pratinjau }

    @GetMapping("/bahan/{id}/ubah")
    @Tindakan(value = "keterangan", bila = "menyusun")
    @Tindakan(value = "bagian", bila = "menyusun")
    @Tindakan(value = "isi", bila = "berbagian")
    String ubah(@PathVariable UUID id, @RequestParam(required = false) UUID bagian,
                @RequestParam(required = false) TampilanSusunan tampilan, Model model) {
        KueriBahan.Bahan b = ada(() -> kueri.bahan(id));
        KueriBahan.Versi v = kueri.draf(id).orElse(null);
        if (v == null || b.ditarik()) {
            return "redirect:/bahan/" + id;
        }
        LocalDate t = LocalDate.now(jam);
        model.addAttribute("b", b);
        model.addAttribute("v", v);
        List<KueriBahan.Susunan> bagianDraf = kueri.susunan(v.id());
        model.addAttribute("bagianDraf", bagianDraf);
        model.addAttribute("menyusun", true);
        model.addAttribute("berbagian", !bagianDraf.isEmpty());
        model.addAttribute("tampilan", tampilan == null ? TampilanSusunan.susunan : tampilan);
        model.addAttribute("bagianTerpilih", bagian);
        model.addAttribute("halamanKeperluan", "/bahan/keperluan/" + b.keperluan().replace(':', '/'));
        model.addAttribute("daftarLembar", lembar.terbit(null).stream().filter(l -> l.status().equals("terbit")).toList());
        model.addAttribute("daftarUnit", organisasi.struktur(t));
        model.addAttribute("unitProgram", b.programUnitId());
        model.addAttribute("daftarIndikator", strategi.indikator(t));
        model.addAttribute("daftarSurvei", mutu.daftarSurvei().stream().filter(s -> s.minimum() != null && !s.kurang()).toList());
        model.addAttribute("daftarDokumen", agenda.dokumen());
        model.addAttribute("daftarTemuan", kueri.pilihanTemuan());
        try {
            model.addAttribute("pratinjau", layanan.susun(v.id()).bagian());
        } catch (PerubahanDitolak e) {
            model.addAttribute("halangan", e.getMessage());
        }
        return "bahan/bahan-ubah";
    }

    @PostMapping("/bahan/keperluan/{jenis}/{id}/susun")
    String buat(@PathVariable String jenis, @PathVariable UUID id, @RequestParam(required = false) String kelompok,
                @RequestParam(required = false) UUID programId, @RequestParam(required = false) List<UUID> unitId,
                @RequestParam(required = false) String judul, @RequestParam(required = false) String kegiatan,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate selesai, RedirectAttributes redirect) {
        if (!LayananPermintaanData.KEPERLUAN.contains(jenis)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        try {
            UUID b = layanan.buat(Rujukan.dari(jenis, id), kelompok, programId, unitId == null ? List.of() : unitId,
                new LayananBahan.Kepala(judul, kegiatan, mulai, selesai));
            return "redirect:/bahan/" + b + "/ubah";
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
            return "redirect:/bahan/keperluan/" + jenis + "/" + id;
        }
    }

    @PostMapping("/bahan/{id}/kepala")
    String kepala(@PathVariable UUID id, @RequestParam(required = false) String judul, @RequestParam(required = false) String kegiatan,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate selesai, RedirectAttributes redirect) {
        return aksi("/bahan/" + id + "/ubah", redirect, "Keterangan diubah.",
            () -> layanan.ubahKepala(id, new LayananBahan.Kepala(judul, kegiatan, mulai, selesai)));
    }

    @PostMapping("/bahan/{id}/bagian")
    String tambahBagian(@PathVariable UUID id, @RequestParam(required = false) String judul, RedirectAttributes redirect) {
        return aksi("/bahan/" + id + "/ubah", redirect, "Bagian ditambahkan.", () -> layanan.tambahBagian(id, judul));
    }

    @PostMapping("/bahan/{id}/bagian/{bagian}/hapus")
    String hapusBagian(@PathVariable UUID id, @PathVariable UUID bagian, RedirectAttributes redirect) {
        return aksi("/bahan/" + id + "/ubah", redirect, "Bagian dihapus.", () -> layanan.hapusBagian(id, bagian));
    }

    @PostMapping("/bahan/{id}/butir")
    String tambahButir(@PathVariable UUID id, @RequestParam UUID bagian, @RequestParam String jenis, @RequestParam(required = false) String rujukan,
                       @RequestParam(required = false) UUID unitId, @RequestParam(required = false) String periode,
                       @RequestParam(required = false) String teks, RedirectAttributes redirect) {
        return aksi("/bahan/" + id + "/ubah", redirect, "Isi ditambahkan.",
            () -> layanan.tambahButir(id, bagian, jenis, rujukan, unitId, periode, teks));
    }

    @PostMapping("/bahan/{id}/butir/{butir}/hapus")
    String hapusButir(@PathVariable UUID id, @PathVariable UUID butir, RedirectAttributes redirect) {
        return aksi("/bahan/" + id + "/ubah", redirect, "Isi dihapus.", () -> layanan.hapusButir(id, butir));
    }

    @PostMapping("/bahan/{id}/terbitkan")
    String terbitkan(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi("/bahan/" + id, redirect, "Bahan diterbitkan.", () -> layanan.terbitkan(id));
    }

    @PostMapping("/bahan/{id}/pengganti")
    String pengganti(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi("/bahan/" + id + "/ubah", redirect, "Pengganti disusun dari versi yang terbit.", () -> layanan.mulaiPengganti(id));
    }

    @PostMapping("/bahan/{id}/tarik")
    String tarik(@PathVariable UUID id, @RequestParam(required = false) String alasan, RedirectAttributes redirect) {
        return aksi("/bahan/" + id, redirect, "Bahan ditarik.", () -> layanan.tarik(id, alasan));
    }

    private static <T> T ada(Supplier<T> cari) {
        try {
            return cari.get();
        } catch (PerubahanDitolak e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private String aksi(String ke, RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:" + ke;
    }
}
