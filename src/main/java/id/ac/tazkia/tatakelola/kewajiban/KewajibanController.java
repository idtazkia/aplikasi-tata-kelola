package id.ac.tazkia.tatakelola.kewajiban;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.organisasi.JenisUnitRepository;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Obligation pages (design, pages). Every employee reads obligations, occurrences, and the report;
 * the list is kept by the administrator and whoever carries quality assurance (R4), checked by the
 * service.
 */
@Controller
class KewajibanController {

    /** The obligation form: the fields of {@link LayananKewajiban.Isian} with the date it applies from. */
    record Form(String kode, String judul, String sumber, String jenisKegiatan, String pemilik, UUID jabatanId, String fungsi,
                UUID unitId, UUID jenisUnitId, Integer hariSebelum, Integer hariIngat, String tempat, String moda,
                String jadwal, String periode, Integer bulanKe, Integer hariKe, String acuan, Integer geserHari,
                Integer bulanInterval, @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggalPertama,
                String kewajibanSebelum, Boolean hariKerja,
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dijadwalkanSejak,
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai) {

        LayananKewajiban.Isian isian() {
            return new LayananKewajiban.Isian(kode, judul, sumber, jenisKegiatan, pemilik,
                "jabatan".equals(pemilik) ? jabatanId : null, "fungsi".equals(pemilik) ? kosong(fungsi) : null,
                unitId, unitId == null ? jenisUnitId : null, hariSebelum, hariIngat, tempat, moda, jadwal,
                "kalender".equals(jadwal) ? kosong(periode) : null, "kalender".equals(jadwal) ? bulanKe : null,
                "kalender".equals(jadwal) ? hariKe : null, "akademik".equals(jadwal) ? kosong(acuan) : null,
                "akademik".equals(jadwal) || "sesudah".equals(jadwal) ? geserHari : null,
                "interval".equals(jadwal) ? bulanInterval : null, "interval".equals(jadwal) ? tanggalPertama : null,
                "sesudah".equals(jadwal) ? kosong(kewajibanSebelum) : null, "sesudah".equals(jadwal) ? hariKerja : null,
                dijadwalkanSejak);
        }

        private static String kosong(String s) {
            return s == null || s.isBlank() ? null : s;
        }
    }

