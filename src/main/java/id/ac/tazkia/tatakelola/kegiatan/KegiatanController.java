package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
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
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Activity pages (design, pages). Every employee lists and reads activities; evidence files only
 * those who may read them (R3, 404 otherwise). Writing is checked by the services against the
 * recorder rule (R2), so a refusal comes back as a message on the page.
 */
@Controller
class KegiatanController {

    record Form(UUID unitId, String jenis, String judul,
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate selesai,
                String tempat, String moda, String uraian, UUID penanggungJawab, List<UUID> peserta,
                String dasarJenis, String dasarKeterangan, UUID dasarNaskahMasuk, UUID dasarKeputusan,
                String alasanTerlambat, UUID dasarButir) {

        LayananKegiatan.Daftar daftar() {
            List<LayananKegiatan.Dasar> dasar = new ArrayList<>();
            if (dasarJenis != null && !dasarJenis.isBlank()) {
                dasar.add(new LayananKegiatan.Dasar(dasarJenis, dasarKeterangan, dasarNaskahMasuk, dasarKeputusan));
            }
            if (dasarButir != null) {
                dasar.add(LayananKegiatan.Dasar.renop(dasarButir));
            }
            return new LayananKegiatan.Daftar(unitId, jenis, judul, mulai, selesai, tempat, moda, uraian, penanggungJawab,
                peserta == null ? List.of() : peserta, dasar, alasanTerlambat, "dicatat", false);
        }

        static Form kosong() {
            return new Form(null, null, null, null, null, null, null, null, null, List.of(), null, null, null, null, null, null);
        }
    }

    private final LayananKegiatan layanan;
    private final KueriKegiatan kueri;
    private final PenjelasPenolakan penjelas;
    private final PenyimpananBerkas penyimpanan;
    private final Clock jam;

