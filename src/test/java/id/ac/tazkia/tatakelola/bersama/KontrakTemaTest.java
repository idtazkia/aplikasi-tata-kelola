package id.ac.tazkia.tatakelola.bersama;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The names a theme may style (docs/ux/07-redesign.md, ADR-0008) exist in the stylesheet, and no
 * page styles itself: a style attribute is blocked by the CSP, and a theme could not reach it.
 */
class KontrakTemaTest {

    static final Path SUMBER = Path.of("src/main/resources");

    static Set<String> cocok(String teks, String pola) {
        Set<String> s = new TreeSet<>();
        Matcher m = Pattern.compile(pola).matcher(teks);
        while (m.find()) {
            s.add(m.group(1));
        }
        return s;
    }

    @Test
    void namaYangDijanjikanAdaDiGaya() throws IOException {
        String dok = Files.readString(Path.of("docs/ux/07-redesign.md"));
        String bagian = dok.substring(dok.indexOf("## Names"), dok.indexOf("## Language"));
        Set<String> janji = new TreeSet<>();
        bagian.lines().filter(l -> l.startsWith("| `")).map(l -> l.split("\\|")[1])
            .forEach(l -> janji.addAll(cocok(l, "\\.([a-z][a-z-]+)")));
        Set<String> gaya = cocok(Files.readString(SUMBER.resolve("static/css/app.css")), "\\.([a-z][a-z-]+)");
        assertThat(janji).hasSizeGreaterThan(30);
        assertThat(gaya).containsAll(janji);
    }

    @Test
    void semuaGayaDiLapisanDasar() throws IOException {
        String css = Files.readString(SUMBER.resolve("static/css/app.css")).replaceAll("(?s)/\\*.*?\\*/", "").strip();
        assertThat(css).startsWith("@layer dasar {");
        int dalam = 0;
        for (int i = 0; i < css.length() - 1; i++) {
            dalam += css.charAt(i) == '{' ? 1 : css.charAt(i) == '}' ? -1 : 0;
            assertThat(dalam == 0 && i > css.indexOf('{')).as("lapisan ditutup sebelum akhir, di " + i).isFalse();
        }
    }

    @Test
    void halamanTidakMemuatGayaSendiri() throws IOException {
        try (Stream<Path> s = Files.walk(SUMBER.resolve("templates"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".html")).toList()) {
                assertThat(Files.readString(p)).as(p.toString()).doesNotContain("style=").doesNotContain("<style");
            }
        }
    }
}
