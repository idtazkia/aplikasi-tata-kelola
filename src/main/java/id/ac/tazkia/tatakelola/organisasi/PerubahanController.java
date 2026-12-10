package id.ac.tazkia.tatakelola.organisasi;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Draft, preview, and enact organization change sets (ORG-21 to ORG-25h).
 */
@Controller
@RequestMapping("/perubahan")
class PerubahanController {

    private final PerubahanService service;
    private final JenisUnitService jenisUnitService;
    private final StrukturService struktur;
    private final OrangService orangService;

    PerubahanController(PerubahanService service, JenisUnitService jenisUnitService,
                        StrukturService struktur, OrangService orangService) {
        this.service = service;
        this.jenisUnitService = jenisUnitService;
        this.struktur = struktur;
        this.orangService = orangService;
    }

    @GetMapping
    String daftar(Model model) {
        model.addAttribute("daftar", service.semua());
        return "perubahan/daftar";
    }

    @GetMapping("/baru")
    String formBaru(Model model) {
        model.addAttribute("form", PerubahanForm.kosong());
        return "perubahan/baru";
    }

    @PostMapping
    String simpanBaru(@Valid @ModelAttribute("form") PerubahanForm form, BindingResult hasil,
                      RedirectAttributes redirect) {
        if (hasil.hasErrors()) {
            return "perubahan/baru";
        }
        UUID id = service.buatDraf(form);
        redirect.addFlashAttribute("pesan", "Draf perubahan dibuat. Tambahkan item perubahan di bawah.");
        return "redirect:/perubahan/" + id;
    }

    @GetMapping("/{id}")
    String rincian(@PathVariable UUID id, Model model) {
        PerubahanService.HeaderPerubahan header = service.cari(id);
        LocalDate tgl = header.tanggalBerlaku();
        model.addAttribute("perubahan", header);
        model.addAttribute("items", service.itemDari(id));
        if ("draf".equals(header.status())) {
            model.addAttribute("pratinjau", service.pratinjau(id));
            model.addAttribute("semuaJenis", jenisUnitService.semuaUrutKode());
            model.addAttribute("unitAktif", struktur.daftarUnitAktif(tgl));
            model.addAttribute("jabatanAktif", struktur.daftarJabatanAktif(tgl));
            model.addAttribute("pemegangAktif", struktur.daftarPemegangAktif(tgl));
            model.addAttribute("semuaOrang", orangService.semuaUrutNama());
        }
        return "perubahan/rincian";
    }