    private final LayananKewajiban layanan;
    private final KueriKewajiban kueri;
    private final KueriKegiatan kegiatan;
    private final KueriOrganisasi organisasi;
    private final JenisUnitRepository jenisUnit;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    KewajibanController(LayananKewajiban layanan, KueriKewajiban kueri, KueriKegiatan kegiatan, KueriOrganisasi organisasi,
                        JenisUnitRepository jenisUnit, PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.kegiatan = kegiatan;
        this.organisasi = organisasi;
        this.jenisUnit = jenisUnit;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    @GetMapping("/kewajiban")
    String daftar(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                  @RequestParam(required = false) String cari, @RequestParam(required = false) UUID unit,
                  @RequestParam(required = false) Integer hal,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        LocalDate t = tanggal == null ? hariIni() : tanggal;
        model.addAttribute("tanggal", t);
        model.addAttribute("cari", cari);
        model.addAttribute("unit", unit);
        model.addAttribute("daftarUnit", organisasi.struktur(hariIni()));
        model.addAttribute("daftar", kueri.cari(t, isi(cari), unit, hal));
        model.addAttribute("pengelola", pengelola(pengguna));
        return "kewajiban/daftar";
    }

    @GetMapping("/kewajiban/baru")
    String baru(Model model) {
        pilihan(model);
        return "kewajiban/baru";
    }

    @PostMapping("/kewajiban/baru")
    String tambah(@ModelAttribute Form form, RedirectAttributes redirect) {
        try {
            layanan.tambah(form.isian(), form.mulai());
            redirect.addFlashAttribute("pesan", "Kewajiban ditambahkan.");
            return "redirect:/kewajiban/v/" + form.kode();
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/kewajiban/baru";
        }
    }

    enum BagianKewajiban { jatuh_tempo, versi }

    @GetMapping("/kewajiban/v/{kode}")
    @Tindakan(value = "ubah", bila = "mengubah")
    @Tindakan(value = "tutup", bila = "mengubah")
    String detail(@PathVariable String kode, @RequestParam(required = false) BagianKewajiban bagian,
                  @RequestParam(required = false) String aksi, @RequestParam(required = false) Integer hal,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        List<KueriKewajiban.Kewajiban> riwayat = kueri.riwayat(kode);
        if (riwayat.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("kode", kode);
        model.addAttribute("riwayat", riwayat);
        model.addAttribute("k", riwayat.getLast());
        model.addAttribute("bagian", bagian == null ? BagianKewajiban.jatuh_tempo : bagian);
        model.addAttribute("jatuhTempo", kueri.halamanPerKode(kode, hal));
        // A closed obligation has no version in force to change.
        model.addAttribute("mengubah", pengelola(pengguna) && riwayat.getLast().sampai() == null);
        if (aksi != null) {
            model.addAttribute("isian", kueri.isian(riwayat.getLast().id()));
            pilihan(model);
        }
        return "kewajiban/detail";
    }

    @PostMapping("/kewajiban/v/{kode}/ubah")
    String ubah(@PathVariable String kode, @ModelAttribute Form form, RedirectAttributes redirect) {
        return aksi("/kewajiban/v/" + kode, redirect, "Kewajiban diubah.",
            () -> layanan.ubah(kode, form.mulai(), form.isian()));
    }

    @PostMapping("/kewajiban/v/{kode}/tutup")
    String tutup(@PathVariable String kode, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                 @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi("/kewajiban/v/" + kode, redirect, "Kewajiban ditutup.",
            () -> layanan.tutup(kode, tanggal, alasan));
    }

    @GetMapping("/kewajiban/kalender")
    String kalender(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dari,
                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                    @RequestParam(required = false) String kewajiban, @RequestParam(required = false) UUID unit,
                    @RequestParam(required = false) String status, @RequestParam(required = false) Integer hal, Model model) {
        LocalDate t = hariIni();
        LocalDate d = dari == null ? t.withDayOfMonth(1) : dari;
        LocalDate s = sampai == null ? d.plusMonths(3).minusDays(1) : sampai;
        model.addAttribute("dari", d);
        model.addAttribute("sampai", s);
        model.addAttribute("kewajiban", kewajiban);
        model.addAttribute("daftarKewajiban", kueri.pilihan());
        model.addAttribute("unit", unit);
        model.addAttribute("status", status);
        model.addAttribute("daftarUnit", organisasi.struktur(t));
        model.addAttribute("daftar", kueri.halamanKalender(d, s, isi(kewajiban), unit, isi(status), hal));
        return "kewajiban/kalender";
    }

    @GetMapping("/kewajiban/jatuh-tempo/{id}")
    @Tindakan(value = "tautkan", bila = "menautkan")
    @Tindakan(value = "tutup", bila = "menutup")
    String jatuhTempo(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriKewajiban.JatuhTempo j;
        try {
            j = kueri.jatuhTempo(id);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("j", j);
        model.addAttribute("pemilik", kueri.namaPemilik(id));
        KueriKegiatan.Ringkas pemenuh = j.kegiatanId() == null ? null : kegiatan.ringkas(j.kegiatanId()).orElseThrow();
        model.addAttribute("kegiatan", pemenuh);
        boolean belumTertaut = j.ditutupTanggal() == null && (pemenuh == null || pemenuh.status().equals("batal"));
        List<KueriKegiatan.Ringkas> pilihan = belumTertaut && pengguna.boleh(Izin.PENUHI_KEWAJIBAN)
            ? kueri.dapatDitautkan(j, pengguna.akunId()) : List.of();
        model.addAttribute("pilihan", pilihan);
        model.addAttribute("belumTertaut", belumTertaut);
        model.addAttribute("menautkan", !pilihan.isEmpty());
        model.addAttribute("jenisNama", kegiatan.jenisKegiatan(j.jenisKegiatan()).orElseThrow().nama());
        model.addAttribute("menutup", pengelola(pengguna) && j.ditutupTanggal() == null);
        return "kewajiban/jatuh-tempo";
    }

    @PostMapping("/kewajiban/jatuh-tempo/{id}/tutup")
    String tutupJatuhTempo(@PathVariable UUID id, @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi("/kewajiban/jatuh-tempo/" + id, redirect, "Jatuh tempo ditutup.", () -> layanan.tutupJatuhTempo(id, alasan));
    }

    @PostMapping("/kewajiban/jatuh-tempo/{id}/tautkan")
    String tautkan(@PathVariable UUID id, @RequestParam UUID kegiatan, RedirectAttributes redirect) {
        return aksi("/kewajiban/jatuh-tempo/" + id, redirect, "Kegiatan ditautkan.", () -> layanan.tautkan(id, kegiatan));
    }

    @GetMapping("/kewajiban/laporan")
    String laporan(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dari,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai, Model model) {
        model.addAttribute("dari", dari);
        model.addAttribute("sampai", sampai);
        if (dari != null && sampai != null) {
            model.addAttribute("baris", kueri.laporan(dari, sampai));
        }
        return "kewajiban/laporan";
    }

    enum BagianKalender { akademik, libur }

    @GetMapping("/kewajiban/libur")
    @Tindakan(value = "tetapkan", bila = "menetapkan")
    String libur(@RequestParam(required = false) BagianKalender bagian, @RequestParam(required = false) String tahun,
                 @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        BagianKalender b = bagian == null ? BagianKalender.akademik : bagian;
        List<KueriKewajiban.TahunLibur> libur = kueri.libur();
        List<KueriKewajiban.Kalender> kalender = kueri.kalenderAkademik();
        List<String> daftarTahun = (b == BagianKalender.libur ? libur.stream().map(y -> String.valueOf(y.tahun()))
            : kalender.stream().map(KueriKewajiban.Kalender::tahunAkademik)).distinct().toList();
        // Without a year asked for, the newest one.
        String dipilih = isi(tahun) != null ? tahun.strip() : daftarTahun.isEmpty() ? null : daftarTahun.getFirst();
        model.addAttribute("bagian", b);
        model.addAttribute("daftarTahun", daftarTahun);
        model.addAttribute("tahun", dipilih);
        KueriKewajiban.TahunLibur terpilih = libur.stream().filter(y -> String.valueOf(y.tahun()).equals(dipilih))
            .findFirst().orElse(null);
        model.addAttribute("libur", terpilih);
        if (isi(tahun) != null && terpilih != null) {
            // The year asked for fills the form that replaces its list.
            model.addAttribute("lama", terpilih);
            model.addAttribute("lamaBaris", terpilih.hari().stream().map(h -> h.tanggal() + " " + h.keterangan())
                .collect(Collectors.joining("\n")));
        }
        model.addAttribute("kalender", kalender.stream().filter(k -> k.tahunAkademik().equals(dipilih)).toList());
        model.addAttribute("daftarAcuan", KalenderAkademik.ACUAN);
        model.addAttribute("menetapkan", pengguna.boleh(Izin.KELOLA_HARI_LIBUR));
        return "kewajiban/libur";
    }

    /** One line per holiday, "YYYY-MM-DD keterangan". */
    @PostMapping("/kewajiban/libur")
    String tetapkanLibur(@RequestParam int tahun, @RequestParam String dasar, @RequestParam String daftar,
                         RedirectAttributes redirect) {
        try {
            List<LayananKewajiban.Libur> libur = new ArrayList<>();
            for (String baris : daftar.strip().split("\\R")) {
                if (baris.isBlank()) {
                    continue;
                }
                String[] b = baris.strip().split("\\s+", 2);
                libur.add(new LayananKewajiban.Libur(LocalDate.parse(b[0]), b.length > 1 ? b[1] : null));
            }
            layanan.tetapkanLibur(tahun, dasar, libur);
            redirect.addFlashAttribute("pesan", "Hari libur tahun " + tahun + " ditetapkan.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        } catch (java.time.DateTimeException e) {
            redirect.addFlashAttribute("galat", "Awali setiap baris dengan tanggal berbentuk TTTT-BB-HH, misalnya 2027-08-17.");
        }
        return "redirect:/kewajiban/libur?bagian=libur&tahun=" + tahun;
    }

    // --- Helpers

    private static String isi(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private boolean pengelola(Pengguna p) {
        return p.boleh(Izin.KELOLA_KEWAJIBAN);
    }

    private void pilihan(Model model) {
        LocalDate t = hariIni();
        model.addAttribute("daftarJenisKegiatan", kegiatan.jenisKegiatan(t));
        model.addAttribute("daftarJabatan", organisasi.jabatan(t));
        model.addAttribute("daftarFungsi", kueri.fungsi());
        model.addAttribute("daftarUnit", organisasi.struktur(t));
        model.addAttribute("daftarJenisUnit", jenisUnit.findAllByOrderByKode());
        model.addAttribute("daftarKewajiban", kueri.belumDitutup());
        model.addAttribute("daftarAcuan", KalenderAkademik.ACUAN);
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
