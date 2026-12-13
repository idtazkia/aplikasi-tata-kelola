package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * List, create, edit, and delete unit types. Every successful POST redirects (Post/Redirect/Get),
 * so reloading the page after saving does not submit the form again.
 */
@Controller
@RequestMapping("/jenis-unit")
class JenisUnitController {

    private final JenisUnitRepository repo;
    private final LayananKoreksi koreksi;
    private final PenjelasPenolakan penjelas;
    private final java.time.Clock jam;

    JenisUnitController(JenisUnitRepository repo, LayananKoreksi koreksi, PenjelasPenolakan penjelas, java.time.Clock jam) {
        this.repo = repo;
        this.koreksi = koreksi;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    @GetMapping
    String daftar(@RequestParam(required = false) Integer hal, Model model) {
        model.addAttribute("daftar", Halaman.dari(repo.findAllByOrderByKode(), hal));
        return "jenis-unit/daftar";
    }

    @GetMapping("/baru")
    String formBaru(Model model) {
        model.addAttribute("form", JenisUnitForm.kosong());
        return "jenis-unit/form";
    }

    @PostMapping
    String simpanBaru(@Valid @ModelAttribute("form") JenisUnitForm form, BindingResult hasil,
                      RedirectAttributes redirect) {
        if (hasil.hasErrors()) {
            return "jenis-unit/form";
        }
        if (!simpan(new JenisUnit(form.kode(), form.nama()), hasil)) {
            return "jenis-unit/form";
        }
        redirect.addFlashAttribute("pesan", "Jenis unit " + form.kode() + " disimpan.");
        return "redirect:/jenis-unit";
    }

    @GetMapping("/{id}/ubah")
    String formUbah(@PathVariable UUID id, Model model) {
        model.addAttribute("form", JenisUnitForm.dari(cari(id)));
        model.addAttribute("id", id);
        return "jenis-unit/form";
    }

    @PostMapping("/{id}")
    String simpanUbah(@PathVariable UUID id, @Valid @ModelAttribute("form") JenisUnitForm form,
                      BindingResult hasil, Model model, RedirectAttributes redirect) {
        model.addAttribute("id", id);
        if (hasil.hasErrors()) {
            return "jenis-unit/form";
        }
        JenisUnit jenis = cari(id);
        jenis.ubah(form.kode(), form.nama());
        if (!simpan(jenis, hasil)) {
            return "jenis-unit/form";
        }
        redirect.addFlashAttribute("pesan", "Jenis unit " + form.kode() + " diubah.");
        return "redirect:/jenis-unit";
    }

    /** A type in use is refused by the database's references (ORG-28); the refusal is shown, not thrown. */
    @PostMapping("/{id}/hapus")
    String hapus(@PathVariable UUID id, RedirectAttributes redirect) {
        JenisUnit jenis = cari(id);
        try {
            koreksi.hapusJenisUnit(id);
            redirect.addFlashAttribute("pesan", "Jenis unit " + jenis.getKode() + " dihapus.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, java.time.LocalDate.now(jam)));
        }
        return "redirect:/jenis-unit";
    }

    /**
     * Saves and reports a duplicate code as a form error. No existsByKode() check first: between
     * the check and the save another user could take the same code. The unique constraint
     * decides (ADR-0003), and its refusal becomes a message on the field.
     */
    private boolean simpan(JenisUnit jenis, BindingResult hasil) {
        try {
            repo.saveAndFlush(jenis);
            return true;
        } catch (DataIntegrityViolationException e) {
            if (!"jenis_unit_kode_unik".equals(namaConstraint(e))) {
                throw e;
            }
            hasil.rejectValue("kode", "ganda", "kode sudah digunakan");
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

    private JenisUnit cari(UUID id) {
        return repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "jenis unit " + id + " tidak ada"));
    }
}
