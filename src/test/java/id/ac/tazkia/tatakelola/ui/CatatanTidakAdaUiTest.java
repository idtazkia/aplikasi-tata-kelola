package id.ac.tazkia.tatakelola.ui;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** TU-77: every page of a record, read from the controllers themselves, opened with an id that does not exist. */
class CatatanTidakAdaUiTest extends SejarahUiTestBase {

    /** Pages that answer 400 without a parameter. */
    private static final Map<String, String> PARAMETER = Map.of(
        "/kegiatan/{id}/naskah/baru", "?jenisArtefak=berita_acara",
        "/perubahan/{id}/item/baru", "?jenis=buat_unit");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping pemetaan;

    private final List<Izin> ditambahkan = new ArrayList<>();

    /** One person who may open every page, so that no answer is about permissions. */
    @BeforeEach
    void semuaIzin() {
        for (Izin i : Izin.values()) {
            if (db.sql("insert into peran_izin (peran, izin, di_menu) values (?, ?, false) on conflict do nothing")
                    .params(Peran.ADMIN_ORGANISASI.kode(), i.name()).update() == 1) {
                ditambahkan.add(i);
            }
        }
    }

    @AfterEach
    void izinSemula() {
        ditambahkan.forEach(i -> db.sql("delete from peran_izin where peran = ? and izin = ?")
            .params(Peran.ADMIN_ORGANISASI.kode(), i.name()).update());
    }

    @Test
    void tu77AlamatLamaMenjawab404() {
        masukSebagaiAdmin();
        List<String> pola = pemetaan.getHandlerMethods().keySet().stream()
            .filter(i -> i.getMethodsCondition().getMethods().contains(RequestMethod.GET))
            .flatMap(i -> i.getPathPatternsCondition().getPatternValues().stream())
            .filter(p -> p.contains("{") && !p.startsWith("/api/") && !p.equals("/ringkasan/{tahun}")).sorted().toList();
        assertThat(pola).hasSizeGreaterThan(50);

        Map<String, Integer> lain = new TreeMap<>();
        for (String p : pola) {
            String alamat = p.replaceAll("\\{(kode|alamat|jenis)}", "TIDAK-ADA").replaceAll("\\{(tahun|urutan)}", "1")
                .replaceAll("\\{[^}]+}", Uuid7.baru().toString());
            int status = page.request().get(url(alamat) + PARAMETER.getOrDefault(p, "")).status();
            if (status != 404) {
                lain.put(p, status);
            }
        }
        assertThat(lain).as("alamat yang tidak menjawab 404").isEmpty();
    }
}