    @PostMapping("/{id}/item/dirikan-unit")
    String dirikanUnit(@PathVariable UUID id,
                       @RequestParam UUID jenisUnitId,
                       @RequestParam String kode,
                       @RequestParam String nama,
                       @RequestParam(required = false) UUID indukId,
                       @RequestParam(required = false) List<UUID> pendahuluIds,
                       RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.DirikanUnit(
            UuidV7.buat(), jenisUnitId, kode.trim(), nama.trim(), indukId,
            pendahuluIds == null ? List.of() : pendahuluIds
        ), redirect);
    }

    @PostMapping("/{id}/item/ubah-nama-unit")
    String ubahNamaUnit(@PathVariable UUID id, @RequestParam UUID unitId,
                        @RequestParam String kode, @RequestParam String nama,
                        RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.UbahNamaUnit(unitId, kode.trim(), nama.trim()), redirect);
    }

    @PostMapping("/{id}/item/pindah-unit")
    String pindahUnit(@PathVariable UUID id, @RequestParam UUID unitId,
                      @RequestParam UUID indukBaruId, RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.PindahUnit(unitId, indukBaruId), redirect);
    }

    @PostMapping("/{id}/item/bubarkan-unit")
    String bubarkanUnit(@PathVariable UUID id, @RequestParam UUID unitId, RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.BubarkanUnit(unitId), redirect);
    }

    @PostMapping("/{id}/item/dirikan-jabatan")
    String dirikanJabatan(@PathVariable UUID id,
                          @RequestParam UUID unitId,
                          @RequestParam String kode,
                          @RequestParam String nama,
                          @RequestParam(required = false) String kodeTawqi,
                          @RequestParam(required = false) UUID atasanId,
                          RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.DirikanJabatan(
            UuidV7.buat(), unitId, kode.trim(), nama.trim(),
            kodeTawqi == null ? "" : kodeTawqi.trim(), atasanId
        ), redirect);
    }

    @PostMapping("/{id}/item/ubah-nama-jabatan")
    String ubahNamaJabatan(@PathVariable UUID id, @RequestParam UUID jabatanId,
                           @RequestParam String kode, @RequestParam String nama,
                           RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.UbahNamaJabatan(jabatanId, kode.trim(), nama.trim()), redirect);
    }

    @PostMapping("/{id}/item/pindah-jabatan")
    String pindahJabatan(@PathVariable UUID id, @RequestParam UUID jabatanId,
                         @RequestParam UUID unitIdBaru, RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.PindahJabatan(jabatanId, unitIdBaru), redirect);
    }

    @PostMapping("/{id}/item/ubah-garis-lapor")
    String ubahGarisLapor(@PathVariable UUID id, @RequestParam UUID jabatanId,
                          @RequestParam(required = false) UUID atasanBaruId,
                          RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.UbahGarisLapor(jabatanId, atasanBaruId), redirect);
    }

    @PostMapping("/{id}/item/hapus-jabatan")
    String hapusJabatan(@PathVariable UUID id, @RequestParam UUID jabatanId, RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.HapusJabatan(jabatanId), redirect);
    }

    @PostMapping("/{id}/item/angkat-pemegang")
    String angkatPemegang(@PathVariable UUID id,
                          @RequestParam UUID jabatanId,
                          @RequestParam UUID orangId,
                          @RequestParam String status,
                          @RequestParam(required = false) LocalDate tanggalSelesai,
                          RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.AngkatPemegang(
            UuidV7.buat(), jabatanId, orangId, status, tanggalSelesai
        ), redirect);
    }

    @PostMapping("/{id}/item/berhentikan-pemegang")
    String berhentikanPemegang(@PathVariable UUID id, @RequestParam UUID pemegangId,
                               RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.BerhentikanPemegang(pemegangId), redirect);
    }

    @PostMapping("/{id}/item/catat-ketidakhadiran")
    String catatKetidakhadiran(@PathVariable UUID id,
                               @RequestParam UUID pemegangId,
                               @RequestParam(required = false) LocalDate tanggalSelesai,
                               RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.CatatKetidakhadiran(
            UuidV7.buat(), pemegangId, tanggalSelesai
        ), redirect);
    }

    @PostMapping("/{id}/item/ubah-gelar")
    String ubahGelar(@PathVariable UUID id,
                     @RequestParam UUID orangId,
                     @RequestParam(required = false) String gelarDepan,
                     @RequestParam(required = false) String gelarBelakang,
                     RedirectAttributes redirect) {
        return tambahItem(id, new ItemPerubahan.UbahGelarOrang(
            orangId,
            gelarDepan == null ? "" : gelarDepan.trim(),
            gelarBelakang == null ? "" : gelarBelakang.trim()
        ), redirect);
    }

    @PostMapping("/{id}/item/{itemId}/hapus")
    String hapusItem(@PathVariable UUID id, @PathVariable UUID itemId, RedirectAttributes redirect) {
        try {
            service.hapusItem(id, itemId);
            redirect.addFlashAttribute("pesan", "Item dihapus dari draf.");
        } catch (PerubahanService.AturanPerubahanException e) {
            redirect.addFlashAttribute("galat", e.getMessage());
        }
        return "redirect:/perubahan/" + id;
    }

    @PostMapping("/{id}/berlakukan")
    String berlakukan(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            service.berlakukan(id);
            redirect.addFlashAttribute("pesan", "Perubahan diberlakukan.");
        } catch (PerubahanService.AturanPerubahanException e) {
            redirect.addFlashAttribute("galat", e.getMessage());
        }
        return "redirect:/perubahan/" + id;
    }

    private String tambahItem(UUID id, ItemPerubahan item, RedirectAttributes redirect) {
        try {
            validasiTeksItem(item);
            service.tambahItem(id, item);
            redirect.addFlashAttribute("pesan", "Item " + item.jenis() + " ditambahkan.");
        } catch (PerubahanService.AturanPerubahanException e) {
            redirect.addFlashAttribute("galat", e.getMessage());
        }
        return "redirect:/perubahan/" + id;
    }

    private static void validasiTeksItem(ItemPerubahan item) {
        switch (item) {
            case ItemPerubahan.DirikanUnit du -> wajibIsi(du.kode(), du.nama());
            case ItemPerubahan.UbahNamaUnit u -> wajibIsi(u.kode(), u.nama());
            case ItemPerubahan.DirikanJabatan dj -> wajibIsi(dj.kode(), dj.nama());
            case ItemPerubahan.UbahNamaJabatan j -> wajibIsi(j.kode(), j.nama());
            default -> {
            }
        }
    }

    private static void wajibIsi(String kode, String nama) {
        if (kode == null || kode.isBlank() || nama == null || nama.isBlank()) {
            throw new PerubahanService.AturanPerubahanException("Kode dan nama wajib diisi.");
        }
    }
}
