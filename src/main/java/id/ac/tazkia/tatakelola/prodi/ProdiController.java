package id.ac.tazkia.tatakelola.prodi;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.keputusan.KueriKeputusan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.LayananAgenda;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Study program pages (design, pages). Every employee reads the list and a program's record;
 * recording is the administrator's, checked by the service (R1).
 */
@Controller
class ProdiController {

    private static final List<String> JENJANG = List.of("D3", "D4", "S1", "S2", "S3", "profesi");
    private static final List<String> TAHAP = List.of("usulan", "diajukan", "ditolak", "beroperasi", "penutupan", "ditutup");

    private final LayananProdi layanan;
    private final KueriProdi kueri;
    private final KueriOrganisasi organisasi;
    private final KueriKeputusan keputusan;
    private final LayananAgenda agenda;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    ProdiController(LayananProdi layanan, KueriProdi kueri, KueriOrganisasi organisasi, KueriKeputusan keputusan,
                    LayananAgenda agenda, PenjelasPenolakan penjelas, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.organisasi = organisasi;
        this.keputusan = keputusan;
        this.agenda = agenda;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    /** The programs on a date, or ({@code bagian=lembaga}) the accreditors they are accredited by. */
    @GetMapping("/prodi")
    @Tindakan(value = "lembaga", bila = "admin")
    String daftar(@RequestParam(required = false) String bagian,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                  @RequestParam(required = false) String jenjang, @RequestParam(required = false) String tahap,
                  @RequestParam(required = false) String teks, @RequestParam(required = false) Integer hal,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        LocalDate t = tanggal == null ? hariIni() : tanggal;
        String b = bagian(List.of("prodi", "lembaga"), bagian);
        model.addAttribute("bagian", b);
        model.addAttribute("tanggal", t);
        model.addAttribute("daftarJenjang", JENJANG);
        model.addAttribute("daftarTahap", TAHAP);
        model.addAttribute("daftar", b.equals("lembaga") ? Halaman.dari(kueri.lembaga(), hal)
            : kueri.cari(t, kosong(jenjang), kosong(tahap), kosong(teks), hal));
        model.addAttribute("admin", pengguna.boleh(Izin.KELOLA_PRODI));
        return "prodi/daftar";
    }

    /** Which procedures are open follows the stage; the service and the database refuse the rest. */
    @GetMapping("/prodi/{id}")
    @Tindakan(value = "putuskan", bila = "mengajukan")
    @Tindakan(value = "pengajuan", bila = "mengajukan")
    @Tindakan(value = "revisi", bila = "diajukan")
    @Tindakan(value = "jawab", bila = "menjawab")
    @Tindakan(value = "izin", bila = "diajukan")
    @Tindakan(value = "tolak", bila = "diajukan")
    @Tindakan(value = "akreditasi", bila = "berunit")
    @Tindakan(value = "penanggung", bila = "berunit")
    @Tindakan(value = "kode", bila = "berunit")
    @Tindakan(value = "penutupan", bila = "menutup")
    @Tindakan(value = "sisa", bila = "menghitungSisa")
    @Tindakan(value = "ditutup", bila = "menyelesaikan")
    String detail(@PathVariable UUID id, @RequestParam(required = false) String bagian, @RequestParam(required = false) String aksi,
                  @RequestParam(required = false) UUID revisi, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriProdi.Detail d;
        try {
            d = kueri.detail(id);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        String tahap = d.ringkas().tahap();
        boolean admin = pengguna.boleh(Izin.KELOLA_PRODI);
        boolean berunit = d.ringkas().unitId() != null;
        boolean mengajukan = admin && List.of("usulan", "ditolak").contains(tahap);
        boolean diajukan = admin && tahap.equals("diajukan");
        List<KueriProdi.Penanggung> penanggung = kueri.daftarPenanggung(id);
        List<String> daftarBagian = new ArrayList<>(List.of("riwayat"));
        if (!d.pengajuan().isEmpty()) {
            daftarBagian.add("pengajuan");
        }
        if (berunit) {
            daftarBagian.add("akreditasi");
        }
        if (d.penutupan().isPresent()) {
            daftarBagian.add("penutupan");
        }
        model.addAttribute("bagian", bagian(daftarBagian, bagian));
        model.addAttribute("d", d);
        model.addAttribute("daftarPenanggung", penanggung);
        model.addAttribute("berlaku", d.akreditasi().stream().filter(KueriProdi.Akreditasi::berlaku).findFirst().orElse(null));
        model.addAttribute("admin", admin);
        model.addAttribute("mengajukan", mengajukan);
        model.addAttribute("diajukan", diajukan);
        model.addAttribute("revisiTerbuka", d.revisi().stream().filter(v -> v.dijawab() == null).toList());
        KueriProdi.Revisi satu = revisi == null ? null : d.revisi().stream().filter(v -> v.id().equals(revisi)).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("v", satu);
        model.addAttribute("menjawab", admin && satu != null && satu.dijawab() == null);
        model.addAttribute("berunit", admin && berunit);
        model.addAttribute("menutup", admin && tahap.equals("beroperasi") && d.penutupan().isEmpty());
        model.addAttribute("menghitungSisa", admin && d.penutupan().isPresent() && !tahap.equals("ditutup"));
        model.addAttribute("menyelesaikan", admin && tahap.equals("penutupan"));
        if (admin && aksi != null) {
            pilihan(aksi, d, pengguna, model);
        }
        return "prodi/detail";
    }

    private void pilihan(String aksi, KueriProdi.Detail d, Pengguna pengguna, Model model) {
        LocalDate t = hariIni();
        switch (aksi) {
            case "izin" -> {
                List<UUID> terpakai = kueri.daftar(t).stream().map(KueriProdi.Ringkas::unitId).filter(Objects::nonNull).toList();
                model.addAttribute("daftarKeputusan", keputusan.pilihan(pengguna));
                model.addAttribute("daftarUnit", organisasi.struktur(t).stream()
                    .filter(u -> u.jenis().equals("prodi") && !terpakai.contains(u.unitId())).toList());
            }
            case "tolak" -> model.addAttribute("daftarMasuk", Stream.of(t.getYear(), t.getYear() - 1)
                .flatMap(tahun -> agenda.masuk(tahun).stream()).toList());
            case "penutupan" -> model.addAttribute("daftarKeputusan", keputusan.pilihan(pengguna));
            case "akreditasi" -> pilihanAkreditasi(d.akreditasi(), pengguna, model);
            case "penanggung" -> model.addAttribute("daftarLembaga", kueri.lembaga());
            default -> { }
        }
    }

    /** A decision is replaced at most once, so those already replaced are not offered. */
    private void pilihanAkreditasi(List<KueriProdi.Akreditasi> akreditasi, Pengguna pengguna, Model model) {
        model.addAttribute("daftarLembaga", kueri.lembaga());
        model.addAttribute("daftarKeputusan", keputusan.pilihan(pengguna));
        model.addAttribute("dapatDigantikan", akreditasi.stream()
            .filter(a -> akreditasi.stream().noneMatch(b -> a.id().equals(b.menggantikanId()))).toList());
    }

    @GetMapping("/prodi/baru")
    String baru(Model model) {
        LocalDate t = hariIni();
        model.addAttribute("daftarUnit", organisasi.struktur(t));
        model.addAttribute("daftarOrang", organisasi.orang().stream().filter(o -> o.jenis().equals("pegawai")).toList());
        model.addAttribute("daftarJenjang", JENJANG);
        return "prodi/baru";
    }

    @PostMapping("/prodi/baru")
    String usulkan(@RequestParam String jenjang, @RequestParam String nama, @RequestParam String gelar,
                   @RequestParam String rumpun, @RequestParam(required = false) String rencanaInduk,
                   @RequestParam UUID unitInduk, @RequestParam UUID penanggungJawab,
                   @RequestParam(required = false) List<UUID> tim,
                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal, RedirectAttributes redirect) {
        try {
            UUID id = layanan.usulkan(new LayananProdi.Usulan(jenjang, nama, gelar, rumpun, rencanaInduk, unitInduk,
                penanggungJawab, tim == null ? List.of() : tim, tanggal));
            redirect.addFlashAttribute("pesan", "Usulan program studi dicatat.");
            return "redirect:/prodi/" + id;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/prodi/baru";
        }
    }

    @PostMapping("/prodi/{id}/putuskan")
    String putuskan(@PathVariable UUID id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                    @RequestParam String dasar, RedirectAttributes redirect) {
        return aksi(id, null, redirect, "Keputusan mengajukan dicatat.", () -> layanan.putuskanMengajukan(id, tanggal, dasar));
    }

    @PostMapping("/prodi/{id}/pengajuan")
    String ajukan(@PathVariable UUID id, @RequestParam String portal, @RequestParam String idPortal,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal, RedirectAttributes redirect) {
        return aksi(id, "pengajuan", redirect, "Pengajuan dicatat.", () -> layanan.ajukan(id, portal, idPortal, tanggal));
    }

    @PostMapping("/prodi/{id}/revisi")
    String revisi(@PathVariable UUID id, @RequestParam UUID pengajuan,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate diterima, @RequestParam String permintaan,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat, RedirectAttributes redirect) {
        return aksi(id, "pengajuan", redirect, "Permintaan revisi dicatat.", () -> layanan.mintaRevisi(pengajuan, diterima, permintaan, tenggat));
    }

    @PostMapping("/prodi/{id}/revisi/{revisi}/jawab")
    String jawab(@PathVariable UUID id, @PathVariable UUID revisi,
                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dijawab, @RequestParam String jawaban,
                 RedirectAttributes redirect) {
        return aksi(id, "pengajuan", redirect, "Jawaban revisi dicatat.", () -> layanan.jawabRevisi(revisi, dijawab, jawaban));
    }

    @PostMapping("/prodi/{id}/ditolak")
    String ditolak(@PathVariable UUID id, @RequestParam UUID naskahMasuk,
                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate diterima, RedirectAttributes redirect) {
        return aksi(id, null, redirect, "Penolakan dicatat.", () -> layanan.ditolak(id, naskahMasuk, diterima));
    }

    @PostMapping("/prodi/{id}/beroperasi")
    String beroperasi(@PathVariable UUID id, @RequestParam UUID unit, @RequestParam UUID keputusanIzin,
                      RedirectAttributes redirect) {
        return aksi(id, null, redirect, "Program studi beroperasi.", () -> layanan.beroperasi(id, unit, keputusanIzin));
    }

    @PostMapping("/prodi/{id}/kode-pddikti")
    String kode(@PathVariable UUID id, @RequestParam String kode, RedirectAttributes redirect) {
        return aksi(id, null, redirect, "Kode PDDikti dicatat.", () -> layanan.kodePddikti(id, kode));
    }

    @PostMapping("/prodi/{id}/akreditasi")
    String akreditasi(@PathVariable UUID id, @RequestParam String lembaga, @RequestParam String nomor,
                      @RequestParam String peringkat,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                      @RequestParam UUID keputusanId, @RequestParam(required = false) UUID menggantikan,
                      RedirectAttributes redirect) {
        UUID unit = kueri.detail(id).ringkas().unitId();
        return aksi(id, "akreditasi", redirect, "Keputusan akreditasi dicatat.", () -> layanan.catatAkreditasi(
            new LayananProdi.Akreditasi(unit, lembaga, nomor, peringkat, mulai, sampai, keputusanId, menggantikan)));
    }

    @PostMapping("/prodi/{id}/penanggung")
    String penanggung(@PathVariable UUID id, @RequestParam String lembaga,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai, RedirectAttributes redirect) {
        return aksi(id, "akreditasi", redirect, "Lembaga akreditasi dicatat.", () -> layanan.tetapkanPenanggung(id, lembaga, mulai));
    }

    @PostMapping("/prodi/{id}/penutupan")
    String tutup(@PathVariable UUID id, @RequestParam UUID keputusanId,
                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate berhentiMenerima,
                 @RequestParam String rencana,
                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate perkiraanSelesai,
                 RedirectAttributes redirect) {
        return aksi(id, "penutupan", redirect, "Penutupan dicatat.", () -> layanan.tutup(id,
            new LayananProdi.Penutupan(keputusanId, berhentiMenerima, rencana, perkiraanSelesai)));
    }

    @PostMapping("/prodi/{id}/sisa")
    String sisa(@PathVariable UUID id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                @RequestParam int jumlah, RedirectAttributes redirect) {
        return aksi(id, "penutupan", redirect, "Jumlah mahasiswa dicatat.", () -> layanan.sisaMahasiswa(id, tanggal, jumlah));
    }

    @PostMapping("/prodi/{id}/ditutup")
    String ditutup(@PathVariable UUID id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                   RedirectAttributes redirect) {
        return aksi(id, null, redirect, "Program studi ditutup.", () -> layanan.ditutup(id, tanggal));
    }

    // --- The institution's accreditation (PRG-34)

    @PostMapping("/prodi/lembaga-akreditasi")
    String lembagaBaru(@RequestParam String kode, @RequestParam String nama,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                       RedirectAttributes redirect) {
        try {
            layanan.tambahLembaga(kode, nama, mulai);
            redirect.addFlashAttribute("pesan", "Lembaga akreditasi " + nama.strip() + " dicatat.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/prodi?bagian=lembaga";
    }

    @GetMapping("/akreditasi-institusi")
    @Tindakan(value = "akreditasi", bila = "admin")
    String institusi(@RequestParam(required = false) String aksi, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        UUID unit = kueri.institusi(hariIni());
        boolean admin = pengguna.boleh(Izin.KELOLA_PRODI);
        List<KueriProdi.Akreditasi> akreditasi = kueri.akreditasiUnit(unit, hariIni());
        model.addAttribute("akreditasi", akreditasi);
        model.addAttribute("berlaku", akreditasi.stream().filter(KueriProdi.Akreditasi::berlaku).findFirst().orElse(null));
        model.addAttribute("admin", admin);
        if (admin && aksi != null) {
            pilihanAkreditasi(akreditasi, pengguna, model);
        }
        return "prodi/institusi";
    }

    @PostMapping("/akreditasi-institusi")
    String akreditasiInstitusi(@RequestParam String lembaga, @RequestParam String nomor, @RequestParam String peringkat,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mulai,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                               @RequestParam UUID keputusanId, @RequestParam(required = false) UUID menggantikan,
                               RedirectAttributes redirect) {
        try {
            layanan.catatAkreditasi(new LayananProdi.Akreditasi(kueri.institusi(hariIni()), lembaga, nomor, peringkat, mulai,
                sampai, keputusanId, menggantikan));
            redirect.addFlashAttribute("pesan", "Keputusan akreditasi institusi dicatat.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/akreditasi-institusi";
    }

    @GetMapping("/prodi/laporan")
    String laporan(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dari,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate sampai,
                   Model model) {
        model.addAttribute("dari", dari);
        model.addAttribute("sampai", sampai);
        if (dari != null && sampai != null) {
            model.addAttribute("l", kueri.laporan(dari, sampai));
            model.addAttribute("revisi", kueri.revisiProgram(sampai));
        }
        return "prodi/laporan";
    }

    // --- Helpers

    private static String kosong(String teks) {
        return teks == null || teks.isBlank() ? null : teks.strip();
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

    private String aksi(UUID id, String bagian, RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/prodi/" + id + (bagian == null ? "" : "?bagian=" + bagian);
    }

    private String jelaskan(PerubahanDitolak e) {
        return penjelas.jelaskan(e, hariIni());
    }
}
