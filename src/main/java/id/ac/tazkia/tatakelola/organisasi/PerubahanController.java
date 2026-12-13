package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.TanggalBerpresisi;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Change sets (ORG-21 to ORG-25): list, draft, items, preview, enact, withdraw. The preview runs
 * on every view of a draft, so a refusal shows as soon as the item that causes it is added.
 * Approval steps replace the enact button after the Access module.
 */
@Controller
@RequestMapping("/perubahan")
class PerubahanController {

    record FormPerubahan(
        @NotBlank(message = "wajib diisi") String judul,
        @NotNull(message = "wajib diisi") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggalBerlaku,
        @NotBlank(message = "wajib diisi") String presisiTanggal,
        @NotBlank(message = "wajib diisi") String jenisDasar,
        @NotBlank(message = "wajib diisi") String keteranganDasar,
        @NotBlank(message = "wajib diisi") String rute) {

        static FormPerubahan kosong() {
            return new FormPerubahan(null, null, null, null, null, null);
        }
    }

    /** A unit whose existence, name or parent differs between the day before and the effective date. */
    record Selisih(String sebelum, String sesudah) {}

    /** What dropdowns offer: things in effect the day before, plus those the draft creates. */
    record Pilihan(List<Opsi> unit, List<Opsi> jabatan, List<Opsi> orang, List<Opsi> badan) {}

    record Opsi(UUID id, String label) {}

    private final LayananPerubahan layanan;
    private final LayananPersetujuan persetujuan;
    private final KueriOrganisasi kueri;
    private final UraianItem uraian;
    private final PenjelasPenolakan penjelas;
    private final JenisUnitRepository jenisUnit;
    private final JsonMapper json;
    private final org.springframework.beans.factory.ObjectProvider<DampakPerubahan> dampak;

    PerubahanController(LayananPerubahan layanan, LayananPersetujuan persetujuan, KueriOrganisasi kueri,
                        UraianItem uraian, PenjelasPenolakan penjelas, JenisUnitRepository jenisUnit, JsonMapper json,
                        org.springframework.beans.factory.ObjectProvider<DampakPerubahan> dampak) {
        this.dampak = dampak;
        this.layanan = layanan;
        this.persetujuan = persetujuan;
        this.kueri = kueri;
        this.uraian = uraian;
        this.penjelas = penjelas;
        this.jenisUnit = jenisUnit;
        this.json = json;
    }

    @GetMapping
    String daftar(@RequestParam(required = false) String teks, @RequestParam(required = false) String status,
                  @RequestParam(required = false) String dasar, @RequestParam(required = false) Integer hal, Model model) {
        model.addAttribute("daftar", layanan.cari(teks, status, dasar, hal));
        return "perubahan/daftar";
    }

    @GetMapping("/baru")
    String formBaru(Model model) {
        model.addAttribute("form", FormPerubahan.kosong());
        return "perubahan/form";
    }

    @PostMapping
    String buat(@Valid @ModelAttribute("form") FormPerubahan form, BindingResult hasil, Model model,
                RedirectAttributes redirect) {
        if (hasil.hasErrors()) {
            return "perubahan/form";
        }
        try {
            UUID id = layanan.buatDraf(new Perubahan(null, form.judul(), form.tanggalBerlaku(), form.presisiTanggal(),
                form.jenisDasar(), form.keteranganDasar(), form.rute()));
            redirect.addFlashAttribute("pesan", "Perubahan dibuat sebagai draf. Tambahkan butirnya.");
            return "redirect:/perubahan/" + id;
        } catch (PerubahanDitolak e) {
            model.addAttribute("galat", penjelas.jelaskan(e, form.tanggalBerlaku()));
            return "perubahan/form";
        }
    }

