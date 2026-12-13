package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** What every page has from the frame: theme, pages of a list, procedures of their own (Module 13, UI-40 to UI-45). */
class KerangkaUiTest extends SejarahUiTestBase {

    @Autowired
    LayananPerubahan perubahan;

    void perencanaan() {
        perubahan.berlakukanLangsung(new Perubahan(null, "Fungsi perencanaan", LocalDate.of(2027, 1, 1), "hari", "sk", "SOTK", "impor"),
            List.of(new ItemPerubahan.TugaskanFungsi("perencanaan", h.id("stmik"), null, h.id("wk1"), null)));
        id.ac.tazkia.tatakelola.JamUji.pada(java.time.LocalDateTime.of(2027, 3, 1, 9, 0));
    }

    void isiIndikator(String kode, String definisi) {
        page.getByLabel("Kode", new Page.GetByLabelOptions().setExact(true)).fill(kode);
        page.getByLabel("Nama").fill("Jumlah contoh " + kode);
        page.getByLabel("Definisi").fill(definisi);
        page.getByLabel("Berlaku mulai").fill("2027-01-01");
        page.getByLabel("Satuan").selectOption("jumlah");
    }

    @Test
    void temaInstalasiDimuatSesudahGayaDasar() {
        Response r = page.navigate(url("/masuk"));
        assertThat(page.locator(".pintu")).containsText("Institusi Contoh");
        // The example theme sets --utama; the button takes it although app.css names another colour.
        assertThat((String) page.evaluate("getComputedStyle(document.querySelector('a.tombol')).backgroundColor")).isEqualTo("rgb(20, 83, 45)");
        String css = page.locator("link[href*='/tema/tema-']").getAttribute("href");
        assertThat(css).as("alamat memuat hash isi").matches("/tema/tema-[0-9a-f]{32}\\.css");
        assertThat(page.request().get(url(css)).headers().get("cache-control")).contains("max-age=31536000");
        assertThat(r.headers().get("cache-control")).as("halaman tidak disimpan browser").contains("no-store");
    }

    @Test
    void formulirYangDitolakKembaliDenganIsiannya() {
        perencanaan();
        masuk("budi@contoh.invalid");
        page.navigate(url("/strategi/indikator"));
        assertThat(page.getByLabel("Definisi")).hasCount(0);
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Tambah indikator")).click();
        assertThat(page.locator("h1")).hasText("Tambah indikator");
        isiIndikator("kode salah", "Definisi yang panjang");
        klik("Tambah");
        assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
        assertThat(page.locator("h1")).hasText("Tambah indikator");
        assertThat(page.getByLabel("Definisi")).hasValue("Definisi yang panjang");
        assertThat(page.getByLabel("Satuan")).hasValue("jumlah");
        assertThat(page.getByLabel("Berlaku mulai")).hasValue("2027-01-01");

        page.getByLabel("Kode", new Page.GetByLabelOptions().setExact(true)).fill("IND-CONTOH");
        klik("Tambah");
        assertThat(page.getByRole(AriaRole.STATUS)).hasText("Indikator IND-CONTOH ditambahkan.");
    }

    @Test
    void isianMenurutPilihan() {
        perencanaan();
        masuk("budi@contoh.invalid");
        page.navigate(url("/strategi/indikator?aksi=tambah"));
        page.getByLabel("Metode").selectOption("lapor");
        assertThat(page.getByLabel("Parameter pengukur (JSON)")).isHidden();
        page.getByLabel("Metode").selectOption("hitung");
        assertThat(page.getByLabel("Parameter pengukur (JSON)")).isVisible();
        assertThat(page.getByLabel("Aplikasi sumber", new Page.GetByLabelOptions().setExact(true))).isDisabled();
    }

    @Test
    void tindakanHanyaUntukYangBerhak() {
        perencanaan();
        masuk("eko@contoh.invalid");
        page.navigate(url("/strategi/indikator"));
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Tambah indikator"))).hasCount(0);
        assertThat(page.navigate(url("/strategi/indikator?aksi=tambah")).status()).isEqualTo(403);
        assertThat(page.navigate(url("/strategi/indikator?aksi=tidakada")).status()).isEqualTo(404);
        // The browser reports the two refusals on its console.
        galatHalaman.clear();
    }

    @Test
    void halamanDaftarMembawaSaringan() {
        perencanaan();
        for (int i = 1; i <= 60; i++) {
            db.sql("""
                    insert into indikator (id, kode, nama, definisi, satuan, arah, metode, jenis_periode, jabatan_id, agregasi, arsip, berlaku)
                    values (?, ?, ?, 'd', 'jumlah', 'naik', 'lapor', 'tahun', ?, 'tidak_ada', false, daterange('2027-01-01', null))""")
                .params(id.ac.tazkia.tatakelola.bersama.Uuid7.baru(), "IND-%02d".formatted(i), (i <= 30 ? "Genap " : "Ganjil ") + i, h.id("wk1")).update();
        }
        masuk("budi@contoh.invalid");
        page.navigate(url("/strategi/indikator"));
        var daftar = page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Halaman daftar"));
        assertThat(daftar).containsText("1–25 dari 60");
        page.getByLabel("Kode, nama, atau penanggung jawab").fill("ganjil");
        klik("Tampilkan");
        assertThat(daftar).containsText("1–25 dari 30");
        daftar.getByRole(AriaRole.LINK, new com.microsoft.playwright.Locator.GetByRoleOptions().setName("Berikutnya")).click();
        assertThat(daftar).containsText("26–30 dari 30");
        assertThat(page.getByRole(AriaRole.TABLE).locator("tbody tr")).hasCount(5);
        assertThat(page.getByLabel("Kode, nama, atau penanggung jawab")).hasValue("ganjil");
        assertThat(page.navigate(url("/strategi/indikator?hal=0")).status()).isEqualTo(404);
        galatHalaman.clear();
    }

    /** On a phone the page opens on its content; the menu opens with a button. */
    @Test
    void menuDiLayarSempit() {
        masuk("budi@contoh.invalid");
        page.setViewportSize(390, 800);
        page.navigate(url("/strategi"));
        var menu = page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Menu utama"));
        var tombol = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Menu").setExact(true));
        assertThat(menu).not().isVisible();
        tombol.click();
        assertThat(menu).isVisible();
        tombol.click();
        assertThat(menu).not().isVisible();
        page.setViewportSize(1280, 800);
        assertThat(menu).isVisible();
        assertThat(tombol).not().isVisible();
    }
}
