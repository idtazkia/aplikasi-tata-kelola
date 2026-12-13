package id.ac.tazkia.tatakelola.akreditasi;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.prodi.KueriProdi;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

/**
 * Accreditation pages (design section 5). Every employee reads rounds, stages, and decisions; who
 * reads readiness, findings, and packages is in {@link AksesAkreditasi}. A cited file opens here
 * only for whoever judges or fills the item, and a package file only for quality assurance.
 */
@Controller
class AkreditasiController {

    private final LayananInstrumen instrumen;
    private final LayananAkreditasi layanan;
    private final LayananPaket paket;
    private final KueriAkreditasi kueri;
    private final AksesAkreditasi akses;
    private final KueriProdi prodi;
    private final KueriOrganisasi organisasi;
    private final PenyimpananBerkas penyimpanan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    AkreditasiController(LayananInstrumen instrumen, LayananAkreditasi layanan, LayananPaket paket, KueriAkreditasi kueri,
                         KueriProdi prodi, KueriOrganisasi organisasi, PenyimpananBerkas penyimpanan,
                         PenjelasPenolakan penjelas, AksesAkreditasi akses, Clock jam) {
        this.akses = akses;
        this.instrumen = instrumen;
        this.layanan = layanan;
        this.paket = paket;
        this.kueri = kueri;
        this.prodi = prodi;
        this.organisasi = organisasi;
        this.penyimpanan = penyimpanan;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    // --- Batches

    @GetMapping("/akreditasi")
    String daftar(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        List<KueriAkreditasi.Gelombang> gelombang = kueri.daftarGelombang();
        Map<UUID, List<KueriAkreditasi.Pengajuan>> pengajuan = new LinkedHashMap<>();
        Map<UUID, Map<String, Long>> hitung = new LinkedHashMap<>();
        for (KueriAkreditasi.Gelombang g : gelombang) {
            List<KueriAkreditasi.Pengajuan> p = kueri.daftarPengajuan(g.id());
            pengajuan.put(g.id(), p);
            p.stream().filter(x -> akses.kesiapan(pengguna.akunId(), x.id())).forEach(x -> hitung.put(x.id(), hitung(kueri.kesiapan(x.id()))));
        }
        model.addAttribute("gelombang", gelombang);
        model.addAttribute("pengajuan", pengajuan);
        model.addAttribute("hitung", hitung);
        model.addAttribute("daftarInstrumen", kueri.daftarInstrumen());
        model.addAttribute("pengelola", kueri.pengelola(pengguna.akunId()));
        return "akreditasi/daftar";
    }

    /** Items per state, in the order a reader acts on them. */
    private static Map<String, Long> hitung(List<KueriAkreditasi.Isian> isian) {
        Map<String, Long> m = new LinkedHashMap<>();
        for (String s : List.of("diterima", "ditinjau", "dikembalikan", "belum_final", "tanpa_bukti", "absen")) {
            m.put(s, isian.stream().filter(i -> i.status().equals(s)).count());
        }
        return m;
    }

    @GetMapping("/akreditasi/gelombang/baru")
    String gelombangBaru(@RequestParam UUID instrumen, Model model) {
        model.addAttribute("i", ada(() -> kueri.instrumen(instrumen)));
        model.addAttribute("berpita", kueri.indikator(instrumen).stream().filter(x -> x.kunci().equals("pita")).toList());
        return "akreditasi/gelombang-baru";
    }

    /** {@code indikator} and {@code periode} are parallel: the period of each banded indicator's figure. */
    @PostMapping("/akreditasi/gelombang")
    String bukaGelombang(@RequestParam String kode, @RequestParam UUID instrumen,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                         @RequestParam(required = false) List<String> indikator, @RequestParam(required = false) List<String> periode,
                         RedirectAttributes redirect) {
        Map<String, String> figur = new LinkedHashMap<>();
        for (int n = 0; indikator != null && n < indikator.size(); n++) {
            figur.put(indikator.get(n), periode == null || periode.size() <= n ? null : periode.get(n));
        }
        try {
            UUID id = layanan.bukaGelombang(kode, instrumen, mulai, sampai, figur);
            redirect.addFlashAttribute("pesan", "Gelombang dibuka.");
            return "redirect:/akreditasi/gelombang/" + id;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/akreditasi/gelombang/baru?instrumen=" + instrumen;
        }
    }

    @GetMapping("/akreditasi/gelombang/{id}")
    String gelombang(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriAkreditasi.Gelombang g = ada(() -> kueri.gelombang(id));
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        model.addAttribute("g", g);
        model.addAttribute("pengajuan", kueri.daftarPengajuan(id));
        if (akses.kesiapanInstitusi(pengguna.akunId(), id)) {
            model.addAttribute("isian", kueri.kesiapanInstitusi(id).stream().map(i -> kueri.untuk(pengguna.akunId(), i)).toList());
        }
        model.addAttribute("periodeFigur", kueri.periodeFigur(id));
        model.addAttribute("pengelola", pengelola);
        if (pengelola) {
            model.addAttribute("daftarUnit", organisasi.struktur(LocalDate.now(jam)).stream()
                .filter(u -> List.of("institusi", "prodi").contains(u.jenis())).toList());
        }
        return "akreditasi/gelombang";
    }

    @PostMapping("/akreditasi/gelombang/{id}/pengajuan")
    String tambahPengajuan(@PathVariable UUID id, @RequestParam UUID unit, RedirectAttributes redirect) {
        return aksi("/akreditasi/gelombang/" + id, redirect, "Pengajuan ditambahkan.", () -> layanan.tambahPengajuan(id, unit));
    }

    // --- Instruments

    @GetMapping("/akreditasi/instrumen")
    String daftarInstrumen(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", kueri.daftarInstrumen());
        model.addAttribute("pengelola", kueri.pengelola(pengguna.akunId()));
        return "akreditasi/instrumen-daftar";
    }

    @PostMapping("/akreditasi/instrumen")
    String muat(@RequestParam MultipartFile berkas, RedirectAttributes redirect) {
        byte[] isi = bytes(berkas);
        return aksi("/akreditasi/instrumen", redirect, "Instrumen dimuat.", () -> instrumen.muat(isi));
    }

    @GetMapping("/akreditasi/instrumen/{id}")
    String instrumen(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("i", ada(() -> kueri.instrumen(id)));
        model.addAttribute("kriteria", kueri.kriteria(id));
        model.addAttribute("ambang", kueri.ambang(id));
        model.addAttribute("indikator", kueri.indikator(id));
        List<KueriAkreditasi.Butir> butir = kueri.butir(id);
        model.addAttribute("butir", butir);
        model.addAttribute("tanpaPernyataan", butir.stream().filter(b -> b.pernyataan().isEmpty()).map(KueriAkreditasi.Butir::nomor).toList());
        model.addAttribute("pengelola", kueri.pengelola(pengguna.akunId()));
        return "akreditasi/instrumen";
    }

    @PostMapping("/akreditasi/instrumen/{id}/butir/{butir}/pernyataan")
    String petakan(@PathVariable UUID id, @PathVariable UUID butir, @RequestParam String rencana, @RequestParam String pernyataan,
                   @RequestParam(defaultValue = "false") boolean lepas, RedirectAttributes redirect) {
        return aksi("/akreditasi/instrumen/" + id, redirect, lepas ? "Pemetaan dilepas." : "Butir dipetakan.", () -> {
            if (lepas) {
                instrumen.lepasPernyataan(butir, rencana, pernyataan);
            } else {
                instrumen.jawabDenganPernyataan(butir, rencana, pernyataan);
            }
        });
    }

    // --- Rounds

    @GetMapping("/akreditasi/pengajuan/{id}")
    String pengajuan(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriAkreditasi.Pengajuan p = ada(() -> kueri.pengajuan(id));
        UUID akun = pengguna.akunId();
        boolean pengelola = kueri.pengelola(akun);
        boolean kesiapan = akses.kesiapan(akun, id);
        model.addAttribute("p", p);
        model.addAttribute("i", kueri.instrumen(p.instrumenId()));
        model.addAttribute("kriteria", kueri.kriteria(p.instrumenId()));
        model.addAttribute("tahap", kueri.tahap(id));
        model.addAttribute("kesiapan", kesiapan);
        List<KueriAkreditasi.Isian> isian = kesiapan ? kueri.kesiapan(id) : List.of();
        if (kesiapan) {
            model.addAttribute("perKriteria", isian.stream().map(x -> kueri.untuk(akun, x))
                .collect(Collectors.groupingBy(x -> x.butir().kriteriaKode())));
            model.addAttribute("hitung", hitung(isian));
            model.addAttribute("perkiraan", kueri.perkiraan(id));
            model.addAttribute("temuan", kueri.temuan(id));
        }
        model.addAttribute("pengelola", pengelola);
        if (pengelola) {
            model.addAttribute("semuaTahap", LayananAkreditasi.TAHAP);
            model.addAttribute("daftarJabatan", organisasi.jabatan(LocalDate.now(jam)));
            model.addAttribute("daftarKeputusan", prodi.akreditasiUnit(p.unitId(), LocalDate.now(jam)));
            model.addAttribute("zona", paket.zona(isian));
            model.addAttribute("berkasDikutip", isian.stream().flatMap(x -> x.bukti().stream()).filter(b -> !b.berkas().isEmpty())
                .distinct().toList());
        }
        boolean bacaPaket = akses.paket(akun, id);
        model.addAttribute("bacaPaket", bacaPaket);
        if (bacaPaket) {
            model.addAttribute("paket", paket.daftar(id));
        }
        return "akreditasi/pengajuan";
    }

    @PostMapping("/akreditasi/pengajuan/{id}/tahap")
    String tahap(@PathVariable UUID id, @RequestParam String tahap,
                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                 @RequestParam(required = false) String kegiatan, RedirectAttributes redirect) {
        return aksi(keP(id), redirect, "Tahap dicatat.", () -> layanan.catatTahap(id, tahap, tanggal, kegiatanDari(kegiatan)));
    }

    /** The activity of a stage, given as its page address or its reference. */
    private static UUID kegiatanDari(String teks) {
        if (teks == null || teks.isBlank()) {
            return null;
        }
        try {
            Rujukan.Bagian b = Rujukan.urai(Rujukan.dariAlamat(teks));
            if (b.jenis().equals("kegiatan")) {
                return b.id();
            }
        } catch (IllegalArgumentException e) {
            throw new PerubahanDitolak("tahap_kegiatan_tidak_ada", "Tidak dikenal: " + teks);
        }
        throw new PerubahanDitolak("tahap_kegiatan_tidak_ada", "Bukan kegiatan: " + teks);
    }

    @PostMapping("/akreditasi/pengajuan/{id}/temuan")
    String temuan(@PathVariable UUID id, @RequestParam String tahap, @RequestParam String kriteria, @RequestParam String uraian,
                  RedirectAttributes redirect) {
        return aksi(keP(id), redirect, "Temuan dicatat.", () -> layanan.catatTemuan(id, tahap, kriteria, uraian));
    }

    @GetMapping("/akreditasi/temuan/{id}")
    String halamanTemuan(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        UUID pengajuan = ada(() -> kueri.satuTemuan(id)).pengajuanId();
        terbaca(akses.kesiapan(pengguna.akunId(), pengajuan));
        return "redirect:" + keP(pengajuan) + "#temuan";
    }

    @PostMapping("/akreditasi/temuan/{id}/tindak-lanjut")
    String tindakLanjut(@PathVariable UUID id, @RequestParam String tindakan, @RequestParam(required = false) UUID jabatan,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat,
                        RedirectAttributes redirect) {
        UUID p = ada(() -> kueri.satuTemuan(id)).pengajuanId();
        return aksi(keP(p), redirect, "Tindak lanjut dicatat.", () -> layanan.tindakLanjuti(id, tindakan, jabatan, tenggat));
    }

    @PostMapping("/akreditasi/pengajuan/{id}/nilai")
    String nilai(@PathVariable UUID id, @RequestParam String indikator, @RequestParam int skor, @RequestParam(required = false) String catatan,
                 RedirectAttributes redirect) {
        return aksi(keP(id), redirect, "Skor indikator " + indikator + " dicatat.", () -> layanan.nilai(id, indikator, skor, catatan));
    }

    @PostMapping("/akreditasi/pengajuan/{id}/keputusan")
    String keputusan(@PathVariable UUID id, @RequestParam UUID akreditasi, RedirectAttributes redirect) {
        return aksi(keP(id), redirect, "Keputusan dicatat.", () -> layanan.catatKeputusan(id, akreditasi));
    }

    // --- Packages

    @PostMapping("/akreditasi/pengajuan/{id}/zona")
    String zona(@PathVariable UUID id, @RequestParam String rujukan, @RequestParam String zona, @RequestParam(required = false) String alasan,
                @RequestParam(defaultValue = "false") boolean tanpaDataPribadi, RedirectAttributes redirect) {
        return aksi(keP(id), redirect, "Zona ditetapkan.", () -> paket.tetapkanZona(rujukan, zona, alasan, tanpaDataPribadi));
    }

    @PostMapping("/akreditasi/pengajuan/{id}/paket")
    String ekspor(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi(keP(id), redirect, "Paket dibuat.", () -> paket.ekspor(id));
    }

    @GetMapping("/akreditasi/paket/{id}")
    String paket(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        LayananPaket.Paket k = ada(() -> paket.paket(id));
        terbaca(akses.paket(pengguna.akunId(), k.pengajuanId()));
        model.addAttribute("k", k);
        model.addAttribute("p", kueri.pengajuan(k.pengajuanId()));
        model.addAttribute("indeks", paket.indeks(id));
        model.addAttribute("selisih", k.nomor() == 1 ? null : paket.selisih(id));
        model.addAttribute("pengelola", kueri.pengelola(pengguna.akunId()));
        return "akreditasi/paket";
    }

    @GetMapping("/akreditasi/paket/{id}/berkas")
    ResponseEntity<byte[]> unduhPaket(@PathVariable UUID id) {
        LayananPaket.Paket k = ada(() -> paket.paket(id));
        // Refused to anyone else, as a page that does not exist for them.
        byte[] isi = ada(() -> paket.unduh(id));
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("paket-akreditasi-" + k.nomor() + ".zip").build().toString())
            .contentType(MediaType.parseMediaType("application/zip")).body(isi);
    }

