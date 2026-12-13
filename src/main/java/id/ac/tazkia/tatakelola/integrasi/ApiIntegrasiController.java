package id.ac.tazkia.tatakelola.integrasi;

import id.ac.tazkia.tatakelola.bahan.BahanAplikasi;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.prodi.KueriProdi;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for other applications (INT-10 to INT-13, INT-40 to INT-43; design section 5). The
 * caller is an application, authenticated by {@link FilterKunciAplikasi}. Guide:
 * {@code docs/api/integrasi.md}.
 */
@RestController
@RequestMapping("/api/v1/integrasi")
public class ApiIntegrasiController {

    record Alasan(String alasan) {
    }

    record Unit(UUID id, UUID indukId, String jenis, String kode, String nama) {
    }

    private final LayananPermintaan layanan;
    private final LayananAplikasi aplikasi;
    private final KueriPermintaan kueri;
    private final KueriOrganisasi organisasi;
    private final KueriProdi prodi;
    private final BahanAplikasi bahan;

    ApiIntegrasiController(LayananPermintaan layanan, LayananAplikasi aplikasi, KueriPermintaan kueri,
                           KueriOrganisasi organisasi, KueriProdi prodi, BahanAplikasi bahan) {
        this.layanan = layanan;
        this.aplikasi = aplikasi;
        this.kueri = kueri;
        this.organisasi = organisasi;
        this.prodi = prodi;
        this.bahan = bahan;
    }

    // --- Documents

    /** The body is parsed by the service, which refuses an unknown field and hashes what it read (INT-22). */
    @PostMapping("/naskah")
    ResponseEntity<KueriPermintaan.Naskah> minta(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a,
                                                 @RequestBody byte[] badan) {
        LayananPermintaan.Diterima d = layanan.terima(a, badan);
        return ResponseEntity.status(d.baru() ? 201 : 200).body(kueri.milik(a.aplikasiId(), d.id()));
    }

    /** The same body as a draft; nothing is stored (INT-50). */
    @PostMapping("/naskah/pratinjau")
    ResponseEntity<byte[]> pratinjau(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a,
                                     @RequestBody byte[] badan) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(layanan.pratinjau(a, badan));
    }

    @GetMapping("/naskah")
    KueriPermintaan.Halaman berubah(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a,
                                    @RequestParam OffsetDateTime sejak, @RequestParam int batas,
                                    @RequestParam(required = false) String kursor) {
        return kueri.berubah(a.aplikasiId(), sejak, batas, kursor);
    }

    @GetMapping("/naskah/{id}")
    KueriPermintaan.Naskah naskah(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a,
                                  @PathVariable UUID id) {
        return kueri.milik(a.aplikasiId(), id);
    }

    @GetMapping("/naskah/{id}/berkas")
    ResponseEntity<byte[]> berkas(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a,
                                  @PathVariable UUID id) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(layanan.berkasTertanda(a, id));
    }

    @PostMapping("/naskah/{id}/tarik")
    KueriPermintaan.Naskah tarik(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a,
                                 @PathVariable UUID id, @RequestBody Alasan b) {
        layanan.tarik(a, id, b.alasan());
        return kueri.milik(a.aplikasiId(), id);
    }

    @PostMapping("/naskah/{id}/cabut")
    KueriPermintaan.Naskah cabut(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a,
                                 @PathVariable UUID id, @RequestBody Alasan b) {
        layanan.cabut(a, id, b.alasan());
        return kueri.milik(a.aplikasiId(), id);
    }

    @GetMapping("/kode")
    KueriPermintaan.DaftarKode kode(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a) {
        return kueri.daftarKode(aplikasi.izin(a.aplikasiId()));
    }

    // --- Organization data, for applications permitted to read it

    @GetMapping("/unit")
    List<Unit> unit(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a,
                    @RequestParam LocalDate tanggal) {
        wajibBaca(a);
        return organisasi.struktur(tanggal).stream()
            .map(u -> new Unit(u.unitId(), u.indukId(), u.jenis(), u.kode(), u.nama())).toList();
    }

    @GetMapping("/jabatan")
    List<KueriPermintaan.Jabatan> jabatan(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a,
                                          @RequestParam LocalDate tanggal) {
        wajibBaca(a);
        return organisasi.jabatan(tanggal).stream().map(j -> new KueriPermintaan.Jabatan(j.jabatanId(), j.kode(), j.nama(),
            j.unitId(), kueri.pelaksana(j.jabatanId(), tanggal))).toList();
    }

    @GetMapping("/prodi")
    List<KueriPermintaan.Prodi> prodi(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a,
                                      @RequestParam LocalDate tanggal) {
        wajibBaca(a);
        return prodi.daftar(tanggal).stream().map(p -> new KueriPermintaan.Prodi(p.id(), kueri.kodePddikti(p.id()), p.nama(),
            p.jenjang(), p.gelar(), p.tahap(), p.unitId(), p.lembaga(), p.peringkat(), p.akreditasiSampai())).toList();
    }

    private static void wajibBaca(LayananAplikasi.Pemakai a) {
        if (!a.bacaOrganisasi()) {
            throw new PerubahanDitolak("izin_aplikasi_kurang", "Aplikasi " + a.kode() + " tidak diizinkan membaca data organisasi.");
        }
    }

    // --- Interview material, for applications permitted to read it (RUJ-30 to RUJ-49)

    @GetMapping("/bahan-wawancara")
    List<BahanAplikasi.Ringkas> bahan(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a,
                                      @RequestParam LocalDate tanggal) {
        wajibBacaBahan(a);
        return bahan.daftar(tanggal);
    }

    @GetMapping("/bahan-wawancara/{id}")
    BahanAplikasi.Rinci bahan(@RequestAttribute(LayananAplikasi.Pemakai.ATRIBUT) LayananAplikasi.Pemakai a, @PathVariable UUID id) {
        wajibBacaBahan(a);
        return bahan.satu(id);
    }

    private static void wajibBacaBahan(LayananAplikasi.Pemakai a) {
        if (!a.bacaBahan()) {
            throw new PerubahanDitolak("izin_aplikasi_kurang", "Aplikasi " + a.kode() + " tidak diizinkan membaca bahan wawancara.");
        }
    }

    /** The OpenAPI description of these endpoints (INT-12). */
    @GetMapping(value = "/openapi.json", produces = MediaType.APPLICATION_JSON_VALUE)
    Resource openapi() {
        return new ClassPathResource("api/integrasi-openapi.json");
    }
}
