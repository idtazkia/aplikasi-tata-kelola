package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import id.ac.tazkia.tatakelola.strategi.RantaiUji;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Strategy pages: a draft with its findings, the trace of a statement, the attainment report, and
 * a unit Renop sent to the head of the parent unit (docs/modules/08-strategy/test-scenarios.md).
 */
class StrategiUiTest extends SejarahUiTestBase {

    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananJenisKegiatan jenis;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananStrategi layanan;
    @Autowired
    KueriStrategi kueri;

    RantaiUji r;

    @BeforeEach
    void strategi() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        for (String berkas : List.of("/kegiatan/jenis-kegiatan.yaml", "/strategi/jenis-kegiatan-strategi.yaml")) {
            try (InputStream in = getClass().getResourceAsStream(berkas)) {
                jenis.impor(in.readAllBytes());
            }
        }
        perubahan.berlakukanLangsung(new Perubahan(null, "Fungsi perencanaan dan kepala TI", LocalDate.of(2027, 1, 1), "hari", "sk",
            "SOTK", "impor"), List.of(
                new ItemPerubahan.TugaskanFungsi("perencanaan", h.id("stmik"), null, h.id("wk1"), null),
                new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        JamUji.pada(LocalDateTime.of(2027, 3, 1, 9, 0));
        r = new RantaiUji(layanan, kueri, h, this::akun).muat("/strategi/rantai-contoh.yaml", LocalDate.of(2027, 1, 1));
    }

    /** The person's account as the browser sign-in creates it: the email is the Google subject in these tests. */
    UUID akun(String ref) {
        UUID orang = h.id(ref);
        return db.sql("select id from akun where orang_id = ?").param(orang).query(UUID.class).optional().orElseGet(() -> {
            String email = db.sql("select email from orang where id = ?").param(orang).query(String.class).single();
            UUID id = Uuid7.baru();
            db.sql("insert into akun (id, subjek, orang_id, instalasi, dibuat_pada) values (?, ?, ?, false, now())")
                .params(id, email, orang).update();
            return id;
        });
    }

    @Test
    void drafDanTemuannya() {
        masuk("budi@contoh.invalid");
        page.navigate(url("/strategi"));
        page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Rencana"))
            .getByRole(AriaRole.LINK, new com.microsoft.playwright.Locator.GetByRoleOptions().setName("RENSTRA-2027")).click();
        assertThat(page.locator("h1")).containsText("RENSTRA-2027");
        page.navigate(url("/strategi/versi/" + r.versi.get("RENSTRA-2027")));
        var temuan = page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Temuan"));
        assertThat(temuan).containsText("S2");
        assertThat(temuan).containsText("IND-AKREDITASI");
        assertThat(temuan).containsText("IND-PKM");

        klik("Periksa kemiripan");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("dugaan baru dicatat");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Temuan")))
            .containsText("Duplikat (Pemeriksaan kemiripan, Terbuka)");

        page.navigate(url("/strategi/temuan"));
        assertThat(page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName("Dugaan"))).containsText("IND-MOU");
    }

    @Test
    void jejakPernyataan() {
        // The downward trace follows plans in force; their adoption is the subject of other tests.
        DataUji.pasangPelaku(db);
        db.sql("""
                update versi_rencana set status = 'berlaku', berlaku = daterange('2027-01-01', null), disetujui_oleh = ?,
                       disetujui_pada = '2027-01-01' where status = 'draf'""").param(h.id("rina")).update();
        masuk("eko@contoh.invalid");
        page.navigate(url("/strategi/pernyataan/" + r.p("RENSTRA-2027", "S1")));
        assertThat(page.locator("h1")).hasText("RENSTRA-2027 S1");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Ke atas"))).containsText("T1");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Ke bawah"))).containsText("P1.1");
        assertThat(page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Ke bawah"))).containsText("B-TI1");
    }

    @Test
    void laporanCapaian() {
        masuk("budi@contoh.invalid");
        page.navigate(url("/strategi/capaian"));
        page.getByLabel("Periode (tahun, tahun akademik, atau semester)").fill("2027");
        page.getByLabel("Rencana yang berlaku pada").fill("2027-03-01");
        klik("Tampilkan");
        assertThat(page.locator("h1")).hasText("Laporan capaian 2027");
        assertThat(page.getByText("Tidak ada target untuk periode ini pada rencana yang berlaku.")).isVisible();
    }

    @Test
    void renopUnitDisetujuiKepalaInduk() {
        masuk("dedi@contoh.invalid");
        page.navigate(url("/strategi/versi/" + r.versi.get("RENOP-TI-2027")));
        klik("Ajukan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Rencana operasional diajukan ke kepala unit induk.");

        masuk("rina@contoh.invalid");
        page.navigate(url("/strategi/versi/" + r.versi.get("RENOP-TI-2027")));
        page.getByLabel("Catatan pengembalian").fill("B-TI2 perlu mitra");
        klik("Kembalikan");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Rencana operasional dikembalikan.");
        assertThat(page.locator("dl")).containsText("B-TI2 perlu mitra");

        masuk("dedi@contoh.invalid");
        page.navigate(url("/strategi/versi/" + r.versi.get("RENOP-TI-2027")));
        klik("Ajukan");
        masuk("rina@contoh.invalid");
        page.navigate(url("/strategi/versi/" + r.versi.get("RENOP-TI-2027")));
        diLayarSempit(page);
        klik("Setujui");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Rencana operasional disetujui dan berlaku.");
        assertThat(page.locator("dl")).containsText("Rina Contoh");
    }
}
