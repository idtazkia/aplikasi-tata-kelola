package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Tindakan;
import id.ac.tazkia.tatakelola.organisasi.PenjelasPenolakan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.KueriRegister;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Internal documents of an activity (ACT-71 to ACT-76): draft, preview, submit to Tawqi, follow the
 * signers, revoke. The template's fields come from the form as the template expects them (design A6).
 */
@Controller
class NaskahKegiatanController {

    /** The form's fields; lists are one item per line. */
    record Form(String jenisArtefak, String penerbit, String klas, String tempat, String kepada, String waktu,
                String acara, List<UUID> petugas, String tugas, String uraian, UUID pimpinan, String pembahasan,
                String keputusan, List<UUID> penanda) {

        LayananNaskahKegiatan.Draf draf(String naskah) {
            Map<String, Object> isi = new LinkedHashMap<>();
            isi.put("tempat", tempat);
            switch (naskah) {
                case "undangan" -> {
                    isi.put("kepada", baris(kepada));
                    isi.put("waktu", waktu);
                    isi.put("acara", acara);
                }
                case "surat_tugas" -> {
                    isi.put("petugas", petugas == null ? List.of() : petugas.stream().map(UUID::toString).toList());
                    isi.put("tugas", tugas);
                    isi.put("waktu", waktu);
                }
                case "berita_acara" -> isi.put("uraian", uraian);
                case "notulen" -> {
                    isi.put("pimpinan", pimpinan == null ? null : pimpinan.toString());
                    isi.put("pembahasan", pembahasan);
                    isi.put("keputusan", baris(keputusan));
                }
                default -> throw new PerubahanDitolak("artefak_tanpa_templat", "Jenis naskah tidak dikenal: " + naskah);
            }
            return new LayananNaskahKegiatan.Draf(jenisArtefak, isi, penerbit, klas,
                penanda == null ? List.of() : penanda.stream().filter(Objects::nonNull).distinct().toList());
        }

        private static List<String> baris(String teks) {
            return teks == null ? List.of() : teks.lines().map(String::strip).filter(s -> !s.isEmpty()).toList();
        }
    }

    private final LayananNaskahKegiatan layanan;
    private final KueriKegiatan kueri;
    private final KueriRegister register;
    private final PenjelasPenolakan penjelas;
    private final ObjectMapper json;
    private final Clock jam;

