package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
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
 * The agent API of the Quality cycle module (QC-72, QC-80, QC-81; design section 5): reading
 * standards, audits, checklists, answers, findings, RTM inputs and decisions, and the cycle report;
 * recording the standards book in force and past cycles with the same service methods and rule
 * codes as the pages. Described for agents in {@code docs/api/mutu.md}.
 */
@RestController
@RequestMapping("/api/v1/mutu")
public class ApiMutuController {

    record Standar(String kode, String teks, Integer urutan, String kelompok) {
    }

    record ButirStandar(String indukKode, String kode, String teks, Integer urutan, LayananStrategi.Abcd abcd) {
    }

    record Rujukan(String jenis, String rujukan) {
    }

    record Alasan(String rujukan, String catatan) {
    }

    record Keputusan(UUID keputusan) {
    }

    record Auditor(UUID orang, String peran) {
    }

    record Final(LocalDate tanggal) {
    }

    record Rtl(String tindakan, LocalDate tenggat) {
    }

    record Rtm(LayananMutu.IsianKegiatan kegiatan, LocalDate tinjauanMulai, LocalDate tinjauanSampai) {
    }

    record Putusan(String uraian, UUID jabatan, LocalDate tenggat, String menjawab) {
    }

    record PutusanTemuan(UUID temuan, String putusan, LocalDate tenggatBaru, String catatan) {
    }

    record Survei(LayananMutu.IsianKegiatan kegiatan, LayananMutu.IsianSurvei survei) {
    }

    record Audit(KueriMutu.Audit audit, List<KueriMutu.Auditi> auditi, List<KueriMutu.Butir> butir, KueriMutu.Konsolidasi konsolidasi) {
    }

    record Auditi(KueriMutu.Auditi auditi, List<KueriMutu.Auditor> tim, List<KueriMutu.Jawaban> jawaban, List<KueriMutu.Temuan> temuan) {
    }

    record RtmLengkap(MasukanRtm.Rtm rtm, MasukanRtm.Masukan masukan, List<KueriKegiatan.TindakLanjut> putusan,
                      List<LayananMutu.PutusanTemuan> putusanTemuan) {
    }

    record Dibuat(UUID id) {
    }

    private final LayananAudit audit;
    private final LayananMutu mutu;
    private final LayananStrategi strategi;
    private final KueriMutu kueri;
    private final KueriSiklus siklus;
    private final MasukanRtm masukan;
    private final KueriKegiatan kegiatan;
    private final AksesMutu akses;
    private final tools.jackson.databind.ObjectMapper json;

    ApiMutuController(LayananAudit audit, LayananMutu mutu, LayananStrategi strategi, KueriMutu kueri, KueriSiklus siklus,
                      MasukanRtm masukan, KueriKegiatan kegiatan, AksesMutu akses, tools.jackson.databind.ObjectMapper json) {
        this.json = json;
        this.akses = akses;
        this.audit = audit;
        this.mutu = mutu;
        this.strategi = strategi;
        this.kueri = kueri;
        this.siklus = siklus;
        this.masukan = masukan;
        this.kegiatan = kegiatan;
    }

    // --- Standards (plans of kind standar; read the rest through /api/v1/strategi)

    @GetMapping("/standar/{versi}")
    List<KueriMutu.PernyataanStandar> standar(@PathVariable UUID versi) {
        return kueri.standarVersi(versi);
    }

    @PostMapping("/standar/{versi}/standar")
    ResponseEntity<Dibuat> tambahStandar(@PathVariable UUID versi, @RequestBody Standar s) {
        return dibuat(strategi.tambahStandar(versi, s.kode(), s.teks(), s.urutan(), s.kelompok()));
    }

    @PostMapping("/standar/{versi}/butir")
    ResponseEntity<Dibuat> tambahButir(@PathVariable UUID versi, @RequestBody ButirStandar b) {
        return dibuat(strategi.tambahButirStandar(versi, b.indukKode(), b.kode(), b.teks(), b.urutan(), b.abcd()));
    }