    @GetMapping("/{id}")
    @Tindakan(value = "butir", bila = "bolehUbah")
    @Tindakan(value = "setujui", bila = "pemutus")
    @Tindakan(value = "kembalikan", bila = "pemutus")
    @Tindakan(value = "tolak", bila = "pemutus")
    String rincian(@PathVariable UUID id, @RequestParam(required = false) String bagian,
                   @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        Perubahan p = baca(id);
        boolean admin = pengguna.boleh(Izin.KELOLA_PERUBAHAN);
        if (!admin && !persetujuan.terlibat(id, pengguna)) {
            throw new AccessDeniedException("tidak terlibat dalam perubahan " + id);
        }
        String status = layanan.status(id);
        boolean draf = status.equals("draf");
        boolean lewatPersetujuan = p.rute().equals("persetujuan");
        String tab = bagian == null ? "butir" : bagian;
        if (!tab.equals("butir") && !(tab.equals("pratinjau") && draf) && !(tab.equals("persetujuan") && lewatPersetujuan)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "bagian " + bagian);
        }
        LayananPersetujuan.Tugas tugas = persetujuan.tugas(pengguna).stream().filter(t -> t.perubahanId().equals(id))
            .findFirst().orElse(null);
        List<ItemPerubahan> item = layanan.item(id);
        boolean berute = false;
        model.addAttribute("bagian", tab);
        model.addAttribute("admin", admin);
        model.addAttribute("bolehUbah", admin && draf);
        model.addAttribute("bolehTarikPengajuan", admin && persetujuan.bolehTarik(id, pengguna));
        model.addAttribute("langkah", persetujuan.langkah(id));
        model.addAttribute("tugas", tugas);
        model.addAttribute("pemutus", tugas != null);
        model.addAttribute("perluRujukan", tugas != null && (tugas.atasNama() || tugas.peran().equals("pertimbangan")));
        if (draf && lewatPersetujuan) {
            try {
                model.addAttribute("rute", persetujuan.ruteHariIni(id));
                berute = true;
            } catch (PerubahanDitolak e) {
                model.addAttribute("ruteDitolak", penjelas.jelaskan(e, p.tanggalBerlaku()));
            }
        }
        model.addAttribute("p", p);
        model.addAttribute("id", id);
        model.addAttribute("status", status);
        model.addAttribute("uraian", uraian.uraikan(p, item));
        model.addAttribute("urutan", layanan.urutanItem(id));
        if (!status.equals("diberlakukan")) {
            model.addAttribute("dampak", dampak.stream().flatMap(x -> x.dampak(item).stream()).toList());
        }
        model.addAttribute("kelompokItem", FormulirItem.SEMUA.values().stream()
            .collect(Collectors.groupingBy(FormulirItem.Jenis::kelompok, LinkedHashMap::new, Collectors.toList())).entrySet());
        if (draf) {
            LayananPerubahan.Pratinjau pratinjau = layanan.pratinjau(id);
            boolean siap = admin && pratinjau.diterima() && !item.isEmpty();
            model.addAttribute("bolehAjukan", siap && berute);
            model.addAttribute("bolehBerlakukan", siap && !lewatPersetujuan);
            model.addAttribute("diterima", pratinjau.diterima());
            if (pratinjau.diterima()) {
                model.addAttribute("selisih", selisih(pratinjau, p.tanggalBerlaku()));
            } else {
                model.addAttribute("penolakan", penjelas.jelaskan(pratinjau.ditolak(), p.tanggalBerlaku()));
            }
        }
        return "perubahan/rincian";
    }

    private List<Selisih> selisih(LayananPerubahan.Pratinjau p, LocalDate d) {
        Map<UUID, KueriOrganisasi.UnitStruktur> a = new LinkedHashMap<>();
        p.sebelum().forEach(u -> a.put(u.unitId(), u));
        Map<UUID, KueriOrganisasi.UnitStruktur> b = new LinkedHashMap<>();
        p.sesudah().forEach(u -> b.put(u.unitId(), u));
        Map<UUID, String> namaSebelum = new LinkedHashMap<>();
        p.sebelum().forEach(u -> namaSebelum.put(u.unitId(), u.nama()));
        Map<UUID, String> namaSesudah = new LinkedHashMap<>();
        p.sesudah().forEach(u -> namaSesudah.put(u.unitId(), u.nama()));
        return p.berbeda().stream()
            .map(id -> new Selisih(tampil(a.get(id), namaSebelum), tampil(b.get(id), namaSesudah)))
            .toList();
    }

    private static String tampil(KueriOrganisasi.UnitStruktur u, Map<UUID, String> nama) {
        if (u == null) {
            return "Tidak ada";
        }
        return "%s [%s]%s".formatted(u.nama(), u.kode(), u.indukId() == null ? "" : ", di bawah " + nama.get(u.indukId()));
    }

    @GetMapping("/{id}/item/baru")
    String formItem(@PathVariable UUID id, @RequestParam String jenis, Model model) {
        Perubahan p = baca(id);
        if (!layanan.status(id).equals("draf")) {
            throw new AccessDeniedException("perubahan " + id + " bukan draf");
        }
        model.addAttribute("p", p);
        model.addAttribute("id", id);
        model.addAttribute("jenis", jenisAda(jenis));
        model.addAttribute("isian", Map.of());
        model.addAttribute("galatMedan", Map.of());
        pilihan(id, p, model);
        return "perubahan/form-item";
    }

    @PostMapping("/{id}/item")
    String tambahItem(@PathVariable UUID id, @RequestParam MultiValueMap<String, String> isian, Model model,
                      RedirectAttributes redirect) {
        Perubahan p = baca(id);
        FormulirItem.Jenis jenis = jenisAda(isian.getFirst("jenis"));
        Map<String, String> galat = FormulirItem.periksa(jenis, isian);
        String galatUmum = null;
        if (galat.isEmpty()) {
            try {
                layanan.tambahItem(id, FormulirItem.ikat(jenis, isian, json));
                redirect.addFlashAttribute("pesan", "Butir ditambahkan: " + jenis.judul() + ".");
                return "redirect:/perubahan/" + id;
            } catch (JacksonException e) {
                galatUmum = "Isian tidak sesuai: " + e.getOriginalMessage();
            } catch (PerubahanDitolak e) {
                galatUmum = penjelas.jelaskan(e, p.tanggalBerlaku());
            }
        }
        model.addAttribute("p", p);
        model.addAttribute("id", id);
        model.addAttribute("jenis", jenis);
        model.addAttribute("isian", isian);
        model.addAttribute("galatMedan", galat);
        model.addAttribute("galat", galatUmum);
        pilihan(id, p, model);
        return "perubahan/form-item";
    }

    @PostMapping("/{id}/item/{urutan}/hapus")
    String hapusItem(@PathVariable UUID id, @PathVariable int urutan, RedirectAttributes redirect) {
        Perubahan p = baca(id);
        try {
            layanan.hapusItem(id, urutan);
            redirect.addFlashAttribute("pesan", "Butir dihapus.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, p.tanggalBerlaku()));
        }
        return "redirect:/perubahan/" + id;
    }

    @PostMapping("/{id}/berlakukan")
    String berlakukan(@PathVariable UUID id, RedirectAttributes redirect) {
        Perubahan p = baca(id);
        try {
            layanan.berlakukan(id);
            redirect.addFlashAttribute("pesan", "Perubahan diberlakukan mulai "
                + TanggalBerpresisi.format(p.tanggalBerlaku(), p.presisiTanggal()) + ".");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, p.tanggalBerlaku()));
        }
        return "redirect:/perubahan/" + id;
    }

    @PostMapping("/{id}/ajukan")
    String ajukan(@PathVariable UUID id, RedirectAttributes redirect) {
        Perubahan p = baca(id);
        try {
            persetujuan.ajukan(id);
            redirect.addFlashAttribute("pesan", "Perubahan diajukan untuk persetujuan.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, p.tanggalBerlaku()));
        }
        return "redirect:/perubahan/" + id + "?bagian=persetujuan";
    }

    record FormLangkah(String keputusan, String catatan, String rujukan) {}

    @PostMapping("/{id}/langkah")
    String langkah(@PathVariable UUID id, FormLangkah form, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                   RedirectAttributes redirect) {
        Perubahan p = baca(id);
        try {
            persetujuan.putuskan(id, form.keputusan(), form.catatan(), form.rujukan(), pengguna);
            redirect.addFlashAttribute("pesan", switch (form.keputusan()) {
                case "setuju" -> "Langkah disetujui.";
                case "kembalikan" -> "Perubahan dikembalikan ke draf.";
                default -> "Perubahan ditolak.";
            });
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, p.tanggalBerlaku()));
        }
        return "redirect:/perubahan/" + id + "?bagian=persetujuan";
    }

    @PostMapping("/{id}/tarik-pengajuan")
    String tarikPengajuan(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                          RedirectAttributes redirect) {
        Perubahan p = baca(id);
        try {
            persetujuan.tarik(id, pengguna);
            redirect.addFlashAttribute("pesan", "Pengajuan ditarik.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, p.tanggalBerlaku()));
        }
        return "redirect:/perubahan/" + id;
    }

    @PostMapping("/{id}/tarik")
    String tarik(@PathVariable UUID id, RedirectAttributes redirect) {
        Perubahan p = baca(id);
        try {
            layanan.tarik(id);
            redirect.addFlashAttribute("pesan", "Draf ditarik.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, p.tanggalBerlaku()));
        }
        return "redirect:/perubahan/" + id;
    }

    /**
     * Dropdown options: units, positions and persons in effect the day before the effective date,
     * plus those in effect on it once the draft is applied. When the draft is refused the second
     * part cannot be computed, and the page says so.
     */
    private void pilihan(UUID id, Perubahan p, Model model) {
        LocalDate d = p.tanggalBerlaku();
        LayananPerubahan.Simulasi<Pilihan> sesudah = layanan.simulasikan(id, x -> pilihanPada(d));
        Pilihan sebelum = pilihanPada(d.minusDays(1));
        Pilihan gabung = sesudah.diterima()
            ? new Pilihan(gabung(sebelum.unit(), sesudah.hasil().unit()), gabung(sebelum.jabatan(), sesudah.hasil().jabatan()),
                gabung(sebelum.orang(), sesudah.hasil().orang()), gabung(sebelum.badan(), sesudah.hasil().badan()))
            : sebelum;
        model.addAttribute("pilihan", gabung);
        model.addAttribute("drafDitolak", !sesudah.diterima());
        model.addAttribute("jenisUnit", jenisUnit.findAllByOrderByKode());
        model.addAttribute("jenisItem", FormulirItem.SEMUA.values());
        model.addAttribute("daftarFungsi", kueri.fungsi());
    }

    private Pilihan pilihanPada(LocalDate t) {
        return new Pilihan(
            kueri.struktur(t).stream().map(u -> new Opsi(u.unitId(), u.nama() + " [" + u.kode() + "]")).toList(),
            kueri.jabatan(t).stream().map(j -> new Opsi(j.jabatanId(), j.nama())).toList(),
            kueri.orang().stream().map(o -> new Opsi(o.id(), o.nama())).toList(),
            kueri.badan(t).stream().map(b -> new Opsi(b.id(), b.nama() + " [" + b.kode() + "]")).toList());
    }

    private static List<Opsi> gabung(List<Opsi> a, List<Opsi> b) {
        Map<UUID, Opsi> m = new LinkedHashMap<>();
        Stream.concat(a.stream(), b.stream()).forEach(o -> m.putIfAbsent(o.id(), o));
        List<Opsi> hasil = new ArrayList<>(m.values());
        hasil.sort((x, y) -> x.label().compareToIgnoreCase(y.label()));
        return hasil;
    }

    private Perubahan baca(UUID id) {
        try {
            return layanan.baca(id);
        } catch (LayananPerubahan.PerubahanTidakAda e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
        }
    }

    private static FormulirItem.Jenis jenisAda(String kode) {
        return FormulirItem.jenis(Objects.requireNonNullElse(kode, ""))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "jenis butir tidak dikenal: " + kode));
    }
}
