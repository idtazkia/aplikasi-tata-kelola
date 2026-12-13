package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.naskah.KlienTawqi;
import id.ac.tazkia.tatakelola.naskah.LayananPemegang;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.KueriRegister;
import id.ac.tazkia.tatakelola.register.LayananAgenda;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Decree pages (design, pages). Listing and reading are for every signed-in person, filtered by
 * the decree's readers; a decree they may not read answers 404 (design section 6). A draft is
 * written by the administrator or a drafter of its unit ({@link #wajibSusun}), a review step is
 * decided by its reviewer (design section 10); everything else that writes is for the
 * administrator of organization data (security configuration).
 */
@Controller
@RequestMapping("/keputusan")
class KeputusanController {

    record FormDraf(String penerbit, String klas, String tentang, String tempat,
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggalBerlaku,
                    // A checkbox: absent when it is not ticked.
                    Boolean sejakDitetapkan,
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate berlakuSampai) {
        LayananKeputusan.Draf draf() {
            return new LayananKeputusan.Draf(penerbit, klas, tentang, tempat, tanggalBerlaku, sejakDitetapkan != null && sejakDitetapkan, berlakuSampai);
        }
    }

    record FormEksternal(String penerbitLuar, String nomor,
                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate diterima,
                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggalBerlaku,
                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate berlakuSampai,
                         String tentang, UUID perubahanId, String pembaca) {
    }

    private static final List<String> JENIS_BAGIAN = List.of("menimbang", "mengingat", "memperhatikan", "tembusan");

    private final LayananKeputusan layanan;
    private final KueriKeputusan kueri;
    private final LayananTelaah telaah;
    private final LayananPemegang pemegang;
    private final ImporKeputusan impor;
    private final KueriRegister register;
    private final KueriOrganisasi organisasi;
    private final LayananPerubahan perubahan;
    private final LayananAgenda agenda;
    private final PenjelasPenolakan penjelas;
    private final Clock jam;
    private final id.ac.tazkia.tatakelola.naskah.LayananPengajuan pengajuan;

    KeputusanController(LayananKeputusan layanan, KueriKeputusan kueri, ImporKeputusan impor, KueriRegister register,
                        KueriOrganisasi organisasi, LayananPerubahan perubahan, LayananAgenda agenda,
                        PenjelasPenolakan penjelas, Clock jam,
                        id.ac.tazkia.tatakelola.naskah.LayananPengajuan pengajuan, LayananPemegang pemegang,
                        LayananTelaah telaah) {
        this.telaah = telaah;
        this.pemegang = pemegang;
        this.pengajuan = pengajuan;
        this.layanan = layanan;
        this.kueri = kueri;
        this.impor = impor;
        this.register = register;
        this.organisasi = organisasi;
        this.perubahan = perubahan;
        this.agenda = agenda;
        this.penjelas = penjelas;
        this.jam = jam;
    }

    // --- Reading

    /** A tab of the list; {@code tindakan} is the administrator's. */
    @GetMapping
    String daftar(@RequestParam(defaultValue = KueriKeputusan.INSTITUSI) String kelompok,
                  @RequestParam(required = false) String cari, @RequestParam(required = false) String penerbit,
                  @RequestParam(required = false) Integer tahun, @RequestParam(required = false) Boolean berlaku,
                  @RequestParam(required = false) Integer hal,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        boolean admin = pengguna.boleh(Izin.KELOLA_KEPUTUSAN_SEMUA);
        List<String> tab = List.of(KueriKeputusan.INSTITUSI, KueriKeputusan.LUAR, KueriKeputusan.PROSES);
        if (!tab.contains(kelompok) && !(admin && kelompok.equals("tindakan"))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("kelompok", kelompok);
        model.addAttribute("admin", admin);
        model.addAttribute("penyusun", admin || !kueri.unitPenyusun(pengguna).isEmpty());
        Map<String, Long> jumlah = new HashMap<>();
        tab.forEach(t -> jumlah.put(t, kueri.jumlah(pengguna, t)));
        if (admin) {
            List<KueriKeputusan.Tindak> tindakan = kueri.perluTindakan();
            jumlah.put("tindakan", (long) tindakan.size());
            if (kelompok.equals("tindakan")) {
                model.addAttribute("tindakan", Halaman.dari(tindakan, hal));
            }
        }
        model.addAttribute("jumlah", jumlah);
        if (tab.contains(kelompok)) {
            KueriKeputusan.Saringan s = new KueriKeputusan.Saringan(cari, penerbit, tahun, Boolean.TRUE.equals(berlaku));
            model.addAttribute("saringan", s);
            model.addAttribute("daftar", kueri.halaman(pengguna, kelompok, s, hal));
            if (!kelompok.equals(KueriKeputusan.PROSES)) {
                model.addAttribute("pilihanPenerbit", kueri.penerbit(pengguna, kelompok));
                model.addAttribute("pilihanTahun", kueri.tahun(pengguna, kelompok));
            }
            if (kelompok.equals(KueriKeputusan.INSTITUSI)) {
                model.addAttribute("namaPenerbit", register.penerbit().stream()
                    .collect(Collectors.toMap(KueriRegister.Kode::kode, KueriRegister.Kode::nama)));
            }
        }
        return "keputusan/daftar";
    }

    /** {@code bagian}: isi, pembaca, or riwayat; the last two are for those who work on the decree. */
    @GetMapping("/{id}")
    @Tindakan(value = "buka", bila = "bolehBuka")
    @Tindakan(value = "pembaca", bila = "bolehPerlebar")
    String detail(@PathVariable UUID id, @RequestParam(defaultValue = "isi") String bagian,
                  @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        wajibBaca(pengguna, id);
        KueriKeputusan.Detail d = kueri.detail(id);
        LayananKeputusan.Baris k = d.k();
        boolean admin = pengguna.boleh(Izin.KELOLA_KEPUTUSAN_SEMUA);
        boolean penyusun = kueri.bolehSusun(pengguna, id);
        List<LayananTelaah.Tugas> giliran = telaah.tugas(pengguna).stream().filter(x -> x.keputusanId().equals(id)).toList();
        boolean pekerja = admin || penyusun || k.disiapkan();
        if (!bagian.equals("isi") && !(pekerja && List.of("pembaca", "riwayat").contains(bagian))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("bagian", bagian);
        model.addAttribute("pekerja", pekerja);
        model.addAttribute("d", d);
        model.addAttribute("admin", admin);
        model.addAttribute("penyusun", penyusun);
        model.addAttribute("giliran", giliran);
        model.addAttribute("tertunda", pengajuan.tertunda("keputusan", id).orElse(null));
        model.addAttribute("gagalKirim", admin && !d.pengajuan().isEmpty() && d.pengajuan().getLast().status().equals("gagal_kirim"));
        model.addAttribute("jenisPertimbangan", List.of("menimbang", "mengingat", "memperhatikan"));
        model.addAttribute("bolehBuka", penyusun && List.of("ditelaah", "disetujui").contains(k.status()));
        boolean perlebar = admin && !k.disiapkan();
        model.addAttribute("bolehPerlebar", perlebar);
        if (perlebar) {
            pilihanPembaca(model);
        }
        return "keputusan/detail";
    }

    @GetMapping("/{id}/berkas")
    ResponseEntity<byte[]> berkas(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        wajibBaca(pengguna, id);
        LayananKeputusan.Baris k = layanan.baris(id);
        if (k.berkasSha256() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return pdf(layanan.berkas(id), k.berkasNama());
    }

    @GetMapping("/{id}/lampiran/{lampiran}")
    ResponseEntity<byte[]> lampiran(@PathVariable UUID id, @PathVariable UUID lampiran,
                                    @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        wajibBaca(pengguna, id);
        try {
            return pdf(layanan.berkasLampiran(id, lampiran), "lampiran.pdf");
        } catch (PerubahanDitolak e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    // --- Drafting

    @GetMapping("/baru")
    String baru(@RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        model.addAttribute("form", new FormDraf(null, null, null, null, null, null, null));
        pilihanBaru(pengguna, model);
        return "keputusan/baru";
    }

    @PostMapping("/baru")
    String buat(@ModelAttribute("form") FormDraf form, @RequestParam(required = false) UUID unit,
                @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model, RedirectAttributes redirect) {
        try {
            if (unit == null ? !pengguna.boleh(Izin.KELOLA_KEPUTUSAN_SEMUA)
                    : kueri.unitPenyusun(pengguna).stream().noneMatch(u -> u.id().equals(unit))) {
                throw new PerubahanDitolak("bukan_penyusun_unit", "Pilih unit penyusun.");
            }
            UUID id = unit == null ? layanan.buatDraf(form.draf()) : layanan.buatDrafUnit(form.draf(), unit);
            redirect.addFlashAttribute("pesan", "Draf keputusan dibuat.");
            return "redirect:/keputusan/" + id + "/ubah";
        } catch (PerubahanDitolak e) {
            model.addAttribute("galat", jelaskan(e));
            model.addAttribute("unitTerpilih", unit);
            pilihanBaru(pengguna, model);
            return "keputusan/baru";
        }
    }

    /** The draft as a whole, a part at a time; every part is changed on a page of its own. */
    @GetMapping("/{id}/ubah")
    @Tindakan(value = "kepala", bila = "draf")
    @Tindakan(value = "teks", bila = "draf")
    @Tindakan(value = "diktum", bila = "draf")
    @Tindakan(value = "mengingat", bila = "draf")
    @Tindakan(value = "lampiran", bila = "draf")
    @Tindakan(value = "relasi", bila = "draf")
    @Tindakan(value = "dokumen", bila = "draf")
    @Tindakan(value = "perubahan", bila = "bolehPerubahan")
    @Tindakan(value = "pembaca", bila = "draf")
    @Tindakan(value = "penelaah", bila = "draf")
    @Tindakan(value = "tetapkan", bila = "bolehTanpaTelaah")
    String ubah(@PathVariable UUID id, @RequestParam(defaultValue = "isi") String bagian,
                @RequestParam(required = false) String jenis, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        wajibSusun(pengguna, id);
        KueriKeputusan.Detail d = kueri.detail(id);
        if (!d.k().status().equals("draf") || !d.k().asal().equals("diterbitkan")) {
            return "redirect:/keputusan/" + id;
        }
        if (!List.of("isi", "hubungan", "pembaca", "telaah").contains(bagian)
                || jenis != null && !JENIS_BAGIAN.contains(jenis)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("d", d);
        model.addAttribute("bagian", bagian);
        model.addAttribute("jenis", jenis);
        model.addAttribute("draf", true);
        LayananKeputusan.Baris k = d.k();
        model.addAttribute("form", new FormDraf(k.penerbit(), k.klas(), k.tentang(), k.tempat(), k.tanggalBerlaku(),
            k.berlakuSejakDitetapkan(), k.berlakuSampai()));
        Map<String, String> teks = new HashMap<>();
        for (String j : JENIS_BAGIAN) {
            teks.put(j, String.join("\n", d.bagian(j).stream().map(KueriKeputusan.BagianTampil::teks).toList()));
        }
        model.addAttribute("teks", teks);
        model.addAttribute("teksDiktum", String.join("\n", d.diktum().stream().map(KueriKeputusan.DiktumTampil::teks).toList()));
        model.addAttribute("daftarKeputusan", kueri.pilihan(pengguna).stream().filter(r -> !r.id().equals(id)).toList());
        boolean admin = pengguna.boleh(Izin.KELOLA_KEPUTUSAN_SEMUA);
        model.addAttribute("admin", admin);
        model.addAttribute("bolehPerubahan", admin && k.perubahanId() == null);
        // A unit's draft is always reviewed (DEC-65).
        model.addAttribute("bolehTanpaTelaah", admin && k.unitPenyusunId() == null);
        // Change sets are the administrator's (DEC-60).
        model.addAttribute("daftarPerubahan", !admin ? List.of() : perubahan.daftar().stream()
            .filter(p -> p.status().equals("draf") && p.rute().equals("persetujuan")).toList());
        model.addAttribute("daftarDokumen", agenda.dokumen());
        model.addAttribute("daftarJenisDokumen", register.jenisDokumen());
        pilihanDraf(model);
        pilihanPembaca(model);
        return "keputusan/ubah";
    }

    @PostMapping("/{id}/ubah")
    String simpanKepala(@PathVariable UUID id, @ModelAttribute FormDraf form, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        return ubahan(id, "isi", redirect, "Kepala keputusan disimpan.", () -> layanan.ubahDraf(id, form.draf()));
    }

    /** One item per line; a line of the legal basis that cites a decree here keeps its citation. */
    @PostMapping("/{id}/bagian/{jenis}")
    String simpanBagian(@PathVariable UUID id, @PathVariable String jenis, @RequestParam String teks,
                        @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        Map<String, UUID> rujukan = new HashMap<>();
        kueri.detail(id).bagian(jenis).stream().filter(b -> b.merujuk() != null)
            .forEach(b -> rujukan.put(b.teks(), b.merujuk()));
        List<LayananKeputusan.Bagian> isi = baris(teks).stream()
            .map(t -> new LayananKeputusan.Bagian(t, rujukan.get(t))).toList();
        return ubahan(id, "isi", redirect, "Bagian " + jenis + " disimpan.", () -> layanan.simpanBagian(id, jenis, isi));
    }

    /** DEC-21: a legal basis citing a decree set here, appended to the list. */
    @PostMapping("/{id}/mengingat")
    String tambahMengingat(@PathVariable UUID id, @RequestParam UUID merujuk, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        wajibBaca(pengguna, merujuk);
        KueriKeputusan.Detail d = kueri.detail(id);
        KueriKeputusan.Detail r = kueri.detail(merujuk);
        List<LayananKeputusan.Bagian> isi = new ArrayList<>(d.bagian("mengingat").stream()
            .map(b -> new LayananKeputusan.Bagian(b.teks(), b.merujuk())).toList());
        isi.add(new LayananKeputusan.Bagian("Keputusan %s Nomor %s tentang %s".formatted(r.penerbit(),
            r.k().nomorTeks(), r.k().tentang()), merujuk));
        return ubahan(id, "isi", redirect, "Dasar hukum ditambahkan.", () -> layanan.simpanBagian(id, "mengingat", isi));
    }

    @PostMapping("/{id}/diktum")
    String simpanDiktum(@PathVariable UUID id, @RequestParam String teks, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        return ubahan(id, "isi", redirect, "Diktum disimpan.", () -> layanan.simpanDiktum(id, baris(teks)));
    }

    @PostMapping("/{id}/lampiran")
    String tambahLampiran(@PathVariable UUID id, @RequestParam String judul, @RequestParam MultipartFile berkas,
                          @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        byte[] isi = bytes(berkas);
        return ubahan(id, "hubungan", redirect, "Lampiran ditambahkan.",
            () -> layanan.tambahLampiran(id, judul, berkas.getOriginalFilename(), isi));
    }

    @PostMapping("/{id}/lampiran/{lampiran}/hapus")
    String hapusLampiran(@PathVariable UUID id, @PathVariable UUID lampiran, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        return ubahan(id, "hubungan", redirect, "Lampiran dihapus.", () -> layanan.hapusLampiran(id, lampiran));
    }

    @PostMapping("/{id}/perubahan")
    String tautkanPerubahan(@PathVariable UUID id, @RequestParam UUID perubahanId, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        return ubahan(id, "hubungan", redirect, "Perubahan dilampirkan.", () -> layanan.tautkanPerubahan(id, perubahanId));
    }

    @PostMapping("/{id}/perubahan/lepas")
    String lepasPerubahan(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        return ubahan(id, "hubungan", redirect, "Perubahan dilepas.", () -> layanan.lepasPerubahan(id));
    }

    @PostMapping("/{id}/relasi")
    String tambahRelasi(@PathVariable UUID id, @RequestParam UUID terhadap, @RequestParam String jenis,
                        @RequestParam(required = false) Integer diktum, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        wajibBaca(pengguna, terhadap);
        return ubahan(id, "hubungan", redirect, "Hubungan ditambahkan.", () -> layanan.tambahRelasi(id, terhadap, jenis, diktum));
    }

    @PostMapping("/{id}/relasi/{relasi}/hapus")
    String hapusRelasi(@PathVariable UUID id, @PathVariable UUID relasi, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        return ubahan(id, "hubungan", redirect, "Hubungan dihapus.", () -> layanan.hapusRelasi(id, relasi));
    }

    @PostMapping("/{id}/dokumen")
    String tambahDokumen(@PathVariable UUID id, @RequestParam(required = false) UUID dokumen,
                         @RequestParam(required = false) String jenis, @RequestParam(required = false) String klas,
                         @RequestParam(required = false) String judul, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        return ubahan(id, "hubungan", redirect, "Dokumen terkendali ditambahkan.",
            () -> layanan.tambahDokumen(id, dokumen, dokumen == null ? jenis : null, dokumen == null ? klas : null,
                dokumen == null ? judul : null));
    }

    @PostMapping("/{id}/pembaca/tambah")
    String tambahPembaca(@PathVariable UUID id, @RequestParam String pembaca, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        return ubahan(id, "pembaca", redirect, "Pembaca ditambahkan.", () -> layanan.tambahPembaca(id, pembaca(pembaca)));
    }

    @PostMapping("/{id}/pembaca/{pembaca}/hapus")
    String hapusPembaca(@PathVariable UUID id, @PathVariable UUID pembaca, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                        RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        return ubahan(id, "pembaca", redirect, "Pembaca dihapus.", () -> layanan.hapusPembaca(id, pembaca));
    }

    @PostMapping("/{id}/penelaah")
    String tambahPenelaah(@PathVariable UUID id, @RequestParam(required = false) UUID jabatan, @RequestParam String peran,
                          @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        return ubahan(id, "telaah", redirect, "Penelaah ditambahkan.", () -> telaah.tambahPenelaah(id, peran, jabatan));
    }

    @PostMapping("/{id}/penelaah/{penelaah}/hapus")
    String hapusPenelaah(@PathVariable UUID id, @PathVariable UUID penelaah,
                         @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        return ubahan(id, "telaah", redirect, "Penelaah dihapus.", () -> telaah.hapusPenelaah(id, penelaah));
    }

    @GetMapping("/{id}/pratinjau")
    ResponseEntity<byte[]> pratinjau(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        wajibBaca(pengguna, id);
        // Readers of a decree get the signed file, never a preview (DEC-13).
        if (!layanan.baris(id).disiapkan()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return pdf(layanan.pratinjau(id), "pratinjau.pdf");
    }

    // --- Review (design section 10)

    @PostMapping("/{id}/telaah")
    String kirimTelaah(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        try {
            telaah.kirim(id);
            redirect.addFlashAttribute("pesan", "Keputusan dikirim untuk ditelaah.");
            return "redirect:/keputusan/" + id;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/keputusan/" + id + "/ubah";
        }
    }

    @PostMapping("/{id}/telaah/{langkah}")
    String putuskanTelaah(@PathVariable UUID id, @PathVariable UUID langkah, @RequestParam String hasil,
                          @RequestParam(required = false) String catatan, @RequestParam(required = false) String rujukan,
                          @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, RedirectAttributes redirect) {
        wajibBaca(pengguna, id);
        try {
            telaah.putuskan(id, langkah, hasil, catatan, rujukan, pengguna);
            redirect.addFlashAttribute("pesan", "Hasil telaah dicatat.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/keputusan/" + id;
    }

    @PostMapping("/{id}/buka")
    String buka(@PathVariable UUID id, @RequestParam String alasan, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                RedirectAttributes redirect) {
        wajibSusun(pengguna, id);
        try {
            telaah.buka(id, alasan);
            redirect.addFlashAttribute("pesan", "Keputusan kembali menjadi draf.");
            return "redirect:/keputusan/" + id + "/ubah";
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/keputusan/" + id;
        }
    }

    // --- Setting and signing

    /** A reviewed decree comes from its own page, a draft sent without review from the draft's. */
    @PostMapping("/{id}/ajukan")
    String ajukan(@PathVariable UUID id, @RequestParam(required = false) String alasanTanpaTelaah, RedirectAttributes redirect) {
        try {
            kiriman(layanan.ajukan(id, alasanTanpaTelaah), redirect);
            return "redirect:/keputusan/" + id;
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/keputusan/" + id + "/ubah";
        }
    }

    /** After a signer's holding ended: resubmits when the new signer is ready, or says why not (DEC-14). */
    @PostMapping("/{id}/ajukan-ulang")
    String ajukanUlang(@PathVariable UUID id, RedirectAttributes redirect) {
        pengajuan.coba("keputusan", id).ifPresentOrElse(k -> redirect.addFlashAttribute(k.terkirim() ? "pesan" : "galat",
                k.terkirim() ? "Keputusan dikirim ulang kepada pemegang jabatan yang baru." : "Pengiriman ke Tawqi gagal: " + k.galat()),
            () -> redirect.addFlashAttribute("galat", "Belum dapat dikirim ulang: "
                + pengajuan.tertunda("keputusan", id).map(x -> x.tertundaKarena()).orElse("tidak menunggu penanda tangan baru")));
        return "redirect:/keputusan/" + id;
    }

    @PostMapping("/{id}/kirim-ulang")
    String kirimUlang(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            kiriman(layanan.kirimUlang(id), redirect);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/keputusan/" + id;
    }

    @PostMapping("/{id}/tarik")
    String tarik(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            layanan.tarik(id);
            redirect.addFlashAttribute("pesan", "Pengajuan ditarik; nomornya dibatalkan dan keputusan kembali menjadi draf.");
            return "redirect:/keputusan/" + id + "/ubah";
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/keputusan/" + id;
        }
    }

    @PostMapping("/{id}/pembaca")
    String perlebarPembaca(@PathVariable UUID id, @RequestParam String pembaca, @RequestParam String alasan,
                           RedirectAttributes redirect) {
        try {
            layanan.perlebarPembaca(id, pembaca(pembaca), alasan);
            redirect.addFlashAttribute("pesan", "Pembaca ditambahkan.");
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/keputusan/" + id + "?bagian=pembaca";
    }

    // --- External decrees, archive, links, reconciliation

    @GetMapping("/eksternal")
    String eksternal(Model model) {
        model.addAttribute("form", new FormEksternal(null, null, null, null, null, null, null, null, null));
        pilihanEksternal(model);
        return "keputusan/eksternal";
    }

    @PostMapping("/eksternal")
    String catatEksternal(@ModelAttribute("form") FormEksternal form, @RequestParam MultipartFile berkas, Model model,
                          RedirectAttributes redirect) {
        try {
            List<LayananKeputusan.Pembaca> pembaca = form.pembaca() == null || form.pembaca().isBlank()
                ? List.of() : List.of(pembaca(form.pembaca()));
            UUID id = layanan.catatEksternal(new LayananKeputusan.Eksternal(form.penerbitLuar(), form.nomor(),
                form.tanggal(), form.diterima(), form.tanggalBerlaku(), form.berlakuSampai(), form.tentang(),
                form.perubahanId(), pembaca, berkas.getOriginalFilename(), bytes(berkas)));
            redirect.addFlashAttribute("pesan", "Keputusan dicatat dengan nomor agenda " + layanan.baris(id).agenda() + ".");
            return "redirect:/keputusan/" + id;
        } catch (PerubahanDitolak e) {
            model.addAttribute("galat", jelaskan(e));
            pilihanEksternal(model);
            return "keputusan/eksternal";
        }
    }

    @GetMapping("/impor")
    String imporForm() {
        return "keputusan/impor";
    }

    @PostMapping("/impor")
    String imporArsip(@RequestParam MultipartFile berkas, Model model, RedirectAttributes redirect) {
        try {
            ImporKeputusan.Hasil h = impor.impor(berkas.getInputStream());
            redirect.addFlashAttribute("pesan", "Diimpor: " + h.uraian() + ".");
            return "redirect:/keputusan/tautan";
        } catch (PerubahanDitolak e) {
            model.addAttribute("galat", jelaskan(e));
            return "keputusan/impor";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @GetMapping("/tautan")
    String tautan(@RequestParam(required = false) Integer hal, Model model) {
        model.addAttribute("calon", Halaman.dari(impor.calon(), hal));
        return "keputusan/tautan";
    }

    @PostMapping("/tautan")
    String putuskanTautan(@RequestParam UUID perubahanId, @RequestParam UUID keputusanId, @RequestParam String aksi,
                          RedirectAttributes redirect) {
        try {
            if (aksi.equals("konfirmasi")) {
                impor.konfirmasi(perubahanId, keputusanId);
                redirect.addFlashAttribute("pesan", "Tautan dikonfirmasi.");
            } else {
                impor.tolak(perubahanId, keputusanId);
                redirect.addFlashAttribute("pesan", "Calon tautan ditolak.");
            }
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/keputusan/tautan";
    }

    /** {@code kelompok}: the signing holders, or what Tawqi answers today; only the latter calls Tawqi. */
    @GetMapping("/tawqi")
    @Tindakan(value = "surat", bila = "bolehSurat")
    @Tindakan(value = "email", bila = "bolehEmail")
    String rekonsiliasi(@RequestParam(defaultValue = "pemegang") String kelompok, @RequestParam(required = false) UUID pemegang,
                        @RequestParam(required = false) Integer hal, Model model) {
        model.addAttribute("kelompok", kelompok);
        List<LayananPemegang.Baris> semua = this.pemegang.daftar();
        model.addAttribute("jumlahKurang", semua.stream().filter(b -> b.keadaan().equals("belum_lengkap")).count());
        LayananPemegang.Pemegang satu = semua.stream().map(LayananPemegang.Baris::pemegang)
            .filter(p -> p.id().equals(pemegang)).findFirst().orElse(null);
        model.addAttribute("p", satu);
        model.addAttribute("bolehSurat", satu != null && satu.menungguSurat());
        model.addAttribute("bolehEmail", satu != null && satu.menungguKonfirmasi());
        switch (kelompok) {
            case "pemegang" -> model.addAttribute("daftar", Halaman.dari(semua, hal));
            case "selisih" -> dariTawqi(model, () -> Halaman.dari(kueri.rekonsiliasi(), hal));
            case "darurat" -> dariTawqi(model, () -> Halaman.dari(this.pemegang.perubahanDarurat(), hal));
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return "keputusan/tawqi";
    }

    /** {@code daftar} is null when Tawqi gave no answer: the page says so instead of showing an empty list. */
    private static void dariTawqi(Model model, Supplier<Halaman<?>> tanya) {
        try {
            model.addAttribute("daftar", tanya.get());
        } catch (KlienTawqi.TawqiGagal e) {
            model.addAttribute("daftar", null);
            model.addAttribute("galat", "Pemeriksaan gagal. " + e.getMessage());
        }
    }

    // --- Helpers

    private void wajibBaca(Pengguna p, UUID id) {
        if (!kueri.bolehBaca(p, id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    /** A draft is written by the administrator and its unit's drafters (DEC-60); to others it does not exist. */
    private void wajibSusun(Pengguna p, UUID id) {
        wajibBaca(p, id);
        if (!kueri.bolehSusun(p, id)) {
            throw new AccessDeniedException("bukan penyusun keputusan " + id);
        }
    }

    private void kiriman(LayananKeputusan.Kiriman k, RedirectAttributes redirect) {
        // A failed call leaves the decree waiting with its number; the record says so until it is sent.
        if (k.terkirim()) {
            redirect.addFlashAttribute("pesan", "Keputusan " + k.nomor() + " dikirim ke Tawqi untuk ditandatangani.");
        }
    }

    /** Back to the part of the draft that changed. */
    private String ubahan(UUID id, String bagian, RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/keputusan/" + id + "/ubah" + (bagian.equals("isi") ? "" : "?bagian=" + bagian);
    }

    private String jelaskan(PerubahanDitolak e) {
        return penjelas.jelaskan(e, LocalDate.now(jam));
    }

    /** The reader picker's value: {@code semua_pegawai}, or {@code jabatan:}, {@code unit:}, {@code orang:} and an id. */
    private static LayananKeputusan.Pembaca pembaca(String nilai) {
        if (nilai.equals("semua_pegawai")) {
            return new LayananKeputusan.Pembaca(nilai, null);
        }
        int titik = nilai.indexOf(':');
        if (titik < 0) {
            throw new PerubahanDitolak("pembaca_jenis_sah", "Pilih pembaca.");
        }
        return new LayananKeputusan.Pembaca(nilai.substring(0, titik), UUID.fromString(nilai.substring(titik + 1)));
    }

    private static List<String> baris(String teks) {
        return teks.lines().map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    private static byte[] bytes(MultipartFile f) {
        try {
            return f.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ResponseEntity<byte[]> pdf(byte[] isi, String nama) {
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(nama).build().toString())
            .contentType(MediaType.APPLICATION_PDF).body(isi);
    }

    private void pilihanBaru(Pengguna pengguna, Model model) {
        model.addAttribute("admin", pengguna.boleh(Izin.KELOLA_KEPUTUSAN_SEMUA));
        model.addAttribute("daftarUnitPenyusun", kueri.unitPenyusun(pengguna));
        pilihanDraf(model);
    }

    private void pilihanDraf(Model model) {
        model.addAttribute("daftarPenerbit", register.penerbit("SK"));
        model.addAttribute("daftarKlas", register.klasifikasi());
    }

    private void pilihanPembaca(Model model) {
        LocalDate t = LocalDate.now(jam);
        model.addAttribute("daftarJabatan", organisasi.jabatan(t));
        model.addAttribute("daftarUnit", organisasi.struktur(t));
        model.addAttribute("daftarOrang", organisasi.orang());
    }

    private void pilihanEksternal(Model model) {
        model.addAttribute("daftarPerubahan", perubahan.daftar().stream()
            .filter(p -> p.status().equals("draf") && p.rute().equals("catat_saja")).toList());
        pilihanPembaca(model);
    }
}
