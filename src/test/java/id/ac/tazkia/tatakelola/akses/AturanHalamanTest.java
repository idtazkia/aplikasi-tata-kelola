package id.ac.tazkia.tatakelola.akses;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.bersama.Izin;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** TU-06: every address the application answers has a permission, read from the controllers themselves. */
@SpringBootTest
@Import(TestcontainersConfig.class)
class AturanHalamanTest {

    /** Sign-in, one's own access, the error page, and the two callers that are not persons. */
    private static final Set<String> LAIN = Set.of("/masuk", "/saya", "/error", "/tawqi/webhook");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping pemetaan;

    private record Alamat(String metode, String pola) {
    }

    private List<Alamat> alamat() {
        List<Alamat> hasil = new ArrayList<>();
        pemetaan.getHandlerMethods().keySet().forEach(i -> i.getPathPatternsCondition().getPatternValues().stream()
            .filter(p -> !LAIN.contains(p) && !p.startsWith("/api/v1/integrasi")).forEach(p -> {
                Set<RequestMethod> metode = i.getMethodsCondition().getMethods();
                metode.forEach(m -> hasil.add(new Alamat(m.name(), p)));
            }));
        return hasil;
    }

    private static Optional<List<Izin>> izin(Alamat a) {
        String jalur = a.pola().replaceAll("\\{[^}]+}", "x");
        MockHttpServletRequest req = new MockHttpServletRequest(a.metode(), jalur);
        req.setServletPath(jalur);
        return AturanHalaman.untuk(jalur.startsWith("/api/") ? AturanHalaman.api() : AturanHalaman.halaman(), req);
    }

    @Test
    void tu06SetiapAlamatPunyaAturan() {
        assertThat(alamat()).hasSizeGreaterThan(300);
        assertThat(alamat()).allSatisfy(a -> assertThat(izin(a)).as(a.toString()).isPresent());
    }

    /** A permission to read never opens an address that writes. */
    @Test
    void tu06MenulisBukanIzinMembaca() {
        assertThat(alamat()).filteredOn(a -> !a.metode().equals("GET") && !a.pola().equals("/pemberitahuan/dibaca"))
            .allSatisfy(a -> assertThat(izin(a).orElseThrow()).as(a.toString()).noneMatch(i -> i.name().startsWith("LIHAT_")));
    }

    /** Every menu entry leads to a page its own permission opens. */
    @Test
    void tu20EntriMenuMembukaHalamannya() {
        for (Izin i : Izin.values()) {
            if (i.alamat() != null) {
                assertThat(izin(new Alamat("GET", i.alamat().replaceAll("\\?.*", "")))).as(i.name())
                    .hasValueSatisfying(x -> assertThat(x).contains(i));
            }
        }
    }
}