    /** A record closed to the reader is a page that does not exist for them (UI-32). */
    private static void terbaca(boolean boleh) {
        if (!boleh) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    // --- One item

    @GetMapping("/akreditasi/isian/{id}")
    String isian(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriAkreditasi.Isian i = ada(() -> kueri.isian(id));
        terbaca(akses.isian(pengguna.akunId(), i));
        boolean terbuka = !kueri.tertutup(i);
        boolean kutip = terbuka && kueri.bolehKutip(pengguna.akunId(), i);
        model.addAttribute("i", kueri.untuk(pengguna.akunId(), i));
        model.addAttribute("g", kueri.gelombang(i.gelombangId()));
        model.addAttribute("p", i.institusi() ? null : kueri.pengajuan(i.pengajuanId()));
        model.addAttribute("kutip", kutip);
        model.addAttribute("bacaBerkas", kueri.bolehKutip(pengguna.akunId(), i));
        model.addAttribute("menilai", terbuka && kueri.pengelola(pengguna.akunId()));
        model.addAttribute("saran", kutip ? kueri.saranUntuk(pengguna.akunId(), i) : List.of());
        return "akreditasi/isian";
    }

    @GetMapping("/akreditasi/isian/{id}/berkas/{alamat}")
    ResponseEntity<byte[]> berkas(@PathVariable UUID id, @PathVariable String alamat, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        KueriAkreditasi.Isian i = ada(() -> kueri.isian(id));
        if (!kueri.bolehKutip(pengguna.akunId(), i)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        KeadaanBukti.Berkas f = i.bukti().stream().flatMap(b -> b.berkas().stream()).filter(x -> x.alamat().equals(alamat)).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(alamat).build().toString())
            .contentType(MediaType.parseMediaType(f.media())).body(penyimpanan.baca(f.sha256()));
    }

    @PostMapping("/akreditasi/isian/{id}/kutip")
    String kutip(@PathVariable UUID id, @RequestParam String rujukan, RedirectAttributes redirect) {
        return aksi(keI(id), redirect, "Bukti dikutip.", () -> layanan.kutip(id, Rujukan.dariAlamat(rujukan)));
    }

    @PostMapping("/akreditasi/isian/{id}/lepas")
    String lepas(@PathVariable UUID id, @RequestParam String rujukan, RedirectAttributes redirect) {
        return aksi(keI(id), redirect, "Kutipan dilepas.", () -> layanan.lepas(id, rujukan));
    }

    @PostMapping("/akreditasi/isian/{id}/terima")
    String terima(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi(keI(id), redirect, "Bukti diterima.", () -> layanan.terima(id));
    }

    @PostMapping("/akreditasi/isian/{id}/kembalikan")
    String kembalikan(@PathVariable UUID id, @RequestParam(required = false) String catatan, RedirectAttributes redirect) {
        return aksi(keI(id), redirect, "Bukti dikembalikan.", () -> layanan.kembalikan(id, catatan));
    }

    @PostMapping("/akreditasi/isian/{id}/absen")
    String absen(@PathVariable UUID id, @RequestParam(required = false) String alasan, @RequestParam(defaultValue = "false") boolean cabut,
                 RedirectAttributes redirect) {
        return aksi(keI(id), redirect, cabut ? "Catatan absen dicabut." : "Absen struktural dicatat.", () -> {
            if (cabut) {
                layanan.cabutAbsen(id);
            } else {
                layanan.catatAbsen(id, alasan);
            }
        });
    }

    // --- Helpers

    private static String keP(UUID pengajuan) {
        return "/akreditasi/pengajuan/" + pengajuan;
    }

    private static String keI(UUID isian) {
        return "/akreditasi/isian/" + isian;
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
        return penjelas.jelaskan(e, LocalDate.now(jam));
    }
}
