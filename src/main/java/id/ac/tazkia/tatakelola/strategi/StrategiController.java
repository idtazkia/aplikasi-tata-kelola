package id.ac.tazkia.tatakelola.strategi;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.keputusan.KueriKeputusan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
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
 * Strategy pages (design, pages). Every employee reads plans, findings, traces, and the attainment
 * report; who may change what (A7) is checked by the service, and the pages show edit controls only
 * to those it would allow.
 */
@Controller
class StrategiController {

    record FormIndikator(String kode, String nama, String definisi, String satuan, String skalaKode, String arah, String metode,
                         String pengukur, String parameter, String sumberLuar, String rujukanLuar, String jenisPeriode,
                         String penanggung, UUID jabatanId, String fungsi, String agregasi, String bobotIndikator, Boolean arsip,
                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai) {

        LayananStrategi.IsianIndikator isian() {
            return new LayananStrategi.IsianIndikator(kode, nama, definisi, satuan, "peringkat".equals(satuan) ? skalaKode : null,
                arah, metode, "hitung".equals(metode) ? pengukur : null, "hitung".equals(metode) ? parameter : null,
                "aplikasi_lain".equals(metode) ? sumberLuar : null, "aplikasi_lain".equals(metode) ? rujukanLuar : null,
                jenisPeriode, "jabatan".equals(penanggung) ? jabatanId : null, "fungsi".equals(penanggung) ? fungsi : null,
                agregasi, "rata_tertimbang".equals(agregasi) ? bobotIndikator : null, Boolean.TRUE.equals(arsip));
        }
    }

    record FormPernyataan(String jenis, String kode, String teks, Integer urutan, UUID jabatanId,
                          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate selesai) {

        LayananStrategi.IsianPernyataan isian() {
            return new LayananStrategi.IsianPernyataan(jenis, kode, teks, urutan, jabatanId, mulai, selesai);
        }
    }

    private final LayananStrategi layanan;
    private final KueriStrategi kueri;
    private final KueriOrganisasi organisasi;
    private final KueriKegiatan kegiatan;
    private final KueriKeputusan keputusan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    StrategiController(LayananStrategi layanan, KueriStrategi kueri, KueriOrganisasi organisasi, KueriKegiatan kegiatan, KueriKeputusan keputusan,
                       PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.organisasi = organisasi;
        this.kegiatan = kegiatan;
        this.keputusan = keputusan;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Plans

    @GetMapping("/strategi")
    @Tindakan(value = "buat", bila = "bolehBuat")
    String daftar(@RequestParam(required = false) String jenis, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", kueri.rencana().stream().filter(r -> jenis == null || jenis.isBlank() || r.jenis().equals(jenis)).toList());
        // The institution's plans and standards have their maintainers; a unit's own plan is its head's (A7).
        UUID akun = pengguna.akunId();
        UUID lembaga = kueri.lembaga(hariIni());
        List<String> bisa = new ArrayList<>();
        if (kueri.pengelolaLembaga(akun)) {
            bisa.addAll(List.of("vmts", "rip", "renstra", "renop"));
        }
        if (kueri.pengelolaStandar(akun)) {
            bisa.add("standar");
        }
        var unit = organisasi.struktur(hariIni()).stream()
            .filter(u -> u.unitId().equals(lembaga) ? !bisa.isEmpty() : kueri.bolehSusunUnit(akun, u.unitId())).toList();
        if (bisa.isEmpty() && !unit.isEmpty()) {
            bisa.addAll(List.of("vmts", "renop"));
        }
        model.addAttribute("bolehBuat", !unit.isEmpty());
        model.addAttribute("daftarUnit", unit);
        model.addAttribute("daftarJenis", bisa);
        model.addAttribute("standar", "standar".equals(jenis));
        return "strategi/daftar";
    }

    @PostMapping("/strategi")
    String buat(@RequestParam String jenis, @RequestParam UUID unitId, @RequestParam String kode, @RequestParam String judul,
                @RequestParam(required = false) Integer mulai, @RequestParam(required = false) Integer sampai,
                @RequestParam(required = false) Boolean arsip, RedirectAttributes redirect) {
        try {
            UUID versi = layanan.buatRencana(new LayananStrategi.IsianRencana(jenis, unitId, kode, judul, mulai, sampai,
                Boolean.TRUE.equals(arsip)));
            redirect.addFlashAttribute("pesan", "Rencana " + kode + " dibuat sebagai draf.");
            return "redirect:/strategi/versi/" + versi;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/strategi";
        }
    }

    @GetMapping("/strategi/rencana/{id}")
    @Tindakan(value = "kutipan", bila = "pengelola")
    String rencana(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriStrategi.Rencana r = ada(() -> kueri.rencana(id));
        model.addAttribute("r", r);
        model.addAttribute("versi", kueri.versiRencana(id));
        model.addAttribute("kutipan", kueri.kutipan(id));
        model.addAttribute("pengelola", kueri.pengelolaRencana(pengguna.akunId(), id));
        return "strategi/rencana";
    }

    @PostMapping("/strategi/rencana/{id}/revisi")
    String revisi(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            UUID versi = layanan.revisi(id);
            redirect.addFlashAttribute("pesan", "Draf revisi dibuka.");
            return "redirect:/strategi/versi/" + versi;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/strategi/rencana/" + id;
        }
    }

