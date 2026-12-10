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
 * List, create, edit, and delete unit types along with their allowed parent types (ORG-01, ORG-02,
 * ORG-28). Every successful POST redirects (Post/Redirect/Get), so reloading the page after saving
 * does not submit the form again.
 */
@Controller
@RequestMapping("/jenis-unit")
class JenisUnitController {

    private final JenisUnitService service;

    JenisUnitController(JenisUnitService service) {
        this.service = service;
    }

    @GetMapping
    String daftar(Model model) {
        model.addAttribute("daftar", service.semuaUrutKode());
        model.addAttribute("aturanInduk", service.petaAturanInduk());
        return "jenis-unit/daftar";
    }

    @GetMapping("/baru")
    String formBaru(Model model) {
        model.addAttribute("form", JenisUnitForm.kosong());
        model.addAttribute("semuaJenis", service.semuaUrutKode());
        return "jenis-unit/form";
    }

    @PostMapping
    String simpanBaru(@Valid @ModelAttribute("form") JenisUnitForm form, BindingResult hasil,
                      Model model, RedirectAttributes redirect) {
        if (hasil.hasErrors() || !simpan(() -> service.simpanBaru(form), hasil)) {
            model.addAttribute("semuaJenis", service.semuaUrutKode());
            return "jenis-unit/form";
        }
        redirect.addFlashAttribute("pesan", "Jenis unit " + form.kode() + " disimpan.");
        return "redirect:/jenis-unit";
    }

    @GetMapping("/{id}/ubah")
    String formUbah(@PathVariable UUID id, Model model) {
        JenisUnit jenis = service.cari(id);
        model.addAttribute("form", JenisUnitForm.dari(jenis, service.indukIds(id)));
        model.addAttribute("id", id);
        model.addAttribute("semuaJenis", service.semuaUrutKode());
        return "jenis-unit/form";
    }

    @PostMapping("/{id}")
    String simpanUbah(@PathVariable UUID id, @Valid @ModelAttribute("form") JenisUnitForm form,
                      BindingResult hasil, Model model, RedirectAttributes redirect) {
        model.addAttribute("id", id);
        if (hasil.hasErrors() || !simpan(() -> service.simpanUbah(id, form), hasil)) {
            model.addAttribute("semuaJenis", service.semuaUrutKode());
            return "jenis-unit/form";
        }
        redirect.addFlashAttribute("pesan", "Jenis unit " + form.kode() + " diubah.");
        return "redirect:/jenis-unit";
    }

    @PostMapping("/{id}/hapus")
    String hapus(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            String kode = service.hapus(id);
            redirect.addFlashAttribute("pesan", "Jenis unit " + kode + " dihapus.");
        } catch (DataIntegrityViolationException e) {
            String kode = service.cari(id).getKode();
            redirect.addFlashAttribute("galat",
                "Jenis unit " + kode + " tidak dapat dihapus karena masih dipakai.");
        }
        return "redirect:/jenis-unit";
    }

    /**
     * Runs a save action and translates expected domain/constraint rejections into field errors.
     * No existsByKode() check first: between the check and the save another user could take the
     * same code. The unique constraint decides (ADR-0003).
     */
    private boolean simpan(Runnable aksi, BindingResult hasil) {
        try {
            aksi.run();
            return true;
        } catch (JenisUnitService.IndukTidakDitemukanException e) {
            hasil.rejectValue("indukIds", "tidak_sah", "jenis induk tidak ditemukan");
            return false;
        } catch (JenisUnitService.AturanIndukDipakaiException e) {
            hasil.rejectValue("indukIds", "dipakai",
                "aturan induk " + e.kodeInduk() + " masih dipakai oleh unit yang ada");
            return false;
        } catch (DataIntegrityViolationException e) {
            if (!"jenis_unit_kode_unik".equals(namaConstraint(e))) {
                throw e;
            }
            hasil.rejectValue("kode", "ganda", "kode sudah dipakai");
            return false;
        }
    }

    /** Name of the violated database constraint, as Hibernate reports it; null if none. */
    private static String namaConstraint(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve) {
                return cve.getConstraintName();
            }
        }
        return null;
    }
}
