package id.ac.tazkia.tatakelola.naskah;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Renders a document with Typst (DEC-17, ACT-71; Module 4 design section 3): the template from
 * this application's resources, the letterhead from the installation's directory. Refuses to start
 * when the letterhead, a template, or Typst is missing, so no document is ever issued with the
 * generic letterhead by accident.
 */
@Component
public class PenyusunNaskah {

    /** A rendered document and the boxes Tawqi draws the signatures in, in signer order. */
    public record Hasil(byte[] pdf, List<KlienTawqi.Kotak> kotak) {
    }

    /** The templates in resources/naskah: a decree and the internal documents of activities. */
    public static final List<String> TEMPLAT = List.of("keputusan", "undangan", "surat_tugas", "berita_acara", "notulen",
        "kalender_akademik", "memo_data", "permintaan", "lampiran", "identitas_lampiran");
    /** Imported by templates, not rendered itself. */
    private static final List<String> PUSTAKA = List.of("blok", "tanda");
    private static final long BATAS_DETIK = 60;

    private final Path kop;
    private final String typst;
    private final ObjectMapper json;
    private final Map<String, byte[]> templat = new java.util.HashMap<>();

    PenyusunNaskah(PengaturanNaskah.Naskah pengaturan, ObjectMapper json) {
        this.kop = Path.of(pengaturan.kop());
        this.typst = pengaturan.typst();
        this.json = json;
        if (!Files.isRegularFile(kop.resolve("kop.typ"))) {
            throw new IllegalStateException("tatakelola.naskah.kop: tidak ada kop.typ di " + kop.toAbsolutePath());
        }
        for (String t : Stream.concat(TEMPLAT.stream(), PUSTAKA.stream()).toList()) {
            try (InputStream in = getClass().getResourceAsStream("/naskah/" + t + ".typ")) {
                if (in == null) {
                    throw new IllegalStateException("templat /naskah/" + t + ".typ tidak ada");
                }
                templat.put(t, in.readAllBytes());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        String versi = jalankan(Path.of("."), List.of(typst, "--version"));
        if (!versi.startsWith("typst ")) {
            throw new IllegalStateException("tatakelola.naskah.typst: " + typst + " bukan Typst: " + versi);
        }
    }

    /**
     * {@code jenis}: one of {@link #TEMPLAT}; {@code data}: its fields; {@code draf} adds the draft
     * mark. The template reports one box per signer as metadata {@code <ttd>}, in signer order.
     */
    public Hasil susun(String jenis, Map<String, Object> data, boolean draf) {
        Hasil h = kompilasi(jenis, data, draf);
        if (h.kotak().isEmpty()) {
            throw new IllegalStateException("templat " + jenis + " tidak memuat kotak tanda tangan");
        }
        return h;
    }

    /** A document nobody signs by itself: an attachment of a decree, or the strips on its pages. */
    public byte[] susunTanpaTanda(String jenis, Map<String, Object> data, boolean draf) {
        return kompilasi(jenis, data, draf).pdf();
    }

    private Hasil kompilasi(String jenis, Map<String, Object> data, boolean draf) {
        byte[] isiTemplat = templat.get(jenis);
        if (isiTemplat == null) {
            throw new IllegalArgumentException("templat naskah tidak dikenal: " + jenis);
        }
        String berkasTemplat = jenis + ".typ";
        Path dir = null;
        try {
            dir = Files.createTempDirectory("naskah-");
            Files.write(dir.resolve(berkasTemplat), isiTemplat);
            for (String p : PUSTAKA) {
                Files.write(dir.resolve(p + ".typ"), templat.get(p));
            }
            salin(kop, dir.resolve("kop"));
            Files.writeString(dir.resolve("data.json"), json.writeValueAsString(data), StandardCharsets.UTF_8);
            List<String> masukan = List.of("--root", dir.toString(), "--input", "data=data.json",
                "--input", "draf=" + (draf ? "ya" : "tidak"));
            List<String> kompilasi = new ArrayList<>(List.of(typst, "compile"));
            kompilasi.addAll(masukan);
            kompilasi.add(dir.resolve(berkasTemplat).toString());
            kompilasi.add(dir.resolve("naskah.pdf").toString());
            jalankan(dir, kompilasi);
            List<String> tanya = new ArrayList<>(List.of(typst, "eval", "query(<ttd>).map(it => it.value)",
                "--in", dir.resolve(berkasTemplat).toString(), "--format", "json"));
            tanya.addAll(masukan);
            List<KlienTawqi.Kotak> kotak = new ArrayList<>();
            for (JsonNode k : json.readTree(jalankan(dir, tanya))) {
                double tinggi = k.get("tinggi").asDouble();
                // Typst measures from the top-left; Tawqi from the bottom-left.
                double y = k.get("tinggi-halaman").asDouble() - k.get("y").asDouble() - tinggi;
                kotak.add(new KlienTawqi.Kotak(k.get("page").asInt(), bulat(k.get("x").asDouble()), bulat(y),
                    k.get("lebar").asDouble(), tinggi));
            }
            return new Hasil(Files.readAllBytes(dir.resolve("naskah.pdf")), List.copyOf(kotak));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            if (dir != null) {
                hapus(dir);
            }
        }
    }

    private static double bulat(double v) {
        return Math.round(v * 100) / 100.0;
    }

    private static String jalankan(Path dir, List<String> perintah) {
        try {
            Path log = Files.createTempFile("typst-", ".log");
            Process p = new ProcessBuilder(perintah).directory(dir.toFile()).redirectError(log.toFile()).start();
            byte[] keluar = p.getInputStream().readAllBytes();
            if (!p.waitFor(BATAS_DETIK, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IllegalStateException("Typst tidak selesai dalam " + BATAS_DETIK + " detik");
            }
            String galat = Files.readString(log, StandardCharsets.UTF_8);
            Files.delete(log);
            if (p.exitValue() != 0) {
                throw new IllegalStateException("Typst gagal: " + galat);
            }
            return new String(keluar, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Typst tidak dapat dijalankan (" + perintah.getFirst() + "): " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Typst terputus", e);
        }
    }

    private static void salin(Path dari, Path ke) throws IOException {
        try (Stream<Path> semua = Files.walk(dari)) {
            for (Path p : semua.toList()) {
                Path tujuan = ke.resolve(dari.relativize(p).toString());
                if (Files.isDirectory(p)) {
                    Files.createDirectories(tujuan);
                } else {
                    Files.copy(p, tujuan);
                }
            }
        }
    }

    private static void hapus(Path dir) {
        try (Stream<Path> semua = Files.walk(dir)) {
            semua.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
