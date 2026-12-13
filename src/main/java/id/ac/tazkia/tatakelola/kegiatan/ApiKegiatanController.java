package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

/**
 * The agent API of the Activities module (ACT-80 to ACT-83; design section 12). Each endpoint calls
 * the same service method as its page, so the rules and rule codes are the same. Described for
 * agents in {@code docs/api/kegiatan.md} and {@code /api/v1/openapi.json}.
 */
@RestController
@RequestMapping("/api/v1")
class ApiKegiatanController {

    record Koreksi(String kolom, String baru, String alasan) {
    }

    record Alasan(String alasan) {
    }

    record Lampiran(String jenisArtefak, boolean akhir, LayananKegiatan.Isi isi, UUID menggantikan) {
    }

    record Rujukan(String jenisArtefak, String sumber, UUID rujukan, UUID menggantikan) {
    }

    record TindakLanjut(String uraian, UUID jabatan, LocalDate tenggat) {
    }

    record Tutup(String catatan, String rujukan) {
    }

    record Dibuat(UUID id) {
    }

    private final LayananKegiatan layanan;
    private final KueriKegiatan kueri;
    private final ObjectMapper json;
    private final Clock jam;

    ApiKegiatanController(LayananKegiatan layanan, KueriKegiatan kueri, ObjectMapper json, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.json = json;
        this.jam = jam;
    }

    // --- Lookups

    @GetMapping("/unit")
    List<KueriKegiatan.PilihanId> unit(@RequestParam String cari) {
        return kueri.unit(cari);
    }

    @GetMapping("/jabatan")
    List<KueriKegiatan.PilihanId> jabatan(@RequestParam String cari) {
        return kueri.jabatan(cari);
    }

    @GetMapping("/orang")
    List<KueriKegiatan.PilihanId> orang(@RequestParam String cari) {
        return kueri.pegawai(cari);
    }

    @GetMapping("/jenis-kegiatan")
    List<KueriKegiatan.Pilihan> jenisKegiatan() {
        return kueri.jenisKegiatan(LocalDate.now(jam));
    }

    @GetMapping("/jenis-artefak")
    List<KueriKegiatan.Pilihan> jenisArtefak() {
        return kueri.jenisArtefak(LocalDate.now(jam));
    }

    @GetMapping("/kegiatan")
    List<KueriKegiatan.Ringkas> cari(@RequestParam(required = false) UUID unit, @RequestParam(required = false) LocalDate dari,
                                     @RequestParam(required = false) LocalDate sampai,
                                     @RequestParam(required = false) String jenis) {
        return kueri.cari(new KueriKegiatan.Kriteria(jenis, unit, false, dari, sampai, null, null, null));
    }

    /** The record; its evidence and closed follow-ups only for those who may read them (R3, UI-32), as on the page. */
    @GetMapping("/kegiatan/{id}")
    KueriKegiatan.Detail kegiatan(@PathVariable UUID id) {
        KueriKegiatan.Detail d = kueri.detail(id);
        List<KueriKegiatan.Bukti> bukti = kueri.bolehBacaBukti(id, Pelaku.wajib(), LocalDate.now(jam)) ? d.bukti() : List.of();
        return new KueriKegiatan.Detail(d.ringkas(), d.tempat(), d.moda(), d.uraian(), d.penanggungJawabId(),
            d.penanggungJawab(), d.didaftarkan(), d.alasanTerlambat(), d.alasanBatal(), d.asal(), d.rekonstruksi(),
            d.peserta(), d.pesertaId(), d.dasar(), d.artefak(), bukti,
            kueri.untuk(Pelaku.wajib(), d.tindakLanjut()), d.koreksi());
    }

    @GetMapping("/status")
    KueriKegiatan.Status status(@RequestParam String rujukan) {
        return kueri.statusUntuk(Pelaku.wajib(), rujukan);
    }

    // --- The activity

    @PostMapping("/kegiatan")
    ResponseEntity<Dibuat> daftarkan(@RequestBody LayananKegiatan.Daftar d) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.daftarkan(d)));
    }

    @PutMapping("/kegiatan/{id}")
    ResponseEntity<Void> ubah(@PathVariable UUID id, @RequestBody LayananKegiatan.Daftar d) {
        layanan.ubah(id, d);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/kegiatan/{id}/koreksi")
    ResponseEntity<Void> koreksi(@PathVariable UUID id, @RequestBody Koreksi k) {
        layanan.koreksi(id, k.kolom(), k.baru(), k.alasan());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/kegiatan/{id}/batal")
    ResponseEntity<Void> batal(@PathVariable UUID id, @RequestBody Alasan a) {
        layanan.batalkan(id, a.alasan());
        return ResponseEntity.noContent().build();
    }

    // --- Evidence

    /** The original as {@code berkas}, the record as {@code data} (JSON {@link Lampiran}). */
    @PostMapping(path = "/kegiatan/{id}/bukti", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<Dibuat> lampirkan(@PathVariable UUID id, @RequestPart("berkas") MultipartFile berkas,
                                     @RequestPart("data") String data) throws IOException {
        Lampiran l = json.readValue(data, Lampiran.class);
        UUID b = layanan.lampirkanBerkas(id, l.jenisArtefak(),
            new LayananKegiatan.Berkas(berkas.getOriginalFilename(), berkas.getContentType(), berkas.getBytes()),
            l.akhir(), l.isi(), l.menggantikan());
        return ResponseEntity.status(201).body(new Dibuat(b));
    }

    @PostMapping("/kegiatan/{id}/rujukan")
    ResponseEntity<Dibuat> rujukan(@PathVariable UUID id, @RequestBody Rujukan r) {
        return ResponseEntity.status(201)
            .body(new Dibuat(layanan.lampirkanRujukan(id, r.jenisArtefak(), r.sumber(), r.rujukan(), r.menggantikan())));
    }

    @PostMapping("/bukti/{id}/final")
    ResponseEntity<Void> akhir(@PathVariable UUID id, @RequestBody LayananKegiatan.Isi isi) {
        layanan.tandaiFinal(id, isi);
        return ResponseEntity.noContent().build();
    }

    // --- Follow-ups

    @PostMapping("/kegiatan/{id}/tindak-lanjut")
    ResponseEntity<Dibuat> tindakLanjut(@PathVariable UUID id, @RequestBody TindakLanjut t) {
        return ResponseEntity.status(201).body(new Dibuat(layanan.catatTindakLanjut(id, t.uraian(), t.jabatan(), t.tenggat())));
    }

    @PostMapping("/tindak-lanjut/{id}/tutup")
    ResponseEntity<Void> tutup(@PathVariable UUID id, @RequestBody Tutup t) {
        layanan.tutupTindakLanjut(id, t.catatan(), t.rujukan());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/tindak-lanjut/{id}/buka")
    ResponseEntity<Void> buka(@PathVariable UUID id, @RequestBody Alasan a) {
        layanan.bukaTindakLanjut(id, a.alasan());
        return ResponseEntity.noContent().build();
    }

    // --- Description

    @GetMapping(path = "/openapi.json", produces = MediaType.APPLICATION_JSON_VALUE)
    byte[] openapi() throws IOException {
        return new ClassPathResource("api/openapi.json").getContentAsByteArray();
    }

    static Map<String, String> galat(String aturan, String pesan) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("aturan", aturan);
        m.put("pesan", pesan);
        return m;
    }
}
