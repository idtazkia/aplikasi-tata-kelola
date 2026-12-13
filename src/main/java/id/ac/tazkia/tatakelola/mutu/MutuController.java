package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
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
    private final AksesMutu akses;
    private final PenyimpananBerkas penyimpanan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    MutuController(LayananAudit audit, LayananMutu mutu, LayananStrategi strategi, KueriMutu kueri, KueriSiklus siklus,
                   MasukanRtm masukan, KueriKegiatan kegiatan, KueriOrganisasi organisasi, PenyimpananBerkas penyimpanan,
                   PenjelasPenolakan penjelas, AksesMutu akses, Clock jam) {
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
    String daftarAudit(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", kueri.daftarAudit());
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
            redirect.addFlashAttribute("pesan", "Rencana audit " + kode + " dibuat.");
            return "redirect:/mutu/audit/" + id;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/mutu/audit";
        }
    }

    @GetMapping("/mutu/audit/{id}")
    String detailAudit(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriMutu.Audit a = ada(() -> kueri.audit(id));
        List<KueriMutu.Auditi> auditi = kueri.daftarAuditi(id);
        model.addAttribute("a", a);
        model.addAttribute("auditi", auditi);
        model.addAttribute("tim", auditi.stream().collect(java.util.stream.Collectors.toMap(KueriMutu.Auditi::id, x -> kueri.tim(x.id()))));
        model.addAttribute("terbaca", auditi.stream().map(KueriMutu.Auditi::id).filter(x -> akses.bolehAuditi(pengguna.akunId(), x)).toList());
        model.addAttribute("butir", kueri.daftarButir(id));
        model.addAttribute("konsolidasi", kueri.konsolidasiUntuk(pengguna.akunId(), id));
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        model.addAttribute("pengelola", pengelola);
        model.addAttribute("ketua", a.status().equals("diajukan") && kueri.pelaksanaKetua(hariIni()).contains(pengguna.orangId()));
        if (pengelola) {
            model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
            model.addAttribute("daftarPegawai", kegiatan.pegawai(""));
            model.addAttribute("daftarPencari", kueri.namaPencari());
        }
        return "mutu/audit";
    }

    @PostMapping("/mutu/audit/{id}/auditi")
    String tambahAuditi(@PathVariable UUID id, @RequestParam UUID unitId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate selesai,
                        @RequestParam String standar, @RequestParam String tempat, @RequestParam String moda, RedirectAttributes redirect) {
        return aksi(keAudit(id), redirect, "Unit yang diaudit ditambahkan.",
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

    @PostMapping("/mutu/audit/{id}/butir")
    String tambahButirPeriksa(@PathVariable UUID id, @RequestParam String kode, @RequestParam String pernyataanKode,
                              @RequestParam String pertanyaan, @RequestParam String jenisBukti,
                              @RequestParam(required = false) String pencari, @RequestParam(required = false) String parameter,
                              @RequestParam(required = false) String uraianBukti, RedirectAttributes redirect) {
        return aksi(keAudit(id), redirect, "Butir " + kode + " ditambahkan.", () -> audit.tambahButir(id,
            new LayananAudit.IsianButir(kode, pernyataanKode, pertanyaan, jenisBukti, pencari, parameter, uraianBukti)));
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

    @GetMapping("/mutu/auditi/{id}")
    String auditi(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriMutu.Auditi x = ada(() -> kueri.auditi(id));
        if (!akses.bolehAuditi(pengguna.akunId(), id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        KueriMutu.Audit a = kueri.audit(x.auditId());
        List<KueriMutu.Auditor> tim = kueri.tim(id);
        model.addAttribute("x", x);
        model.addAttribute("a", a);
        model.addAttribute("tim", tim);
        model.addAttribute("jawaban", kueri.jawaban(id));
        model.addAttribute("temuan", kueri.temuanAuditi(id));
        boolean terbuka = a.status().equals("disetujui") && x.laporanFinalPada() == null;
        boolean kepala = kueri.kepala(pengguna.akunId(), x.unitId());
        boolean auditor = tim.stream().anyMatch(o -> o.orangId().equals(pengguna.orangId()));
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        model.addAttribute("terbuka", terbuka);
        model.addAttribute("kepala", kepala);
        model.addAttribute("auditor", auditor || (a.arsip() && pengelola));
        model.addAttribute("ketuaAuditor", tim.stream().anyMatch(o -> o.ketua() && o.orangId().equals(pengguna.orangId())));
        model.addAttribute("pengelola", pengelola);
        if (terbuka && kepala) {
            model.addAttribute("cocok", kueri.jawaban(id).stream().filter(j -> j.jenisBukti().equals("aplikasi"))
                .collect(java.util.stream.Collectors.toMap(KueriMutu.Jawaban::butirId, j -> audit.cocok(id, j.butirId()))));
        }
        return "mutu/auditi";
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
        return aksi(keAuditi(id), redirect, diliput ? "Butir ditandai untuk diliput." : "Tanda liput dihapus.",
            () -> audit.tandaiLiput(id, butir, diliput));
    }

    @PostMapping("/mutu/auditi/{id}/butir/{butir}/nilai")
    String nilai(@PathVariable UUID id, @PathVariable UUID butir, @RequestParam String hasil, RedirectAttributes redirect) {
        return aksi(keAuditi(id), redirect, "Hasil butir disimpan.", () -> audit.nilai(id, butir, hasil));
    }

    @PostMapping("/mutu/auditi/{id}/temuan")
    String catatTemuan(@PathVariable UUID id, @RequestParam String pernyataanKode, @RequestParam String kategori,
                       @RequestParam String kondisi, @RequestParam(required = false) String akarPenyebab,
                       @RequestParam(required = false) String akibat, @RequestParam(required = false) String rekomendasi,
                       @RequestParam(required = false) String bukti, RedirectAttributes redirect) {
        return aksi(keAuditi(id), redirect, "Temuan dicatat.", () -> audit.catatTemuan(id, new LayananAudit.IsianTemuan(pernyataanKode,
            kategori, kondisi, akarPenyebab, akibat, rekomendasi, bukti == null || bukti.isBlank() ? List.of() : daftar(bukti))));
    }

    @PostMapping("/mutu/auditi/{id}/final")
    String finalkan(@PathVariable UUID id,
                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                    RedirectAttributes redirect) {
        return aksi(keAuditi(id), redirect, "Laporan audit final.", () -> {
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
    String daftarTemuan(@RequestParam(required = false) UUID audit, @RequestParam(required = false) UUID unit,
                        @RequestParam(required = false) String kategori, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        Model model) {
        model.addAttribute("daftar", kueri.daftarTemuan(pengguna.akunId(), audit, unit, kategori == null || kategori.isBlank() ? null : kategori));
        model.addAttribute("daftarAudit", kueri.daftarAudit());
        model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
        model.addAttribute("audit", audit);
        model.addAttribute("unit", unit);
        model.addAttribute("kategori", kategori);
        model.addAttribute("kebijakan", kueri.kebijakanTemuan());
        model.addAttribute("pengelola", kueri.pengelola(pengguna.akunId()));
        return "mutu/temuan-daftar";
    }

    @GetMapping("/mutu/temuan/{id}")
    String temuan(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriMutu.Temuan t = ada(() -> kueri.temuan(id));
        KueriMutu.Auditi x = kueri.auditi(t.auditiId());
        if (!akses.bolehTemuan(pengguna.akunId(), id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("t", t);
        model.addAttribute("bacaLaporan", akses.bolehAuditi(pengguna.akunId(), x.id()));
        model.addAttribute("x", x);
        model.addAttribute("riwayat", t.tindakLanjutId() == null ? List.of() : kegiatan.riwayatTindakLanjut(t.tindakLanjutId()));
        model.addAttribute("batas", x.laporanFinalPada() == null || t.kategori().equals("praktik_baik") ? null : audit.batasTenggat(id));
        model.addAttribute("kepala", kueri.kepala(pengguna.akunId(), x.unitId()));
        model.addAttribute("pengelola", kueri.pengelola(pengguna.akunId()));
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
        return aksi("/mutu/temuan/" + id, redirect, "RTL dicatat.", () -> audit.catatRtl(id, tindakan, tenggat));
    }

    @PostMapping("/mutu/temuan/{id}/tenggat")
    String ubahTenggat(@PathVariable UUID id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat,
                       @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi("/mutu/temuan/" + id, redirect, "Tenggat RTL diubah.", () -> audit.ubahTenggatRtl(id, tenggat, alasan));
    }

    @PostMapping("/mutu/temuan/{id}/verifikasi")
    String verifikasi(@PathVariable UUID id, @RequestParam boolean diterima, @RequestParam(required = false) String catatan,
                      RedirectAttributes redirect) {
        return aksi("/mutu/temuan/" + id, redirect, diterima ? "Penutupan diterima." : "Penutupan dikembalikan.",
            () -> audit.verifikasi(id, diterima, catatan));
    }

    @PostMapping("/mutu/kebijakan-temuan")
    String kebijakan(@RequestParam String kategori, @RequestParam int batasHari,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                     RedirectAttributes redirect) {
        return aksi("/mutu/temuan", redirect, "Batas hari diubah.", () -> audit.ubahKebijakanTemuan(kategori, batasHari, mulai));
    }

    private String keTemuanAuditi(UUID temuan) {
        return keAuditi(ada(() -> kueri.temuan(temuan)).auditiId());
    }

    // --- Monitoring (QC-10, QC-11)

    @GetMapping("/mutu/monev")
    String monev(@RequestParam(required = false) String periode, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        model.addAttribute("periode", periode);
        model.addAttribute("pengelola", pengelola);
        model.addAttribute("laporan", kueri.daftarMonev());
        if (periode != null && !periode.isBlank()) {
            model.addAttribute("kegiatanMonev", kueri.daftarMonev().stream().filter(l -> l.periode().equals(periode.strip()))
                .map(KueriMutu.LaporanMonev::kegiatanId).findFirst().orElse(null));
            try {
                model.addAttribute("baris", kueri.monevUntuk(pengguna.akunId(), periode.strip()));
            } catch (PerubahanDitolak e) {
                model.addAttribute("galat", jelaskan(e));
            }
        }
        if (pengelola) {
            model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
            model.addAttribute("daftarPegawai", kegiatan.pegawai(""));
            model.addAttribute("daftarJabatan", organisasi.jabatan(hariIni()));
        }
        return "mutu/monev";
    }

    @PostMapping("/mutu/monev")
    String buatMonev(@RequestParam String periode, @RequestParam UUID unitId, @RequestParam String judul,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate selesai,
                     @RequestParam String tempat, @RequestParam String moda, @RequestParam UUID penanggungJawab,
                     @RequestParam(required = false) String alasanTerlambat, RedirectAttributes redirect) {
        return aksi("/mutu/monev?periode=" + periode, redirect, "Laporan monev didaftarkan.", () -> mutu.buatMonev(
            new LayananMutu.IsianKegiatan(unitId, judul, mulai, selesai, tempat, moda, penanggungJawab, List.of(), "dicatat",
                kosong(alasanTerlambat)), periode));
    }

    @PostMapping("/mutu/monev/menyimpang")
    String menyimpang(@RequestParam String indikator, @RequestParam UUID unitId, @RequestParam String periode,
                      @RequestParam boolean menyimpang, @RequestParam(required = false) String alasan, RedirectAttributes redirect) {
        return aksi("/mutu/monev?periode=" + periode, redirect, "Penilaian disimpan.",
            () -> mutu.nilaiMenyimpang(indikator, unitId, periode, menyimpang, alasan));
    }

    @PostMapping("/mutu/monev/{kegiatan}/analisis")
    String analisis(@PathVariable UUID kegiatan, @RequestParam String periode, @RequestParam String indikator, @RequestParam UUID unitId,
                    @RequestParam String analisis, @RequestParam String tindakan, @RequestParam UUID jabatanId,
                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat,
                    RedirectAttributes redirect) {
        return aksi("/mutu/monev?periode=" + periode, redirect, "Analisis dan tindak lanjut dicatat.",
            () -> mutu.analisis(kegiatan, indikator, unitId, analisis, tindakan, jabatanId, tenggat));
    }

    // --- Surveys (QC-40 to QC-42)

    @GetMapping("/mutu/survei")
    String survei(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        model.addAttribute("daftar", kueri.daftarSurvei());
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
    String daftarRtm(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        model.addAttribute("daftar", masukan.daftar().stream().filter(r -> akses.boleh(pengguna.akunId(), r.unitId())).toList());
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

    @GetMapping("/mutu/rtm/{id}")
    String rtm(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        MasukanRtm.Rtm r = ada(() -> masukan.rtm(id));
        if (!akses.boleh(pengguna.akunId(), r.unitId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        model.addAttribute("r", r);
        model.addAttribute("m", masukan.masukan(id));
        model.addAttribute("putusan", kegiatan.tindakLanjutKegiatan(id));
        model.addAttribute("putusanTemuan", mutu.putusanTemuan(id));
        model.addAttribute("pengelola", pengelola);
        if (pengelola) {
            model.addAttribute("daftarJabatan", organisasi.jabatan(hariIni()));
        }
        return "mutu/rtm";
    }

    @PostMapping("/mutu/rtm/{id}/bekukan")
    String bekukan(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi("/mutu/rtm/" + id, redirect, "Masukan RTM dibekukan.", () -> mutu.bekukan(id));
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
