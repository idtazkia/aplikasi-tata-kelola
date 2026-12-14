package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The organization as of a date (ORG-06, ORG-08a, ORG-16 to ORG-20a), a unit's history, a person's
 * record, and corrections. Every page takes the date in its URL, so a link shows the same thing
 * whenever it is opened; without a date the page redirects to today's.
 */
@Controller
@RequestMapping("/organisasi")
class StrukturController {

    /** A unit in the tree, with its positions and the units under it. */
    record Simpul(KueriOrganisasi.UnitStruktur unit, List<JabatanSimpul> jabatan, List<Simpul> anak) {}

    record JabatanSimpul(KueriOrganisasi.Jabatan jabatan, String atasan, List<KueriOrganisasi.Pemegang> pemegang,
                         boolean berhalangan) {}

    /** A position in the org chart, with the positions whose holders report to it (ORG-08a). */
    record Bagan(KueriOrganisasi.Jabatan jabatan, List<KueriOrganisasi.Pemegang> pemegang, boolean berhalangan, List<Bagan> bawahan) {

        public boolean bertumpuk() {
            return bawahan.stream().allMatch(b -> b.bawahan().isEmpty());
        }
    }

    record PeringatanTampil(String jabatan, String orang, String pesan) {}

    /** Tabs of the structure; the first one opens. */
    private static final List<String> BAGIAN = List.of("bagan", "unit", "badan", "fungsi", "kosong");

    private final KueriOrganisasi kueri;
    private final LayananKoreksi koreksi;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    private final Jejak jejak;
    private final JenisUnitRepository jenisUnit;

    StrukturController(KueriOrganisasi kueri, LayananKoreksi koreksi, PenjelasPenolakan penjelas, Clock jam,
                       Jejak jejak, JenisUnitRepository jenisUnit) {
        this.jenisUnit = jenisUnit;
        this.jejak = jejak;
        this.kueri = kueri;
        this.koreksi = koreksi;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    @GetMapping
    String struktur(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                    @RequestParam(required = false) String bagian, Model model) {
        if (tanggal == null) {
            return "redirect:/organisasi?tanggal=" + LocalDate.now(jam);
        }
        String tab = bagian == null || bagian.isEmpty() ? BAGIAN.getFirst() : bagian;
        if (!BAGIAN.contains(tab)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "bagian " + bagian);
        }
        model.addAttribute("bagian", tab);
        List<KueriOrganisasi.UnitStruktur> unit = kueri.struktur(tanggal);
        Map<UUID, List<KueriOrganisasi.Jabatan>> jabatanPerUnit = kueri.jabatan(tanggal).stream()
            .collect(Collectors.groupingBy(KueriOrganisasi.Jabatan::unitId));
        if (tab.equals("bagan")) {
            List<Bagan> puncak = bagan(tanggal);
            model.addAttribute("bagan", puncak.stream().filter(b -> !b.bawahan().isEmpty()).toList());
            model.addAttribute("tanpaGarisLapor", puncak.stream().filter(b -> b.bawahan().isEmpty()).toList());
        }
        List<Simpul> akar = unit.stream().filter(u -> u.indukId() == null)
            .map(u -> simpul(u, unit, jabatanPerUnit, tanggal)).toList();
        model.addAttribute("tanggal", tanggal);
        model.addAttribute("akar", akar);
        model.addAttribute("jumlahUnit", unit.size());
        model.addAttribute("unitJabatan", unit.stream()
            .collect(Collectors.toMap(KueriOrganisasi.UnitStruktur::unitId, KueriOrganisasi.UnitStruktur::nama)));
        model.addAttribute("namaJenis", jenisUnit.findAllByOrderByKode().stream()
            .collect(Collectors.toMap(JenisUnit::getKode, JenisUnit::getNama)));
        model.addAttribute("peringatan", kueri.peringatan(tanggal).stream()
            .map(p -> new PeringatanTampil(nama(p.jabatanId(), tanggal), nama(p.orangId(), tanggal), p.pesan())).toList());
        model.addAttribute("kosong", kueri.jabatanKosong(tanggal));
        LocalDate t = tanggal;
        model.addAttribute("badan", kueri.badan(t).stream()
            .map(b -> java.util.Map.entry(b, kueri.anggota(b.id(), t))).toList());
        model.addAttribute("penugasan", kueri.penugasan(t));
        return "organisasi/struktur";
    }

