package id.ac.tazkia.tatakelola.akses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananKoreksi;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;

/**
 * The Access scenarios with no page of their own (docs/modules/02-access/test-scenarios.md): the
 * 12-hour limit, which no browser test can wait for; the configuration's grant; and the rules the
 * database enforces. The first administrator is Sari Contoh here, an employee in the history, for
 * TA-10; the browser tests use an email outside the history.
 */
@SpringBootTest(properties = "tatakelola.akses.admin-awal=sari@contoh.invalid")
@Import(TestcontainersConfig.class)
class SkenarioAksesTest {

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah impor;
    @Autowired
    LayananMasuk masuk;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananKoreksi koreksi;
    @Autowired
    KueriAkses kueri;
    @Autowired
    Jejak jejak;
    @Autowired
    Clock jam;
    @Autowired
    LayananPersetujuan persetujuan;

    ImporSejarah.Hasil h;
    UUID pemasang;

    @BeforeEach
    void sejarah() throws IOException {
        DataUji.kosongkan(db);
        pemasang = DataUji.pasangPelaku(db);
        try (InputStream in = getClass().getResourceAsStream("/organisasi/sejarah-contoh.yaml")) {
            h = impor.impor(in);
        }
    }

    @AfterEach
    void kosongkan() {
        SecurityContextHolder.clearContext();
        DataUji.kosongkan(db);
    }

