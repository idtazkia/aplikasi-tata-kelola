package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.keputusan.KueriKeputusan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Quality cycle pages (design, pages). Every employee reads audit plans, figures, and the cycle
 * report; who reads reports, findings, and management reviews is in {@link AksesMutu} (404
 * otherwise). Writing is checked by the services.
 */
@Controller
class MutuController {

    private final LayananAudit audit;
    private final LayananMutu mutu;
    private final LayananStrategi strategi;
    private final KueriMutu kueri;
    private final KueriSiklus siklus;
    private final MasukanRtm masukan;
    private final KueriKegiatan kegiatan;
    private final KueriOrganisasi organisasi;
    private final KueriKeputusan keputusan;
    private final TampilRujukan rujukan;
    private final ObjectMapper json;
    private final AksesMutu akses;
    private final PenyimpananBerkas penyimpanan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    MutuController(LayananAudit audit, LayananMutu mutu, LayananStrategi strategi, KueriMutu kueri, KueriSiklus siklus,
                   MasukanRtm masukan, KueriKegiatan kegiatan, KueriOrganisasi organisasi, PenyimpananBerkas penyimpanan,
                   PenjelasPenolakan penjelas, AksesMutu akses, KueriKeputusan keputusan, TampilRujukan rujukan, ObjectMapper json,
                   Clock jam) {
        this.keputusan = keputusan;
        this.rujukan = rujukan;
        this.json = json;
        this.akses = akses;
        this.audit = audit;
        this.mutu = mutu;
        this.strategi = strategi;
        this.kueri = kueri;
        this.siklus = siklus;
        this.masukan = masukan;
        this.kegiatan = kegiatan;
        this.organisasi = organisasi;
        this.penyimpanan = penyimpanan;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Standards book (QC-01 to QC-05, QC-60): forms on the plan version page of Module 8

    @PostMapping("/mutu/standar/{versi}/standar")
    String tambahStandar(@PathVariable UUID versi, @RequestParam String kode, @RequestParam String teks, @RequestParam Integer urutan,
                         @RequestParam String kelompok, RedirectAttributes redirect) {
        return aksi(keVersi(versi), redirect, "Standar " + kode + " ditambahkan.",
            () -> strategi.tambahStandar(versi, kode, teks, urutan, kelompok));
    }

    @PostMapping("/mutu/standar/{versi}/butir")
    String tambahButir(@PathVariable UUID versi, @RequestParam String indukKode, @RequestParam String kode, @RequestParam String teks,
                       @RequestParam Integer urutan, @RequestParam String audience, @RequestParam String behavior,
                       @RequestParam String condition, @RequestParam String degree, RedirectAttributes redirect) {
        return aksi(keVersi(versi), redirect, "Pernyataan " + kode + " ditambahkan.", () -> strategi.tambahButirStandar(versi, indukKode,
            kode, teks, urutan, new LayananStrategi.Abcd(audience, behavior, condition, degree)));
    }

    @PostMapping("/mutu/standar/{versi}/pernyataan/{id}/rujukan")
    String rujuk(@PathVariable UUID versi, @PathVariable UUID id, @RequestParam String jenis, @RequestParam String rujukan,
                 RedirectAttributes redirect) {
        return aksi(keVersi(versi), redirect, "Rujukan dicatat.", () -> strategi.rujukStandar(id, jenis, rujukan));
    }

    @PostMapping("/mutu/standar/{versi}/pernyataan/{id}/alasan")
    String alasan(@PathVariable UUID versi, @PathVariable UUID id, @RequestParam String rujukan,
                  @RequestParam(required = false) String catatan, RedirectAttributes redirect) {
        return aksi(keVersi(versi), redirect, "Alasan perubahan dicatat.", () -> strategi.catatAlasanRevisi(id, rujukan, catatan));
    }

    @PostMapping("/mutu/standar/{versi}/yayasan")
    String yayasan(@PathVariable UUID versi, @RequestParam UUID keputusan, RedirectAttributes redirect) {
        return aksi(keVersi(versi), redirect, "Persetujuan yayasan dicatat.", () -> strategi.catatPersetujuanYayasan(versi, keputusan));
    }

    private static String keVersi(UUID versi) {
        return "/strategi/versi/" + versi;
    }

    // --- Audits (QC-20 to QC-31)

    @GetMapping("/mutu/audit")
    @Tindakan(value = "buat", bila = "pengelola")
    String daftarAudit(@RequestParam(required = false) String tahun, @RequestParam(required = false) String status,
                       @RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", kueri.cariAudit(kosong(tahun), kosong(status), hal));
        model.addAttribute("daftarTahun", kueri.tahunAudit());
        model.addAttribute("pengelola", kueri.pengelola(pengguna.akunId()));
        model.addAttribute("daftarStandar", kueri.bukuStandar());
        return "mutu/audit-daftar";
    }

    @PostMapping("/mutu/audit")
    String buatAudit(@RequestParam String kode, @RequestParam String tahunAkademik, @RequestParam String tujuan,
                     @RequestParam String rencanaStandarKode,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tinjauanMulai,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tinjauanSampai,
                     @RequestParam(defaultValue = "false") boolean arsip, RedirectAttributes redirect) {
        try {
            UUID id = audit.buatAudit(new LayananAudit.IsianAudit(kode, tahunAkademik, tujuan, rencanaStandarKode, tinjauanMulai,
                tinjauanSampai, arsip));
            redirect.addFlashAttribute("pesan", "Rencana audit " + kode + " dibuat sebagai draf.");
            return "redirect:/mutu/audit/" + id;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/mutu/audit";
        }
    }

    /** What the signed-in person works on in one audited unit. */
    public record Tugasku(UUID auditiId, String unit, String sebagai) {
    }

    @GetMapping("/mutu/audit/{id}")
    @Tindakan(value = "auditi", bila = "ubah")
    @Tindakan(value = "auditor", bila = "ubahTim")
    @Tindakan(value = "butir", bila = "pengelola")
    @Tindakan(value = "keputusan-tim", bila = "pengelola")
    @Tindakan(value = "kembalikan", bila = "ketua")
    String detailAudit(@PathVariable UUID id, @RequestParam(required = false) String bagian, @RequestParam(required = false) UUID auditi,
                       @RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriMutu.Audit a = ada(() -> kueri.audit(id));
        List<KueriMutu.Auditi> unit = kueri.daftarAuditi(id);
        Map<UUID, List<KueriMutu.Auditor>> tim = unit.stream().collect(Collectors.toMap(KueriMutu.Auditi::id, x -> kueri.tim(x.id())));
        List<KueriMutu.Butir> butir = kueri.daftarButir(id);
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        boolean ubah = pengelola && a.status().equals("draf");
        model.addAttribute("a", a);
        model.addAttribute("bagian", bagian(List.of("unit", "butir", "laporan"), bagian));
        model.addAttribute("auditi", unit);
        model.addAttribute("tim", tim);
        model.addAttribute("terbaca", unit.stream().map(KueriMutu.Auditi::id).filter(x -> akses.bolehAuditi(pengguna.akunId(), x)).toList());
        model.addAttribute("butir", Halaman.dari(butir, hal));
        model.addAttribute("pencarian", butir.stream().filter(b -> b.jenisBukti().equals("aplikasi"))
            .collect(Collectors.toMap(KueriMutu.Butir::id, this::isianPencarian)));
        KueriMutu.Konsolidasi laporan = kueri.konsolidasiUntuk(pengguna.akunId(), id);
        model.addAttribute("konsolidasi", laporan);
        model.addAttribute("pengelola", pengelola);
        model.addAttribute("ubah", ubah);
        model.addAttribute("ketua", a.status().equals("diajukan") && pengguna.boleh(Izin.SETUJUI_RENCANA_AUDIT)
            && kueri.pelaksanaKetua(hariIni()).contains(pengguna.orangId()));
        List<String> tanpaKetua = unit.stream().filter(x -> tim.get(x.id()).stream().noneMatch(KueriMutu.Auditor::ketua))
            .map(KueriMutu.Auditi::unit).toList();
        List<String> tanpaAnggota = unit.stream().filter(x -> tim.get(x.id()).stream().anyMatch(KueriMutu.Auditor::ketua)
            && tim.get(x.id()).size() < 2).map(KueriMutu.Auditi::unit).toList();
        model.addAttribute("tanpaKetua", tanpaKetua);
        model.addAttribute("tanpaAnggota", a.arsip() ? List.of() : tanpaAnggota);
        model.addAttribute("siap", ubah && !unit.isEmpty() && tanpaKetua.isEmpty() && (a.arsip() || tanpaAnggota.isEmpty()));
        model.addAttribute("tugasku", !a.status().equals("disetujui") ? List.of() : tugasku(unit, tim, pengguna));
        KueriMutu.Auditi satu = auditi == null ? null : unit.stream().filter(x -> x.id().equals(auditi)).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("satu", satu);
        model.addAttribute("ubahTim", ubah && satu != null);
        if (pengelola) {
            List<KueriMutu.PilihanPernyataan> pernyataan = kueri.pernyataanBuku(a.rencanaStandarId());
            model.addAttribute("daftarPernyataan", pernyataan);
            model.addAttribute("daftarStandar", pernyataan.stream().filter(p -> p.jenis().equals("standar")).toList());
            model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
            model.addAttribute("daftarPegawai", kegiatan.pegawai(""));
            model.addAttribute("daftarPencari", kueri.namaPencari());
            model.addAttribute("daftarJenisKegiatan", kegiatan.jenisKegiatan(hariIni()));
            model.addAttribute("daftarDokumen", kueri.dokumenTerkendali());
            model.addAttribute("daftarTopik", kueri.topikRujukan());
            model.addAttribute("daftarKeputusan", keputusan.pilihan(pengguna));
        }
        return "mutu/audit";
    }

    private List<Tugasku> tugasku(List<KueriMutu.Auditi> unit, Map<UUID, List<KueriMutu.Auditor>> tim, Pengguna pengguna) {
        List<Tugasku> hasil = new ArrayList<>();
        for (KueriMutu.Auditi x : unit) {
            if (x.laporanFinalPada() != null) {
                continue;
            }
            if (kueri.kepala(pengguna.akunId(), x.unitId())) {
                hasil.add(new Tugasku(x.id(), x.unit(), "kepala"));
            }
            tim.get(x.id()).stream().filter(o -> o.orangId().equals(pengguna.orangId()))
                .forEach(o -> hasil.add(new Tugasku(x.id(), x.unit(), o.peran())));
        }
        return hasil;
    }

    /** The parameters of an item's search as they were chosen: names of activity types, else the text itself. */
    private String isianPencarian(KueriMutu.Butir b) {
        Map<String, String> nama = kegiatan.jenisKegiatan(hariIni()).stream()
            .collect(Collectors.toMap(KueriKegiatan.Pilihan::kode, KueriKegiatan.Pilihan::nama));
        List<String> isi = new ArrayList<>();
        for (JsonNode n : json.readTree(b.parameter())) {
            if (n.isArray()) {
                n.forEach(x -> isi.add(nama.getOrDefault(x.asString(), x.asString())));
            } else {
                isi.add(n.asString());
            }
        }
        return String.join(", ", isi);
    }

    @PostMapping("/mutu/audit/{id}/auditi")
    String tambahAuditi(@PathVariable UUID id, @RequestParam UUID unitId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate selesai,
                        @RequestParam String standar, @RequestParam String tempat, @RequestParam String moda, RedirectAttributes redirect) {
        return aksi(keAudit(id), redirect, "Unit ditambahkan.",
            () -> audit.tambahAuditi(id, new LayananAudit.IsianAuditi(unitId, mulai, selesai, daftar(standar), tempat, moda)));
    }

    @PostMapping("/mutu/auditi/{id}/auditor")
    String tetapkanAuditor(@PathVariable UUID id, @RequestParam UUID orangId, @RequestParam String peran, RedirectAttributes redirect) {
        return aksi(keAudit(auditIdDari(id)), redirect, "Auditor ditetapkan.", () -> audit.tetapkanAuditor(id, orangId, peran));
    }

    @PostMapping("/mutu/auditi/{id}/auditor/{orang}/hapus")
    String hapusAuditor(@PathVariable UUID id, @PathVariable UUID orang, RedirectAttributes redirect) {
        return aksi(keAudit(auditIdDari(id)), redirect, "Auditor dihapus.", () -> audit.hapusAuditor(id, orang));
    }

    /**
     * {@code parameter} is the search's parameter as JSON, or is made from the fields of the page:
     * {@code jenisKegiatan}, {@code tentang}, {@code dokumen}, {@code topik}.
     */
    @PostMapping("/mutu/audit/{id}/butir")
    String tambahButirPeriksa(@PathVariable UUID id, @RequestParam String kode, @RequestParam String pernyataanKode,
                              @RequestParam String pertanyaan, @RequestParam String jenisBukti,
                              @RequestParam(required = false) String pencari, @RequestParam(required = false) String parameter,
                              @RequestParam(required = false) String uraianBukti, @RequestParam(required = false) List<String> jenisKegiatan,
                              @RequestParam(required = false) String tentang, @RequestParam(required = false) String dokumen,
                              @RequestParam(required = false) String topik, RedirectAttributes redirect) {
        String p = kosong(parameter) != null || !jenisBukti.equals("aplikasi") ? parameter
            : parameterPencarian(jenisKegiatan, tentang, dokumen, topik);
        return aksi(keAudit(id) + "?bagian=butir", redirect, "Butir " + kode + " ditambahkan.", () -> audit.tambahButir(id,
            new LayananAudit.IsianButir(kode, pernyataanKode, pertanyaan, jenisBukti, pencari, p, uraianBukti)));
    }

    /** Only the fields of the chosen search are sent; the search itself says what is missing. */
    private String parameterPencarian(List<String> jenisKegiatan, String tentang, String dokumen, String topik) {
        Map<String, Object> p = new LinkedHashMap<>();
        if (jenisKegiatan != null) {
            p.put("jenis", jenisKegiatan);
        }
        if (tentang != null) {
            p.put("tentang", tentang);
        }
        if (dokumen != null) {
            p.put("kode", dokumen);
        }
        if (topik != null) {
            p.put("topik", topik);
        }
        return json.writeValueAsString(p);
    }

    @PostMapping("/mutu/audit/{id}/keputusan-tim")
    String keputusanTim(@PathVariable UUID id, @RequestParam UUID keputusan, RedirectAttributes redirect) {
        return aksi(keAudit(id), redirect, "Keputusan tim audit ditautkan.", () -> audit.namaiKeputusanTim(id, keputusan));
    }

    @PostMapping("/mutu/audit/{id}/ajukan")
    String ajukan(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi(keAudit(id), redirect, "Rencana audit diajukan kepada Ketua.", () -> audit.ajukan(id));
    }

    @PostMapping("/mutu/audit/{id}/setujui")
    String setujui(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi(keAudit(id), redirect, "Rencana audit disetujui.", () -> audit.setujui(id));
    }

    @PostMapping("/mutu/audit/{id}/kembalikan")
    String kembalikan(@PathVariable UUID id, @RequestParam String catatan, RedirectAttributes redirect) {
        return aksi(keAudit(id), redirect, "Rencana audit dikembalikan.", () -> audit.kembalikan(id, catatan));
    }

    @PostMapping("/mutu/audit/{id}/arsip")
    String catatArsip(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi(keAudit(id), redirect, "Audit arsip dicatat.", () -> audit.catatArsip(id));
    }

    private UUID auditIdDari(UUID auditi) {
        return ada(() -> kueri.auditi(auditi)).auditId();
    }

    private static String keAudit(UUID id) {
        return "/mutu/audit/" + id;
    }

    // --- An auditee: checklist, outcomes, findings, report

    /** A record to choose as evidence. */
    public record PilihanBukti(String rujukan, String judul) {
    }

    @GetMapping("/mutu/auditi/{id}")
    @Tindakan(value = "jawab", bila = "menjawabButir")
    @Tindakan(value = "nilai", bila = "menilaiButir")
    @Tindakan(value = "temuan", bila = "menilai")
    @Tindakan(value = "final", bila = "finalArsip")
    String auditi(@PathVariable UUID id, @RequestParam(required = false) String bagian, @RequestParam(required = false) String keadaan,
                  @RequestParam(required = false) UUID butir, @RequestParam(required = false) String aksi,
                  @RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriMutu.Auditi x = ada(() -> kueri.auditi(id));
        if (!akses.bolehAuditi(pengguna.akunId(), id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        KueriMutu.Audit a = kueri.audit(x.auditId());
        List<KueriMutu.Auditor> tim = kueri.tim(id);
        List<KueriMutu.Jawaban> jawaban = kueri.jawaban(id);
        List<KueriMutu.Temuan> temuan = kueri.temuanAuditi(id);
        boolean berjalan = a.status().equals("disetujui") && x.laporanFinalPada() == null;
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        boolean auditor = tim.stream().anyMatch(o -> o.orangId().equals(pengguna.orangId()));
        boolean menjawab = berjalan && pengguna.boleh(Izin.JAWAB_AUDIT) && kueri.kepala(pengguna.akunId(), x.unitId());
        boolean menilai = berjalan && pengguna.boleh(Izin.PERIKSA_AUDIT) && (auditor || (a.arsip() && pengelola));
        boolean ketuaAuditor = tim.stream().anyMatch(o -> o.ketua() && o.orangId().equals(pengguna.orangId()));
        long belumDijawab = jawaban.stream().filter(j -> j.terpenuhi() == null).count();
        long belumDinilai = jawaban.stream().filter(j -> j.hasil() == null).count();
        long diusulkan = temuan.stream().filter(t -> t.statusKonfirmasi().equals("diusulkan")).count();
        long disanggah = temuan.stream().filter(t -> t.statusKonfirmasi().equals("disanggah")).count();
        model.addAttribute("x", x);
        model.addAttribute("a", a);
        model.addAttribute("tim", tim);
        model.addAttribute("bagian", bagian(List.of("periksa", "temuan"), bagian));
        model.addAttribute("keadaan", keadaan);
        model.addAttribute("jumlahButir", jawaban.size());
        model.addAttribute("daftar", Halaman.dari(jawaban.stream().filter(keadaanButir(keadaan)).toList(), hal));
        model.addAttribute("temuan", temuan);
        model.addAttribute("belumDijawab", belumDijawab);
        model.addAttribute("belumDinilai", belumDinilai);
        model.addAttribute("diusulkan", diusulkan);
        model.addAttribute("disanggah", disanggah);
        model.addAttribute("menjawab", menjawab);
        model.addAttribute("menilai", menilai);
        model.addAttribute("pengelola", pengelola);
        model.addAttribute("memimpin", menilai && ketuaAuditor && !a.arsip());
        model.addAttribute("siapFinal", menilai && ketuaAuditor && !a.arsip() && belumDinilai == 0 && diusulkan == 0 && disanggah == 0);
        model.addAttribute("finalArsip", berjalan && a.arsip() && pengelola);
        KueriMutu.Jawaban satu = butir == null ? null : jawaban.stream().filter(j -> j.butirId().equals(butir)).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("satu", satu);
        model.addAttribute("menjawabButir", menjawab && satu != null);
        model.addAttribute("menilaiButir", menilai && satu != null);
        if ("jawab".equals(aksi) && menjawab && satu != null && satu.jenisBukti().equals("aplikasi")) {
            model.addAttribute("cocok", audit.cocok(id, butir));
        }
        if ("temuan".equals(aksi) && menilai) {
            model.addAttribute("daftarPernyataan", kueri.pernyataanBuku(a.rencanaStandarId()).stream()
                .filter(p -> x.standar().contains(p.kode()) || x.standar().contains(p.indukKode())).toList());
            model.addAttribute("daftarBukti", pilihanBukti(a, x, jawaban));
        }
        return "mutu/auditi";
    }

    private static Predicate<KueriMutu.Jawaban> keadaanButir(String keadaan) {
        return switch (keadaan) {
            case null -> j -> true;
            case "" -> j -> true;
            case "belum_dijawab" -> j -> j.terpenuhi() == null;
            case "belum_dinilai" -> j -> j.hasil() == null;
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "keadaan " + keadaan);
        };
    }

    /** What the unit cited in its answers, then its activities of the audited period. */
    private List<PilihanBukti> pilihanBukti(KueriMutu.Audit a, KueriMutu.Auditi x, List<KueriMutu.Jawaban> jawaban) {
        Map<String, String> hasil = new LinkedHashMap<>();
        jawaban.forEach(j -> j.bukti().forEach(r -> hasil.putIfAbsent(r, rujukan.judul(r))));
        kegiatan.cari(new KueriKegiatan.Kriteria(null, x.unitId(), true, a.tinjauanMulai(), a.tinjauanSampai(), null, null, null))
            .forEach(k -> hasil.putIfAbsent("kegiatan:" + k.id(), k.judul()));
        return hasil.entrySet().stream().map(e -> new PilihanBukti(e.getKey(), e.getValue())).toList();
    }

    @PostMapping("/mutu/auditi/{id}/butir/{butir}/jawab")
    String jawab(@PathVariable UUID id, @PathVariable UUID butir, @RequestParam(required = false) Boolean terpenuhi,
                 @RequestParam(required = false) String catatan, @RequestParam(required = false) List<String> bukti,
                 @RequestParam(required = false) MultipartFile berkas, RedirectAttributes redirect) {
        LayananAudit.Berkas b = berkas == null || berkas.isEmpty() ? null : new LayananAudit.Berkas(berkas.getOriginalFilename(), bytes(berkas));
        return aksi(keAuditi(id), redirect, "Jawaban disimpan.", () -> audit.jawab(id, butir, terpenuhi, catatan, bukti, b));
    }

    @GetMapping("/mutu/auditi/{id}/butir/{butir}/berkas")
    ResponseEntity<byte[]> berkas(@PathVariable UUID id, @PathVariable UUID butir, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        if (!akses.bolehAuditi(pengguna.akunId(), id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        KueriMutu.Jawaban j = kueri.jawaban(id).stream().filter(x -> x.butirId().equals(butir) && x.berkasSha256() != null).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(j.berkasNama()).build().toString())
            .contentType(MediaType.APPLICATION_PDF).body(penyimpanan.baca(j.berkasSha256()));
    }

    @PostMapping("/mutu/auditi/{id}/butir/{butir}/liput")
    String liput(@PathVariable UUID id, @PathVariable UUID butir, @RequestParam boolean diliput, RedirectAttributes redirect) {
        return aksi(keAuditi(id), redirect, diliput ? "Butir ditandai untuk kunjungan." : "Tanda kunjungan dihapus.",
            () -> audit.tandaiLiput(id, butir, diliput));
    }

    @PostMapping("/mutu/auditi/{id}/butir/{butir}/nilai")
    String nilai(@PathVariable UUID id, @PathVariable UUID butir, @RequestParam String hasil, RedirectAttributes redirect) {
        return aksi(keAuditi(id), redirect, "Penilaian butir disimpan.", () -> audit.nilai(id, butir, hasil));
    }

    @PostMapping("/mutu/auditi/{id}/temuan")
    String catatTemuan(@PathVariable UUID id, @RequestParam String pernyataanKode, @RequestParam String kategori,
                       @RequestParam String kondisi, @RequestParam(required = false) String akarPenyebab,
                       @RequestParam(required = false) String akibat, @RequestParam(required = false) String rekomendasi,
                       @RequestParam(required = false) String bukti, RedirectAttributes redirect) {
        return aksi(keAuditi(id) + "?bagian=temuan", redirect, "Temuan dicatat.", () -> audit.catatTemuan(id, new LayananAudit.IsianTemuan(pernyataanKode,
            kategori, kondisi, akarPenyebab, akibat, rekomendasi, bukti == null || bukti.isBlank() ? List.of() : daftar(bukti))));
    }

    @PostMapping("/mutu/auditi/{id}/final")
    String finalkan(@PathVariable UUID id,
                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                    RedirectAttributes redirect) {
        return aksi(keAuditi(id), redirect, "Laporan audit difinalkan.", () -> {
            if (tanggal == null) {
                audit.finalkanLaporan(id);
            } else {
                audit.finalkanLaporanArsip(id, tanggal);
            }
        });
    }

    private static String keAuditi(UUID id) {
        return "/mutu/auditi/" + id;
    }

    // --- Findings

    @GetMapping("/mutu/temuan")
    @Tindakan(value = "batas", bila = "pengelola")
    String daftarTemuan(@RequestParam(required = false) String bagian, @RequestParam(required = false) UUID audit,
                        @RequestParam(required = false) UUID unit, @RequestParam(required = false) String kategori,
                        @RequestParam(required = false) String rtl, @RequestParam(required = false) Integer hal,
                        @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("bagian", bagian(List.of("temuan", "batas"), bagian));
        model.addAttribute("daftar",
            Halaman.dari(kueri.daftarTemuan(pengguna.akunId(), audit, unit, kosong(kategori), kosong(rtl)), hal));
        model.addAttribute("daftarAudit", kueri.daftarAudit());
        model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
        model.addAttribute("audit", audit);
        model.addAttribute("unit", unit);
        model.addAttribute("kebijakan", kueri.kebijakanTemuan());
        model.addAttribute("pengelola", kueri.pengelola(pengguna.akunId()));
        return "mutu/temuan-daftar";
    }

    @GetMapping("/mutu/temuan/{id}")
    @Tindakan(value = "sanggah", bila = "menanggapi")
    @Tindakan(value = "putuskan", bila = "memutuskan")
    @Tindakan(value = "rtl", bila = "menyusunRtl")
    @Tindakan(value = "tenggat", bila = "mengubahTenggat")
    @Tindakan(value = "verifikasi", bila = "memverifikasi")
    String temuan(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriMutu.Temuan t = ada(() -> kueri.temuan(id));
        KueriMutu.Auditi x = kueri.auditi(t.auditiId());
        if (!akses.bolehTemuan(pengguna.akunId(), id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        KueriMutu.Audit a = kueri.audit(x.auditId());
        boolean berjalan = a.status().equals("disetujui") && x.laporanFinalPada() == null;
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        boolean kepala = pengguna.boleh(Izin.JAWAB_AUDIT) && kueri.kepala(pengguna.akunId(), x.unitId());
        model.addAttribute("t", t);
        model.addAttribute("bacaLaporan", akses.bolehAuditi(pengguna.akunId(), x.id()));
        model.addAttribute("x", x);
        model.addAttribute("a", a);
        model.addAttribute("riwayat", t.tindakLanjutId() == null ? List.of() : kegiatan.riwayatTindakLanjut(t.tindakLanjutId()));
        model.addAttribute("batas", x.laporanFinalPada() == null || t.kategori().equals("praktik_baik") ? null : audit.batasTenggat(id));
        model.addAttribute("menanggapi", berjalan && kepala && t.statusKonfirmasi().equals("diusulkan"));
        model.addAttribute("memutuskan", pengelola && t.statusKonfirmasi().equals("disanggah"));
        model.addAttribute("menyusunRtl", t.tindakLanjutId() == null && x.laporanFinalPada() != null && !t.kategori().equals("praktik_baik")
            && (a.arsip() ? pengelola && pengguna.boleh(Izin.JAWAB_AUDIT) : kepala));
        model.addAttribute("mengubahTenggat", kepala && "terbuka".equals(t.statusTindakLanjut()));
        model.addAttribute("memverifikasi", audit.bolehVerifikasi(t, pengguna.orangId()));
        return "mutu/temuan";
    }

    @PostMapping("/mutu/temuan/{id}/terima")
    String terimaTemuan(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi(keTemuanAuditi(id), redirect, "Temuan diterima.", () -> audit.terimaTemuan(id));
    }

    @PostMapping("/mutu/temuan/{id}/sanggah")
    String sanggah(@PathVariable UUID id, @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi(keTemuanAuditi(id), redirect, "Sanggahan dicatat.", () -> audit.sanggahTemuan(id, alasan));
    }

    @PostMapping("/mutu/temuan/{id}/putuskan")
    String putuskanSanggah(@PathVariable UUID id, @RequestParam String putusan, RedirectAttributes redirect) {
        return aksi(keTemuanAuditi(id), redirect, "Sanggahan diputuskan.", () -> audit.putuskanSanggah(id, putusan));
    }

    @PostMapping("/mutu/temuan/{id}/rtl")
    String rtl(@PathVariable UUID id, @RequestParam String tindakan,
               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat,
               RedirectAttributes redirect) {
        return aksi("/mutu/temuan/" + id, redirect, "RTL disimpan.", () -> audit.catatRtl(id, tindakan, tenggat));
    }

    @PostMapping("/mutu/temuan/{id}/tenggat")
    String ubahTenggat(@PathVariable UUID id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat,
                       @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi("/mutu/temuan/" + id, redirect, "Tenggat RTL diubah.", () -> audit.ubahTenggatRtl(id, tenggat, alasan));
    }

    @PostMapping("/mutu/temuan/{id}/verifikasi")
    String verifikasi(@PathVariable UUID id, @RequestParam boolean diterima, @RequestParam(required = false) String catatan,
                      RedirectAttributes redirect) {
        return aksi("/mutu/temuan/" + id, redirect, diterima ? "Penutupan temuan diterima." : "Penutupan temuan dikembalikan.",
            () -> audit.verifikasi(id, diterima, catatan));
    }

    @PostMapping("/mutu/kebijakan-temuan")
    String kebijakan(@RequestParam String kategori, @RequestParam int batasHari,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                     RedirectAttributes redirect) {
        return aksi("/mutu/temuan?bagian=batas", redirect, "Batas hari RTL diubah.", () -> audit.ubahKebijakanTemuan(kategori, batasHari, mulai));
    }

    private String keTemuanAuditi(UUID temuan) {
        return keAuditi(ada(() -> kueri.temuan(temuan)).auditiId()) + "?bagian=temuan";
    }

    // --- Monitoring (QC-10, QC-11)

    /** The figures of a period, or ({@code bagian=laporan}) the reports drawn up from them. */
    @GetMapping("/mutu/monev")
    @Tindakan(value = "daftar", bila = "pengelola")
    @Tindakan(value = "menyimpang", bila = "menilaiBaris")
    @Tindakan(value = "analisis", bila = "menganalisis")
    String monev(@RequestParam(required = false) String bagian, @RequestParam(required = false) String periode,
                 @RequestParam(required = false) UUID unit, @RequestParam(required = false) String hasil,
                 @RequestParam(required = false) String indikator, @RequestParam(required = false) UUID unitId,
                 @RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        List<KueriMutu.LaporanMonev> laporan = kueri.daftarMonev();
        String p = kosong(periode) == null ? null : periode.strip();
        Set<String> daftarPeriode = new LinkedHashSet<>(kueri.periodeMonev());
        if (p != null) {
            daftarPeriode.add(p);
        }
        UUID kegiatanMonev = p == null ? null : laporan.stream().filter(l -> l.periode().equals(p)).map(KueriMutu.LaporanMonev::kegiatanId)
            .findFirst().orElse(null);
        model.addAttribute("bagian", bagian(List.of("hasil", "laporan"), bagian));
        model.addAttribute("periode", p);
        model.addAttribute("daftarPeriode", daftarPeriode);
        model.addAttribute("pengelola", pengelola);
        model.addAttribute("laporan", Halaman.dari(laporan, "laporan".equals(bagian) ? hal : null));
        model.addAttribute("kegiatanMonev", kegiatanMonev);
        model.addAttribute("unit", unit);
        model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
        if (p != null) {
            try {
                List<KueriMutu.BarisMonev> baris = kueri.monevUntuk(pengguna.akunId(), p);
                model.addAttribute("jumlahPerlu", baris.stream().filter(b -> b.perluTindakan() && b.tindakLanjutId() == null).count());
                model.addAttribute("baris", Halaman.dari(baris.stream().filter(b -> unit == null || b.unitId().equals(unit))
                    .filter(hasilMonev(hasil)).toList(), "laporan".equals(bagian) ? null : hal));
                baris.stream().filter(b -> b.indikatorKode().equals(indikator) && b.unitId().equals(unitId)).findFirst().ifPresent(b -> {
                    model.addAttribute("b", b);
                    model.addAttribute("menilaiBaris", pengelola && !b.menyimpang());
                    model.addAttribute("menganalisis", pengelola && kegiatanMonev != null && b.perluTindakan() && b.tindakLanjutId() == null);
                });
            } catch (PerubahanDitolak e) {
                model.addAttribute("galat", jelaskan(e));
            }
        }
        if (pengelola) {
            model.addAttribute("daftarPegawai", kegiatan.pegawai(""));
            model.addAttribute("daftarJabatan", organisasi.jabatan(hariIni()));
        }
        return "mutu/monev";
    }

    private static Predicate<KueriMutu.BarisMonev> hasilMonev(String hasil) {
        return switch (hasil) {
            case null -> b -> true;
            case "" -> b -> true;
            case "perlu" -> b -> b.perluTindakan() && b.tindakLanjutId() == null;
            case "tanpa" -> b -> b.hasil() == null && !b.menyimpang();
            case "menyimpang" -> KueriMutu.BarisMonev::menyimpang;
            default -> b -> hasil.equals(b.hasil());
        };
    }

    @PostMapping("/mutu/monev")
    String buatMonev(@RequestParam String periode, @RequestParam UUID unitId, @RequestParam String judul,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate selesai,
                     @RequestParam String tempat, @RequestParam String moda, @RequestParam UUID penanggungJawab,
                     @RequestParam(required = false) String alasanTerlambat, RedirectAttributes redirect) {
        return aksi("/mutu/monev?bagian=laporan", redirect, "Laporan monev didaftarkan.", () -> mutu.buatMonev(
            new LayananMutu.IsianKegiatan(unitId, judul, mulai, selesai, tempat, moda, penanggungJawab, List.of(), "dicatat",
                kosong(alasanTerlambat)), periode));
    }

    @PostMapping("/mutu/monev/menyimpang")
    String menyimpang(@RequestParam String indikator, @RequestParam UUID unitId, @RequestParam String periode,
                      @RequestParam boolean menyimpang, @RequestParam(required = false) String alasan, RedirectAttributes redirect) {
        return aksi("/mutu/monev?periode=" + periode, redirect, menyimpang ? "Indikator ditandai menyimpang." : "Tanda menyimpang dihapus.",
            () -> mutu.nilaiMenyimpang(indikator, unitId, periode, menyimpang, alasan));
    }

    @PostMapping("/mutu/monev/{kegiatan}/analisis")
    String analisis(@PathVariable UUID kegiatan, @RequestParam String periode, @RequestParam String indikator, @RequestParam UUID unitId,
                    @RequestParam String analisis, @RequestParam String tindakan, @RequestParam UUID jabatanId,
                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat,
                    RedirectAttributes redirect) {
        return aksi("/mutu/monev?periode=" + periode, redirect, "Analisis dan tindak lanjut disimpan.",
            () -> mutu.analisis(kegiatan, indikator, unitId, analisis, tindakan, jabatanId, tenggat));
    }

    // --- Surveys (QC-40 to QC-42)

    @GetMapping("/mutu/survei")
    @Tindakan(value = "catat", bila = "pengelola")
    String survei(@RequestParam(required = false) String kelompok, @RequestParam(required = false) String teks,
                  @RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        model.addAttribute("daftar", kueri.cariSurvei(kosong(kelompok), kosong(teks), hal));
        model.addAttribute("pengelola", pengelola);
        if (pengelola) {
            model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
            model.addAttribute("daftarPegawai", kegiatan.pegawai(""));
        }
        return "mutu/survei";
    }

    @PostMapping("/mutu/survei")
    String catatSurvei(@RequestParam UUID unitId, @RequestParam String judul,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate selesai,
                       @RequestParam String tempat, @RequestParam String moda, @RequestParam UUID penanggungJawab,
                       @RequestParam String kelompok, @RequestParam String periode, @RequestParam(required = false) Integer populasi,
                       @RequestParam(required = false) Integer responden, @RequestParam(required = false) String alasanTerlambat,
                       RedirectAttributes redirect) {
        return aksi("/mutu/survei", redirect, "Survei dicatat.", () -> mutu.catatSurvei(
            new LayananMutu.IsianKegiatan(unitId, judul, mulai, selesai, tempat, moda, penanggungJawab, List.of(), "dicatat",
                kosong(alasanTerlambat)), new LayananMutu.IsianSurvei(kelompok, periode, populasi, responden)));
    }

    // --- RTM (QC-50 to QC-52)

    @GetMapping("/mutu/rtm")
    @Tindakan(value = "daftar", bila = "pengelola")
    String daftarRtm(@RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        model.addAttribute("daftar",
            Halaman.dari(masukan.daftar().stream().filter(r -> akses.boleh(pengguna.akunId(), r.unitId())).toList(), hal));
        model.addAttribute("pengelola", pengelola);
        if (pengelola) {
            model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
            model.addAttribute("daftarPegawai", kegiatan.pegawai(""));
        }
        return "mutu/rtm-daftar";
    }

    @PostMapping("/mutu/rtm")
    String buatRtm(@RequestParam UUID unitId, @RequestParam String judul,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate selesai,
                   @RequestParam String tempat, @RequestParam String moda, @RequestParam UUID penanggungJawab,
                   @RequestParam(required = false) List<UUID> peserta,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tinjauanMulai,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tinjauanSampai,
                   @RequestParam(required = false) String alasanTerlambat, RedirectAttributes redirect) {
        try {
            UUID id = mutu.buatRtm(new LayananMutu.IsianKegiatan(unitId, judul, mulai, selesai, tempat, moda, penanggungJawab, peserta,
                "dicatat", kosong(alasanTerlambat)), tinjauanMulai, tinjauanSampai);
            redirect.addFlashAttribute("pesan", "RTM didaftarkan.");
            return "redirect:/mutu/rtm/" + id;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/mutu/rtm";
        }
    }

    /** The parts of an RTM: its decisions, then its inputs (QC-50). */
    private static final List<String> BAGIAN_RTM = List.of("putusan", "sebelumnya", "temuan", "monev", "capaian", "survei", "kewajiban",
        "lewat", "perubahan");

    @GetMapping("/mutu/rtm/{id}")
    @Tindakan(value = "putusan", bila = "pengelola")
    @Tindakan(value = "temuan", bila = "memutusTemuan")
    String rtm(@PathVariable UUID id, @RequestParam(required = false) String bagian, @RequestParam(required = false) Integer hal,
               @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        MasukanRtm.Rtm r = ada(() -> masukan.rtm(id));
        if (!akses.boleh(pengguna.akunId(), r.unitId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        MasukanRtm.Masukan m = masukan.masukan(id);
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        List<KueriKegiatan.TindakLanjut> putusan = kegiatan.tindakLanjutKegiatan(id);
        List<LayananMutu.PutusanTemuan> putusanTemuan = mutu.putusanTemuan(id);
        String b = bagian(BAGIAN_RTM, bagian);
        model.addAttribute("r", r);
        model.addAttribute("bagian", b);
        Map<String, Integer> jumlah = new LinkedHashMap<>();
        List<List<?>> isi = List.of(putusan, m.putusanSebelumnya(), m.temuan(), m.monev(), m.capaian(), m.survei(), m.kewajiban(),
            m.lewatTenggat(), m.perubahan());
        for (int i = 0; i < BAGIAN_RTM.size(); i++) {
            jumlah.put(BAGIAN_RTM.get(i), isi.get(i).size() + (i == 0 ? putusanTemuan.size() : 0));
        }
        model.addAttribute("jumlah", jumlah);
        model.addAttribute("daftar", Halaman.dari(isi.get(BAGIAN_RTM.indexOf(b)), hal));
        model.addAttribute("putusanTemuan", putusanTemuan);
        model.addAttribute("pengelola", pengelola);
        model.addAttribute("memutusTemuan", pengelola && !m.temuan().isEmpty());
        model.addAttribute("belumDiputus", m.temuan().stream().filter(KueriMutu.Temuan::terbuka)
            .filter(t -> putusanTemuan.stream().noneMatch(p -> p.temuanId().equals(t.id()))).count());
        if (pengelola) {
            model.addAttribute("daftarTemuan", m.temuan());
            model.addAttribute("daftarJabatan", organisasi.jabatan(hariIni()));
            model.addAttribute("daftarMenjawab", pilihanMenjawab(m));
        }
        return "mutu/rtm";
    }

    /** The inputs a decision can answer, by part; the value is the reference the decision keeps. */
    private static Map<String, List<PilihanBukti>> pilihanMenjawab(MasukanRtm.Masukan m) {
        Map<String, List<PilihanBukti>> hasil = new LinkedHashMap<>();
        hasil.put("Temuan audit", m.temuan().stream().map(t -> new PilihanBukti("temuan:" + t.id(), t.kode() + " " + t.kondisi())).toList());
        hasil.put("Indikator standar", m.monev().stream()
            .map(b -> new PilihanBukti("indikator:" + b.indikatorKode(), b.indikatorKode() + " " + b.indikatorNama())).distinct().toList());
        hasil.put("Putusan RTM sebelumnya", tindakLanjut(m.putusanSebelumnya()));
        hasil.put("Tindak lanjut lewat tenggat", tindakLanjut(m.lewatTenggat()));
        hasil.values().removeIf(List::isEmpty);
        return hasil;
    }

    private static List<PilihanBukti> tindakLanjut(List<KueriKegiatan.TindakLanjut> daftar) {
        return daftar.stream().map(x -> new PilihanBukti("tindak_lanjut:" + x.id(), x.uraian())).toList();
    }

    @PostMapping("/mutu/rtm/{id}/bekukan")
    String bekukan(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi("/mutu/rtm/" + id, redirect, "Masukan dibekukan.", () -> mutu.bekukan(id));
    }

    @PostMapping("/mutu/rtm/{id}/putusan")
    String putusan(@PathVariable UUID id, @RequestParam String uraian, @RequestParam UUID jabatanId,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat,
                   @RequestParam(required = false) String menjawab, RedirectAttributes redirect) {
        return aksi("/mutu/rtm/" + id, redirect, "Putusan dicatat.", () -> mutu.catatPutusan(id, uraian, jabatanId, tenggat, menjawab));
    }

    @PostMapping("/mutu/rtm/{id}/temuan")
    String putusanTemuan(@PathVariable UUID id, @RequestParam UUID temuan, @RequestParam String putusan,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggatBaru,
                         @RequestParam String catatan, RedirectAttributes redirect) {
        return aksi("/mutu/rtm/" + id, redirect, "Putusan atas temuan dicatat.",
            () -> mutu.putuskanTemuan(id, temuan, putusan, tenggatBaru, catatan));
    }

    // --- Cycle report (QC-70)

    @GetMapping("/mutu/siklus")
    String siklus(@RequestParam(required = false) String tahun, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("tahun", tahun);
        if (tahun != null && !tahun.isBlank()) {
            try {
                KueriSiklus.Siklus s = siklus.siklus(tahun.strip());
                model.addAttribute("s", s);
                model.addAttribute("rtmTerbaca", s.rtm().stream().map(KueriSiklus.Rtm::kegiatanId)
                    .filter(x -> akses.boleh(pengguna.akunId(), masukan.rtm(x).unitId())).toList());
            } catch (PerubahanDitolak e) {
                model.addAttribute("galat", jelaskan(e));
            }
        }
        return "mutu/siklus";
    }

    // --- Helpers

    /** The part of a record or list that is shown; without one, the first. */
    private static String bagian(List<String> daftar, String b) {
        if (b == null) {
            return daftar.getFirst();
        }
        if (!daftar.contains(b)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "bagian " + b);
        }
        return b;
    }

    private static List<String> daftar(String s) {
        return Arrays.stream(s.split("[,\\s]+")).map(String::strip).filter(x -> !x.isEmpty()).toList();
    }

    private static String kosong(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static byte[] bytes(MultipartFile f) {
        try {
            return f.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private <T> T ada(Supplier<T> cari) {
        try {
            return cari.get();
        } catch (PerubahanDitolak e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private String aksi(String ke, RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:" + ke;
    }

    private String jelaskan(PerubahanDitolak e) {
        return penjelas.jelaskan(e, hariIni());
    }
}