    NaskahKegiatanController(LayananNaskahKegiatan layanan, KueriKegiatan kueri, KueriRegister register,
                             PenjelasPenolakan penjelas, ObjectMapper json, Clock jam) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.register = register;
        this.penjelas = penjelas;
        this.json = json;
        this.jam = jam;
    }

    @GetMapping("/kegiatan/{id}/naskah/baru")
    String baru(@PathVariable UUID id, @RequestParam String jenisArtefak, Model model, RedirectAttributes redirect) {
        model.addAttribute("kegiatan", ringkas(id));
        try {
            layanan.periksaSusun(id);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
            return "redirect:/kegiatan/" + id;
        }
        model.addAttribute("form", new Form(jenisArtefak, null, null, null, null, null, null, List.of(), null, null, null,
            null, null, List.of()));
        model.addAttribute("naskah", naskahJenis(jenisArtefak));
        pilihan(model, jenisArtefak);
        return "kegiatan/naskah-baru";
    }

    @PostMapping("/kegiatan/{id}/naskah/baru")
    String buat(@PathVariable UUID id, Form form, Model model, RedirectAttributes redirect) {
        String naskah = naskahJenis(form.jenisArtefak());
        try {
            UUID n = layanan.buatDraf(id, form.draf(naskah));
            redirect.addFlashAttribute("pesan", "Draf naskah disimpan.");
            return "redirect:/kegiatan/naskah/" + n;
        } catch (PerubahanDitolak e) {
            model.addAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
            model.addAttribute("kegiatan", ringkas(id));
            model.addAttribute("form", form);
            model.addAttribute("naskah", naskah);
            pilihan(model, form.jenisArtefak());
            return "kegiatan/naskah-baru";
        }
    }

    @GetMapping("/kegiatan/naskah/{id}")
    @Tindakan(value = "ubah", bila = "mengubah")
    @Tindakan(value = "cabut", bila = "mencabut")
    String detail(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna, Model model) {
        KueriKegiatan.Naskah n = naskah(id);
        model.addAttribute("n", n);
        model.addAttribute("kegiatan", ringkas(n.kegiatanId()));
        Form form = form(n);
        model.addAttribute("form", form);
        model.addAttribute("naskah", n.naskah());
        // A memo of reference data is written on its sheet (Module 14), not here.
        String lembar = n.naskah().equals("memo_data") ? teks(json.readTree(n.isi()), "lembar") : null;
        model.addAttribute("lembar", lembar);
        model.addAttribute("pembaca", bolehBaca(n, pengguna));
        boolean perekam = kueri.bolehCatatKegiatan(n.kegiatanId(), pengguna.akunId(), LocalDate.now(jam));
        model.addAttribute("perekam", perekam);
        model.addAttribute("mengubah", perekam && n.status().equals("draf") && kueri.jenisBernaskah(LocalDate.now(jam)).stream()
            .anyMatch(j -> j.kode().equals(n.jenisArtefak())));
        model.addAttribute("mencabut", perekam && n.status().equals("ditandatangani"));
        model.addAttribute("penanda", nama(form.penanda(), kueri.jabatan("")));
        model.addAttribute("petugas", nama(form.petugas(), kueri.pegawai("")));
        model.addAttribute("pimpinan", nama(form.pimpinan() == null ? List.of() : List.of(form.pimpinan()), kueri.pegawai("")));
        if (!n.status().equals("draf")) {
            model.addAttribute("progres", layanan.progres(id));
            model.addAttribute("gagal", layanan.kirimanGagal(id));
            model.addAttribute("tertunda", layanan.tertunda(id).orElse(null));
        }
        pilihan(model, n.jenisArtefak());
        return "kegiatan/naskah";
    }

    @PostMapping("/kegiatan/naskah/{id}")
    String simpan(@PathVariable UUID id, Form form, RedirectAttributes redirect) {
        KueriKegiatan.Naskah n = naskah(id);
        return aksi(id, redirect, "Perubahan naskah disimpan.", () -> layanan.ubahDraf(id, form.draf(n.naskah())));
    }

    @GetMapping("/kegiatan/naskah/{id}/pratinjau")
    ResponseEntity<byte[]> pratinjau(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        wajibBaca(naskah(id), pengguna);
        return pdf(layanan.pratinjau(id), "pratinjau.pdf");
    }

    @GetMapping("/kegiatan/naskah/{id}/berkas")
    ResponseEntity<byte[]> berkas(@PathVariable UUID id, @RequestAttribute(Pengguna.ATRIBUT) Pengguna pengguna) {
        KueriKegiatan.Naskah n = naskah(id);
        wajibBaca(n, pengguna);
        try {
            return pdf(layanan.berkas(id, n.status().equals("ditandatangani") || n.status().equals("dicabut")),
                (n.nomorTeks() == null ? n.jenisArtefak() : n.nomorTeks().replace('/', '-')) + ".pdf");
        } catch (PerubahanDitolak e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @PostMapping("/kegiatan/naskah/{id}/ajukan")
    String ajukan(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            LayananNaskahKegiatan.Kiriman k = layanan.ajukan(id);
            if (k.terkirim()) {
                redirect.addFlashAttribute("pesan", "Naskah " + (k.nomor() == null ? "" : k.nomor() + " ")
                    + "dikirim ke Tawqi untuk ditandatangani.");
            } else {
                redirect.addFlashAttribute("galat", "Pengiriman ke Tawqi gagal: " + k.galat()
                    + ". Kirim ulang, atau tarik naskah ini.");
            }
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/kegiatan/naskah/" + id;
    }

    @PostMapping("/kegiatan/naskah/{id}/kirim-ulang")
    String kirimUlang(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            LayananNaskahKegiatan.Kiriman k = layanan.kirimUlang(id);
            redirect.addFlashAttribute(k.terkirim() ? "pesan" : "galat",
                k.terkirim() ? "Naskah dikirim ulang ke Tawqi." : "Pengiriman ke Tawqi gagal lagi: " + k.galat());
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/kegiatan/naskah/" + id;
    }

    /** After a signer's holding ended: resubmits when the new signers are ready, or says why not (ACT-75). */
    @PostMapping("/kegiatan/naskah/{id}/ajukan-ulang")
    String ajukanUlang(@PathVariable UUID id, RedirectAttributes redirect) {
        layanan.cobaAjukanUlang(id).ifPresentOrElse(k -> redirect.addFlashAttribute(k.terkirim() ? "pesan" : "galat",
                k.terkirim() ? "Naskah dikirim ulang kepada pemegang jabatan yang baru." : "Pengiriman ke Tawqi gagal: " + k.galat()),
            () -> redirect.addFlashAttribute("galat", "Belum dapat dikirim ulang: "
                + layanan.tertunda(id).map(x -> x.tertundaKarena()).orElse("tidak menunggu penanda tangan baru")));
        return "redirect:/kegiatan/naskah/" + id;
    }

    @PostMapping("/kegiatan/naskah/{id}/tarik")
    String tarik(@PathVariable UUID id, RedirectAttributes redirect) {
        return aksi(id, redirect, "Naskah ditarik dan kembali menjadi draf.", () -> layanan.tarik(id));
    }

    @PostMapping("/kegiatan/naskah/{id}/cabut")
    String cabut(@PathVariable UUID id, @RequestParam String alasan, RedirectAttributes redirect) {
        return aksi(id, redirect, "Naskah dicabut.", () -> layanan.cabut(id, alasan));
    }

    // --- Helpers

    private Form form(KueriKegiatan.Naskah n) {
        JsonNode isi = json.readTree(n.isi());
        return new Form(n.jenisArtefak(), n.penerbit(), n.klas(), teks(isi, "tempat"), garis(isi, "kepada"),
            teks(isi, "waktu"), teks(isi, "acara"), daftarId(isi, "petugas"), teks(isi, "tugas"), teks(isi, "uraian"),
            isi.hasNonNull("pimpinan") ? UUID.fromString(isi.get("pimpinan").asString()) : null, teks(isi, "pembahasan"),
            garis(isi, "keputusan"), kueri.penandaNaskah(n.id()));
    }

    private static List<String> nama(List<UUID> id, List<KueriKegiatan.PilihanId> daftar) {
        return id.stream().flatMap(x -> daftar.stream().filter(p -> p.id().equals(x))).map(KueriKegiatan.PilihanId::nama).toList();
    }

    private static String teks(JsonNode n, String m) {
        return n.hasNonNull(m) ? n.get(m).asString() : null;
    }

    private static String garis(JsonNode n, String m) {
        if (!n.has(m)) {
            return null;
        }
        StringBuilder b = new StringBuilder();
        n.get(m).forEach(x -> b.append(x.asString()).append('\n'));
        return b.toString().strip();
    }

    private static List<UUID> daftarId(JsonNode n, String m) {
        if (!n.has(m)) {
            return List.of();
        }
        List<UUID> hasil = new java.util.ArrayList<>();
        n.get(m).forEach(x -> hasil.add(UUID.fromString(x.asString())));
        return hasil;
    }

    /** The document's text has the readers of evidence, from draft to signed (ACT-51). */
    private boolean bolehBaca(KueriKegiatan.Naskah n, Pengguna pengguna) {
        return kueri.bolehBacaBukti(n.kegiatanId(), pengguna.akunId(), LocalDate.now(jam));
    }

    private void wajibBaca(KueriKegiatan.Naskah n, Pengguna pengguna) {
        if (!bolehBaca(n, pengguna)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private String naskahJenis(String jenisArtefak) {
        return jenis(jenisArtefak).naskah();
    }

    private KueriKegiatan.JenisLengkap jenis(String jenisArtefak) {
        return kueri.semuaJenisArtefak().stream().filter(j -> j.kode().equals(jenisArtefak) && j.naskah() != null).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private KueriKegiatan.Ringkas ringkas(UUID id) {
        return kueri.ringkas(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private KueriKegiatan.Naskah naskah(UUID id) {
        try {
            return kueri.naskah(id);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private void pilihan(Model model, String jenisArtefak) {
        KueriKegiatan.JenisLengkap jenis = jenis(jenisArtefak);
        model.addAttribute("jenisNama", jenis.nama());
        model.addAttribute("bernomor", jenis.jenisNaskah() != null);
        model.addAttribute("daftarPenerbit", register.penerbit());
        model.addAttribute("daftarKlas", register.klasifikasi());
        model.addAttribute("daftarJabatan", kueri.jabatan(""));
        model.addAttribute("daftarPegawai", kueri.pegawai(""));
    }

    private String aksi(UUID id, RedirectAttributes redirect, String pesan, Runnable kerja) {
        try {
            kerja.run();
            redirect.addFlashAttribute("pesan", pesan);
        } catch (PerubahanDitolak e) {
            redirect.addFlashAttribute("galat", penjelas.jelaskan(e, LocalDate.now(jam)));
        }
        return "redirect:/kegiatan/naskah/" + id;
    }

    private static ResponseEntity<byte[]> pdf(byte[] isi, String nama) {
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(nama).build().toString())
            .contentType(MediaType.APPLICATION_PDF).body(isi);
    }
}