    static LayananMasuk.Klaim klaim(String email) {
        return new LayananMasuk.Klaim(email, email, true, "contoh.invalid");
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).isEqualTo(aturan));
    }

    /** A request of a signed-in account through the authority filter, signed in {@code lalu} ago. */
    MockHttpServletResponse permintaan(UUID akun, Duration lalu, boolean htmx, MockFilterChain rantai)
            throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/organisasi");
        MockHttpSession sesi = new MockHttpSession();
        sesi.setAttribute(FilterPengguna.MASUK_PADA, Instant.now(jam).minus(lalu));
        req.setSession(sesi);
        if (htmx) {
            req.addHeader("HX-Request", "true");
        }
        OidcIdToken token = new OidcIdToken("token", Instant.now(), Instant.now().plusSeconds(60), Map.of("sub", "uji"));
        SecurityContextHolder.getContext().setAuthentication(
            new OAuth2AuthenticationToken(new PenggunaOidc(akun, token, null), List.of(), "google"));
        MockHttpServletResponse res = new MockHttpServletResponse();
        new FilterPengguna(kueri, jejak, jam).doFilter(req, res, rantai);
        return res;
    }

    @Test
    void ta07SesiBerakhirSetelah12Jam() throws Exception {
        UUID eko = masuk.terima(klaim("eko@contoh.invalid"));

        MockFilterChain lanjut = new MockFilterChain();
        permintaan(eko, Duration.ofHours(11).plusMinutes(59), false, lanjut);
        assertThat(lanjut.getRequest()).isNotNull();
        assertThat(((Pengguna) lanjut.getRequest().getAttribute(Pengguna.ATRIBUT)).nama()).isEqualTo("Eko Contoh");

        MockFilterChain berhenti = new MockFilterChain();
        MockHttpServletResponse res = permintaan(eko, Duration.ofHours(12).plusMinutes(1), false, berhenti);
        assertThat(res.getRedirectedUrl()).isEqualTo("/masuk?habis");
        assertThat(berhenti.getRequest()).isNull();
    }

    @Test
    void ta17SesiDiblokirPadaPermintaanHtmx() throws Exception {
        UUID eko = masuk.terima(klaim("eko@contoh.invalid"));
        db.sql("insert into blokir_masuk (id, orang_id, dari, oleh, alasan) values (?, ?, now(), ?, 'Keluar')")
            .params(Uuid7.baru(), h.id("eko"), pemasang).update();

        MockHttpServletResponse res = permintaan(eko, Duration.ofMinutes(5), true, new MockFilterChain());
        assertThat(res.getStatus()).isEqualTo(204);
        assertThat(res.getHeader("HX-Redirect")).isEqualTo("/masuk?ditolak=diblokir");
    }

    @Test
    void ta05SurelBerubahDiGoogleDitolakSampaiDikoreksi() {
        UUID eko = masuk.terima(klaim("eko@contoh.invalid"));
        LayananMasuk.Klaim surelBaru = new LayananMasuk.Klaim("eko@contoh.invalid", "eko.baru@contoh.invalid", true,
            "contoh.invalid");
        assertThatThrownBy(() -> masuk.terima(surelBaru))
            .isInstanceOfSatisfying(MasukDitolak.class, d -> assertThat(d.kode).isEqualTo("akun_tidak_cocok"));

        koreksi.koreksi("orang", h.id("eko"), "email", "eko.baru@contoh.invalid", "Surel kantor diganti");
        assertThat(masuk.terima(surelBaru)).isEqualTo(eko);
    }

    @Test
    void ta10AdministratorAwalPegawaiMendapatPeranDariKonfigurasi() {
        masuk.terima(klaim("sari@contoh.invalid"));
        masuk.terima(klaim("sari@contoh.invalid"));

        assertThat(db.sql("""
                select diberikan_oleh is null from peran_orang
                where orang_id = ? and peran = 'admin_sistem' and dicabut_pada is null""")
            .param(h.id("sari")).query(Boolean.class).list()).containsExactly(true);
        assertThat(db.sql("select count(*) from jejak where kapasitas = 'konfigurasi' and aksi = 'beri_peran'")
            .query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void a1AkunInstalasiTertautKePegawaiDenganSurelAdministratorAwal() {
        UUID akun = masuk.terima(new LayananMasuk.Klaim(DataUji.SUBJEK_PEMASANG, "sari@contoh.invalid", true,
            "contoh.invalid"));
        assertThat(akun).isEqualTo(pemasang);
        assertThat(db.sql("select orang_id from akun where id = ?").param(akun).query(UUID.class).single())
            .isEqualTo(h.id("sari"));
    }

    @Test
    void ta20BarisMencatatPembuatDanPengubahnya() {
        UUID eko = masuk.terima(klaim("eko@contoh.invalid"));
        UUID budi = masuk.terima(klaim("budi@contoh.invalid"));

        UUID draf = Pelaku.sebagai(eko, () -> perubahan.buatDraf(
            new Perubahan(null, "Draf uji", LocalDate.of(2026, 12, 1), "hari", "sk", "SK uji", "persetujuan")));
        Pelaku.sebagai(budi, () -> {
            perubahan.tarik(draf);
            return null;
        });

        record Pencatat(UUID dibuatOleh, OffsetDateTime dibuatPada, UUID diubahOleh, OffsetDateTime diubahPada) {}
        Pencatat p = db.sql("select dibuat_oleh, dibuat_pada, diubah_oleh, diubah_pada from perubahan where id = ?")
            .param(draf).query(Pencatat.class).single();
        assertThat(p.dibuatOleh()).isEqualTo(eko);
        assertThat(p.diubahOleh()).isEqualTo(budi);
        assertThat(p.dibuatPada()).isNotNull();
        assertThat(p.diubahPada()).isNotNull();
    }

    @Test
    void ta21PenulisanTanpaPelakuDitolak() {
        List<UUID> jenis = db.sql("select id from jenis_unit order by kode limit 2").query(UUID.class).list();
        Pelaku.hapus();
        ditolak("pelaku_tidak_diketahui", () -> koreksi.izinkanInduk(jenis.get(0), jenis.get(1)));
    }

    @Test
    void ta23JejakTidakDapatDiubahAtauDihapus() {
        UUID entri = db.sql("select id from jejak where aksi = 'impor'").query(UUID.class).single();
        ditolak("jejak_tidak_diubah", () -> ubah("update jejak set uraian = 'diubah' where id = ?", entri));
        ditolak("jejak_tidak_diubah", () -> ubah("delete from jejak where id = ?", entri));
    }

    private void ubah(String sql, UUID id) {
        try {
            db.sql(sql).param(id).update();
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }

    @Test
    void ta24OrangYangPernahMasukTidakDihapusSebagaiSalahInput() {
        UUID rudi = Uuid7.baru();
        new PersetujuanUji(db, perubahan, persetujuan).berlakukan(
            new Perubahan(null, "Pegawai baru", LocalDate.of(2026, 12, 1), "hari", "sk", "SK uji", "persetujuan"),
            List.of(new ItemPerubahan.CatatOrang(rudi, "pegawai", "Rudi Contoh", "rudi@contoh.invalid", "000-0000-0000",
                "T-0100", null, null, null)));
        masuk.terima(klaim("rudi@contoh.invalid"));

        ditolak("akun_orang_id_fkey", () -> koreksi.hapusOrang(rudi));
    }
}
