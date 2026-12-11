package id.ac.tazkia.tatakelola.kewajiban;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The agent API of the Obligations module (OBL-51; design section 7): reading obligations and
 * occurrences, and entering past cycles from the archive with the same service methods and rule
 * codes as the pages. Activities are entered through the Activities API first and referred to by
 * id. Described for agents in {@code docs/api/kewajiban.md}.
 */
@RestController
@RequestMapping("/api/v1")
public class ApiKewajibanController {

    record Arsip(String kode, UUID unit, String periode, LocalDate tanggal, UUID kegiatan) {
    }

    record Kalender(String tahunAkademik, List<LayananKewajiban.Semester> semester, UUID kegiatan, LocalDate ditandatangani) {
    }

    record Mulai(LocalDate mulai, LayananKewajiban.Isian isian) {
    }

    record Dibuat(UUID id) {
    }

    private final LayananKewajiban layanan;
    private final KueriKewajiban kueri;

    ApiKewajibanController(LayananKewajiban layanan, KueriKewajiban kueri) {
        this.layanan = layanan;
        this.kueri = kueri;
    }

    @GetMapping("/kewajiban")
    List<KueriKewajiban.Kewajiban> daftar(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal) {
        return kueri.daftar(tanggal);
    }

    @GetMapping("/kewajiban/jatuh-tempo")
    List<KueriKewajiban.JatuhTempo> jatuhTempo(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dari,
                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                                               @RequestParam(required = false) UUID unit,
                                               @RequestParam(required = false) String status) {
        return kueri.kalender(dari, sampai, unit, null, status);
    }

    @GetMapping("/kewajiban/jatuh-tempo/{id}")
    KueriKewajiban.JatuhTempo satu(@PathVariable UUID id) {
        return kueri.jatuhTempo(id);
    }

    @PostMapping("/kewajiban")
    ResponseEntity<Dibuat> tambah(@RequestBody Mulai m) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.tambah(m.isian(), m.mulai())));
    }

    @PostMapping("/kewajiban/jatuh-tempo/arsip")
    ResponseEntity<Dibuat> arsip(@RequestBody Arsip a) {
        return ResponseEntity.status(201)
            .body(new Dibuat(layanan.catatArsip(a.kode(), a.unit(), a.periode(), a.tanggal(), a.kegiatan())));
    }

    @PostMapping("/kalender-akademik/arsip")
    ResponseEntity<Dibuat> kalender(@RequestBody Kalender k) {
        return ResponseEntity.status(201)
            .body(new Dibuat(layanan.catatKalenderArsip(k.tahunAkademik(), k.semester(), k.kegiatan(), k.ditandatangani())));
    }
}
