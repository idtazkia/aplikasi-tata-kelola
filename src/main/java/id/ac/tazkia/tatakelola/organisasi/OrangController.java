package id.ac.tazkia.tatakelola.organisasi;

import jakarta.validation.Valid;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * List, create, inspect, correct, and delete persons (ORG-10, ORG-10a, ORG-17, ORG-20, ORG-27).
 */
@Controller
@RequestMapping("/orang")
class OrangController {

    private final OrangService service;

    OrangController(OrangService service) {
        this.service = service;
    }

    @GetMapping
    String daftar(Model model) {
        model.addAttribute("daftar", service.semuaUrutNama());
        return "orang/daftar";
    }

    @GetMapping("/{id}")
    String rincian(@PathVariable UUID id, Model model) {
        model.addAttribute("orang", service.cari(id));
        model.addAttribute("riwayatJabatan", service.riwayatJabatan(id));
        model.addAttribute("riwayatGelar", service.riwayatGelar(id));
        model.addAttribute("riwayatKoreksi", service.riwayatKoreksi(id));
        return "orang/rincian";
    }

    @GetMapping("/baru")
    String formBaru(Model model) {
        model.addAttribute("form", OrangForm.kosong());
        return "orang/form";
    }

    @PostMapping
    String simpanBaru(@Valid @ModelAttribute("form") OrangForm form, BindingResult hasil,
                      RedirectAttributes redirect) {
        if (hasil.hasErrors() || !simpan(() -> service.simpanBaru(form), hasil)) {
            return "orang/form";
        }
        redirect.addFlashAttribute("pesan", "Data " + form.nama().trim() + " disimpan.");
        return "redirect:/orang";
    }

    @GetMapping("/{id}/koreksi")
    String formKoreksi(@PathVariable UUID id, Model model) {
        model.addAttribute("form", OrangForm.dari(service.cari(id)));
        model.addAttribute("id", id);
        return "orang/form";
    }

    @PostMapping("/{id}/koreksi")
    String simpanKoreksi(@PathVariable UUID id, @Valid @ModelAttribute("form") OrangForm form,
                         BindingResult hasil, Model model, RedirectAttributes redirect) {
        model.addAttribute("id", id);
        if (hasil.hasErrors() || !simpan(() -> service.simpanKoreksi(id, form), hasil)) {
            return "orang/form";
        }
        redirect.addFlashAttribute("pesan", "Koreksi untuk " + form.nama().trim() + " disimpan.");
        return "redirect:/orang/" + id;
    }

    @PostMapping("/{id}/hapus")
    String hapus(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            String nama = service.hapus(id);
            redirect.addFlashAttribute("pesan", "Data " + nama + " dihapus.");
        } catch (DataIntegrityViolationException e) {
            String nama = service.cari(id).getNama();
            redirect.addFlashAttribute("galat",
                "Data " + nama + " tidak dapat dihapus karena sudah tercatat pada jabatan atau gelar.");
        }
        return "redirect:/orang";
    }

    private boolean simpan(Runnable aksi, BindingResult hasil) {
        try {
            aksi.run();
            return true;
        } catch (OrangService.ValidasiOrangException e) {
            hasil.rejectValue(e.kolom(), "tidak_sah", e.pesan());
            return false;
        } catch (OrangService.AlasanKoreksiKosongException e) {
            hasil.rejectValue("alasan", "wajib", "alasan koreksi wajib diisi");
            return false;
        } catch (DataIntegrityViolationException e) {
            String constraint = namaConstraint(e);
            if ("orang_email_unik".equals(constraint)) {
                hasil.rejectValue("email", "ganda", "email sudah dipakai");
                return false;
            }
            if ("orang_nip_unik".equals(constraint)) {
                hasil.rejectValue("nip", "ganda", "NIP sudah dipakai");
                return false;
            }
            if ("orang_nidn_unik".equals(constraint)) {
                hasil.rejectValue("nidn", "ganda", "NIDN sudah dipakai");
                return false;
            }
            throw e;
        }
    }

    private static String namaConstraint(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve) {
                return cve.getConstraintName();
            }
        }
        return null;
    }
}
