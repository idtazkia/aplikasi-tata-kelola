package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * Interview material through the agent API: reading, and composing drafts. Publishing, replacing,
 * and withdrawing are done by a person on the pages. Guide: {@code docs/api/bahan.md}.
 */
@RestController
@RequestMapping("/api/v1/bahan")
public class ApiBahanController {

    record Baru(String keperluan, String kelompok, UUID programId, List<UUID> unitId, String judul, String kegiatan, LocalDate mulai,
                LocalDate selesai) {
    }

    record Susunan(List<LayananBahan.BagianDraf> bagian) {
    }

    record Terbit(KueriBahan.Bahan bahan, KueriBahan.Versi versi, IsiBahan isi) {
    }

    /** {@code halangan}: what keeps the draft from being published now; null when nothing does. */
    record Draf(KueriBahan.Versi versi, List<KueriBahan.Bagian> bagian, String halangan) {
    }

    record Dibuat(UUID id) {
    }

    private final KueriBahan kueri;
    private final LayananBahan layanan;
    private final AksesBahan akses;

    ApiBahanController(KueriBahan kueri, LayananBahan layanan, AksesBahan akses) {
        this.kueri = kueri;
        this.layanan = layanan;
        this.akses = akses;
    }

    @GetMapping("/terbit")
    List<KueriBahan.Bahan> terbit() {
        return kueri.terbuka(Pelaku.wajib());
    }

    /** Material the account may not open, or that was never published, answers as if it did not exist. */
    @GetMapping("/{id}")
    Terbit satu(@PathVariable UUID id) {
        KueriBahan.Bahan b = kueri.bahan(id);
        if (!akses.boleh(Pelaku.wajib(), id)) {
            throw tidakAda(id);
        }
        KueriBahan.Versi v = kueri.terbit(id).orElseThrow(() -> tidakAda(id));
        return new Terbit(b, v, kueri.isi(v.id()));
    }

    @GetMapping("/{id}/draf")
    Draf draf(@PathVariable UUID id) {
        KueriBahan.Versi v = kueri.draf(id)
            .orElseThrow(() -> new PerubahanDitolak("draf_bahan_tidak_ada", "Bahan wawancara " + id + " tidak memiliki draf."));
        String halangan = null;
        try {
            layanan.susun(v.id());
        } catch (PerubahanDitolak e) {
            halangan = e.getMessage();
        }
        return new Draf(v, kueri.bagian(v.id()), halangan);
    }

    @PostMapping("/draf")
    ResponseEntity<Dibuat> buat(@RequestBody Baru b) {
        UUID id = layanan.buat(b.keperluan(), b.kelompok(), b.programId(), b.unitId() == null ? List.of() : b.unitId(),
            new LayananBahan.Kepala(b.judul(), b.kegiatan(), b.mulai(), b.selesai()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new Dibuat(id));
    }

    @PutMapping("/{id}/draf")
    Draf susun(@PathVariable UUID id, @RequestBody Susunan s) {
        if (s.bagian() == null) {
            throw new PerubahanDitolak("susunan_bahan_wajib", "Daftar bagian wajib diisi.");
        }
        layanan.gantiSusunan(id, s.bagian());
        return draf(id);
    }

    private static PerubahanDitolak tidakAda(UUID id) {
        return new PerubahanDitolak("bahan_tidak_ada", "Bahan wawancara " + id + " tidak ada.");
    }
}
