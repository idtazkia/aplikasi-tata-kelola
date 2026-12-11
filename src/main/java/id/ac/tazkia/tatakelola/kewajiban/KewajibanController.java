package id.ac.tazkia.tatakelola.kewajiban;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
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
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        LocalDate t = tanggal == null ? hariIni() : tanggal;
        model.addAttribute("tanggal", t);
        model.addAttribute("daftar", kueri.daftar(t));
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
            redirect.addFlashAttribute("pesan", "Kewajiban " + form.kode() + " ditambahkan.");
            return "redirect:/kewajiban/v/" + form.kode();
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/kewajiban/baru";
        }
    }

    @GetMapping("/kewajiban/v/{kode}")
    String detail(@PathVariable String kode, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        List<KueriKewajiban.Kewajiban> riwayat = kueri.riwayat(kode);
        if (riwayat.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("kode", kode);
        model.addAttribute("riwayat", riwayat);
        model.addAttribute("isian", kueri.isian(riwayat.getLast().id()));
        model.addAttribute("jatuhTempo", kueri.perKode(kode));
        boolean pengelola = pengelola(pengguna);
        model.addAttribute("pengelola", pengelola);
        if (pengelola) {
            pilihan(model);
        }
        return "kewajiban/detail";
    }

    @PostMapping("/kewajiban/v/{kode}/ubah")
    String ubah(@PathVariable String kode, @ModelAttribute Form form, RedirectAttributes redirect) {
        return aksi("/kewajiban/v/" + kode, redirect, "Kewajiban diubah mulai " + form.mulai() + ".",
            () -> layanan.ubah(kode, form.mulai(), form.isian()));
    }

    @PostMapping("/kewajiban/v/{kode}/tutup")
    String tutup(@PathVariable String kode, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                 @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi("/kewajiban/v/" + kode, redirect, "Kewajiban ditutup mulai " + tanggal + ".",
            () -> layanan.tutup(kode, tanggal, alasan));
    }

    @GetMapping("/kewajiban/kalender")
    String kalender(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dari,
                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                    @RequestParam(required = false) UUID unit, @RequestParam(required = false) String status, Model model) {
        LocalDate t = hariIni();
        LocalDate d = dari == null ? t.withDayOfMonth(1) : dari;
        LocalDate s = sampai == null ? d.plusMonths(3).minusDays(1) : sampai;
        model.addAttribute("dari", d);
        model.addAttribute("sampai", s);
        model.addAttribute("unit", unit);
        model.addAttribute("status", status);
        model.addAttribute("daftarUnit", organisasi.struktur(t));
        model.addAttribute("daftar", kueri.kalender(d, s, unit, null, status == null || status.isBlank() ? null : status));
        return "kewajiban/kalender";
    }

    @GetMapping("/kewajiban/saya")
    String saya(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("daftar", pengguna.orangId() == null ? List.of() : kueri.milik(pengguna.orangId()));
        return "kewajiban/saya";
    }

    @GetMapping("/kewajiban/jatuh-tempo/{id}")
    String jatuhTempo(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriKewajiban.JatuhTempo j;
        try {
            j = kueri.jatuhTempo(id);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("j", j);
        model.addAttribute("pemilik", kueri.namaPemilik(id));
        model.addAttribute("kegiatan", j.kegiatanId() == null ? null : kegiatan.ringkas(j.kegiatanId()).orElseThrow());
        model.addAttribute("pengelola", pengelola(pengguna));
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

    @GetMapping("/kewajiban/libur")
    String libur(Model model) {
        model.addAttribute("tahun", kueri.libur());
        model.addAttribute("kalender", kueri.kalenderAkademik());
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
            redirect.addFlashAttribute("galat", "Tanggal ditulis TTTT-BB-HH di awal setiap baris: " + e.getMessage());
        }
        return "redirect:/kewajiban/libur";
    }

    // --- Helpers

    private boolean pengelola(Pengguna p) {
        return p.boleh(Peran.ADMIN_ORGANISASI) || kueri.pembawaMutuInstitusi(p.akunId(), hariIni());
    }

    private void pilihan(Model model) {
        LocalDate t = hariIni();
        model.addAttribute("daftarJenisKegiatan", kegiatan.jenisKegiatan(t));
        model.addAttribute("daftarJabatan", organisasi.jabatan(t));
        model.addAttribute("daftarFungsi", organisasi.fungsi());
        model.addAttribute("daftarUnit", organisasi.struktur(t));
        model.addAttribute("daftarJenisUnit", jenisUnit.findAllByOrderByKode());
        model.addAttribute("daftarKewajiban", kueri.daftar(t));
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
