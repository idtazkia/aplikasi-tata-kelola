package id.ac.tazkia.tatakelola.surat;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.naskah.LayananPengajuan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.KueriRegister;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tools.jackson.databind.ObjectMapper;

/** Letters and memos (Module 15 design section 5). */
@Controller
@RequestMapping("/surat")
class SuratController {

    /** The form as typed, so a refusal gives it back unchanged. */
    record Form(UUID unitId, JenisSurat jenis, String subjenis, String penerbit, String klas, String perihal, String tempat,
                List<TulisanBlok> blok, String alamatLuar, List<String> kepada, List<String> tembusan, String tembusanLuar,
                boolean tertutup) {

        static Form kosong(UUID unit, JenisSurat jenis) {
            return new Form(unit, jenis, null, null, null, null, null, List.of(new TulisanBlok(TulisanBlok.PARAGRAF, "angka", "")), null,
                List.of(), List.of(), null, false);
        }

        static Form dari(LayananSurat.Draf d) {
            return new Form(d.unitId(), d.jenis(), d.subjenis(), d.penerbit(), d.klas(), d.perihal(), d.tempat(),
                d.blok().stream().map(TulisanBlok::dari).toList(), d.alamatLuar(), d.kepada().stream().map(Tujuan::nilai).toList(),
                d.tembusan().stream().map(Tujuan::nilai).toList(), d.tembusanLuar(), d.tertutup());
        }

        /** Read by name: binding a single value to a list would split it at its commas. */
        static Form baca(UUID unit, JenisSurat jenis, MultiValueMap<String, String> p) {
            List<String> tipe = semua(p, "blokTipe");
            List<String> penomoran = semua(p, "blokPenomoran");
            List<String> teks = semua(p, "blokTeks");
            if (tipe.size() != teks.size() || tipe.size() != penomoran.size()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "bagian isi tidak lengkap");
            }
            List<TulisanBlok> blok = new ArrayList<>();
            for (int i = 0; i < tipe.size(); i++) {
                blok.add(new TulisanBlok(tipe.get(i), penomoran.get(i), teks.get(i)));
            }
            return new Form(unit, jenis, isi(p, "subjenis"), isi(p, "penerbit"), isi(p, "klas"), isi(p, "perihal"), isi(p, "tempat"), blok,
                isi(p, "alamatLuar"), semua(p, "kepada"), semua(p, "tembusan"), isi(p, "tembusanLuar"), p.containsKey("tertutup"));
        }

        LayananSurat.Draf draf() {
            return new LayananSurat.Draf(unitId, jenis, subjenis, penerbit, klas, perihal, tempat, TulisanBlok.baca(blok), alamatLuar,
                kepada.stream().map(Tujuan::dari).toList(), tembusan.stream().map(Tujuan::dari).toList(), tembusanLuar, tertutup);
        }

        private static String isi(MultiValueMap<String, String> p, String nama) {
            String s = p.getFirst(nama);
            return s == null || s.isBlank() ? null : s;
        }