    /** The positions that report to nobody on the date, or to a position no longer in effect then. */
    private List<Bagan> bagan(LocalDate t) {
        List<KueriOrganisasi.Jabatan> semua = kueri.jabatan(t);
        Set<UUID> ada = semua.stream().map(KueriOrganisasi.Jabatan::jabatanId).collect(Collectors.toSet());
        Map<UUID, List<KueriOrganisasi.Jabatan>> bawahan = new HashMap<>();
        List<KueriOrganisasi.Jabatan> puncak = new ArrayList<>();
        for (KueriOrganisasi.Jabatan j : semua) {
            kueri.atasanPada(j.jabatanId(), t).filter(ada::contains)
                .ifPresentOrElse(a -> bawahan.computeIfAbsent(a, k -> new ArrayList<>()).add(j), () -> puncak.add(j));
        }
        return puncak.stream().map(j -> bagan(j, bawahan, t)).toList();
    }

    private Bagan bagan(KueriOrganisasi.Jabatan j, Map<UUID, List<KueriOrganisasi.Jabatan>> bawahan, LocalDate t) {
        List<KueriOrganisasi.Pemegang> pemegang = kueri.pemegangPada(j.jabatanId(), t);
        return new Bagan(j, pemegang, pemegang.stream().anyMatch(p -> p.status().equals("plh")),
            bawahan.getOrDefault(j.jabatanId(), List.of()).stream().map(b -> bagan(b, bawahan, t)).toList());
    }

    private Simpul simpul(KueriOrganisasi.UnitStruktur u, List<KueriOrganisasi.UnitStruktur> semua,
                          Map<UUID, List<KueriOrganisasi.Jabatan>> jabatanPerUnit, LocalDate t) {
        List<JabatanSimpul> jabatan = new ArrayList<>();
        for (KueriOrganisasi.Jabatan j : jabatanPerUnit.getOrDefault(u.unitId(), List.of())) {
            String atasan = kueri.atasanPada(j.jabatanId(), t).map(a -> nama(a, t)).orElse(null);
            List<KueriOrganisasi.Pemegang> pemegang = kueri.pemegangPada(j.jabatanId(), t);
            boolean berhalangan = pemegang.stream().anyMatch(p -> p.status().equals("plh"));
            jabatan.add(new JabatanSimpul(j, atasan, pemegang, berhalangan));
        }
        List<Simpul> anak = semua.stream().filter(a -> u.unitId().equals(a.indukId()))
            .map(a -> simpul(a, semua, jabatanPerUnit, t)).toList();
        return new Simpul(u, jabatan, anak);
    }