    KegiatanController(LayananKegiatan layanan, KueriKegiatan kueri, PenjelasPenolakan penjelas,
                       PenyimpananBerkas penyimpanan, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.penjelas = penjelas;
        this.penyimpanan = penyimpanan;
        this.jam = jam;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Lists and the record

    /** Own activities or all of them (Module 13, UI-14): who records for no unit starts with their own. */
    enum Milik { saya, semua }

    @GetMapping("/kegiatan")
    String daftar(@RequestParam(required = false) UUID unit, @RequestParam(required = false) String jenis,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dari,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                  @RequestParam(required = false) String kelengkapan, @RequestParam(required = false) Milik milik,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        String lengkap = kelengkapan == null || kelengkapan.isBlank() ? null : kelengkapan;
        String j = jenis == null || jenis.isBlank() ? null : jenis;
        boolean perekam = !kueri.unitBolehCatat(pengguna.akunId()).isEmpty();
        boolean tanpaSaringan = unit == null && j == null && dari == null && sampai == null && lengkap == null;
        boolean saya = pengguna.orangId() != null && (milik == null ? tanpaSaringan && !perekam : milik == Milik.saya);
        KueriKegiatan.Kriteria f = new KueriKegiatan.Kriteria(j, unit, true, dari, sampai, lengkap, null, saya ? pengguna.orangId() : null);
        model.addAttribute("daftar", kueri.cari(f));
        model.addAttribute("f", f);
        model.addAttribute("milik", saya ? Milik.saya : Milik.semua);
        model.addAttribute("daftarUnit", kueri.unit(""));
        model.addAttribute("daftarJenis", kueri.jenisKegiatan(hariIni()));
        model.addAttribute("bolehCatat", perekam);
        if (pengguna.boleh(Izin.CATAT_KEGIATAN_SEMUA)) {
            model.addAttribute("terlambat", kueri.terlambat(hariIni()));
        }
        return "kegiatan/daftar";
    }

    @GetMapping("/kegiatan/{id}")
    String detail(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriKegiatan.Detail d = ada(() -> kueri.detail(id));
        model.addAttribute("d", d);
        model.addAttribute("tindakLanjut", kueri.untuk(pengguna.akunId(), d.tindakLanjut()));
        model.addAttribute("bacaBukti", kueri.bolehBacaBukti(id, pengguna.akunId(), hariIni()));
        model.addAttribute("perekam", kueri.bolehCatatKegiatan(d.ringkas().id(), pengguna.akunId(), hariIni()));
        model.addAttribute("naskah", kueri.naskahKegiatan(id));
        model.addAttribute("daftarJabatan", kueri.jabatan(""));
        model.addAttribute("daftarJenisArtefak", kueri.jenisArtefak(hariIni()));
        model.addAttribute("daftarBernaskah", kueri.jenisBernaskah(hariIni()));
        model.addAttribute("daftarUnit", kueri.unitBolehCatat(pengguna.akunId()));
        model.addAttribute("daftarJenis", kueri.jenisKegiatan(hariIni()));
        model.addAttribute("hariIni", hariIni());
        return "kegiatan/detail";
    }

    @GetMapping("/kegiatan/bukti/{id}")
    ResponseEntity<byte[]> berkasBukti(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        UUID kegiatan = ada(() -> kueri.kegiatanBukti(id));
        if (!kueri.bolehBacaBukti(kegiatan, pengguna.akunId(), hariIni())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        KueriKegiatan.Bukti b = kueri.bukti(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (b.berkasSha256() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(b.namaAsli()).build().toString())
            .contentType(MediaType.parseMediaType(b.media())).body(penyimpanan.baca(b.berkasSha256()));
    }

    // --- Registering and editing

    @GetMapping("/kegiatan/baru")
    String baru(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("form", Form.kosong());
        pilihan(pengguna, model);
        return "kegiatan/baru";
    }

    @PostMapping("/kegiatan/baru")
    String daftarkan(@ModelAttribute("form") Form form, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                     Model model, RedirectAttributes redirect) {
        try {
            UUID id = layanan.daftarkan(form.daftar());
            redirect.addFlashAttribute("pesan", "Kegiatan didaftarkan.");
            return "redirect:/kegiatan/" + id;
        } catch (PerubahanDitolak e) {
            model.addAttribute("galat", jelaskan(e));
            pilihan(pengguna, model);
            return "kegiatan/baru";
        }
    }

    @GetMapping("/kegiatan/{id}/ubah")
    String ubah(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model,
                RedirectAttributes redirect) {
        KueriKegiatan.Detail d = ada(() -> kueri.detail(id));
        try {
            layanan.periksaUbah(id);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/kegiatan/" + id;
        }
        KueriKegiatan.Dasar x = d.dasar().stream().filter(a -> a.jenis().equals("eksternal")).findFirst().orElse(null);
        UUID butir = d.dasar().stream().filter(a -> a.jenis().equals("renop")).map(KueriKegiatan.Dasar::pernyataanId).findFirst()
            .orElse(null);
        model.addAttribute("id", id);
        model.addAttribute("form", new Form(d.ringkas().unitId(), d.ringkas().jenis(), d.ringkas().judul(),
            d.ringkas().mulai(), d.ringkas().selesai(), d.tempat(), d.moda(), d.uraian(), d.penanggungJawabId(),
            d.pesertaId(), x == null ? null : x.jenisLuar(), x == null ? null : x.keterangan(), x == null ? null : x.naskahMasukId(),
            x == null ? null : x.keputusanId(), d.alasanTerlambat(), butir));
        pilihan(pengguna, model);
        return "kegiatan/ubah";
    }

    @PostMapping("/kegiatan/{id}/ubah")
    String simpan(@PathVariable UUID id, @ModelAttribute("form") Form form,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model, RedirectAttributes redirect) {
        try {
            layanan.ubah(id, form.daftar());
            redirect.addFlashAttribute("pesan", "Kegiatan disimpan.");
            return "redirect:/kegiatan/" + id;
        } catch (PerubahanDitolak e) {
            model.addAttribute("galat", jelaskan(e));
            model.addAttribute("id", id);
            pilihan(pengguna, model);
            return "kegiatan/ubah";
        }
    }

    @PostMapping("/kegiatan/{id}/koreksi")
    String koreksi(@PathVariable UUID id, @RequestParam String kolom, @RequestParam String baru,
                   @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi(id, redirect, "Koreksi dicatat.", () -> layanan.koreksi(id, kolom, baru, alasan));
    }

    @PostMapping("/kegiatan/{id}/batal")
    String batal(@PathVariable UUID id, @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi(id, redirect, "Kegiatan dibatalkan.", () -> layanan.batalkan(id, alasan));
    }

    @PostMapping("/kegiatan/{id}/artefak")
    String artefak(@PathVariable UUID id, @RequestParam String jenisArtefak, RedirectAttributes redirect) {
        return aksi(id, redirect, "Artefak pilihan ditambahkan.", () -> layanan.tambahArtefak(id, jenisArtefak));
    }

    // --- Evidence

    @PostMapping("/kegiatan/{id}/bukti")
    String lampirkan(@PathVariable UUID id, @RequestParam String jenisArtefak, @RequestParam MultipartFile berkas,
                     @RequestParam(defaultValue = "false") boolean akhir,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate isiTanggal,
                     @RequestParam(required = false) String isiNomor, @RequestParam(required = false) String isiPenandatangan,
                     @RequestParam(required = false) String isiRingkasan, @RequestParam(required = false) UUID menggantikan,
                     RedirectAttributes redirect) {
        byte[] isi = bytes(berkas);
        return aksi(id, redirect, "Bukti dilampirkan.", () -> layanan.lampirkanBerkas(id, jenisArtefak,
            new LayananKegiatan.Berkas(berkas.getOriginalFilename(), berkas.getContentType(), isi), akhir,
            new LayananKegiatan.Isi(isiTanggal, isiNomor, isiPenandatangan, isiRingkasan), menggantikan));
    }

    @PostMapping("/kegiatan/{id}/rujukan")
    String rujukan(@PathVariable UUID id, @RequestParam String jenisArtefak, @RequestParam String sumber,
                   @RequestParam UUID rujukan, @RequestParam(required = false) UUID menggantikan,
                   RedirectAttributes redirect) {
        return aksi(id, redirect, "Bukti dilampirkan dengan rujukan.",
            () -> layanan.lampirkanRujukan(id, jenisArtefak, sumber, rujukan, menggantikan));
    }

    @PostMapping("/kegiatan/bukti/{bukti}/final")
    String akhir(@PathVariable UUID bukti,
                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate isiTanggal,
                 @RequestParam(required = false) String isiNomor, @RequestParam(required = false) String isiPenandatangan,
                 @RequestParam(required = false) String isiRingkasan, RedirectAttributes redirect) {
        UUID id = ada(() -> kueri.kegiatanBukti(bukti));
        return aksi(id, redirect, "Bukti ditandai final.",
            () -> layanan.tandaiFinal(bukti, new LayananKegiatan.Isi(isiTanggal, isiNomor, isiPenandatangan, isiRingkasan)));
    }

    // --- Follow-ups

    @PostMapping("/kegiatan/{id}/tindak-lanjut")
    String tindakLanjut(@PathVariable UUID id, @RequestParam String uraian, @RequestParam(required = false) UUID jabatan,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat,
                        RedirectAttributes redirect) {
        return aksi(id, redirect, "Tindak lanjut dicatat.", () -> layanan.catatTindakLanjut(id, uraian, jabatan, tenggat));
    }

    @GetMapping("/tindak-lanjut")
    String tindakLanjutSaya(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", kueri.tindakLanjutTerbuka(pengguna.akunId()));
        return "kegiatan/tindak-lanjut";
    }

    @GetMapping("/tindak-lanjut/{id}")
    String tindakLanjutDetail(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriKegiatan.TindakLanjut t = ada(() -> kueri.tindakLanjut(id));
        if (!kueri.bolehBaca(pengguna.akunId(), "tindak_lanjut:" + id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("t", t);
        model.addAttribute("riwayat", kueri.riwayatTindakLanjut(id));
        return "kegiatan/tindak-lanjut-detail";
    }

    @PostMapping("/tindak-lanjut/{id}/tutup")
    String tutup(@PathVariable UUID id, @RequestParam String catatan, @RequestParam String rujukan,
                 RedirectAttributes redirect) {
        return aksiTl(id, redirect, "Tindak lanjut ditutup.", () -> layanan.tutupTindakLanjut(id, catatan, rujukan));
    }

    @PostMapping("/tindak-lanjut/{id}/buka")
    String buka(@PathVariable UUID id, @RequestParam String alasan, RedirectAttributes redirect) {
        return aksiTl(id, redirect, "Tindak lanjut dibuka kembali.", () -> layanan.bukaTindakLanjut(id, alasan));
    }

    // --- Report (ACT-50)

    @GetMapping("/kegiatan/laporan")
    String laporan(@RequestParam(required = false) UUID unit,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dari,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                   @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftarUnit", kueri.unit(""));
        model.addAttribute("unit", unit);
        model.addAttribute("dari", dari);
        model.addAttribute("sampai", sampai);
        if (unit != null && dari != null && sampai != null) {
            KueriKegiatan.Laporan l = kueri.laporan(unit, dari, sampai);
            model.addAttribute("l", l);
            model.addAttribute("lewat", kueri.untuk(pengguna.akunId(), l.lewatTenggat()));
        }
        return "kegiatan/laporan";
    }

    // --- Helpers

    private void pilihan(Pengguna pengguna, Model model) {
        model.addAttribute("daftarUnit", kueri.unitBolehCatat(pengguna.akunId()));
        model.addAttribute("daftarJenis", kueri.jenisKegiatan(hariIni()));
        model.addAttribute("daftarPegawai", kueri.pegawai(""));
        model.addAttribute("daftarModa", List.of("luring", "daring", "hibrida"));
        model.addAttribute("daftarButir", kueri.butirBerlaku(hariIni()));
        model.addAttribute("daftarJenisLuar",
            List.of("hibah", "regulasi", "undangan", "permintaan_mitra", "asesmen_eksternal"));
    }

    private String aksi(UUID id, RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/kegiatan/" + id;
    }

    private String aksiTl(UUID id, RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/tindak-lanjut/" + id;
    }

    private String jelaskan(PerubahanDitolak e) {
        return penjelas.jelaskan(e, hariIni());
    }

    private static <T> T ada(Supplier<T> baca) {
        try {
            return baca.get();
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private static byte[] bytes(MultipartFile f) {
        try {
            return f.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
