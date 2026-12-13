package id.ac.tazkia.tatakelola.ringkasan;

import java.time.Clock;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

/** The summary of a year for every employee (Module 13, UI-20). */
@Controller
class RingkasanController {

    private final KueriRingkasan kueri;
    private final Clock jam;

    RingkasanController(KueriRingkasan kueri, Clock jam) {
        this.kueri = kueri;
        this.jam = jam;
    }

    @GetMapping("/ringkasan")
    String kini() {
        return "redirect:/ringkasan/" + LocalDate.now(jam).getYear();
    }

    @GetMapping("/ringkasan/{tahun}")
    String tahun(@PathVariable String tahun, Model model) {
        if (!tahun.matches("[12][0-9]{3}")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        KueriRingkasan.Ringkasan r = kueri.ringkasan(Integer.parseInt(tahun));
        model.addAttribute("r", r);
        model.addAttribute("tahunAkademik", KueriRingkasan.tahunAkademik(r.tahun()));
        model.addAttribute("totalAudit", KueriRingkasan.total(r.audit()));
        model.addAttribute("totalKewajiban", KueriRingkasan.totalKewajiban(r.kewajiban()));
        return "ringkasan";
    }
}
