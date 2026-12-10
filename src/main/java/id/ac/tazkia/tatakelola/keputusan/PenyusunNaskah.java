package id.ac.tazkia.tatakelola.keputusan;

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
 * Renders a decree with Typst (DEC-17; design section 3): the template from this application's
 * resources, the letterhead from the installation's directory. Refuses to start when the
 * letterhead or Typst is missing, so no decree is ever issued with the generic letterhead by accident.
 */
@Component
public class PenyusunNaskah {

    /** A rendered decree and the box Tawqi draws the signature in. */
    public record Hasil(byte[] pdf, KlienTawqi.Kotak kotak) {
    }

    private static final String TEMPLAT = "keputusan.typ";
    private static final long BATAS_DETIK = 60;

    private final Path kop;
    private final String typst;
    private final ObjectMapper json;
    private final byte[] templat;

    PenyusunNaskah(PengaturanKeputusan.Naskah pengaturan, ObjectMapper json) {
        this.kop = Path.of(pengaturan.kop());
        this.typst = pengaturan.typst();
        this.json = json;
        if (!Files.isRegularFile(kop.resolve("kop.typ"))) {
            throw new IllegalStateException("tatakelola.naskah.kop: tidak ada kop.typ di " + kop.toAbsolutePath());
        }
        try (InputStream in = getClass().getResourceAsStream("/naskah/" + TEMPLAT)) {
            if (in == null) {
                throw new IllegalStateException("templat /naskah/" + TEMPLAT + " tidak ada");
            }
            this.templat = in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String versi = jalankan(Path.of("."), List.of(typst, "--version"));
        if (!versi.startsWith("typst ")) {
            throw new IllegalStateException("tatakelola.naskah.typst: " + typst + " bukan Typst: " + versi);
        }
    }

    /** {@code data}: the template's fields (keputusan.typ); {@code draf} adds the draft mark. */
    public Hasil susun(Map<String, Object> data, boolean draf) {
        Path dir = null;
        try {
            dir = Files.createTempDirectory("keputusan-");
            Files.write(dir.resolve(TEMPLAT), templat);
            salin(kop, dir.resolve("kop"));
            Files.writeString(dir.resolve("data.json"), json.writeValueAsString(data), StandardCharsets.UTF_8);
            List<String> masukan = List.of("--root", dir.toString(), "--input", "data=data.json",
                "--input", "draf=" + (draf ? "ya" : "tidak"));
            List<String> kompilasi = new ArrayList<>(List.of(typst, "compile"));
            kompilasi.addAll(masukan);
            kompilasi.add(dir.resolve(TEMPLAT).toString());
            kompilasi.add(dir.resolve("keputusan.pdf").toString());
            jalankan(dir, kompilasi);
            List<String> tanya = new ArrayList<>(List.of(typst, "eval", "query(<ttd>).map(it => it.value)",
                "--in", dir.resolve(TEMPLAT).toString(), "--format", "json"));
            tanya.addAll(masukan);
            JsonNode kotak = json.readTree(jalankan(dir, tanya));
            if (kotak.size() != 1) {
                throw new IllegalStateException("templat keputusan harus memuat tepat satu kotak tanda tangan, ada " + kotak.size());
            }
            JsonNode k = kotak.get(0);
            double tinggi = k.get("tinggi").asDouble();
            // Typst measures from the top-left; Tawqi from the bottom-left.
            double y = k.get("tinggi-halaman").asDouble() - k.get("y").asDouble() - tinggi;
            return new Hasil(Files.readAllBytes(dir.resolve("keputusan.pdf")),
                new KlienTawqi.Kotak(k.get("page").asInt(), bulat(k.get("x").asDouble()), bulat(y),
                    k.get("lebar").asDouble(), tinggi));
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
