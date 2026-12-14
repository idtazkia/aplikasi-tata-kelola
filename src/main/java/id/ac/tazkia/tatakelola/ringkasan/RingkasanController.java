package id.ac.tazkia.tatakelola.ringkasan;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.mutu.AksesMutu;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/** The summary of a year for every employee (Module 13, UI-20). */
@Controller
class RingkasanController {

    /** A tab of the page. */
    public enum Bagian {
        indikator("Indikator"), audit("Audit mutu internal"), survei("Survei kepuasan"), akreditasi("Akreditasi"), kewajiban("Kewajiban");

        private final String nama;

        Bagian(String nama) {
            this.nama = nama;
        }

        public String nama() {
            return nama;
        }
    }

    private final KueriRingkasan kueri;
    private final AksesMutu aksesMutu;
    private final Clock jam;

    RingkasanController(KueriRingkasan kueri, AksesMutu aksesMutu, Clock jam) {
        this.kueri = kueri;
        this.aksesMutu = aksesMutu;
        this.jam = jam;
    }

    @GetMapping("/ringkasan")
    String kini() {
        return "redirect:/ringkasan/" + LocalDate.now(jam).getYear();
    }

    @GetMapping("/ringkasan/{tahun}")
    String tahun(@PathVariable String tahun, @RequestParam(required = false) Bagian bagian,
                 @RequestParam(required = false) Integer hal,
                 @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        if (!tahun.matches("[12][0-9]{3}")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        KueriRingkasan.Ringkasan r = kueri.ringkasan(Integer.parseInt(tahun));
        model.addAttribute("r", r);
        model.addAttribute("bagian", bagian == null ? Bagian.indikator : bagian);
        model.addAttribute("daftarBagian", Bagian.values());
        model.addAttribute("indikator", Halaman.dari(r.indikator(), hal));
        model.addAttribute("tahunAkademik", KueriRingkasan.tahunAkademik(r.tahun()));
        // The counts are for everyone; the findings behind them only for those who may read the unit's.
        model.addAttribute("unitTerbaca", !pengguna.boleh(Izin.LIHAT_TEMUAN_AUDIT) ? java.util.Set.<UUID>of()
            : r.audit().stream().map(KueriRingkasan.Audit::unitId).filter(u -> aksesMutu.boleh(pengguna.akunId(), u))
                .collect(Collectors.toSet()));
        model.addAttribute("totalAudit", KueriRingkasan.total(r.audit()));
        model.addAttribute("totalKewajiban", KueriRingkasan.totalKewajiban(r.kewajiban()));
        return "ringkasan";
    }
}
