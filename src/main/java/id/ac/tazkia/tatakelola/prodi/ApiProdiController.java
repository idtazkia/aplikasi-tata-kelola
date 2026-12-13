package id.ac.tazkia.tatakelola.prodi;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The agent API of the Study programs module (PRG-60; design section 8), for entering the archive:
 * the same service methods as the pages, the same rules and rule codes. Decrees, incoming letters
 * and dossier files go through their own modules' endpoints first and are referred to by id here.
 * Described for agents in {@code docs/api/prodi.md}.
 */
@RestController
@RequestMapping("/api/v1")
public class ApiProdiController {

    record Nama(String nama, String gelar, String rumpun, LocalDate mulai, UUID keputusan) {
    }

    record Pengajuan(String portal, String idPortal, LocalDate tanggal) {
    }

    record Revisi(LocalDate diterima, String permintaan, LocalDate tenggat) {
    }

    record Jawaban(LocalDate dijawab, String jawaban) {
    }

    record Ditolak(UUID naskahMasuk, LocalDate diterima) {
    }

    record Beroperasi(UUID unit, UUID keputusanIzin) {
    }

    record Penanggung(String lembaga, LocalDate mulai) {
    }

    record Lembaga(String kode, String nama, LocalDate mulai) {
    }

    record Dibuat(UUID id) {
    }

    private final LayananProdi layanan;
    private final KueriProdi kueri;
    private final Clock jam;

    ApiProdiController(LayananProdi layanan, KueriProdi kueri, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.jam = jam;
    }

    @GetMapping("/prodi")
    List<KueriProdi.Ringkas> daftar(@RequestParam LocalDate tanggal) {
        return kueri.daftar(tanggal);
    }

    @GetMapping("/prodi/{id}")
    KueriProdi.Detail detail(@PathVariable UUID id) {
        return kueri.detail(id);
    }

    @GetMapping("/lembaga-akreditasi")
    List<KueriProdi.KueriPilihan> lembaga() {
        return kueri.lembaga();
    }

    @PostMapping("/lembaga-akreditasi")
    ResponseEntity<Void> lembagaBaru(@RequestBody Lembaga l) {
        layanan.tambahLembaga(l.kode(), l.nama(), l.mulai());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/prodi/usulan")
    ResponseEntity<Dibuat> usulan(@RequestBody LayananProdi.Usulan u) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.usulkan(u)));
    }

    @PostMapping("/prodi/terpasang")
    ResponseEntity<Dibuat> terpasang(@RequestBody LayananProdi.Terpasang p) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.catatTerpasang(p)));
    }

    @PostMapping("/prodi/{id}/nama")
    ResponseEntity<Void> nama(@PathVariable UUID id, @RequestBody Nama n) {
        layanan.gantiNama(id, n.nama(), n.gelar(), n.rumpun(), n.mulai(), n.keputusan());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/prodi/{id}/pengajuan")
    ResponseEntity<Dibuat> pengajuan(@PathVariable UUID id, @RequestBody Pengajuan p) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.ajukan(id, p.portal(), p.idPortal(), p.tanggal())));
    }

    @PostMapping("/prodi/pengajuan/{id}/revisi")
    ResponseEntity<Dibuat> revisi(@PathVariable UUID id, @RequestBody Revisi r) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.mintaRevisi(id, r.diterima(), r.permintaan(), r.tenggat())));
    }

    @PostMapping("/prodi/revisi/{id}/jawab")
    ResponseEntity<Void> jawab(@PathVariable UUID id, @RequestBody Jawaban j) {
        layanan.jawabRevisi(id, j.dijawab(), j.jawaban());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/prodi/{id}/ditolak")
    ResponseEntity<Void> ditolak(@PathVariable UUID id, @RequestBody Ditolak d) {
        layanan.ditolak(id, d.naskahMasuk(), d.diterima());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/prodi/{id}/beroperasi")
    ResponseEntity<Void> beroperasi(@PathVariable UUID id, @RequestBody Beroperasi b) {
        layanan.beroperasi(id, b.unit(), b.keputusanIzin());
        return ResponseEntity.noContent().build();
    }

    /** A decision of a program's unit or of the institution's unit (A5). */
    @PostMapping("/akreditasi")
    ResponseEntity<Dibuat> akreditasi(@RequestBody LayananProdi.Akreditasi a) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.catatAkreditasi(a)));
    }

    @PostMapping("/prodi/{id}/penanggung")
    ResponseEntity<Void> penanggung(@PathVariable UUID id, @RequestBody Penanggung p) {
        layanan.tetapkanPenanggung(id, p.lembaga(), p.mulai());
        return ResponseEntity.noContent().build();
    }
}
