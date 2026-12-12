package id.ac.tazkia.tatakelola.akreditasi;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Accreditation API for agents (guide {@code docs/api/akreditasi.md}). Acceptance, scores, and
 * zones are a person's judgment and have no endpoint here.
 */
@RestController
@RequestMapping("/api/v1/akreditasi")
public class ApiAkreditasiController {

    record Dibuat(UUID id) {
    }

    record Pernyataan(String rencana, String pernyataan) {
    }

    record Gelombang(String kode, UUID instrumen, LocalDate mulai, LocalDate sampai, Map<String, String> periodeFigur) {
    }

    record Unit(UUID unit) {
    }

    record Tahap(LocalDate tanggal, UUID kegiatan) {
    }

    record Temuan(String tahap, String kriteria, String uraian) {
    }

    record TindakLanjut(String tindakan, UUID jabatan, LocalDate tenggat) {
    }

    record Keputusan(UUID akreditasi) {
    }

    record Bukti(String rujukan) {
    }

    record Absen(String alasan) {
    }

    record DetailInstrumen(KueriAkreditasi.Instrumen instrumen, List<KueriAkreditasi.Kriteria> kriteria, List<KueriAkreditasi.Ambang> ambang,
                           List<KueriAkreditasi.Indikator> indikator, List<KueriAkreditasi.Butir> butir) {
    }

    record DetailGelombang(KueriAkreditasi.Gelombang gelombang, Map<String, String> periodeFigur, List<KueriAkreditasi.Pengajuan> pengajuan,
                           List<KueriAkreditasi.Isian> butirInstitusi) {
    }

    record DetailPengajuan(KueriAkreditasi.Pengajuan pengajuan, List<KueriAkreditasi.Tahap> tahap, List<KueriAkreditasi.Isian> butir,
                           KueriAkreditasi.Perkiraan perkiraan, List<KueriAkreditasi.TemuanAsesmen> temuan) {
    }

    record DetailIsian(KueriAkreditasi.Isian butir, List<KeadaanBukti.Keadaan> saran) {
    }

    private final LayananInstrumen instrumen;
    private final LayananAkreditasi layanan;
    private final LayananPaket paket;
    private final KueriAkreditasi kueri;

    ApiAkreditasiController(LayananInstrumen instrumen, LayananAkreditasi layanan, LayananPaket paket, KueriAkreditasi kueri) {
        this.instrumen = instrumen;
        this.layanan = layanan;
        this.paket = paket;
        this.kueri = kueri;
    }

    @GetMapping("/instrumen")
    List<KueriAkreditasi.Instrumen> daftarInstrumen() {
        return kueri.daftarInstrumen();
    }

    @GetMapping("/instrumen/{id}")
    DetailInstrumen instrumen(@PathVariable UUID id) {
        return new DetailInstrumen(kueri.instrumen(id), kueri.kriteria(id), kueri.ambang(id), kueri.indikator(id), kueri.butir(id));
    }

    @PostMapping("/instrumen")
    ResponseEntity<Dibuat> muat(@RequestBody JsonNode isi) {
        return dibuat(instrumen.muat(isi));
    }

    @PostMapping("/butir/{id}/pernyataan")
    ResponseEntity<Void> petakan(@PathVariable UUID id, @RequestBody Pernyataan p) {
        instrumen.jawabDenganPernyataan(id, p.rencana(), p.pernyataan());
        return ResponseEntity.status(201).build();
    }

    @GetMapping("/gelombang")
    List<KueriAkreditasi.Gelombang> daftarGelombang() {
        return kueri.daftarGelombang();
    }

    @GetMapping("/gelombang/{id}")
    DetailGelombang gelombang(@PathVariable UUID id) {
        return new DetailGelombang(kueri.gelombang(id), kueri.periodeFigur(id), kueri.daftarPengajuan(id), kueri.kesiapanInstitusi(id));
    }

    @PostMapping("/gelombang")
    ResponseEntity<Dibuat> bukaGelombang(@RequestBody Gelombang g) {
        return dibuat(layanan.bukaGelombang(g.kode(), g.instrumen(), g.mulai(), g.sampai(), g.periodeFigur()));
    }

    @PostMapping("/gelombang/{id}/pengajuan")
    ResponseEntity<Dibuat> tambahPengajuan(@PathVariable UUID id, @RequestBody Unit u) {
        return dibuat(layanan.tambahPengajuan(id, u.unit()));
    }

    @GetMapping("/pengajuan/{id}")
    DetailPengajuan pengajuan(@PathVariable UUID id) {
        return new DetailPengajuan(kueri.pengajuan(id), kueri.tahap(id), kueri.kesiapan(id), kueri.perkiraan(id), kueri.temuan(id));
    }

    @PutMapping("/pengajuan/{id}/tahap/{tahap}")
    ResponseEntity<Void> tahap(@PathVariable UUID id, @PathVariable String tahap, @RequestBody Tahap t) {
        layanan.catatTahap(id, tahap, t.tanggal(), t.kegiatan());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/pengajuan/{id}/temuan")
    ResponseEntity<Dibuat> temuan(@PathVariable UUID id, @RequestBody Temuan t) {
        return dibuat(layanan.catatTemuan(id, t.tahap(), t.kriteria(), t.uraian()));
    }

    @PostMapping("/temuan/{id}/tindak-lanjut")
    ResponseEntity<Dibuat> tindakLanjut(@PathVariable UUID id, @RequestBody TindakLanjut t) {
        return dibuat(layanan.tindakLanjuti(id, t.tindakan(), t.jabatan(), t.tenggat()));
    }

    @PostMapping("/pengajuan/{id}/keputusan")
    ResponseEntity<Void> keputusan(@PathVariable UUID id, @RequestBody Keputusan k) {
        layanan.catatKeputusan(id, k.akreditasi());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/isian/{id}")
    DetailIsian isian(@PathVariable UUID id) {
        KueriAkreditasi.Isian i = kueri.isian(id);
        return new DetailIsian(i, kueri.saran(i));
    }

    @PostMapping("/isian/{id}/bukti")
    ResponseEntity<Void> kutip(@PathVariable UUID id, @RequestBody Bukti b) {
        layanan.kutip(id, b.rujukan());
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/isian/{id}/lepas")
    ResponseEntity<Void> lepas(@PathVariable UUID id, @RequestBody Bukti b) {
        layanan.lepas(id, b.rujukan());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/isian/{id}/absen")
    ResponseEntity<Void> absen(@PathVariable UUID id, @RequestBody Absen a) {
        layanan.catatAbsen(id, a.alasan());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/pengajuan/{id}/paket")
    List<LayananPaket.Paket> daftarPaket(@PathVariable UUID id) {
        return paket.daftar(id);
    }

    @PostMapping("/pengajuan/{id}/paket")
    ResponseEntity<Dibuat> ekspor(@PathVariable UUID id) {
        return dibuat(paket.ekspor(id));
    }

    @GetMapping("/paket/{id}")
    LayananPaket.Indeks indeks(@PathVariable UUID id) {
        return paket.indeks(id);
    }

    @GetMapping("/paket/{id}/selisih")
    LayananPaket.Selisih selisih(@PathVariable UUID id) {
        return paket.selisih(id);
    }

    @GetMapping(value = "/paket/{id}/berkas", produces = "application/zip")
    byte[] unduh(@PathVariable UUID id) {
        return paket.unduh(id);
    }

    private static ResponseEntity<Dibuat> dibuat(UUID id) {
        return ResponseEntity.status(201).body(new Dibuat(id));
    }
}
