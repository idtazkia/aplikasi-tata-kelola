package id.ac.tazkia.tatakelola.strategi;

import java.math.BigDecimal;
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
 * The agent API of the Strategy module (STR-15, STR-16, STR-60; design section 8): reading plans,
 * links, indicators, realization, and findings; filing suspected findings; entering the current
 * documents with the same service methods and rule codes as the pages. Described for agents in
 * {@code docs/api/strategi.md}.
 */
@RestController
@RequestMapping("/api/v1/strategi")
public class ApiStrategiController {

    record Versi(KueriStrategi.Versi versi, List<KueriStrategi.Pernyataan> pernyataan, List<KueriStrategi.Turunan> turunan,
                 List<KueriStrategi.IndikatorRencana> indikator, List<KueriStrategi.Target> target,
                 List<KueriStrategi.Temuan> temuan, List<KueriStrategi.Dugaan> dugaan) {
    }

    record Tautan(String atasRencana, String atasKode, String kontribusi) {
    }

    record Kutip(UUID pernyataan, String indikator, String klasifikasi) {
    }

    record Indikator(LocalDate mulai, LayananStrategi.IsianIndikator isian) {
    }

    record Capaian(String indikator, UUID unit, String periode, BigDecimal nilai, String peringkat, List<String> bukti,
                   Boolean baseline) {
    }

    record Dugaan(String jenis, List<String> subjek, String alasan) {
    }

    record Keputusan(UUID keputusan) {
    }

    record Dibuat(UUID id) {
    }

    private final LayananStrategi layanan;
    private final KueriStrategi kueri;

    ApiStrategiController(LayananStrategi layanan, KueriStrategi kueri) {
        this.layanan = layanan;
        this.kueri = kueri;
    }

    @GetMapping("/rencana")
    List<KueriStrategi.Rencana> rencana() {
        return kueri.rencana();
    }

    @GetMapping("/rencana/{id}/versi")
    List<KueriStrategi.Versi> versiRencana(@PathVariable UUID id) {
        kueri.rencana(id);
        return kueri.versiRencana(id);
    }

    @GetMapping("/versi/{id}")
    Versi versi(@PathVariable UUID id) {
        return new Versi(kueri.versi(id), kueri.pernyataan(id), kueri.turunan(id), kueri.indikatorRencana(id), kueri.target(id),
            kueri.temuan(id), kueri.dugaanVersi(id));
    }

    @GetMapping("/temuan")
    List<KueriStrategi.Temuan> temuan(@RequestParam UUID versi) {
        return kueri.temuan(versi);
    }

    @GetMapping("/pernyataan/{id}/jejak")
    KueriStrategi.Jejak jejak(@PathVariable UUID id) {
        return kueri.jejak(id);
    }

    @GetMapping("/indikator")
    List<KueriStrategi.Indikator> indikator(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal) {
        return kueri.indikator(tanggal);
    }

    @GetMapping("/capaian")
    KueriStrategi.Nilai capaian(@RequestParam String indikator, @RequestParam UUID unit, @RequestParam String periode) {
        return kueri.nilai(indikator, unit, periode);
    }

    @GetMapping("/capaian/laporan")
    List<KueriStrategi.BarisCapaian> laporan(@RequestParam String periode,
                                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal) {
        return kueri.laporan(periode, tanggal);
    }

    @GetMapping("/dugaan")
    List<KueriStrategi.Dugaan> dugaan() {
        return kueri.dugaan();
    }

    @PostMapping("/dugaan")
    ResponseEntity<Dibuat> ajukanDugaan(@RequestBody Dugaan d) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.ajukanDugaan(d.jenis(), d.subjek(), d.alasan())));
    }

    /** Creates a plan and its first draft; the answer is the draft's id. */
    @PostMapping("/rencana")
    ResponseEntity<Dibuat> buatRencana(@RequestBody LayananStrategi.IsianRencana r) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.buatRencana(r)));
    }

    @PostMapping("/versi/{id}/pernyataan")
    ResponseEntity<Dibuat> pernyataan(@PathVariable UUID id, @RequestBody LayananStrategi.IsianPernyataan p) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.tambahPernyataan(id, p)));
    }

    @PostMapping("/pernyataan/{id}/turunan")
    ResponseEntity<Dibuat> tautkan(@PathVariable UUID id, @RequestBody Tautan t) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.tautkan(id, t.atasRencana(), t.atasKode(), t.kontribusi())));
    }

    @PostMapping("/versi/{id}/indikator")
    ResponseEntity<Void> kutip(@PathVariable UUID id, @RequestBody Kutip k) {
        layanan.kutipIndikator(id, k.pernyataan(), k.indikator(), k.klasifikasi());
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/versi/{id}/target")
    ResponseEntity<Void> target(@PathVariable UUID id, @RequestBody LayananStrategi.IsianTarget t) {
        layanan.tetapkanTarget(id, t);
        return ResponseEntity.status(201).build();
    }

    /** Records a version as adopted by a recorded archive or external decree (STR-60). */
    @PostMapping("/versi/{id}/arsip")
    ResponseEntity<Void> arsip(@PathVariable UUID id, @RequestBody Keputusan k) {
        layanan.catatArsip(id, k.keputusan());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/indikator")
    ResponseEntity<Dibuat> tambahIndikator(@RequestBody Indikator i) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.tambahIndikator(i.isian(), i.mulai())));
    }

    @PostMapping("/capaian")
    ResponseEntity<Dibuat> lapor(@RequestBody Capaian c) {
        if (c.baseline() == null) {
            throw new id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak("capaian_baseline_wajib",
                "Nyatakan apakah capaian ini nilai awal: baseline true atau false.");
        }
        return ResponseEntity.status(201).body(new Dibuat(layanan.laporCapaian(new LayananStrategi.IsianCapaian(c.indikator(), c.unit(),
            c.periode(), c.nilai(), c.peringkat(), c.bukti(), null, null, c.baseline()))));
    }
}