    @PostMapping("/pernyataan/{id}/rujukan")
    ResponseEntity<Void> rujuk(@PathVariable UUID id, @RequestBody Rujukan r) {
        strategi.rujukStandar(id, r.jenis(), r.rujukan());
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/pernyataan/{id}/alasan")
    ResponseEntity<Void> alasan(@PathVariable UUID id, @RequestBody Alasan a) {
        strategi.catatAlasanRevisi(id, a.rujukan(), a.catatan());
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/standar/{versi}/yayasan")
    ResponseEntity<Void> yayasan(@PathVariable UUID versi, @RequestBody Keputusan k) {
        strategi.catatPersetujuanYayasan(versi, k.keputusan());
        return ResponseEntity.ok().build();
    }

    // --- Audits

    @GetMapping("/audit")
    List<KueriMutu.Audit> daftarAudit() {
        return kueri.daftarAudit();
    }

    @GetMapping("/audit/{id}")
    Audit audit(@PathVariable UUID id) {
        return new Audit(kueri.audit(id), kueri.daftarAuditi(id), kueri.daftarButir(id), kueri.konsolidasiUntuk(Pelaku.wajib(), id));
    }

    /** As on the page: who works on it before the report is final, then the readers of UI-30. */
    @GetMapping("/auditi/{id}")
    Auditi auditi(@PathVariable UUID id) {
        if (!akses.bolehAuditi(Pelaku.wajib(), id)) {
            throw new PerubahanDitolak("auditi_tidak_ada", "Unit yang diaudit " + id + " tidak ada.");
        }
        return new Auditi(kueri.auditi(id), kueri.tim(id), kueri.jawaban(id), kueri.temuanAuditi(id));
    }

    @GetMapping("/temuan")
    List<KueriMutu.Temuan> temuan(@RequestParam(required = false) UUID audit, @RequestParam(required = false) UUID unit,
                                  @RequestParam(required = false) String kategori) {
        return kueri.daftarTemuan(Pelaku.wajib(), audit, unit, kategori);
    }

    @PostMapping("/audit")
    ResponseEntity<Dibuat> buatAudit(@RequestBody LayananAudit.IsianAudit a) {
        return dibuat(audit.buatAudit(a));
    }

    @PostMapping("/audit/{id}/auditi")
    ResponseEntity<Dibuat> tambahAuditi(@PathVariable UUID id, @RequestBody LayananAudit.IsianAuditi a) {
        return dibuat(audit.tambahAuditi(id, a));
    }

    @PostMapping("/auditi/{id}/auditor")
    ResponseEntity<Void> auditor(@PathVariable UUID id, @RequestBody Auditor a) {
        audit.tetapkanAuditor(id, a.orang(), a.peran());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/audit/{id}/butir")
    ResponseEntity<Dibuat> butir(@PathVariable UUID id, @RequestBody LayananAudit.IsianButir b) {
        return dibuat(audit.tambahButir(id, b));
    }

    @PostMapping("/audit/{id}/keputusan-tim")
    ResponseEntity<Void> keputusanTim(@PathVariable UUID id, @RequestBody Keputusan k) {
        audit.namaiKeputusanTim(id, k.keputusan());
        return ResponseEntity.ok().build();
    }

    /** Records a past audit as it happened (QC-81); the audit must have been created with arsip true. */
    @PostMapping("/audit/{id}/arsip")
    ResponseEntity<Void> arsip(@PathVariable UUID id) {
        audit.catatArsip(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/auditi/{id}/temuan")
    ResponseEntity<Dibuat> catatTemuan(@PathVariable UUID id, @RequestBody LayananAudit.IsianTemuan t) {
        return dibuat(audit.catatTemuan(id, t));
    }

    @PostMapping("/auditi/{id}/final")
    ResponseEntity<Void> finalkan(@PathVariable UUID id, @RequestBody Final f) {
        audit.finalkanLaporanArsip(id, f.tanggal());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/temuan/{id}/rtl")
    ResponseEntity<Dibuat> rtl(@PathVariable UUID id, @RequestBody Rtl r) {
        return dibuat(audit.catatRtl(id, r.tindakan(), r.tenggat()));
    }

    // --- Surveys and RTM

    private static final java.util.Set<String> MEDAN_SURVEI = java.util.Set.of("kelompok", "periode", "populasi", "responden");

    /** Only aggregates: a body carrying anything else (responses, respondents) is refused, not ignored (QC-40). */
    @PostMapping("/survei")
    ResponseEntity<Dibuat> survei(@RequestBody tools.jackson.databind.JsonNode badan) {
        java.util.List<String> lain = new java.util.ArrayList<>();
        badan.propertyNames().forEach(n -> {
            if (!n.equals("kegiatan") && !n.equals("survei")) {
                lain.add(n);
            }
        });
        badan.path("survei").propertyNames().forEach(n -> {
            if (!MEDAN_SURVEI.contains(n)) {
                lain.add("survei." + n);
            }
        });
        if (!lain.isEmpty()) {
            throw new PerubahanDitolak("survei_tanpa_jawaban", "Aplikasi ini tidak menyimpan jawaban atau identitas responden; medan "
                + String.join(", ", lain) + " ditolak. Yang diterima: kelompok, periode, populasi, responden.");
        }
        Survei s = json.treeToValue(badan, Survei.class);
        return dibuat(mutu.catatSurvei(s.kegiatan(), s.survei()));
    }

    @GetMapping("/rtm")
    List<MasukanRtm.Rtm> daftarRtm() {
        return masukan.daftar().stream().filter(r -> akses.boleh(Pelaku.wajib(), r.unitId())).toList();
    }

    @GetMapping("/rtm/{id}")
    RtmLengkap rtm(@PathVariable UUID id) {
        MasukanRtm.Rtm r = masukan.rtm(id);
        if (!akses.boleh(Pelaku.wajib(), r.unitId())) {
            throw new PerubahanDitolak("rtm_tidak_ada", "RTM " + id + " tidak ada.");
        }
        return new RtmLengkap(r, masukan.masukan(id), kegiatan.tindakLanjutKegiatan(id), mutu.putusanTemuan(id));
    }

    @PostMapping("/rtm")
    ResponseEntity<Dibuat> buatRtm(@RequestBody Rtm r) {
        return dibuat(mutu.buatRtm(r.kegiatan(), r.tinjauanMulai(), r.tinjauanSampai()));
    }

    @PostMapping("/rtm/{id}/bekukan")
    ResponseEntity<Void> bekukan(@PathVariable UUID id) {
        mutu.bekukan(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/rtm/{id}/putusan")
    ResponseEntity<Dibuat> putusan(@PathVariable UUID id, @RequestBody Putusan p) {
        return dibuat(mutu.catatPutusan(id, p.uraian(), p.jabatan(), p.tenggat(), p.menjawab()));
    }

    @PostMapping("/rtm/{id}/temuan")
    ResponseEntity<Dibuat> putusanTemuan(@PathVariable UUID id, @RequestBody PutusanTemuan p) {
        return dibuat(mutu.putuskanTemuan(id, p.temuan(), p.putusan(), p.tenggatBaru(), p.catatan()));
    }

    // --- Cycle report

    @GetMapping("/siklus")
    KueriSiklus.Siklus siklus(@RequestParam String tahun) {
        return siklus.siklus(tahun);
    }

    private static ResponseEntity<Dibuat> dibuat(UUID id) {
        return ResponseEntity.status(201).body(new Dibuat(id));
    }
}
