package id.ac.tazkia.tatakelola.akreditasi;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.keputusan.KueriKeputusan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.prodi.KueriProdi;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    private final KueriKegiatan kegiatan;
    private final KueriKeputusan keputusan;
    private final KeadaanBukti keadaan;
    private final PenyimpananBerkas penyimpanan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    AkreditasiController(LayananInstrumen instrumen, LayananAkreditasi layanan, LayananPaket paket, KueriAkreditasi kueri,
                         KueriProdi prodi, KueriOrganisasi organisasi, PenyimpananBerkas penyimpanan,
                         PenjelasPenolakan penjelas, AksesAkreditasi akses, KueriKegiatan kegiatan, KueriKeputusan keputusan,
                         KeadaanBukti keadaan, Clock jam) {
        this.kegiatan = kegiatan;
        this.keputusan = keputusan;
        this.keadaan = keadaan;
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
    String daftar(@RequestParam(required = false) String bagian, @RequestParam(required = false) UUID gelombang,
                  @RequestParam(required = false) String keputusan, @RequestParam(required = false) Integer hal,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        String b = bagian(List.of("pengajuan", "gelombang"), bagian);
        List<KueriAkreditasi.Gelombang> semua = kueri.daftarGelombang();
        model.addAttribute("bagian", b);
        model.addAttribute("daftarGelombang", semua);
        model.addAttribute("gelombang", gelombang);
        if (b.equals("gelombang")) {
            model.addAttribute("daftar", Halaman.dari(semua, hal));
        } else {
            Halaman<KueriAkreditasi.Pengajuan> daftar = kueri.cariPengajuan(gelombang, kosong(keputusan), hal);
            Map<UUID, Map<String, Long>> hitung = new LinkedHashMap<>();
            daftar.isi().stream().filter(x -> akses.kesiapan(pengguna.akunId(), x.id()))
                .forEach(x -> hitung.put(x.id(), hitung(kueri.kesiapan(x.id()))));
            model.addAttribute("daftar", daftar);
            model.addAttribute("hitung", hitung);
        }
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

    /** The instrument first: which periods are asked depends on it. */
    @GetMapping("/akreditasi/gelombang/baru")
    String gelombangBaru(@RequestParam(required = false) UUID instrumen, Model model) {
        if (instrumen == null) {
            model.addAttribute("daftarInstrumen", kueri.daftarInstrumen());
            return "akreditasi/gelombang-instrumen";
        }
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
    @Tindakan(value = "pengajuan", bila = "pengelola")
    String gelombang(@PathVariable UUID id, @RequestParam(required = false) String bagian, @RequestParam(required = false) String status,
                     @RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriAkreditasi.Gelombang g = ada(() -> kueri.gelombang(id));
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        List<KueriAkreditasi.Pengajuan> pengajuan = kueri.daftarPengajuan(id);
        model.addAttribute("g", g);
        model.addAttribute("pengajuan", pengajuan);
        boolean terbaca = akses.kesiapanInstitusi(pengguna.akunId(), id);
        model.addAttribute("bagian", bagian(terbaca ? List.of("pengajuan", "butir") : List.of("pengajuan"), bagian));
        model.addAttribute("terbaca", terbaca);
        if (terbaca) {
            List<KueriAkreditasi.Isian> isian = kueri.kesiapanInstitusi(id);
            model.addAttribute("jumlahButir", isian.size());
            model.addAttribute("hitung", hitung(isian));
            model.addAttribute("butir", Halaman.dari(saring(isian, null, status).stream().map(i -> kueri.untuk(pengguna.akunId(), i)).toList(), hal));
        }
        model.addAttribute("periodeFigur", kueri.periodeFigur(id));
        model.addAttribute("pengelola", pengelola);
        if (pengelola) {
            model.addAttribute("daftarUnit", organisasi.struktur(LocalDate.now(jam)).stream()
                .filter(u -> List.of("institusi", "prodi").contains(u.jenis()))
                .filter(u -> pengajuan.stream().noneMatch(p -> p.unitId().equals(u.unitId()))).toList());
        }
        return "akreditasi/gelombang";
    }

    private static List<KueriAkreditasi.Isian> saring(List<KueriAkreditasi.Isian> isian, String kriteria, String status) {
        return isian.stream().filter(i -> kosong(kriteria) == null || i.butir().kriteriaKode().equals(kriteria))
            .filter(i -> kosong(status) == null || i.status().equals(status)).toList();
    }

    @PostMapping("/akreditasi/gelombang/{id}/pengajuan")
    String tambahPengajuan(@PathVariable UUID id, @RequestParam UUID unit, RedirectAttributes redirect) {
        return aksi("/akreditasi/gelombang/" + id, redirect, "Pengajuan ditambahkan.", () -> layanan.tambahPengajuan(id, unit));
    }

    // --- Instruments

    @GetMapping("/akreditasi/instrumen")
    @Tindakan(value = "muat", bila = "pengelola")
    String daftarInstrumen(@RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", Halaman.dari(kueri.daftarInstrumen(), hal));
        model.addAttribute("pengelola", kueri.pengelola(pengguna.akunId()));
        return "akreditasi/instrumen-daftar";
    }

    @PostMapping("/akreditasi/instrumen")
    String muat(@RequestParam MultipartFile berkas, RedirectAttributes redirect) {
        byte[] isi = bytes(berkas);
        return aksi("/akreditasi/instrumen", redirect, "Instrumen dimuat.", () -> instrumen.muat(isi));
    }

    /** The indicators and their scoring keys, or ({@code bagian=butir}) the evidence items and the statements that answer them. */
    @GetMapping("/akreditasi/instrumen/{id}")
    @Tindakan(value = "petakan", bila = "memetakan")
    String instrumen(@PathVariable UUID id, @RequestParam(required = false) String bagian, @RequestParam(required = false) String kriteria,
                     @RequestParam(required = false) String pemetaan, @RequestParam(required = false) UUID butir,
                     @RequestParam(required = false) String aksi, @RequestParam(required = false) Integer hal,
                     @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("i", ada(() -> kueri.instrumen(id)));
        String b = bagian(List.of("indikator", "butir"), bagian);
        boolean pengelola = kueri.pengelola(pengguna.akunId());
        List<KueriAkreditasi.Indikator> indikator = kueri.indikator(id);
        List<KueriAkreditasi.Butir> semua = kueri.butir(id);
        model.addAttribute("bagian", b);
        model.addAttribute("kriteria", kueri.kriteria(id));
        model.addAttribute("ambang", kueri.ambang(id));
        model.addAttribute("jumlahIndikator", indikator.size());
        model.addAttribute("jumlahButir", semua.size());
        model.addAttribute("indikator", Halaman.dari(indikator.stream()
            .filter(x -> kosong(kriteria) == null || x.kriteriaKode().equals(kriteria)).toList(), b.equals("indikator") ? hal : null));
        model.addAttribute("butir", Halaman.dari(semua.stream()
            .filter(x -> kosong(kriteria) == null || x.kriteriaKode().equals(kriteria)).filter(terpetakan(kosong(pemetaan))).toList(),
            b.equals("butir") ? hal : null));
        model.addAttribute("tanpaPernyataan", semua.stream().filter(x -> x.pernyataan().isEmpty()).count());
        model.addAttribute("pengelola", pengelola);
        KueriAkreditasi.Butir satu = butir == null ? null : semua.stream().filter(x -> x.id().equals(butir)).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("satu", satu);
        model.addAttribute("memetakan", pengelola && satu != null);
        if ("petakan".equals(aksi) && pengelola) {
            model.addAttribute("daftarPernyataan", kueri.pilihanPernyataan().stream()
                .collect(Collectors.groupingBy(KueriAkreditasi.PilihanPernyataan::rencana, LinkedHashMap::new, Collectors.toList())));
        }
        return "akreditasi/instrumen";
    }

    private static Predicate<KueriAkreditasi.Butir> terpetakan(String pemetaan) {
        return switch (pemetaan) {
            case null -> x -> true;
            case "belum" -> x -> x.pernyataan().isEmpty();
            case "sudah" -> x -> !x.pernyataan().isEmpty();
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "pemetaan " + pemetaan);
        };
    }

    @PostMapping("/akreditasi/instrumen/{id}/butir/{butir}/pernyataan")
    String petakan(@PathVariable UUID id, @PathVariable UUID butir, @RequestParam String rencana, @RequestParam String pernyataan,
                   @RequestParam(defaultValue = "false") boolean lepas, RedirectAttributes redirect) {
        return aksi("/akreditasi/instrumen/" + id + "?bagian=butir", redirect, lepas ? "Pemetaan dihapus." : "Butir dipetakan.", () -> {
            if (lepas) {
                instrumen.lepasPernyataan(butir, rencana, pernyataan);
            } else {
                instrumen.jawabDenganPernyataan(butir, rencana, pernyataan);
            }
        });
    }

    // --- Rounds

    /** A document of the round and the zone it is published in; {@code zona} null while it has none. */
    public record DokumenPaket(KeadaanBukti.Keadaan bukti, LayananPaket.Zona zona) {
    }

    @GetMapping("/akreditasi/pengajuan/{id}")
    @Tindakan(value = "nilai", bila = "menilai")
    @Tindakan(value = "tahap", bila = "pengelola")
    @Tindakan(value = "keputusan", bila = "mencatatKeputusan")
    @Tindakan(value = "temuan", bila = "mencatatTemuan")
    @Tindakan(value = "tindak-lanjut", bila = "menindaklanjuti")
    @Tindakan(value = "zona", bila = "menetapkanZona")
    String pengajuan(@PathVariable UUID id, @RequestParam(required = false) String bagian, @RequestParam(required = false) String kriteria,
                     @RequestParam(required = false) String status, @RequestParam(required = false) String indikator,
                     @RequestParam(required = false) UUID temuan, @RequestParam(required = false) String rujukan,
                     @RequestParam(required = false) String aksi, @RequestParam(required = false) Integer hal,
                     @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriAkreditasi.Pengajuan p = ada(() -> kueri.pengajuan(id));
        UUID akun = pengguna.akunId();
        LocalDate t = LocalDate.now(jam);
        boolean pengelola = kueri.pengelola(akun);
        boolean kesiapan = akses.kesiapan(akun, id);
        boolean bacaPaket = akses.paket(akun, id);
        List<String> daftarBagian = new ArrayList<>();
        if (kesiapan) {
            daftarBagian.addAll(List.of("kesiapan", "skor"));
        }
        daftarBagian.add("tahap");
        if (kesiapan) {
            daftarBagian.add("temuan");
        }
        if (bacaPaket) {
            daftarBagian.add("paket");
        }
        String b = bagian(daftarBagian, bagian);
        List<KueriAkreditasi.Tahap> tahap = kueri.tahap(id);
        KueriAkreditasi.Instrumen i = kueri.instrumen(p.instrumenId());
        model.addAttribute("p", p);
        model.addAttribute("i", i);
        model.addAttribute("bagian", b);
        model.addAttribute("kriteria", kueri.kriteria(p.instrumenId()));
        model.addAttribute("tahap", tahap);
        model.addAttribute("kesiapan", kesiapan);
        model.addAttribute("bacaPaket", bacaPaket);
        model.addAttribute("pengelola", pengelola);
        List<KueriAkreditasi.Isian> isian = kesiapan ? kueri.kesiapan(id) : List.of();
        if (kesiapan) {
            KueriAkreditasi.Perkiraan perkiraan = kueri.perkiraan(id);
            List<KueriAkreditasi.TemuanAsesmen> daftarTemuan = kueri.temuan(id);
            boolean kepala = pengguna.boleh(Izin.KUTIP_BUKTI) && !pengelola && !p.diputuskan()
                && isian.stream().anyMatch(x -> !x.institusi() && kueri.bolehKutip(akun, x));
            model.addAttribute("daftar", Halaman.dari(saring(isian, kriteria, status).stream().map(x -> kueri.untuk(akun, x)).toList(),
                b.equals("kesiapan") ? hal : null));
            model.addAttribute("jumlahButir", isian.size());
            model.addAttribute("hitung", hitung(isian));
            model.addAttribute("kepala", kepala);
            model.addAttribute("milikProdi", hitung(isian.stream().filter(x -> !x.institusi()).toList()));
            model.addAttribute("perkiraan", perkiraan);
            model.addAttribute("belumDinilai", perkiraan.skor().stream()
                .filter(x -> x.skor() == null && !x.indikator().kunci().equals("pita")).count());
            model.addAttribute("temuan", daftarTemuan);
            model.addAttribute("tanpaTindakLanjut", daftarTemuan.stream().filter(x -> x.tindakLanjutId() == null).count());
            KueriAkreditasi.Skor skor = indikator == null ? null : perkiraan.skor().stream()
                .filter(x -> x.indikator().kode().equals(indikator)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            model.addAttribute("skor", skor);
            model.addAttribute("menilai", pengelola && !p.diputuskan() && skor != null && !skor.indikator().kunci().equals("pita"));
            KueriAkreditasi.TemuanAsesmen satu = temuan == null ? null : daftarTemuan.stream().filter(x -> x.id().equals(temuan)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            model.addAttribute("satuTemuan", satu);
            model.addAttribute("tahapBerkegiatan", tahap.stream().filter(x -> x.kegiatanId() != null).map(KueriAkreditasi.Tahap::tahap).toList());
            model.addAttribute("menindaklanjuti", pengelola && satu != null && satu.tindakLanjutId() == null
                && tahap.stream().anyMatch(x -> x.tahap().equals(satu.tahap()) && x.kegiatanId() != null));
        }
        if (pengelola) {
            List<String> asesmen = tahap.stream().map(KueriAkreditasi.Tahap::tahap).filter(x -> x.startsWith("asesmen_")).toList();
            List<KueriProdi.Akreditasi> keputusanUnit = prodi.akreditasiUnit(p.unitId(), t).stream()
                .filter(x -> x.lembaga().equals(i.lembagaNama())).toList();
            Map<String, LayananPaket.Zona> zona = paket.zona(isian);
            List<DokumenPaket> dokumen = isian.stream().flatMap(x -> x.bukti().stream()).filter(x -> !x.berkas().isEmpty()).distinct()
                .map(x -> new DokumenPaket(x, zona.get(x.rujukan()))).toList();
            model.addAttribute("semuaTahap", LayananAkreditasi.TAHAP);
            model.addAttribute("tahapAsesmen", asesmen);
            model.addAttribute("mencatatTemuan", !asesmen.isEmpty());
            model.addAttribute("daftarJabatan", organisasi.jabatan(t));
            model.addAttribute("daftarKeputusan", keputusanUnit);
            model.addAttribute("mencatatKeputusan", !p.diputuskan() && !keputusanUnit.isEmpty());
            model.addAttribute("dokumen", Halaman.dari(dokumen, b.equals("paket") ? hal : null));
            model.addAttribute("tanpaZona", dokumen.stream().filter(x -> x.zona() == null).count());
            DokumenPaket d = rujukan == null ? null : dokumen.stream().filter(x -> x.bukti().rujukan().equals(rujukan)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            model.addAttribute("d", d);
            model.addAttribute("menetapkanZona", d != null);
            if ("tahap".equals(aksi)) {
                model.addAttribute("daftarKegiatan", kegiatan.cari(new KueriKegiatan.Kriteria(null, null, false, null, null, null, null, null))
                    .stream().filter(x -> !x.status().equals("dibatalkan")).toList());
            }
        }
        if (bacaPaket) {
            model.addAttribute("paket", paket.daftar(id));
        }
        return "akreditasi/pengajuan";
    }

    @PostMapping("/akreditasi/pengajuan/{id}/tahap")
    String tahap(@PathVariable UUID id, @RequestParam String tahap,
                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                 @RequestParam(required = false) String kegiatan, RedirectAttributes redirect) {
        return aksi(keP(id) + "?bagian=tahap", redirect, "Tahap dicatat.", () -> layanan.catatTahap(id, tahap, tanggal, kegiatanDari(kegiatan)));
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
            throw new PerubahanDitolak("tahap_kegiatan_tidak_ada", "Alamat ini bukan halaman kegiatan: " + teks);
        }
        throw new PerubahanDitolak("tahap_kegiatan_tidak_ada", "Alamat ini bukan halaman kegiatan: " + teks);
    }

    @PostMapping("/akreditasi/pengajuan/{id}/temuan")
    String temuan(@PathVariable UUID id, @RequestParam String tahap, @RequestParam String kriteria, @RequestParam String uraian,
                  RedirectAttributes redirect) {
        return aksi(keP(id) + "?bagian=temuan", redirect, "Temuan dicatat.", () -> layanan.catatTemuan(id, tahap, kriteria, uraian));
    }

    @GetMapping("/akreditasi/temuan/{id}")
    String halamanTemuan(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        UUID pengajuan = ada(() -> kueri.satuTemuan(id)).pengajuanId();
        terbaca(akses.kesiapan(pengguna.akunId(), pengajuan));
        return "redirect:" + keP(pengajuan) + "?bagian=temuan";
    }

    @PostMapping("/akreditasi/temuan/{id}/tindak-lanjut")
    String tindakLanjut(@PathVariable UUID id, @RequestParam String tindakan, @RequestParam(required = false) UUID jabatan,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat,
                        RedirectAttributes redirect) {
        UUID p = ada(() -> kueri.satuTemuan(id)).pengajuanId();
        return aksi(keP(p) + "?bagian=temuan", redirect, "Tindak lanjut dicatat.", () -> layanan.tindakLanjuti(id, tindakan, jabatan, tenggat));
    }

    @PostMapping("/akreditasi/pengajuan/{id}/nilai")
    String nilai(@PathVariable UUID id, @RequestParam String indikator, @RequestParam int skor, @RequestParam(required = false) String catatan,
                 RedirectAttributes redirect) {
        return aksi(keP(id) + "?bagian=skor", redirect, "Skor indikator " + indikator + " dicatat.", () -> layanan.nilai(id, indikator, skor, catatan));
    }

    @PostMapping("/akreditasi/pengajuan/{id}/keputusan")
    String keputusan(@PathVariable UUID id, @RequestParam UUID akreditasi, RedirectAttributes redirect) {
        return aksi(keP(id) + "?bagian=tahap", redirect, "Keputusan dicatat.", () -> layanan.catatKeputusan(id, akreditasi));
    }

    // --- Packages

    @PostMapping("/akreditasi/pengajuan/{id}/zona")
    String zona(@PathVariable UUID id, @RequestParam String rujukan, @RequestParam String zona, @RequestParam(required = false) String alasan,
                @RequestParam(defaultValue = "false") boolean tanpaDataPribadi, RedirectAttributes redirect) {
        return aksi(keP(id) + "?bagian=paket", redirect, "Zona ditetapkan.", () -> paket.tetapkanZona(rujukan, zona, alasan, tanpaDataPribadi));
    }

    @PostMapping("/akreditasi/pengajuan/{id}/paket")
    String ekspor(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi(keP(id) + "?bagian=paket", redirect, "Paket dibuat.", () -> paket.ekspor(id));
    }

    @GetMapping("/akreditasi/paket/{id}")
    String paket(@PathVariable UUID id, @RequestParam(required = false) String kriteria,
                 @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        LayananPaket.Paket k = ada(() -> paket.paket(id));
        terbaca(akses.paket(pengguna.akunId(), k.pengajuanId()));
        LayananPaket.Indeks indeks = paket.indeks(id);
        String kode = bagian(indeks.kriteria().stream().map(LayananPaket.KriteriaPaket::kode).toList(), kriteria);
        model.addAttribute("k", k);
        model.addAttribute("p", kueri.pengajuan(k.pengajuanId()));
        model.addAttribute("indeks", indeks);
        model.addAttribute("kr", indeks.kriteria().stream().filter(x -> x.kode().equals(kode)).findFirst().orElseThrow());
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
    @Tindakan(value = "kutip", bila = "kutip")
    @Tindakan(value = "kembalikan", bila = "mengembalikan")
    @Tindakan(value = "absen", bila = "mencatatAbsen")
    String isian(@PathVariable UUID id, @RequestParam(required = false) String aksi,
                 @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriAkreditasi.Isian i = ada(() -> kueri.isian(id));
        UUID akun = pengguna.akunId();
        terbaca(akses.isian(akun, i));
        boolean terbuka = !kueri.tertutup(i);
        boolean mengisi = terbuka && pengguna.boleh(Izin.KUTIP_BUKTI) && kueri.bolehKutip(akun, i);
        boolean kutip = mengisi && i.absenAlasan() == null;
        boolean menilai = terbuka && kueri.pengelola(akun);
        KueriAkreditasi.Gelombang g = kueri.gelombang(i.gelombangId());
        model.addAttribute("i", kueri.untuk(akun, i));
        model.addAttribute("g", g);
        model.addAttribute("p", i.institusi() ? null : kueri.pengajuan(i.pengajuanId()));
        model.addAttribute("kutip", kutip);
        model.addAttribute("melepas", mengisi);
        model.addAttribute("bacaBerkas", kueri.bolehKutip(akun, i));
        model.addAttribute("menerima", menilai && List.of("ditinjau", "dikembalikan").contains(i.status()));
        model.addAttribute("mengembalikan", menilai && !i.bukti().isEmpty());
        model.addAttribute("mencatatAbsen", menilai && i.bukti().isEmpty() && i.absenAlasan() == null);
        model.addAttribute("mencabutAbsen", menilai && i.absenAlasan() != null);
        model.addAttribute("saran", kutip ? kueri.saranUntuk(akun, i) : List.of());
        if (kutip && "kutip".equals(aksi)) {
            List<String> dikutip = i.bukti().stream().map(KeadaanBukti.Keadaan::rujukan).toList();
            model.addAttribute("daftarKeputusan", keputusan.pilihan(pengguna).stream()
                .map(x -> new KueriAkreditasi.PilihanBukti("keputusan:" + x.id(), x.nomor() + " " + x.tentang()))
                .filter(x -> !dikutip.contains(x.rujukan())).toList());
            model.addAttribute("daftarKegiatan", kegiatan.cari(new KueriKegiatan.Kriteria(null, i.institusi() ? null : i.unitId(), true,
                    g.tinjauanMulai(), g.tinjauanSampai(), null, null, null)).stream()
                .filter(x -> !x.status().equals("dibatalkan"))
                .map(x -> new KueriAkreditasi.PilihanBukti("kegiatan:" + x.id(), x.judul()))
                .filter(x -> !dikutip.contains(x.rujukan()) && keadaan.bolehBaca(x.rujukan(), akun)).toList());
            model.addAttribute("daftarDokumen", kueri.pilihanDokumen());
            model.addAttribute("daftarIndikator", kueri.pilihanIndikator(i.unitId()));
        }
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
        return aksi(keI(id), redirect, "Kutipan dihapus.", () -> layanan.lepas(id, rujukan));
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

    private static String kosong(String teks) {
        return teks == null || teks.isBlank() ? null : teks;
    }

    /** The part of a record or list that is shown; without one, the first the reader has. */
    private static String bagian(List<String> daftar, String b) {
        if (b == null) {
            return daftar.getFirst();
        }
        if (!daftar.contains(b)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "bagian " + b);
        }
        return b;
    }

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
