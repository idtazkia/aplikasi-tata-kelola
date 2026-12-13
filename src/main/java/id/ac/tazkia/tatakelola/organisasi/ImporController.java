package id.ac.tazkia.tatakelola.organisasi;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tools.jackson.core.JacksonException;

/** The import route (ORG-25h) as a page: upload a history file into an empty application. */
@Controller
@RequestMapping("/impor")
class ImporController {

    private final ImporSejarah impor;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    ImporController(ImporSejarah impor, PenjelasPenolakan penjelas, Clock jam) {
        this.impor = impor;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    @GetMapping
    String form() {
        return "impor/form";
    }

    @PostMapping
    String impor(@RequestParam MultipartFile berkas, RedirectAttributes redirect) throws IOException {
        try (InputStream in = berkas.getInputStream()) {
            ImporSejarah.Hasil hasil = impor.impor(in);
            redirect.addFlashAttribute("pesan", hasil.perubahan().size() + " perubahan organisasi diimpor.");
            return "redirect:/perubahan";
        } catch (ImporSejarah.ImporBerhenti e) {
            redirect.addFlashAttribute("galat", "Impor berhenti pada perubahan ke-%d, \"%s\". %s".formatted(
                e.getUrutan(), e.getJudul(), penjelas.jelaskan(e.getSebab(), LocalDate.now(jam))));
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        } catch (IllegalArgumentException | JacksonException e) {
            redirect.addFlashAttribute("galat", "File tidak sesuai format: " + e.getMessage());
        }
        return "redirect:/impor";
    }
}