    @PostMapping("/strategi/rencana/{id}/kutipan")
    String kutipan(@PathVariable UUID id, @RequestParam String kode, @RequestParam String dokumen, RedirectAttributes redirect) {
        return aksi("/strategi/rencana/" + id, redirect, "Dokumen pengutip dicatat.", () -> layanan.tambahKutipan(id, kode, dokumen));
    }

    // --- A version

    @GetMapping("/strategi/versi/{id}")
    @Tindakan(value = "pernyataan", bila = "ubahRencana")
    @Tindakan(value = "ubah", bila = "ubahRencana")
    @Tindakan(value = "turunan", bila = "ubah")
    @Tindakan(value = "kutip", bila = "ubah")
    @Tindakan(value = "target", bila = "ubah")
    @Tindakan(value = "standar", bila = "ubahStandar")
    @Tindakan(value = "butir", bila = "ubahStandar")
    @Tindakan(value = "rujukan", bila = "ubahStandar")
    @Tindakan(value = "alasan", bila = "ubahStandar")
    @Tindakan(value = "yayasan", bila = "ubahStandar")
    @Tindakan(value = "keputusan", bila = "berkeputusan")
    @Tindakan(value = "arsip", bila = "ubah")
    @Tindakan(value = "kembalikan", bila = "penyetuju")
    String versi(@PathVariable UUID id, @RequestParam(required = false) String bagian, @RequestParam(required = false) UUID p,
                 @RequestParam(required = false) String jenis, @RequestParam(required = false) Integer hal,
                 @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriStrategi.Versi v = ada(() -> kueri.versi(id));
        UUID akun = pengguna.akunId();
        boolean pengelola = kueri.pengelolaRencana(akun, v.rencanaId());
        model.addAttribute("v", v);
        model.addAttribute("pernyataan", kueri.pernyataan(id));
        model.addAttribute("turunan", kueri.turunan(id).stream().collect(Collectors.groupingBy(KueriStrategi.Turunan::pernyataanId)));
        model.addAttribute("indikator", kueri.indikatorRencana(id));
        List<KueriStrategi.Target> target = kueri.target(id);
        model.addAttribute("target", target);
        model.addAttribute("periodeTarget", target.stream().map(KueriStrategi.Target::periode).distinct().sorted().toList());
        model.addAttribute("barisTarget", target.stream()
            .collect(Collectors.groupingBy(x -> x.indikatorKode() + "|" + x.unitId(), LinkedHashMap::new,
                Collectors.toMap(KueriStrategi.Target::periode, x -> x)))
            .values().stream().map(m -> {
                KueriStrategi.Target satu = m.values().iterator().next();
                return new BarisTarget(satu.indikatorKode(), satu.unit(), m);
            }).toList());
        List<KueriStrategi.Temuan> temuan = kueri.temuan(id);
        model.addAttribute("bagian", bagian(bagian));
        model.addAttribute("temuan", temuan);
        model.addAttribute("menghalangi", temuan.stream().filter(KueriStrategi.Temuan::menghalangi).count());
        model.addAttribute("jumlahTemuan", temuan.stream()
            .collect(Collectors.groupingBy(KueriStrategi.Temuan::jenis, LinkedHashMap::new, Collectors.counting())));
        if (jenis != null && !jenis.isBlank()) {
            model.addAttribute("rincianTemuan", kueri.rincianTemuan(id, temuan, jenis, hal));
        }
        model.addAttribute("temuanPernyataan", kueri.matriks(id, temuan, "pernyataan"));
        model.addAttribute("temuanIndikator", kueri.matriks(id, temuan, "indikator"));
        model.addAttribute("dugaan", kueri.dugaanVersi(id));
        if (p != null) {
            model.addAttribute("satu", kueri.pernyataan(id).stream().filter(x -> x.id().equals(p)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        }
        model.addAttribute("terbitUlang", kueri.terbitUlang(id));
        model.addAttribute("pengelola", pengelola);
        boolean standar = v.jenis().equals("standar");
        model.addAttribute("ubah", pengelola && v.draf());
        model.addAttribute("ubahRencana", pengelola && v.draf() && !standar);
        model.addAttribute("ubahStandar", pengelola && v.draf() && standar);
        model.addAttribute("mutu", kueri.pembawaMutu(akun));
        boolean renopUnit = v.jenis().equals("renop") && !v.unitId().equals(kueri.lembaga(hariIni()));
        model.addAttribute("renopUnit", renopUnit);
        model.addAttribute("berkeputusan", pengelola && v.draf() && !renopUnit);
        model.addAttribute("penyetuju", renopUnit && v.status().equals("diajukan")
            && kueri.indukDari(v.unitId(), hariIni()).map(u -> kueri.kepala(akun, u)).orElse(false));
        if (pengelola && v.draf()) {
            model.addAttribute("daftarJabatan", organisasi.jabatan(hariIni()));
            model.addAttribute("daftarRencana", kueri.rencana());
            model.addAttribute("daftarIndikator", kueri.indikator(hariIni()));
            model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
            model.addAttribute("jenisPernyataan", JENIS_PERNYATAAN.get(v.jenis()));
            model.addAttribute("keputusanDraf", keputusan.draf(pengguna));
            model.addAttribute("keputusanTercatat", keputusan.tercatat(pengguna));
        }
        return "strategi/versi";
    }

    /** The targets of one indicator and unit, by period. */
    public record BarisTarget(String indikatorKode, String unit, Map<String, KueriStrategi.Target> perPeriode) {
    }

    private static final List<String> BAGIAN = List.of("pernyataan", "indikator", "temuan");

    /** The part of a version that is shown; without one, its statements. */
    private static String bagian(String b) {
        if (b == null) {
            return BAGIAN.getFirst();
        }
        if (!BAGIAN.contains(b)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return b;
    }

    private static final Map<String, List<String>> JENIS_PERNYATAAN = Map.of(
        "vmts", List.of("visi", "misi", "tujuan", "nilai"),
        "rip", List.of("fokus", "fase"),
        "renstra", List.of("sasaran", "program"),
        "renop", List.of("butir"));

    @PostMapping("/strategi/versi/{id}/pernyataan")
    String tambahPernyataan(@PathVariable UUID id, @ModelAttribute FormPernyataan p, RedirectAttributes redirect) {
        return aksi(ke(id), redirect, "Pernyataan " + p.kode() + " ditambahkan.", () -> layanan.tambahPernyataan(id, p.isian()));
    }

    @PostMapping("/strategi/pernyataan/{id}/ubah")
    String ubahPernyataan(@PathVariable UUID id, @ModelAttribute FormPernyataan p, RedirectAttributes redirect) {
        return aksi(ke(ada(() -> kueri.satuPernyataan(id)).versiId()), redirect, "Pernyataan " + p.kode() + " diubah.",
            () -> layanan.ubahPernyataan(id, p.isian()));
    }

    @PostMapping("/strategi/pernyataan/{id}/hapus")
    String hapusPernyataan(@PathVariable UUID id, RedirectAttributes redirect) {
        UUID versi = ada(() -> kueri.satuPernyataan(id)).versiId();
        return aksi(ke(versi), redirect, "Pernyataan dihapus.", () -> layanan.hapusPernyataan(id));
    }

    @PostMapping("/strategi/pernyataan/{id}/turunan")
    String tautkan(@PathVariable UUID id, @RequestParam String atasRencana, @RequestParam String atasKode,
                   @RequestParam String kontribusi, RedirectAttributes redirect) {
        UUID versi = ada(() -> kueri.satuPernyataan(id)).versiId();
        return aksi(ke(versi), redirect, "Turunan dicatat.", () -> layanan.tautkan(id, atasRencana, atasKode, kontribusi));
    }

    @PostMapping("/strategi/turunan/{id}/lepas")
    String lepas(@PathVariable UUID id, RedirectAttributes redirect) {
        UUID versi = kueri.satuPernyataan(ada(() -> kueri.satuTurunan(id)).pernyataanId()).versiId();
        return aksi(ke(versi), redirect, "Turunan dilepas.", () -> layanan.lepasTautan(id));
    }

    @PostMapping("/strategi/turunan/{id}/konfirmasi")
    String konfirmasi(@PathVariable UUID id, RedirectAttributes redirect) {
        UUID versi = kueri.satuPernyataan(ada(() -> kueri.satuTurunan(id)).pernyataanId()).versiId();
        return aksi(ke(versi), redirect, "Turunan dikonfirmasi ulang.", () -> layanan.konfirmasiUlang(id));
    }

    @PostMapping("/strategi/versi/{id}/indikator")
    String kutipIndikator(@PathVariable UUID id, @RequestParam UUID pernyataan, @RequestParam String indikator,
                          @RequestParam String klasifikasi, RedirectAttributes redirect) {
        return aksi(ke(id) + "?bagian=indikator", redirect, "Indikator " + indikator + " dikutip.",
            () -> layanan.kutipIndikator(id, pernyataan, indikator, klasifikasi));
    }

    @PostMapping("/strategi/versi/{id}/indikator/lepas")
    String lepasIndikator(@PathVariable UUID id, @RequestParam UUID pernyataan, @RequestParam String indikator,
                          RedirectAttributes redirect) {
        return aksi(ke(id) + "?bagian=indikator", redirect, "Indikator " + indikator + " dilepas.", () -> layanan.lepasIndikator(id, pernyataan, indikator));
    }

    @PostMapping("/strategi/versi/{id}/target")
    String target(@PathVariable UUID id, @ModelAttribute LayananStrategi.IsianTarget t, RedirectAttributes redirect) {
        return aksi(ke(id) + "?bagian=indikator", redirect, "Target " + t.indikatorKode() + " " + t.periode() + " ditetapkan.",
            () -> layanan.tetapkanTarget(id, t));
    }

    @PostMapping("/strategi/target/{id}/hapus")
    String hapusTarget(@PathVariable UUID id, @RequestParam UUID versi, RedirectAttributes redirect) {
        return aksi(ke(versi) + "?bagian=indikator", redirect, "Target dihapus.", () -> layanan.hapusTarget(id));
    }

    @PostMapping("/strategi/versi/{id}/kemiripan")
    String kemiripan(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            int n = layanan.periksaKemiripan(id);
            redirect.addFlashAttribute("pesan", n == 0 ? "Tidak ada dugaan baru." : n + " dugaan baru dicatat dan menunggu penilaian.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:" + ke(id) + "?bagian=temuan";
    }

    @PostMapping("/strategi/versi/{id}/batal")
    String batal(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi(ke(id), redirect, "Draf dibatalkan.", () -> layanan.batal(id));
    }

    @PostMapping("/strategi/versi/{id}/keputusan")
    String lampirkan(@PathVariable UUID id, @RequestParam UUID keputusan, RedirectAttributes redirect) {
        return aksi(ke(id), redirect, "Draf dilampirkan pada draf keputusan; berlaku saat keputusan ditetapkan.",
            () -> layanan.lampirkanKeputusan(id, keputusan));
    }

    @PostMapping("/strategi/versi/{id}/arsip")
    String arsip(@PathVariable UUID id, @RequestParam UUID keputusan, RedirectAttributes redirect) {
        return aksi(ke(id), redirect, "Rencana dicatat dari arsip.", () -> layanan.catatArsip(id, keputusan));
    }

    @PostMapping("/strategi/versi/{id}/ajukan")
    String ajukan(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi(ke(id), redirect, "Rencana operasional diajukan ke kepala unit induk.", () -> layanan.ajukanRenop(id));
    }

    @PostMapping("/strategi/versi/{id}/setujui")
    String setujui(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi(ke(id), redirect, "Rencana operasional disetujui dan berlaku.", () -> layanan.setujuiRenop(id));
    }

    @PostMapping("/strategi/versi/{id}/kembalikan")
    String kembalikan(@PathVariable UUID id, @RequestParam String catatan, RedirectAttributes redirect) {
        return aksi(ke(id), redirect, "Rencana operasional dikembalikan.", () -> layanan.kembalikanRenop(id, catatan));
    }

    // --- Trace and canonical text

    @GetMapping("/strategi/pernyataan/{id}")
    String pernyataan(@PathVariable UUID id, Model model) {
        model.addAttribute("j", ada(() -> kueri.jejak(id)));
        return "strategi/pernyataan";
    }

    @GetMapping("/strategi/kegiatan/{id}")
    String jejakKegiatan(@PathVariable UUID id, Model model) {
        model.addAttribute("k", kegiatan.ringkas(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        model.addAttribute("atas", kueri.jejakKegiatan(id));
        return "strategi/kegiatan";
    }

    @GetMapping("/strategi/vmts")
    String vmts(@RequestParam(required = false) UUID unit,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal, Model model) {
        LocalDate t = tanggal == null ? hariIni() : tanggal;
        UUID u = unit == null ? kueri.lembaga(t) : unit;
        model.addAttribute("tanggal", t);
        model.addAttribute("unit", u);
        model.addAttribute("namaUnit", kueri.namaUnit(u, t));
        model.addAttribute("daftarUnit", organisasi.struktur(t));
        kueri.vmts(u, t).ifPresent(v -> {
            model.addAttribute("v", v);
            model.addAttribute("pernyataan", kueri.pernyataan(v.id()));
        });
        return "strategi/vmts";
    }

    // --- Indicators and realization

    @GetMapping("/strategi/indikator")
    @Tindakan(value = "tambah", bila = "pengelola")
    String indikator(@RequestParam(required = false) String teks, @RequestParam(required = false) String metode,
                     @RequestParam(required = false) Integer hal,
                     @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", kueri.cariIndikator(hariIni(), teks, metode, hal));
        boolean pengelola = kueri.pengelolaLembaga(pengguna.akunId());
        model.addAttribute("pengelola", pengelola);
        if (pengelola) {
            pilihanIndikator(model);
        }
        return "strategi/indikator";
    }

    @PostMapping("/strategi/indikator")
    String tambahIndikator(@ModelAttribute FormIndikator f, RedirectAttributes redirect) {
        try {
            layanan.tambahIndikator(f.isian(), f.mulai());
            redirect.addFlashAttribute("pesan", "Indikator " + f.kode() + " ditambahkan.");
            return "redirect:/strategi/indikator/" + f.kode();
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/strategi/indikator";
        }
    }

    @GetMapping("/strategi/indikator/{kode}")
    @Tindakan(value = "ubah", bila = "pengelola")
    @Tindakan(value = "tutup", bila = "pengelola")
    @Tindakan(value = "lapor", bila = "pelapor")
    @Tindakan(value = "koreksi", bila = "pelapor")
    String detailIndikator(@PathVariable String kode, @RequestParam(required = false) UUID capaian,
                           @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        List<KueriStrategi.Indikator> riwayat = kueri.riwayatIndikator(kode);
        if (riwayat.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        KueriStrategi.Indikator i = riwayat.getLast();
        model.addAttribute("i", i);
        model.addAttribute("riwayat", riwayat);
        model.addAttribute("target", kueri.targetIndikator(kode).stream().map(t -> kueri.baris(t, null)).toList());
        List<KueriStrategi.Capaian> tersimpan = kueri.capaian(kode);
        model.addAttribute("capaian", tersimpan);
        model.addAttribute("tertutup", kueri.periodeTertutup(kode));
        model.addAttribute("skala", i.skalaKode() == null ? Map.of() : kueri.skala(i.skalaKode()));
        boolean pengelola = kueri.pengelolaLembaga(pengguna.akunId());
        model.addAttribute("pengelola", pengelola);
        var unitLapor = organisasi.struktur(hariIni()).stream()
            .filter(u -> kueri.bolehLapor(pengguna.akunId(), i, u.unitId())).toList();
        model.addAttribute("daftarUnit", unitLapor);
        model.addAttribute("pelapor", !unitLapor.isEmpty());
        if (capaian != null) {
            model.addAttribute("dikoreksi", tersimpan.stream().filter(c -> c.id().equals(capaian) && c.berlaku()).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        }
        if (pengelola) {
            pilihanIndikator(model);
        }
        return "strategi/indikator-detail";
    }

    @PostMapping("/strategi/indikator/{kode}/ubah")
    String ubahIndikator(@PathVariable String kode, @ModelAttribute FormIndikator f, RedirectAttributes redirect) {
        return aksi("/strategi/indikator/" + kode, redirect, "Indikator diubah mulai " + f.mulai() + ".",
            () -> layanan.ubahIndikator(kode, f.mulai(), f.isian()));
    }

    @PostMapping("/strategi/indikator/{kode}/capaian")
    String lapor(@PathVariable String kode, @RequestParam UUID unitId, @RequestParam String periode,
                 @RequestParam(required = false) BigDecimal nilai, @RequestParam(required = false) String peringkat,
                 @RequestParam(required = false) String bukti, @RequestParam(required = false) MultipartFile berkas,
                 @RequestParam(required = false) Boolean baseline, RedirectAttributes redirect) {
        List<String> rujukan = bukti == null ? List.of() : Arrays.stream(bukti.split("\\R")).map(String::strip)
            .filter(s -> !s.isEmpty()).toList();
        return aksi("/strategi/indikator/" + kode, redirect, "Capaian " + periode + " dilaporkan.",
            () -> layanan.laporCapaian(new LayananStrategi.IsianCapaian(kode, unitId, periode, nilai, kosong(peringkat), rujukan,
                berkas == null || berkas.isEmpty() ? null : berkas.getOriginalFilename(), isi(berkas), Boolean.TRUE.equals(baseline))));
    }

    @PostMapping("/strategi/capaian/{id}/koreksi")
    String koreksi(@PathVariable UUID id, @RequestParam(required = false) BigDecimal nilai,
                   @RequestParam(required = false) String peringkat, @RequestParam String alasan, RedirectAttributes redirect) {
        String kode = ada(() -> kueri.capaianSatu(id)).indikatorKode();
        return aksi("/strategi/indikator/" + kode, redirect, "Capaian dikoreksi.",
            () -> layanan.koreksiCapaian(id, nilai, kosong(peringkat), alasan));
    }

    @PostMapping("/strategi/indikator/{kode}/tutup")
    String tutup(@PathVariable String kode, @RequestParam String periode, RedirectAttributes redirect) {
        return aksi("/strategi/indikator/" + kode, redirect, "Periode " + periode + " ditutup.", () -> layanan.tutupPeriode(kode, periode));
    }

    @GetMapping("/strategi/capaian")
    String capaian(@RequestParam(required = false) String periode,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal, Model model) {
        LocalDate t = tanggal == null ? hariIni() : tanggal;
        String p = periode == null || periode.isBlank() ? String.valueOf(t.getYear()) : periode.strip();
        model.addAttribute("periode", p);
        model.addAttribute("tanggal", t);
        model.addAttribute("baris", kueri.laporan(p, t));
        return "strategi/capaian";
    }

    // --- Findings

    /** The gaps counted per plan, or the suspected findings; the gaps themselves are on the plan's page. */
    @GetMapping("/strategi/temuan")
    @Tindakan(value = "putuskan", bila = "bolehPutuskan")
    String temuan(@RequestParam(required = false) String kelompok, @RequestParam(required = false) UUID dugaan,
                  @RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        UUID akun = pengguna.akunId();
        List<KueriStrategi.Dugaan> semua = kueri.dugaan();
        Halaman<KueriStrategi.Dugaan> halaman = Halaman.dari(semua, hal);
        model.addAttribute("kelompok", "dugaan".equals(kelompok) ? "dugaan" : "rencana");
        model.addAttribute("dugaan", halaman);
        model.addAttribute("dugaanTerbuka", semua.stream().filter(KueriStrategi.Dugaan::terbuka).count());
        if (dugaan != null) {
            KueriStrategi.Dugaan d = semua.stream().filter(x -> x.id().equals(dugaan)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            model.addAttribute("satu", d);
            model.addAttribute("labelSatu", d.subjek().stream().map(kueri::labelSubjek).toList());
            model.addAttribute("bolehPutuskan", d.terbuka() && kueri.penilaiDugaan(akun, d.subjek()));
        }
        model.addAttribute("penilai", halaman.isi().stream().filter(d -> kueri.penilaiDugaan(akun, d.subjek()))
            .map(KueriStrategi.Dugaan::id).collect(Collectors.toSet()));
        model.addAttribute("label", halaman.isi().stream().flatMap(d -> d.subjek().stream()).distinct()
            .collect(Collectors.toMap(s -> s, kueri::labelSubjek)));
        List<KueriStrategi.RingkasanTemuan> ringkasan = kueri.ringkasanTemuan();
        model.addAttribute("ringkasan", ringkasan);
        model.addAttribute("jenis", ringkasan.stream().flatMap(r -> r.jumlah().keySet().stream()).distinct().sorted().toList());
        return "strategi/temuan";
    }

    @PostMapping("/strategi/dugaan")
    String ajukanDugaan(@RequestParam String jenis, @RequestParam String subjek, @RequestParam String alasan,
                        RedirectAttributes redirect) {
        List<String> daftar = Arrays.stream(subjek.split("[\\s,]+")).filter(s -> !s.isBlank()).toList();
        return aksi("/strategi/temuan?kelompok=dugaan", redirect, "Dugaan dicatat.", () -> layanan.ajukanDugaan(jenis, daftar, alasan));
    }

    @PostMapping("/strategi/dugaan/{id}/putuskan")
    String putuskan(@PathVariable UUID id, @RequestParam boolean diterima, @RequestParam String catatan,
                    @RequestParam(required = false) String kembali, RedirectAttributes redirect) {
        String ke = kembali != null && kembali.startsWith("/strategi/") ? kembali : "/strategi/temuan?kelompok=dugaan";
        return aksi(ke, redirect, diterima ? "Dugaan diterima." : "Dugaan ditolak.", () -> layanan.putuskanDugaan(id, diterima, catatan));
    }

    // --- Helpers

    private void pilihanIndikator(Model model) {
        model.addAttribute("daftarJabatan", organisasi.jabatan(hariIni()));
        model.addAttribute("daftarFungsi", organisasi.fungsi());
        model.addAttribute("daftarPengukur", kueri.pengukur().keySet().stream().sorted().toList());
        model.addAttribute("daftarIndikator", kueri.indikator(hariIni()));
    }

    private static String ke(UUID versi) {
        return "/strategi/versi/" + versi;
    }

    private static String kosong(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static byte[] isi(MultipartFile f) {
        if (f == null || f.isEmpty()) {
            return null;
        }
        try {
            return f.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static <T> T ada(Supplier<T> baca) {
        try {
            return baca.get();
        } catch (IllegalArgumentException e) {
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