        private static List<String> semua(MultiValueMap<String, String> p, String nama) {
            List<String> x = p.get(nama);
            return x == null ? List.of() : x;
        }
    }

    private final LayananSurat layanan;
    private final KueriSurat kueri;
    private final AksesSurat akses;
    private final LayananPengajuan pengajuan;
    private final KueriRegister register;
    private final KueriOrganisasi organisasi;
    private final PenjelasPenolakan penjelas;
    private final ObjectMapper json;
    private final Clock jam;

    SuratController(LayananSurat layanan, KueriSurat kueri, AksesSurat akses, LayananPengajuan pengajuan, KueriRegister register,
                    KueriOrganisasi organisasi, PenjelasPenolakan penjelas, ObjectMapper json, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.akses = akses;
        this.pengajuan = pengajuan;
        this.register = register;
        this.organisasi = organisasi;
        this.penjelas = penjelas;
        this.json = json;
        this.jam = jam;
    }

    private static final List<String> KELOMPOK = List.of(KueriSurat.TERBIT, KueriSurat.PROSES, KueriSurat.DRAF, KueriSurat.DICABUT);

    @GetMapping
    String daftar(@RequestParam(defaultValue = KueriSurat.TERBIT) String kelompok, @RequestParam(required = false) String jenis,
                  @RequestParam(required = false) String cari, @RequestParam(required = false) Integer tahun,
                  @RequestParam(required = false) Integer hal, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        if (!KELOMPOK.contains(kelompok)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("kelompok", kelompok);
        model.addAttribute("daftarKelompok", KELOMPOK);
        model.addAttribute("jumlah", kueri.jumlah(pengguna));
        saringan(jenis, cari, tahun, kueri.tahun(pengguna), model);
        model.addAttribute("daftar", kueri.halaman(pengguna, kelompok, kosong(jenis), kosong(cari), tahun, hal));
        return "surat/daftar";
    }

    @GetMapping("/masuk")
    String masuk(@RequestParam(required = false) String cari, @RequestParam(required = false) String jenis,
                 @RequestParam(required = false) Integer tahun, @RequestParam(required = false) Integer hal,
                 @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        saringan(jenis, cari, tahun, kueri.tahunMasuk(pengguna), model);
        model.addAttribute("daftar", kueri.masuk(pengguna, kosong(cari), kosong(jenis), tahun, hal));
        return "surat/masuk";
    }

    private static void saringan(String jenis, String cari, Integer tahun, List<Integer> pilihanTahun, Model model) {
        model.addAttribute("jenis", kosong(jenis));
        model.addAttribute("cari", kosong(cari));
        model.addAttribute("tahun", tahun);
        model.addAttribute("pilihanTahun", pilihanTahun);
        model.addAttribute("daftarJenis", JenisSurat.values());
    }

    /** First the unit and the type, which decide the issuers and the fields; then the letter. */
    @GetMapping("/baru")
    String baru(@RequestParam(required = false) UUID unit, @RequestParam(required = false) JenisSurat jenis,
                @RequestParam(required = false) UUID dari, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        if (dari != null) {
            LayananSurat.Draf d = layanan.draf(terbaca(dari, pengguna).id());
            if (!akses.menulis(pengguna.akunId(), d.unitId())) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            formulir(Form.dari(d), pengguna, model);
            return "surat/baru";
        }
        List<KueriSurat.Unit> daftarUnit = kueri.unit(pengguna);
        model.addAttribute("daftarUnit", daftarUnit);
        model.addAttribute("daftarJenis", JenisSurat.values());
        if (unit != null && jenis != null) {
            if (daftarUnit.stream().noneMatch(u -> u.id().equals(unit))) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            formulir(Form.kosong(unit, jenis), pengguna, model);
        }
        return "surat/baru";
    }

    @PostMapping("/baru")
    String buat(@RequestParam UUID unitId, @RequestParam JenisSurat jenis, @RequestParam MultiValueMap<String, String> isi,
                @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model, RedirectAttributes redirect) {
        Form form = Form.baca(unitId, jenis, isi);
        try {
            UUID id = layanan.buat(form.draf());
            redirect.addFlashAttribute("pesan", "Draf disimpan. Periksa pratinjaunya sebelum diajukan.");
            return "redirect:/surat/" + id;
        } catch (PerubahanDitolak e) {
            model.addAttribute("galat", jelaskan(e));
            formulir(form, pengguna, model);
            return "surat/baru";
        }
    }

    @GetMapping("/{id}")
    @Tindakan(value = "ubah", bila = "bolehUbah")
    @Tindakan(value = "lampiran", bila = "bolehUbah")
    @Tindakan(value = "cabut", bila = "bolehCabut")
    String detail(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        LayananSurat.Baris s = terbaca(id, pengguna);
        halaman(s, pengguna, model);
        if (Boolean.TRUE.equals(model.getAttribute("bolehUbah"))) {
            formulir(Form.dari(layanan.draf(id)), pengguna, model);
        }
        return "surat/detail";
    }

    @PostMapping("/{id}")
    String ubah(@PathVariable UUID id, @RequestParam MultiValueMap<String, String> isi,
                @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model, RedirectAttributes redirect) {
        LayananSurat.Baris s = terbaca(id, pengguna);
        Form form = Form.baca(s.unitId(), s.jenis(), isi);
        try {
            layanan.ubah(id, form.draf());
            redirect.addFlashAttribute("pesan", "Draf disimpan.");
            return "redirect:/surat/" + id;
        } catch (PerubahanDitolak e) {
            model.addAttribute("galat", jelaskan(e));
            halaman(s, pengguna, model);
            if (!Boolean.TRUE.equals(model.getAttribute("bolehUbah"))) {
                return "surat/detail";
            }
            formulir(form, pengguna, model);
            return "surat/detail-ubah";
        }
    }

    @GetMapping("/{id}/pratinjau")
    ResponseEntity<byte[]> pratinjau(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        LayananSurat.Baris s = terbaca(id, pengguna);
        if (!s.status().equals("draf") && !s.status().equals("diajukan")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return pdf(layanan.pratinjau(id), "pratinjau.pdf");
    }

    @GetMapping("/{id}/berkas")
    ResponseEntity<byte[]> berkas(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        LayananSurat.Baris s = terbaca(id, pengguna);
        if (s.nomorTeks() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return pdf(layanan.berkas(id), s.nomorTeks().replace('/', '-') + ".pdf");
    }

    @GetMapping("/{id}/lampiran/{lampiran}")
    ResponseEntity<byte[]> lampiran(@PathVariable UUID id, @PathVariable UUID lampiran,
                                    @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        terbaca(id, pengguna);
        KueriSurat.Lampiran l = kueri.lampiran(id).stream().filter(x -> x.id().equals(lampiran)).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return pdf(layanan.berkasLampiran(id, lampiran), l.nama());
    }

    @PostMapping("/{id}/lampiran")
    String tambahLampiran(@PathVariable UUID id, @RequestParam String judul, @RequestParam MultipartFile berkas,
                          @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, RedirectAttributes redirect) throws IOException {
        byte[] isi = berkas.getBytes();
        return aksi(id, pengguna, redirect, () -> {
            layanan.tambahLampiran(id, judul, berkas.getOriginalFilename(), isi);
            return "Lampiran disimpan.";
        });
    }

    @PostMapping("/{id}/lampiran/{lampiran}/hapus")
    String hapusLampiran(@PathVariable UUID id, @PathVariable UUID lampiran, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                         RedirectAttributes redirect) {
        return aksi(id, pengguna, redirect, () -> {
            layanan.hapusLampiran(id, lampiran);
            return "Lampiran dihapus.";
        });
    }

    @PostMapping("/{id}/ajukan")
    String ajukan(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, RedirectAttributes redirect) {
        return aksi(id, pengguna, redirect, () -> {
            LayananSurat.Hasil h = layanan.ajukan(id);
            if (h.menungguKarena() != null) {
                return "Naskah diajukan, tetapi belum bernomor. Nomor diberikan dan naskah dikirim setelah penanda tangannya siap.";
            }
            return h.galat() != null ? "Naskah bernomor " + h.nomor() + ", tetapi belum diterima Tawqi. Pengiriman diulang otomatis."
                : "Naskah bernomor " + h.nomor() + " dan dikirim ke penanda tangan.";
        });
    }

    @PostMapping("/{id}/tarik")
    String tarik(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, RedirectAttributes redirect) {
        return aksi(id, pengguna, redirect, () -> {
            layanan.tarik(id);
            return "Naskah ditarik dan kembali menjadi draf.";
        });
    }

    @PostMapping("/{id}/cabut")
    String cabut(@PathVariable UUID id, @RequestParam String alasan, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna,
                 RedirectAttributes redirect) {
        return aksi(id, pengguna, redirect, () -> {
            layanan.cabut(id, alasan);
            return "Naskah dicabut dan penerimanya diberi tahu.";
        });
    }

    @PostMapping("/{id}/hapus")
    String hapus(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, RedirectAttributes redirect) {
        terbaca(id, pengguna);
        try {
            layanan.hapus(id);
            redirect.addFlashAttribute("pesan", "Draf dihapus.");
            return "redirect:/surat";
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
            return "redirect:/surat/" + id;
        }
    }

    private String aksi(UUID id, Pengguna pengguna, RedirectAttributes redirect, Supplier<String> kerja) {
        terbaca(id, pengguna);
        try {
            redirect.addFlashAttribute("pesan", kerja.get());
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", jelaskan(e));
        }
        return "redirect:/surat/" + id;
    }

    /** A letter the person may not read answers as one that does not exist (L9). */
    private LayananSurat.Baris terbaca(UUID id, Pengguna pengguna) {
        LayananSurat.Baris s;
        try {
            s = layanan.baris(id);
        } catch (PerubahanDitolak e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (s.status().equals("dibatalkan") || !akses.membaca(pengguna.akunId(), id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return s;
    }

    private void halaman(LayananSurat.Baris s, Pengguna pengguna, Model model) {
        LocalDate t = s.tanggal() == null ? LocalDate.now(jam) : s.tanggal();
        boolean penulis = pengguna.boleh(Izin.TULIS_SURAT) && akses.menulis(pengguna.akunId(), s.unitId());
        model.addAttribute("s", s);
        boolean draf = s.status().equals("draf");
        model.addAttribute("penulis", penulis);
        model.addAttribute("bolehUbah", penulis && draf);
        model.addAttribute("bolehCabut", penulis && s.status().equals("ditandatangani"));
        model.addAttribute("bolehPratinjau", penulis && (draf || s.status().equals("diajukan")));
        model.addAttribute("unit", kueri.namaUnit(s.unitId()));
        List<KueriSurat.NamaTujuan> tujuan = kueri.tujuan(s.id(), t);
        for (String peran : List.of("kepada", "tembusan")) {
            model.addAttribute(peran, tujuan.stream().filter(x -> x.peran().equals(peran)).map(KueriSurat.NamaTujuan::nama).toList());
        }
        model.addAttribute("lampiran", kueri.lampiran(s.id()));
        if (s.status().equals("draf") || s.status().equals("diajukan")) {
            model.addAttribute("calon", layanan.penerima(s.id()));
        } else {
            model.addAttribute("penerima", kueri.penerima(s.id()));
        }
        // Until Tawqi has it.
        model.addAttribute("dapatDitarik", penulis && (s.status().equals("diajukan")
            || s.status().equals("menunggu_tanda_tangan") && pengajuan.gagalTerakhir(LayananSurat.PEMILIK, s.id()).isPresent()));
    }

    private void formulir(Form form, Pengguna pengguna, Model model) {
        LocalDate t = LocalDate.now(jam);
        model.addAttribute("form", form);
        model.addAttribute("blokAwal", json.writeValueAsString(form.blok()));
        model.addAttribute("namaUnit", kueri.namaUnit(form.unitId()));
        model.addAttribute("daftarPenerbit", kueri.penerbit(form.unitId(), form.jenis(), pengguna));
        model.addAttribute("daftarKlas", register.klasifikasi());
        model.addAttribute("daftarSubjenis", register.subjenis());
        model.addAttribute("daftarJabatan", organisasi.jabatan(t));
        model.addAttribute("daftarUnitTujuan", organisasi.struktur(t));
        model.addAttribute("daftarOrang", organisasi.orang().stream().filter(o -> o.jenis().equals("pegawai")).toList());
    }

    private String jelaskan(PerubahanDitolak e) {
        return penjelas.jelaskan(e, LocalDate.now(jam));
    }

    private static String kosong(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private static ResponseEntity<byte[]> pdf(byte[] isi, String nama) {
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(nama).build().toString())
            .contentType(MediaType.APPLICATION_PDF).body(isi);
    }
}
