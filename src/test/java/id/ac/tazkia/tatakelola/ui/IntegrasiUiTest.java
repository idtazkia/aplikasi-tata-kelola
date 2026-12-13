package id.ac.tazkia.tatakelola.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.integrasi.LayananAplikasi;
import id.ac.tazkia.tatakelola.integrasi.LayananPermintaan;
import id.ac.tazkia.tatakelola.integrasi.PemrosesIntegrasi;
import id.ac.tazkia.tatakelola.integrasi.PermintaanUji;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pages of the Integration module (TI-60, TI-61, TI-70, TI-71): registering an application, the
 * requests it sent, and what an employee sees of a closed document.
 */
class IntegrasiUiTest extends SejarahUiTestBase {

    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananAplikasi aplikasi;
    @Autowired
    LayananPermintaan permintaan;
    @Autowired
    PemrosesIntegrasi pemroses;

    @BeforeEach
    void register() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/register/register-contoh.yaml")) {
            imporRegister.impor(in);
        }
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        TawqiUji.kosongkan();
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Budi Contoh", "budi@contoh.invalid", true);
    }

    @AfterEach
    void tawqi() {
        TawqiUji.kosongkan();
    }

    String kunci() {
        UUID id = aplikasi.daftarkan(new LayananAplikasi.Isian("siakad", "SIAKAD Contoh", h.id("lina"),
            "http://localhost:1/callback", true, false));
        aplikasi.beriIzin(id, "S", "WK1", "AK");
        aplikasi.beriIzin(id, "SK", "KET", "AK");
        return aplikasi.buatKunci(id, "Produksi", LocalDate.of(2027, 6, 30));
    }

    UUID minta(String kunci, Map<String, Object> badan) throws Exception {
        JsonMapper json = JsonMapper.builder().build();
        HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(url("/api/v1/integrasi/naskah")))
            .header("Authorization", "Bearer " + kunci).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(badan))).build(), HttpResponse.BodyHandlers.ofString());
        org.assertj.core.api.Assertions.assertThat(r.statusCode()).as(r.body()).isEqualTo(201);
        return UUID.fromString(json.readTree(r.body()).get("id").asString());
    }

    Locator tabel(String nama) {
        return page.getByRole(AriaRole.TABLE, new Page.GetByRoleOptions().setName(nama).setExact(true));
    }

    private void tab(String nav, String nama) {
        Locator tab = page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName(nav))
            .getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName(nama));
        tab.click();
        assertThat(tab).hasAttribute("aria-current", "page");
    }

    private void bagian(String nama) {
        tab("Bagian aplikasi", nama);
    }

    private void kelompok(String nama) {
        tab("Kelompok permintaan", nama);
    }

    @Test
    void daftarkanAplikasi() {
        akses.beriPeran(h.id("wati"), Peran.ADMIN_SISTEM, "Administrator sistem");
        masuk(ADMIN);
        page.navigate(url("/akses"));
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Aplikasi lain")).click();
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Daftarkan aplikasi").setExact(true)).click();
        page.getByLabel("Nama aplikasi").fill("SIAKAD Contoh");
        page.locator("#kode").fill("siakad");
        page.locator("#penanggungJawab").selectOption(new SelectOption().setLabel("Lina Contoh"));
        page.locator("#urlCallback").fill("siakad.contoh.invalid");
        klik("Daftarkan aplikasi");
        assertThat(page.getByRole(AriaRole.ALERT)).containsText("Alamat callback harus lengkap");
        assertThat(page.locator("#kode")).hasValue("siakad");
        page.locator("#urlCallback").fill("http://siakad.contoh.invalid/callback");
        page.getByLabel("Boleh membaca unit").check();
        klik("Daftarkan aplikasi");
        assertThat(page.locator(".peringatan code")).hasText(java.util.regex.Pattern.compile("^cb_.{43}$"));

        bagian("Izin naskah");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Beri izin").setExact(true)).click();
        page.locator("#jenis").selectOption("S");
        page.locator("#penerbit").selectOption("WK1");
        page.locator("#klas").selectOption("AK");
        klik("Beri izin");
        assertThat(tabel("Izin")).containsText("WK1");
        assertThat(page.locator(".peringatan")).hasCount(0);

        bagian("Kunci");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Buat kunci").setExact(true)).click();
        page.getByLabel("Nama kunci").fill("Produksi");
        page.locator("#berakhir").fill("2027-06-30");
        klik("Buat kunci");
        assertThat(page.locator(".peringatan code")).hasText(java.util.regex.Pattern.compile("^ak_.{43}$"));
        page.reload();
        assertThat(page.locator(".peringatan")).hasCount(0);
        assertThat(tabel("Daftar kunci")).containsText("Aktif");
        page.onDialog(d -> d.accept());
        klik("Cabut kunci");
        assertThat(tabel("Daftar kunci")).containsText("Dicabut");
        klik("Ganti rahasia callback");
        assertThat(page.locator(".peringatan code")).hasText(java.util.regex.Pattern.compile("^cb_.{43}$"));
        bagian("Izin naskah");
        klik("Cabut izin");
        assertThat(page.getByText("Belum ada izin")).isVisible();
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Ubah data").setExact(true)).click();
        page.locator("#nama").fill("SIAKAD Baru");
        klik("Simpan");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("SIAKAD Baru"))).isVisible();

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Nonaktifkan").setExact(true)).click();
        page.getByLabel("Alasan").fill("Diganti");
        klik("Nonaktifkan aplikasi");
        assertThat(page.getByText("Dinonaktifkan 11 Januari 2027").first()).isVisible();
        page.navigate(url("/akses/jejak"));
        assertThat(page.getByText("Menonaktifkan aplikasi siakad")).isVisible();
        org.assertj.core.api.Assertions.assertThat(page.request().get(url("/permintaan")).status()).isEqualTo(403);
    }

    @Test
    void permintaanDanNaskahTertutup() throws Exception {
        String kunci = kunci();
        UUID surat = minta(kunci, PermintaanUji.keterangan("r-1"));
        UUID sk = minta(kunci, PermintaanUji.kalender("k-1"));
        masukSebagaiAdmin();
        page.navigate(url("/permintaan"));
        Locator perlu = page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Perlu tindakan"));
        assertThat(perlu).containsText("Periksa draf keputusan");
        kelompok("Semua permintaan");
        assertThat(tabel("Permintaan")).containsText("Keterangan aktif kuliah Putri Contoh");
        org.assertj.core.api.Assertions.assertThat(page.request().get(url("/permintaan/" + surat + "/berkas")).status()).isEqualTo(200);

        page.navigate(url("/permintaan/" + sk));
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Tolak permintaan").setExact(true)).click();
        page.getByLabel("Alasan").fill("Belum lengkap");
        klik("Tolak permintaan");
        assertThat(page.locator(".status.ditolak")).isVisible();
        pemroses.proses();
        page.navigate(url("/permintaan/" + sk));
        Locator kiriman = page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Pemberitahuan ke aplikasi"));
        assertThat(kiriman).containsText("Menunggu dikirim");
        assertThat(kiriman).containsText("ConnectException");
        for (int menit : new int[] {1, 5, 30, 120, 720, 1440}) {
            JamUji.pada(LocalDateTime.ofInstant(JamUji.JAM.instant(), JamUji.JAM.getZone()).plusMinutes(menit));
            pemroses.proses();
        }
        // The clock moved past the session's limit.
        masuk(ADMIN);
        page.navigate(url("/permintaan"));
        kelompok("Pemberitahuan gagal");
        klik("Kirim ulang");
        assertThat(page.getByRole(AriaRole.STATUS)).containsText("dikirim ulang");

        UUID nomor = permintaan.baris(surat).nomorId();
        page.navigate(url("/register/nomor/" + nomor));
        assertThat(page.getByText("SIAKAD Contoh")).isVisible();
        assertThat(page.getByText("Putri Contoh")).isVisible();

        masuk("joko@contoh.invalid");
        page.navigate(url("/register/nomor/" + nomor));
        assertThat(page.getByText("Tertutup")).isVisible();
        assertThat(page.getByText("Putri Contoh")).hasCount(0);
        page.navigate(url("/register?teks=001/S-WK1"));
        assertThat(tabel("Hasil pencarian")).containsText("Tertutup");
        // TU-41: the search field neither finds the number by its subject nor shows the subject.
        page.navigate(url("/cari?teks=Keterangan+aktif+kuliah"));
        assertThat(page.locator("main")).containsText("Tidak ada yang memuat");
        for (String jalur : new String[] {"/permintaan/" + surat, "/permintaan/" + surat + "/berkas", "/register/nomor/" + nomor + "/berkas"}) {
            org.assertj.core.api.Assertions.assertThat(page.request().get(url(jalur)).status()).as(jalur).isEqualTo(404);
        }
        org.assertj.core.api.Assertions.assertThat(page.request().get(url("/permintaan")).status()).isEqualTo(403);

        masuk("budi@contoh.invalid");
        page.navigate(url("/permintaan/" + surat));
        assertThat(page.getByText("Naskah yang dikirim untuk ditandatangani")).isVisible();
        assertThat(page.locator("main").getByText("Permintaan naskah")).hasCount(0);
    }
}
