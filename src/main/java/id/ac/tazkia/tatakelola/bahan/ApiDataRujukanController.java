package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The agent API of reference data: reads published sheets and drafts new ones. Sending the memo for
 * signature and confirming an existing source are done by a person on the pages. Described for
 * agents in {@code docs/api/data-rujukan.md}.
 */
@RestController
@RequestMapping("/api/v1/data-rujukan")
public class ApiDataRujukanController {

    record Isi(KueriLembar.Lembar lembar, List<KueriLembar.Baris> baris) {
    }

    record TopikUnit(KueriLembar.Topik topik, KueriLembar.Lembar versiTerakhir) {
    }

    record TopikBaru(String nama) {
    }

    record VersiBaru(LocalDate perTanggal) {
    }

    record Ubah(LocalDate perTanggal, List<KueriLembar.Baris> baris) {
    }

    record Dibuat(UUID id) {
    }

    private final KueriLembar kueri;
    private final LayananLembar layanan;
    private final AksesLembar akses;

    ApiDataRujukanController(KueriLembar kueri, LayananLembar layanan, AksesLembar akses) {
        this.kueri = kueri;
        this.layanan = layanan;
        this.akses = akses;
    }

    @GetMapping
    List<KueriLembar.Lembar> terbit(@RequestParam(required = false) String cari) {
        return kueri.terbit(cari);
    }

    /** A draft the account may not read answers as if it did not exist. */
    @GetMapping("/lembar/{id}")
    Isi lembar(@PathVariable UUID id) {
        KueriLembar.Lembar l = kueri.lembar(id);
        if (!akses.boleh(Pelaku.wajib(), new Rujukan.Bagian("lembar", id))) {
            throw new PerubahanDitolak("lembar_tidak_ada", "Lembar data rujukan " + id + " tidak ada.");
        }
        return new Isi(l, kueri.baris(id));
    }

    @GetMapping("/unit/{unit}/topik")
    List<TopikUnit> topik(@PathVariable UUID unit) {
        boolean terlibat = akses.mengisi(Pelaku.wajib(), unit) || akses.pengelola(Pelaku.wajib());
        return kueri.topikUnit(unit).entrySet().stream()
            .map(e -> new TopikUnit(e.getKey(), terlibat || e.getValue() == null || e.getValue().pernahTerbit() ? e.getValue() : null)).toList();
    }

    @PostMapping("/unit/{unit}/topik")
    ResponseEntity<Dibuat> tambahTopik(@PathVariable UUID unit, @RequestBody TopikBaru t) {
        return dibuat(layanan.tambahTopik(unit, t.nama()));
    }

    @PostMapping("/topik/{id}/lembar")
    ResponseEntity<Dibuat> mulai(@PathVariable UUID id, @RequestBody VersiBaru v) {
        return dibuat(layanan.mulaiVersi(id, v.perTanggal()));
    }

    @PutMapping("/lembar/{id}")
    Isi ubah(@PathVariable UUID id, @RequestBody Ubah u) {
        if (u.baris() == null) {
            throw new PerubahanDitolak("lembar_kosong", "Daftar baris wajib diisi.");
        }
        layanan.simpan(id, u.perTanggal(), u.baris());
        return lembar(id);
    }

    @PostMapping("/lembar/{id}/memo")
    ResponseEntity<Dibuat> memo(@PathVariable UUID id, @RequestBody LayananLembar.Memo m) {
        return dibuat(layanan.buatMemo(id, m));
    }

    private static ResponseEntity<Dibuat> dibuat(UUID id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(new Dibuat(id));
    }
}