    @GetMapping("/unit/{id}")
    @Tindakan(value = "koreksi", bila = "bolehKoreksi")
    String unit(@PathVariable UUID id,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        if (tanggal == null) {
            return "redirect:/organisasi/unit/" + id + "?tanggal=" + LocalDate.now(jam);
        }
        List<KueriOrganisasi.RiwayatUnit> riwayat = kueri.riwayatUnit(id);
        if (riwayat.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "unit " + id + " tidak ada");
        }
        model.addAttribute("id", id);
        model.addAttribute("tanggal", tanggal);
        String nama = kueri.namaUnitPada(id, tanggal).map(KueriOrganisasi.Nama::nama).orElse(null);
        model.addAttribute("nama", nama);
        model.addAttribute("bolehKoreksi", nama != null && pengguna.boleh(Izin.KOREKSI_ORGANISASI));
        model.addAttribute("namaTerakhir", riwayat.stream().filter(r -> r.apa().equals("nama")).reduce((a, b) -> b)
            .orElseThrow().nilai());
        model.addAttribute("riwayat", riwayat);
        model.addAttribute("pendahulu", kueri.pendahulu(id).stream().map(p -> nama(p, tanggal)).toList());
        model.addAttribute("penerus", kueri.penerus(id).stream().map(p -> nama(p, tanggal)).toList());
        return "organisasi/unit";
    }

    /** Corrects the name valid on the date, on every date that name covers (ORG-27). */
    @PostMapping("/unit/{id}/koreksi-nama")
    String koreksiNama(@PathVariable UUID id,
                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                       @RequestParam String nama, @RequestParam String alasan, RedirectAttributes redirect) {
        UUID baris = kueri.barisNamaUnit(id, tanggal)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "unit tidak bernama pada " + tanggal));
        try {
            koreksi.koreksi("unit_nama", baris, "nama", nama, alasan);
            redirect.addFlashAttribute("pesan", "Nama dikoreksi menjadi " + nama + ".");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, tanggal));
        }
        return "redirect:/organisasi/unit/" + id + "?tanggal=" + tanggal;
    }

    /**
     * A person's record. Mobile phone, NIP and NIDN are shown to the person and to the
     * administrator of organization data only (ACC-14); the administrator's view of someone
     * else's record is recorded in the audit trail (ACC-24).
     */
    @GetMapping("/orang/{id}")
    @Tindakan(value = "koreksi", bila = "bolehKoreksi")
    String orang(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriOrganisasi.Orang orang = kueri.orang(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "orang " + id + " tidak ada"));
        boolean admin = pengguna.boleh(Izin.LIHAT_DATA_PRIBADI);
        boolean diriSendiri = pengguna.adalah(id);
        if (admin && !diriSendiri) {
            jejak.catat("lihat_data_pribadi", Peran.ADMIN_ORGANISASI, "orang", id, "Melihat data pribadi " + orang.nama());
        }
        model.addAttribute("orang", orang);
        model.addAttribute("dataPribadi", admin || diriSendiri);
        model.addAttribute("bolehKoreksi", pengguna.boleh(Izin.KOREKSI_ORGANISASI));
        model.addAttribute("riwayat", kueri.riwayatOrang(id));
        return "organisasi/orang";
    }

    @PostMapping("/orang/{id}/koreksi")
    String koreksiOrang(@PathVariable UUID id, @RequestParam String kolom, @RequestParam String nilai,
                        @RequestParam String alasan, RedirectAttributes redirect) {
        try {
            koreksi.koreksi("orang", id, kolom, nilai, alasan);
            redirect.addFlashAttribute("pesan", "Data dikoreksi.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/organisasi/orang/" + id;
    }

    @PostMapping("/orang/{id}/hapus")
    String hapusOrang(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            koreksi.hapusOrang(id);
            redirect.addFlashAttribute("pesan", "Orang dihapus.");
            return "redirect:/organisasi/orang";
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
            return "redirect:/organisasi/orang/" + id;
        }
    }

    @GetMapping("/orang")
    String daftarOrang(@RequestParam(required = false) String teks, @RequestParam(required = false) String jenis,
                       @RequestParam(required = false) Integer hal, Model model) {
        model.addAttribute("daftar", kueri.cariOrang(teks, jenis, hal));
        return "organisasi/daftar-orang";
    }

    @GetMapping("/fakta-tanpa-sk")
    String faktaTanpaSk(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                        @RequestParam(defaultValue = "false") boolean impor,
                        @RequestParam(required = false) String fakta, @RequestParam(required = false) Integer hal, Model model) {
        if (tanggal == null) {
            return "redirect:/organisasi/fakta-tanpa-sk?tanggal=" + LocalDate.now(jam);
        }
        model.addAttribute("tanggal", tanggal);
        model.addAttribute("impor", impor);
        model.addAttribute("daftar", kueri.faktaTanpaSk(tanggal, impor, fakta, hal));
        return "organisasi/fakta-tanpa-sk";
    }

    private String nama(UUID id, LocalDate t) {
        return kueri.namaPada(id, t).orElse(id.toString());
    }
}
