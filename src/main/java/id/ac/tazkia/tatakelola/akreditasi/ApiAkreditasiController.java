package id.ac.tazkia.tatakelola.akreditasi;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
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

    /** {@code butirInstitusi}, {@code butir}, {@code perkiraan}, {@code temuan}: null for whoever does not read them (UI-36). */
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
    private final AksesAkreditasi akses;

    ApiAkreditasiController(LayananInstrumen instrumen, LayananAkreditasi layanan, LayananPaket paket, KueriAkreditasi kueri,
                            AksesAkreditasi akses) {
        this.akses = akses;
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
        return new DetailGelombang(kueri.gelombang(id), kueri.periodeFigur(id), kueri.daftarPengajuan(id),
            akses.kesiapanInstitusi(Pelaku.wajib(), id) ? untukPembaca(kueri.kesiapanInstitusi(id)) : null);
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
        KueriAkreditasi.Pengajuan p = kueri.pengajuan(id);
        boolean baca = akses.kesiapan(Pelaku.wajib(), id);
        return new DetailPengajuan(p, kueri.tahap(id), baca ? untukPembaca(kueri.kesiapan(id)) : null, baca ? kueri.perkiraan(id) : null,
            baca ? kueri.temuan(id) : null);
    }

    private List<KueriAkreditasi.Isian> untukPembaca(List<KueriAkreditasi.Isian> isian) {
        return isian.stream().map(i -> kueri.untuk(Pelaku.wajib(), i)).toList();
    }

    /** As for a record that does not exist (UI-32). */
    private void periksaPaket(UUID id) {
        if (!akses.paket(Pelaku.wajib(), paket.paket(id).pengajuanId())) {
            throw new PerubahanDitolak("paket_tidak_ada", "Paket " + id + " tidak ada.");
        }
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
        if (!akses.isian(Pelaku.wajib(), i)) {
            throw new PerubahanDitolak("isian_tidak_ada", "Butir akreditasi " + id + " tidak ada.");
        }
        return new DetailIsian(kueri.untuk(Pelaku.wajib(), i), kueri.saranUntuk(Pelaku.wajib(), i));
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
        if (!akses.paket(Pelaku.wajib(), kueri.pengajuan(id).id())) {
            throw new PerubahanDitolak("pengajuan_akreditasi_tidak_ada", "Pengajuan akreditasi " + id + " tidak ada.");
        }
        return paket.daftar(id);
    }

    @PostMapping("/pengajuan/{id}/paket")
    ResponseEntity<Dibuat> ekspor(@PathVariable UUID id) {
        return dibuat(paket.ekspor(id));
    }

    @GetMapping("/paket/{id}")
    LayananPaket.Indeks indeks(@PathVariable UUID id) {
        periksaPaket(id);
        return paket.indeks(id);
    }

    @GetMapping("/paket/{id}/selisih")
    LayananPaket.Selisih selisih(@PathVariable UUID id) {
        periksaPaket(id);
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
