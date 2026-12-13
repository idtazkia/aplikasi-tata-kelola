package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.akreditasi.KeadaanBukti;
import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.prodi.KueriProdi;
import id.ac.tazkia.tatakelola.register.KueriRegister;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Pages of reference data and of the requests for it (design section 7). Every employee reads what
 * is published; a draft answers 404 to anyone who does not work on it.
 */
@Controller
class DataRujukanController {

    /** Empty lines offered below the existing ones; more appear after saving. */
    private static final int BARIS_BARU = 5;

    /** One line of the form, with the value of the version before it (RUJ-05). */
    record BarisForm(String label, String nilai, String satuan, String keterangan, String nilaiSebelumnya) {
    }

    record BarisBahan(KueriBahan.Bahan bahan, KueriBahan.Versi terbit, KueriBahan.Versi draf) {
    }

    private final KueriBahan bahan;
    private final KueriProdi prodi;
    private final KueriLembar kueri;
    private final LayananLembar layanan;
    private final LayananPermintaanData permintaan;
    private final AksesLembar akses;
    private final KeadaanBukti keadaan;
    private final KueriKegiatan kegiatan;
    private final KueriOrganisasi organisasi;
    private final KueriRegister register;
    private final PengaturanBahan pengaturan;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;

    DataRujukanController(KueriBahan bahan, KueriProdi prodi, KueriLembar kueri, LayananLembar layanan, LayananPermintaanData permintaan, AksesLembar akses,
                          KeadaanBukti keadaan, KueriKegiatan kegiatan, KueriOrganisasi organisasi, KueriRegister register,
                          PengaturanBahan pengaturan, PenjelasPenolakan penjelas, Clock jam) {
        this.bahan = bahan;
        this.prodi = prodi;
        this.kueri = kueri;
        this.layanan = layanan;
        this.permintaan = permintaan;
        this.akses = akses;
        this.keadaan = keadaan;
        this.kegiatan = kegiatan;
        this.organisasi = organisasi;
        this.register = register;
        this.pengaturan = pengaturan;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    // --- Reading

    @GetMapping("/data-rujukan")
    String daftar(@RequestParam(required = false) String cari, @RequestParam(required = false) UUID unit,
                  @RequestParam(required = false) Integer hal, Model model) {
        model.addAttribute("cari", cari);
        model.addAttribute("unit", unit);
        model.addAttribute("daftarUnit", kueri.unitTerbit());
        model.addAttribute("daftar", kueri.halamanTerbit(cari, unit, hal));
        return "bahan/data-daftar";
    }

    enum BagianUnit { diminta, topik }

    /** The units the person fills data for, with their topics. */
    @GetMapping("/data-rujukan/unit")
    @Tindakan(value = "tambah-topik", bila = "mengisi")
    String unit(@RequestParam(required = false) BagianUnit bagian, @RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        List<KueriKegiatan.PilihanId> unit = kegiatan.unitBolehCatat(pengguna.akunId());
        Map<KueriLembar.Topik, KueriLembar.Lembar> topik = new LinkedHashMap<>();
        unit.forEach(u -> topik.putAll(kueri.topikUnit(u.id())));
        model.addAttribute("daftarUnit", unit);
        model.addAttribute("mengisi", !unit.isEmpty());
        List<KueriLembar.Permintaan> diminta = kueri.permintaanTerbuka().stream()
            .filter(r -> topik.keySet().stream().anyMatch(p -> p.id().equals(r.topikId()))).toList();
        // What is asked for comes first, as long as there is any.
        model.addAttribute("bagian", bagian != null ? bagian : diminta.isEmpty() ? BagianUnit.topik : BagianUnit.diminta);
        model.addAttribute("topik", Halaman.dari(List.copyOf(topik.entrySet()), hal));
        model.addAttribute("diminta", Halaman.dari(diminta, hal));
        return "bahan/data-unit";
    }

    @GetMapping("/data-rujukan/topik/{id}")
    @Tindakan(value = "versi", bila = "menyusun")
    String topik(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriLembar.Topik p = ada(() -> kueri.topik(id));
        boolean pengisi = mengisi(pengguna, p.unitId());
        boolean terlibat = pengisi || akses.pengelola(pengguna.akunId());
        List<KueriLembar.Lembar> versi = kueri.versi(id);
        model.addAttribute("p", p);
        model.addAttribute("versi", versi.stream().filter(l -> terlibat || l.pernahTerbit()).toList());
        KueriLembar.Lembar draf = versi.stream().filter(l -> !l.pernahTerbit()).findFirst().orElse(null);
        model.addAttribute("draf", pengisi ? draf : null);
        model.addAttribute("menyusun", pengisi && draf == null);
        model.addAttribute("pernah", !versi.isEmpty());
        model.addAttribute("diminta", terlibat ? kueri.permintaanTopik(id) : List.of());
        model.addAttribute("hariIni", LocalDate.now(jam));
        return "bahan/data-topik";
    }

    @GetMapping("/data-rujukan/lembar/{id}")
    @Tindakan(value = "memo", bila = "bermemo")
    @Tindakan(value = "terbitkan", bila = "menerbitkan")
    String lembar(@PathVariable UUID id, @RequestParam(required = false) String aksi, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriLembar.Lembar l = terbaca(id, pengguna);
        boolean pengisi = mengisi(pengguna, l.unitId());
        model.addAttribute("l", l);
        model.addAttribute("baris", kueri.baris(id));
        // Published after this one; the reader of an old version is sent to it.
        model.addAttribute("lebihBaru", !l.pernahTerbit() ? null : kueri.versi(l.topikId()).stream()
            .filter(x -> x.pernahTerbit() && x.nomor() > l.nomor()).findFirst().orElse(null));
        model.addAttribute("pemakai", pengisi || akses.pengelola(pengguna.akunId()) ? kueri.pemakai(id) : List.of());
        model.addAttribute("sumberTerbaca", l.sumber() != null && keadaan.bolehBaca(l.sumber(), pengguna.akunId()));
        model.addAttribute("pengisi", pengisi);
        // Both ways of publishing need lines, each with its value.
        List<KueriLembar.Baris> isi = kueri.baris(id);
        boolean lengkap = l.draf() && !isi.isEmpty() && isi.stream().noneMatch(b -> b.nilai() == null);
        model.addAttribute("lengkap", lengkap);
        model.addAttribute("bermemo", lengkap && pengisi);
        model.addAttribute("menerbitkan", lengkap && pengguna.boleh(Izin.ISI_DATA_RUJUKAN) && akses.kepala(pengguna.akunId(), l.unitId()));
        if ("terbitkan".equals(aksi)) {
            model.addAttribute("sumber", kueri.sumber(l.unitId(), pengguna.akunId()));
        }
        if (l.draf() && pengisi) {
            KueriKegiatan.Naskah n = l.naskahId() == null ? null : kegiatan.naskah(l.naskahId());
            model.addAttribute("memo", n);
            model.addAttribute("daftarKegiatan", kueri.kegiatanMemo(l.unitId(), pengaturan.jenisKegiatan()));
            model.addAttribute("daftarKlas", register.klasifikasi());
        }
        return "bahan/data-lembar";
    }

    @GetMapping("/data-rujukan/lembar/{id}/ubah")
    String formUbah(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriLembar.Lembar l = terbaca(id, pengguna);
        if (!l.draf() || !mengisi(pengguna, l.unitId())) {
            return "redirect:/data-rujukan/lembar/" + id;
        }
        tampilkan(model, l, l.perTanggal(), kueri.baris(id));
        return "bahan/data-ubah";
    }

    // --- Writing

    @PostMapping("/data-rujukan/topik")
    String tambahTopik(@RequestParam(required = false) UUID unitId, @RequestParam(required = false) String nama, RedirectAttributes redirect) {
        try {
            UUID id = layanan.tambahTopik(unitId, nama);
            redirect.addFlashAttribute("pesan", "Topik ditambahkan.");
            return "redirect:/data-rujukan/topik/" + id;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/data-rujukan/unit";
        }
    }

    @PostMapping("/data-rujukan/topik/{id}/versi")
    String mulaiVersi(@PathVariable UUID id,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate perTanggal,
                      RedirectAttributes redirect) {
        try {
            return "redirect:/data-rujukan/lembar/" + layanan.mulaiVersi(id, perTanggal) + "/ubah";
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/data-rujukan/topik/" + id;
        }
    }

    /** The fields of a line are repeated parameters in the same order; read raw, since binding a list splits at commas. */
    @PostMapping("/data-rujukan/lembar/{id}/ubah")
    String ubah(@PathVariable UUID id, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate perTanggal,
                @RequestParam MultiValueMap<String, String> isian, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model,
                RedirectAttributes redirect) {
        List<KueriLembar.Baris> baris = baris(isian);
        try {
            layanan.simpan(id, perTanggal, baris);
            redirect.addFlashAttribute("pesan", "Data disimpan.");
            return "redirect:/data-rujukan/lembar/" + id;
        } catch (PerubahanDitolak e) {
            // What was typed stays on the page.
            KueriLembar.Lembar l = terbaca(id, pengguna);
            model.addAttribute("galat", jelaskan(e));
            tampilkan(model, l, perTanggal, baris);
            return "bahan/data-ubah";
        }
    }

    @PostMapping("/data-rujukan/lembar/{id}/memo")
    String memo(@PathVariable UUID id, @RequestParam(required = false) UUID kegiatanId, @RequestParam(required = false) String tempat,
                @RequestParam(required = false) String klas, RedirectAttributes redirect) {
        try {
            UUID n = layanan.buatMemo(id, new LayananLembar.Memo(kegiatanId, tempat, klas));
            redirect.addFlashAttribute("pesan", "Memo disusun. Periksa pratinjaunya, lalu ajukan untuk ditandatangani.");
            return "redirect:/kegiatan/naskah/" + n;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/data-rujukan/lembar/" + id;
        }
    }

    @PostMapping("/data-rujukan/lembar/{id}/terbitkan")
    String terbitkan(@PathVariable UUID id, @RequestParam(required = false) String rujukan, RedirectAttributes redirect) {
        return aksi("/data-rujukan/lembar/" + id, redirect, "Data diterbitkan.", () -> layanan.terbitkan(id, rujukan));
    }

    // --- Requests for one occasion (quality assurance)

    enum BagianKeperluan { permintaan, wawancara }

    @GetMapping("/bahan/keperluan/{jenis}/{id}")
    @Tindakan(value = "minta", bila = "pengelola")
    @Tindakan(value = "susun", bila = "pengelola")
    @Tindakan(value = "jawab", bila = "menjawab")
    @Tindakan(value = "batal", bila = "membatalkan")
    String keperluan(@PathVariable String jenis, @PathVariable UUID id, @RequestParam(required = false) BagianKeperluan bagian,
                     @RequestParam(required = false) UUID permintaan, @RequestParam(required = false) Integer hal,
                     @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        String k = keperluan(jenis, id);
        List<KueriLembar.Permintaan> semua = kueri.permintaanKeperluan(k);
        Map<UUID, List<KueriLembar.Lembar>> pilihan = new LinkedHashMap<>();
        for (KueriLembar.Permintaan r : semua) {
            pilihan.put(r.id(), kueri.versi(r.topikId()).stream()
                .filter(l -> l.status().equals("terbit") && !l.id().equals(r.lembarId())).toList());
        }
        model.addAttribute("judul", ada(() -> this.permintaan.judul(k)));
        model.addAttribute("jenis", jenis);
        model.addAttribute("id", id);
        model.addAttribute("tautan", Rujukan.halaman(k));
        model.addAttribute("bagian", bagian == null ? BagianKeperluan.permintaan : bagian);
        model.addAttribute("permintaan", Halaman.dari(semua, hal));
        model.addAttribute("pengelola", akses.pengelola(pengguna.akunId()));
        KueriLembar.Permintaan terpilih = semua.stream().filter(r -> r.id().equals(permintaan) && r.alasanBatal() == null)
            .findFirst().orElse(null);
        model.addAttribute("r", terpilih);
        model.addAttribute("membatalkan", terpilih != null);
        model.addAttribute("menjawab", terpilih != null && !pilihan.get(terpilih.id()).isEmpty());
        model.addAttribute("pilihan", pilihan);
        model.addAttribute("bahan", bahan.keperluan(k).stream().map(b -> new BarisBahan(b, bahan.terbit(b.id()).orElse(null),
            bahan.draf(b.id()).orElse(null))).toList());
        model.addAttribute("daftarProgram", prodi.daftar(LocalDate.now(jam)));
        model.addAttribute("daftarUnit", organisasi.struktur(LocalDate.now(jam)));
        model.addAttribute("daftarTopik", kueri.namaTopik());
        return "bahan/keperluan";
    }

    @PostMapping("/bahan/keperluan/{jenis}/{id}/permintaan")
    String minta(@PathVariable String jenis, @PathVariable UUID id, @RequestParam(required = false) UUID unitId,
                 @RequestParam(required = false) String topik,
                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tenggat, RedirectAttributes redirect) {
        String k = keperluan(jenis, id);
        return aksi("/bahan/keperluan/" + jenis + "/" + id, redirect, "Data diminta.",
            () -> permintaan.minta(k, unitId, topik, tenggat));
    }

    @PostMapping("/bahan/permintaan/{id}/jawab")
    String jawab(@PathVariable UUID id, @RequestParam UUID lembarId, RedirectAttributes redirect) {
        return aksi(keKeperluan(id), redirect, "Versi data dipilih.", () -> permintaan.jawab(id, lembarId));
    }

    @PostMapping("/bahan/permintaan/{id}/batal")
    String batal(@PathVariable UUID id, @RequestParam(required = false) String alasan, RedirectAttributes redirect) {
        return aksi(keKeperluan(id), redirect, "Permintaan dibatalkan.", () -> permintaan.batalkan(id, alasan));
    }

    // --- Helpers

    /** The permission opens the pages, the unit's rule what is in them. */
    private boolean mengisi(Pengguna pengguna, UUID unit) {
        return pengguna.boleh(Izin.ISI_DATA_RUJUKAN) && akses.mengisi(pengguna.akunId(), unit);
    }

    private void tampilkan(Model model, KueriLembar.Lembar l, LocalDate perTanggal, List<KueriLembar.Baris> baris) {
        KueriLembar.Lembar lama = kueri.sebelumnya(l).orElse(null);
        Map<String, String> nilai = new LinkedHashMap<>();
        if (lama != null) {
            kueri.baris(lama.id()).forEach(b -> nilai.put(b.label(), b.nilai() + (b.satuan() == null ? "" : " " + b.satuan())));
        }
        List<BarisForm> form = new ArrayList<>();
        baris.forEach(b -> form.add(new BarisForm(b.label(), b.nilai(), b.satuan(), b.keterangan(), nilai.get(b.label()))));
        for (int i = 0; i < BARIS_BARU; i++) {
            form.add(new BarisForm(null, null, null, null, null));
        }
        model.addAttribute("l", l);
        model.addAttribute("perTanggal", perTanggal);
        model.addAttribute("sebelumnya", lama);
        model.addAttribute("baris", form);
    }

    /** Lines with nothing in them are left out. */
    private static List<KueriLembar.Baris> baris(MultiValueMap<String, String> isian) {
        List<String> label = kolom(isian, "label");
        List<String> nilai = kolom(isian, "nilai");
        List<String> satuan = kolom(isian, "satuan");
        List<String> keterangan = kolom(isian, "keterangan");
        if (nilai.size() != label.size() || satuan.size() != label.size() || keterangan.size() != label.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        List<KueriLembar.Baris> hasil = new ArrayList<>();
        for (int i = 0; i < label.size(); i++) {
            if (!(label.get(i) + nilai.get(i) + satuan.get(i) + keterangan.get(i)).isBlank()) {
                hasil.add(new KueriLembar.Baris(label.get(i), nilai.get(i), satuan.get(i), keterangan.get(i)));
            }
        }
        return hasil;
    }

    private static List<String> kolom(MultiValueMap<String, String> isian, String nama) {
        List<String> k = isian.get(nama);
        return k == null ? List.of() : k;
    }

    private KueriLembar.Lembar terbaca(UUID id, Pengguna pengguna) {
        KueriLembar.Lembar l = ada(() -> kueri.lembar(id));
        if (!akses.boleh(pengguna.akunId(), new Rujukan.Bagian("lembar", id))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return l;
    }

    private static String keperluan(String jenis, UUID id) {
        if (!LayananPermintaanData.KEPERLUAN.contains(jenis)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return Rujukan.dari(jenis, id);
    }

    private String keKeperluan(UUID id) {
        return "/bahan/keperluan/" + ada(() -> kueri.permintaan(id)).keperluan().replace(':', '/');
    }

    private static <T> T ada(Supplier<T> cari) {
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
