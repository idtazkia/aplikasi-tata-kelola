package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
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

    /** Own activities, those of the units the person records for, or all of them (Module 13, UI-14). */
    enum Milik { saya, unit, semua }

    enum Bagian { ringkasan, bukti, naskah, tindak_lanjut, koreksi }

    @GetMapping("/kegiatan")
    String daftar(@RequestParam(required = false) UUID unit, @RequestParam(required = false) String jenis,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dari,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                  @RequestParam(required = false) String kelengkapan, @RequestParam(required = false) Milik milik, @RequestParam(required = false) Integer hal,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        String lengkap = isi(kelengkapan);
        String j = isi(jenis);
        boolean semuaUnit = pengguna.boleh(Izin.CATAT_KEGIATAN_SEMUA);
        List<UUID> unitPerekam = kueri.unitBolehCatat(pengguna.akunId()).stream().map(KueriKegiatan.PilihanId::id).toList();
        // Who records for every unit has no units of their own to single out.
        boolean tabUnit = !semuaUnit && !unitPerekam.isEmpty();
        boolean tanpaSaringan = unit == null && j == null && dari == null && sampai == null && lengkap == null;
        Milik m = milik != null ? milik : tanpaSaringan && unitPerekam.isEmpty() ? Milik.saya : Milik.semua;
        if (m == Milik.saya && pengguna.orangId() == null || m == Milik.unit && !tabUnit) {
            m = Milik.semua;
        }
        KueriKegiatan.Kriteria f = new KueriKegiatan.Kriteria(j, unit, true, dari, sampai, lengkap, null,
            m == Milik.saya ? pengguna.orangId() : null);
        model.addAttribute("daftar", kueri.halaman(f, m == Milik.unit ? unitPerekam : null, hal));
        model.addAttribute("f", f);
        model.addAttribute("milik", m);
        model.addAttribute("tabSaya", pengguna.orangId() != null);
        model.addAttribute("tabUnit", tabUnit);
        model.addAttribute("daftarUnit", kueri.unit(""));
        model.addAttribute("daftarJenis", kueri.jenisKegiatan(hariIni()));
        model.addAttribute("bolehCatat", !unitPerekam.isEmpty());
        if (semuaUnit) {
            model.addAttribute("terlambat", kueri.jumlah(new KueriKegiatan.Kriteria(null, null, true, null, null, "terlambat",
                null, null), null));
        }
        return "kegiatan/daftar";
    }

    @GetMapping("/kegiatan/{id}")
    @Tindakan(value = "lampirkan", bila = "mencatat")
    @Tindakan(value = "rujukan", bila = "mencatat")
    @Tindakan(value = "final", bila = "menandaiFinal")
    @Tindakan(value = "artefak", bila = "mencatat")
    @Tindakan(value = "tindak-lanjut", bila = "mencatat")
    @Tindakan(value = "koreksi", bila = "mengoreksi")
    @Tindakan(value = "batal", bila = "mencatat")
    String detail(@PathVariable UUID id, @RequestParam(required = false) Bagian bagian,
                  @RequestParam(required = false) String aksi, @RequestParam(required = false) UUID bukti,
                  @RequestParam(required = false) String jenis,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriKegiatan.Detail d = ada(() -> kueri.detail(id));
        boolean perekam = kueri.bolehCatatKegiatan(id, pengguna.akunId(), hariIni());
        String status = d.ringkas().status();
        KueriKegiatan.Bukti dipilih = d.bukti().stream().filter(b -> b.id().equals(bukti)).findFirst().orElse(null);
        model.addAttribute("d", d);
        model.addAttribute("bagian", bagian == null ? Bagian.ringkasan : bagian);
        model.addAttribute("tindakLanjut", kueri.untuk(pengguna.akunId(), d.tindakLanjut()));
        model.addAttribute("bacaBukti", kueri.bolehBacaBukti(id, pengguna.akunId(), hariIni()));
        model.addAttribute("naskah", kueri.naskahKegiatan(id));
        model.addAttribute("koreksi", kueri.terbaca(d.koreksi()));
        model.addAttribute("perekam", perekam);
        model.addAttribute("mencatat", perekam && !status.equals("batal"));
        model.addAttribute("mengoreksi", perekam && !List.of("batal", "direncanakan").contains(status));
        model.addAttribute("menandaiFinal", perekam && dipilih != null && draf(dipilih));
        model.addAttribute("daftarBernaskah", kueri.jenisBernaskah(hariIni()));
        model.addAttribute("bukti", dipilih);
        model.addAttribute("jenis", jenis);
        if (aksi != null) {
            pilihanTindakan(aksi, d, pengguna, model);
        }
        return "kegiatan/detail";
    }

    /** An uploaded document that still has to be read and marked final (ACT-21). */
    private static boolean draf(KueriKegiatan.Bukti b) {
        return b.keadaan().equals("draf") && b.sumber().equals("berkas");
    }

    private void pilihanTindakan(String aksi, KueriKegiatan.Detail d, Pengguna pengguna, Model model) {
        switch (aksi) {
            case "rujukan" -> {
                int dari = d.ringkas().mulai().getYear() - 1;
                int hingga = d.ringkas().selesai().getYear() + 1;
                model.addAttribute("dari", dari);
                model.addAttribute("hingga", hingga);
                // A list of records shows only what the person may list.
                if (pengguna.boleh(Izin.LIHAT_NOMOR)) {
                    model.addAttribute("daftarNomor", kueri.nomorDirujuk(pengguna.akunId(), dari, hingga));
                }
                if (pengguna.boleh(Izin.LIHAT_KEPUTUSAN)) {
                    model.addAttribute("daftarKeputusan", kueri.keputusanDirujuk(dari, hingga));
                }
                if (pengguna.boleh(Izin.KELOLA_NASKAH_MASUK)) {
                    model.addAttribute("daftarAgenda", kueri.agendaDirujuk(dari, hingga));
                }
            }
            case "artefak" -> {
                List<String> ada = d.artefak().stream().map(KueriKegiatan.Artefak::jenisArtefak).toList();
                model.addAttribute("daftarJenisArtefak",
                    kueri.jenisArtefak(hariIni()).stream().filter(a -> !ada.contains(a.kode())).toList());
            }
            case "tindak-lanjut" -> model.addAttribute("daftarJabatan", kueri.jabatan(""));
            case "koreksi" -> {
                model.addAttribute("daftarUnit", kueri.unitBolehCatat(pengguna.akunId()));
                model.addAttribute("daftarJenis", kueri.jenisKegiatan(hariIni()));
            }
            default -> { }
        }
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
            redirect.addFlashAttribute("pesan", "Perubahan kegiatan disimpan.");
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
        return aksi(id, redirect, "Kegiatan dikoreksi.", () -> layanan.koreksi(id, kolom, baru, alasan));
    }

    @PostMapping("/kegiatan/{id}/batal")
    String batal(@PathVariable UUID id, @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi(id, redirect, "Kegiatan dibatalkan.", () -> layanan.batalkan(id, alasan));
    }

    @PostMapping("/kegiatan/{id}/artefak")
    String artefak(@PathVariable UUID id, @RequestParam String jenisArtefak, RedirectAttributes redirect) {
        return aksi(id, redirect, "Jenis bukti ditambahkan.", () -> layanan.tambahArtefak(id, jenisArtefak));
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
        return aksi(id, redirect, "File dilampirkan.", () -> layanan.lampirkanBerkas(id, jenisArtefak,
            new LayananKegiatan.Berkas(berkas.getOriginalFilename(), berkas.getContentType(), isi), akhir,
            new LayananKegiatan.Isi(isiTanggal, isiNomor, isiPenandatangan, isiRingkasan), menggantikan));
    }

    @PostMapping("/kegiatan/{id}/rujukan")
    String rujukan(@PathVariable UUID id, @RequestParam String jenisArtefak, @RequestParam String sumber,
                   @RequestParam UUID rujukan, @RequestParam(required = false) UUID menggantikan,
                   RedirectAttributes redirect) {
        return aksi(id, redirect, "Dokumen dihubungkan.",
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
        return aksi(id, redirect, "Tindak lanjut dicatat.", () -> layanan.catatTindakLanjut(id, uraian, jabatan, tenggat))
            + "?bagian=tindak_lanjut";
    }

    @GetMapping("/tindak-lanjut")
    String tindakLanjutSaya(@RequestParam(defaultValue = "false") boolean selesai, @RequestParam(required = false) Integer hal,
                            @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", kueri.tindakLanjutMilik(pengguna.akunId(), selesai, hal));
        model.addAttribute("selesai", selesai);
        model.addAttribute("jumlahBelum", kueri.jumlahTindakLanjutMilik(pengguna.akunId(), false));
        model.addAttribute("jumlahSelesai", kueri.jumlahTindakLanjutMilik(pengguna.akunId(), true));
        model.addAttribute("semua", pengguna.boleh(Izin.TUTUP_TINDAK_LANJUT_SEMUA));
        model.addAttribute("hariIni", hariIni());
        return "kegiatan/tindak-lanjut";
    }

    @GetMapping("/tindak-lanjut/{id}")
    @Tindakan(value = "tutup", bila = "bolehTutup")
    @Tindakan(value = "buka", bila = "bolehBuka")
    String tindakLanjutDetail(@PathVariable UUID id, @RequestParam(required = false) String aksi,
                              @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriKegiatan.TindakLanjut t = ada(() -> kueri.tindakLanjut(id));
        if (!kueri.bolehBaca(pengguna.akunId(), "tindak_lanjut:" + id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        List<KueriKegiatan.Riwayat> riwayat = kueri.riwayatTindakLanjut(id);
        boolean pemilik = kueri.pemilikTindakLanjut(pengguna.akunId(), id);
        model.addAttribute("t", t);
        model.addAttribute("riwayat", riwayat);
        model.addAttribute("judul", Stream.concat(Stream.ofNullable(t.ditutupDengan()),
                riwayat.stream().map(KueriKegiatan.Riwayat::rujukan).filter(Objects::nonNull)).distinct()
            .collect(Collectors.toMap(r -> r, r -> kueri.statusUntuk(pengguna.akunId(), r).judul())));
        model.addAttribute("bolehTutup", pemilik && t.status().equals("terbuka"));
        model.addAttribute("bolehBuka", pemilik && t.status().equals("selesai"));
        if ("tutup".equals(aksi)) {
            LocalDate sejak = ada(() -> kueri.detail(t.kegiatanId())).ringkas().mulai();
            model.addAttribute("sejak", sejak);
            model.addAttribute("daftarKegiatan", kueri.kegiatanSejak(sejak));
            model.addAttribute("daftarKeputusan", kueri.keputusanDirujuk(sejak.getYear(), hariIni().getYear()));
            model.addAttribute("daftarDokumen", kueri.dokumenDirujuk());
        }
        return "kegiatan/tindak-lanjut-detail";
    }

    @PostMapping("/tindak-lanjut/{id}/tutup")
    String tutup(@PathVariable UUID id, @RequestParam String catatan, @RequestParam String rujukan,
                 RedirectAttributes redirect) {
        return aksiTl(id, redirect, "Tindak lanjut diselesaikan.", () -> layanan.tutupTindakLanjut(id, catatan, rujukan));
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

    private static String isi(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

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
