package id.ac.tazkia.tatakelola.strategi;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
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
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    StrategiController(LayananStrategi layanan, KueriStrategi kueri, KueriOrganisasi organisasi, KueriKegiatan kegiatan,
                       PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.organisasi = organisasi;
        this.kegiatan = kegiatan;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Plans

    @GetMapping("/strategi")
    String daftar(@RequestParam(required = false) String jenis, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", kueri.rencana().stream().filter(r -> jenis == null || jenis.isBlank() || r.jenis().equals(jenis)).toList());
        model.addAttribute("pengelola", kueri.pengelolaLembaga(pengguna.akunId()));
        model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
        model.addAttribute("daftarJenis", List.of("vmts", "rip", "renstra", "renop", "standar"));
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
    String versi(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriStrategi.Versi v = ada(() -> kueri.versi(id));
        UUID akun = pengguna.akunId();
        boolean pengelola = kueri.pengelolaRencana(akun, v.rencanaId());
        model.addAttribute("v", v);
        model.addAttribute("pernyataan", kueri.pernyataan(id));
        model.addAttribute("turunan", kueri.turunan(id).stream().collect(Collectors.groupingBy(KueriStrategi.Turunan::pernyataanId)));
        model.addAttribute("indikator", kueri.indikatorRencana(id));
        model.addAttribute("target", kueri.target(id));
        model.addAttribute("temuan", kueri.temuan(id));
        model.addAttribute("dugaan", kueri.dugaanVersi(id));
        model.addAttribute("terbitUlang", kueri.terbitUlang(id));
        model.addAttribute("pengelola", pengelola);
        model.addAttribute("ubah", pengelola && v.draf());
        model.addAttribute("mutu", kueri.pembawaMutu(akun));
        boolean renopUnit = v.jenis().equals("renop") && !v.unitId().equals(kueri.lembaga(hariIni()));
        model.addAttribute("renopUnit", renopUnit);
        model.addAttribute("penyetuju", renopUnit && v.status().equals("diajukan")
            && kueri.indukDari(v.unitId(), hariIni()).map(u -> kueri.kepala(akun, u)).orElse(false));
        if (pengelola && v.draf()) {
            model.addAttribute("daftarJabatan", organisasi.jabatan(hariIni()));
            model.addAttribute("daftarRencana", kueri.rencana());
            model.addAttribute("daftarIndikator", kueri.indikator(hariIni()));
            model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
            model.addAttribute("jenisPernyataan", JENIS_PERNYATAAN.get(v.jenis()));
        }
        return "strategi/versi";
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
        return aksi(ke(id), redirect, "Indikator " + indikator + " dikutip.",
            () -> layanan.kutipIndikator(id, pernyataan, indikator, klasifikasi));
    }

    @PostMapping("/strategi/versi/{id}/indikator/lepas")
    String lepasIndikator(@PathVariable UUID id, @RequestParam UUID pernyataan, @RequestParam String indikator,
                          RedirectAttributes redirect) {
        return aksi(ke(id), redirect, "Indikator " + indikator + " dilepas.", () -> layanan.lepasIndikator(id, pernyataan, indikator));
    }

    @PostMapping("/strategi/versi/{id}/target")
    String target(@PathVariable UUID id, @ModelAttribute LayananStrategi.IsianTarget t, RedirectAttributes redirect) {
        return aksi(ke(id), redirect, "Target " + t.indikatorKode() + " " + t.periode() + " ditetapkan.",
            () -> layanan.tetapkanTarget(id, t));
    }

    @PostMapping("/strategi/target/{id}/hapus")
    String hapusTarget(@PathVariable UUID id, @RequestParam UUID versi, RedirectAttributes redirect) {
        return aksi(ke(versi), redirect, "Target dihapus.", () -> layanan.hapusTarget(id));
    }

    @PostMapping("/strategi/versi/{id}/kemiripan")
    String kemiripan(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            int n = layanan.periksaKemiripan(id);
            redirect.addFlashAttribute("pesan", n == 0 ? "Tidak ada dugaan baru." : n + " dugaan baru dicatat; nilai di bawah.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:" + ke(id);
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
    String indikator(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", kueri.indikator(hariIni()));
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
    String detailIndikator(@PathVariable String kode, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        List<KueriStrategi.Indikator> riwayat = kueri.riwayatIndikator(kode);
        if (riwayat.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        KueriStrategi.Indikator i = riwayat.getLast();
        model.addAttribute("i", i);
        model.addAttribute("riwayat", riwayat);
        model.addAttribute("target", kueri.targetIndikator(kode).stream().map(t -> kueri.baris(t, null)).toList());
        model.addAttribute("capaian", kueri.capaian(kode));
        model.addAttribute("tertutup", kueri.periodeTertutup(kode));
        model.addAttribute("skala", i.skalaKode() == null ? Map.of() : kueri.skala(i.skalaKode()));
        boolean pengelola = kueri.pengelolaLembaga(pengguna.akunId());
        model.addAttribute("pengelola", pengelola);
        model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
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

    @GetMapping("/strategi/temuan")
    String temuan(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        UUID akun = pengguna.akunId();
        List<KueriStrategi.Dugaan> dugaan = kueri.dugaan();
        model.addAttribute("dugaan", dugaan);
        model.addAttribute("penilai", dugaan.stream().filter(d -> kueri.penilaiDugaan(akun, d.subjek()))
            .map(KueriStrategi.Dugaan::id).collect(Collectors.toSet()));
        model.addAttribute("label", dugaan.stream().flatMap(d -> d.subjek().stream()).distinct()
            .collect(Collectors.toMap(s -> s, kueri::labelSubjek)));
        model.addAttribute("versi", kueri.rencana().stream()
            .flatMap(r -> java.util.stream.Stream.of(r.versiBerlakuId(), r.versiDrafId()).filter(java.util.Objects::nonNull)
                .map(v -> Map.entry(kueri.versi(v), kueri.temuan(v))))
            .filter(e -> !e.getValue().isEmpty()).toList());
        return "strategi/temuan";
    }

    @PostMapping("/strategi/dugaan")
    String ajukanDugaan(@RequestParam String jenis, @RequestParam String subjek, @RequestParam String alasan,
                        RedirectAttributes redirect) {
        List<String> daftar = Arrays.stream(subjek.split("[\\s,]+")).filter(s -> !s.isBlank()).toList();
        return aksi("/strategi/temuan", redirect, "Dugaan dicatat.", () -> layanan.ajukanDugaan(jenis, daftar, alasan));
    }

    @PostMapping("/strategi/dugaan/{id}/putuskan")
    String putuskan(@PathVariable UUID id, @RequestParam boolean diterima, @RequestParam String catatan,
                    @RequestParam(required = false) String kembali, RedirectAttributes redirect) {
        String ke = kembali != null && kembali.startsWith("/strategi/") ? kembali : "/strategi/temuan";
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
