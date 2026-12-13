package id.ac.tazkia.tatakelola.organisasi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The approval scenarios TS-45 to TS-51 (docs/modules/01-organization/test-scenarios.md), against
 * the services, on the imported history with the statute's routes: the Ketua (Rina) proposes, the
 * Senate (its chair, Gita) considers appointments to the statute's positions, the Foundation (its
 * chair, Hadi, an external person) decides through an administrator who records its decree.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
class SkenarioPersetujuanTest {

    @org.springframework.beans.factory.annotation.Autowired
    HakAkses hak;

    /** Module 12, TB-20. */
    @Autowired
    BerandaPersetujuan beranda;
    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah impor;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;
    UUID pemasang;

    @BeforeEach
    void sejarah() {
        SejarahContoh.kosongkan(db);
        h = SejarahContoh.impor(impor);
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        pemasang = Pelaku.wajib();
    }

    @AfterEach
    void kosongkan() {
        SejarahContoh.kosongkan(db);
    }

    /** A signed-in person, with the roles given. */
    Pengguna pengguna(String ref, Peran... peran) {
        UUID orang = h.id(ref);
        record Orang(String nama, String email) {}
        Orang o = db.sql("select nama, email from orang where id = ?").param(orang).query(Orang.class).single();
        return new Pengguna(uji.akun(orang), orang, o.nama(), o.email(), Set.of(peran), hak.izin(Set.of(peran)));
    }

    /** The installation account as organization data administrator, the usual submitter here. */
    Pengguna pemasang() {
        Set<Peran> peran = Set.of(Peran.ADMIN_ORGANISASI, Peran.ADMIN_SISTEM);
        return new Pengguna(pemasang, null, "Administrator instalasi", null, peran, hak.izin(peran));
    }

    void sebagai(Pengguna p, Runnable kerja) {
        Pelaku.sebagai(p.akunId(), () -> {
            kerja.run();
            return null;
        });
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    UUID drafSdm() {
        UUID id = perubahan.buatDraf(new Perubahan(null, "Bagian SDM menjadi Bagian Kepegawaian", LocalDate.of(2027, 1, 1),
            "hari", "sk", "SK uji", "persetujuan"));
        perubahan.tambahItem(id, new ItemPerubahan.GantiNamaUnit(h.id("sdm"), "SDM", "Bagian Kepegawaian"));
        return id;
    }

    List<String> langkahTertunda(UUID id) {
        return persetujuan.langkah(id).stream().filter(l -> l.keputusan() == null)
            .map(l -> l.peran() + ":" + l.jabatan()).toList();
    }

    List<String> pemberitahuan(String ref) {
        return db.sql("select teks from pemberitahuan where orang_id = ? order by waktu, id").param(h.id(ref))
            .query(String.class).list();
    }

    @Test
    void ts45RuteGantiNamaTanpaSenat() {
        UUID id = drafSdm();
        persetujuan.ajukan(id);
        assertThat(perubahan.status(id)).isEqualTo("diajukan");
        assertThat(langkahTertunda(id)).containsExactly("usul:Ketua", "putusan:Ketua Yayasan Tazkia Cendekia");
    }

    @Test
    void ts46PengangkatanKpsMelaluiSenat() {
        UUID id = perubahan.buatDraf(new Perubahan(null, "KPS SI definitif", LocalDate.of(2027, 1, 1), "hari", "sk",
            "SK uji", "persetujuan"));
        perubahan.tambahItem(id, new ItemPerubahan.Angkat(h.id("kps_si"), h.id("agus"), "definitif", null));
        assertThat(persetujuan.ruteHariIni(id)).extracting(l -> l.peran() + ":" + l.jabatan())
            .containsExactly("usul:Ketua", "pertimbangan:Ketua Senat", "putusan:Ketua Yayasan Tazkia Cendekia");
    }

    @Test
    void ts47LangkahUsulDitawarkanKepadaPlhKetua() {
        JamUji.pada(LocalDateTime.of(2026, 5, 13, 10, 0));
        UUID id = drafSdm();
        persetujuan.ajukan(id);
        Pengguna budi = pengguna("budi");
        Pengguna rina = pengguna("rina");
        assertThat(persetujuan.tugas(budi)).extracting(LayananPersetujuan.Tugas::perubahanId).containsExactly(id);
        assertThat(persetujuan.tugas(rina)).isEmpty();
        assertThat(beranda.tugas(budi, LocalDate.now(JamUji.JAM), null)).singleElement()
            .satisfies(x -> assertThat(x.tautan()).isEqualTo("/perubahan/" + id));
        assertThat(beranda.tugas(rina, LocalDate.now(JamUji.JAM), null)).isEmpty();
        ditolak("bukan_giliran", () -> sebagai(rina, () -> persetujuan.putuskan(id, "setuju", null, null, rina)));

        sebagai(budi, () -> persetujuan.putuskan(id, "setuju", null, null, budi));
        LayananPersetujuan.LangkahTercatat usul = persetujuan.langkah(id).getFirst();
        assertThat(usul.pelaku()).isEqualTo("Budi Contoh");
        assertThat(usul.sebagai()).isEqualTo("Plh. Ketua");
        assertThat(perubahan.status(id)).isEqualTo("dalam_persetujuan");
    }

    @Test
    void ts48KembalikanTanpaCatatanDanPengajuMenyetujuiDitolak() {
        Pengguna rina = pengguna("rina", Peran.ADMIN_ORGANISASI);
        UUID id = drafSdm();
        sebagai(rina, () -> persetujuan.ajukan(id));
        ditolak("pengaju_tidak_memutuskan", () -> sebagai(rina, () -> persetujuan.putuskan(id, "setuju", null, null, rina)));

        UUID lain = drafSdm();
        persetujuan.ajukan(lain);
        ditolak("catatan_wajib", () -> sebagai(rina, () -> persetujuan.putuskan(lain, "kembalikan", " ", null, rina)));
        assertThat(perubahan.status(lain)).isEqualTo("diajukan");
    }

    @Test
    void ts49PerubahanTerajukanTidakDapatDiubahSampaiDikembalikan() {
        Pengguna wati = pengguna("wati", Peran.ADMIN_ORGANISASI);
        Pengguna rina = pengguna("rina");
        UUID id = drafSdm();
        sebagai(wati, () -> persetujuan.ajukan(id));
        ItemPerubahan lagi = new ItemPerubahan.GantiNamaUnit(h.id("lab"), "LAB", "Laboratorium Terpadu");
        ditolak("perubahan_bukan_draf", () -> perubahan.tambahItem(id, lagi));

        sebagai(rina, () -> persetujuan.putuskan(id, "setuju", null, null, rina));
        // The Foundation's chair is external: the administrator records its decision, here a return.
        sebagai(wati, () -> persetujuan.putuskan(id, "kembalikan", "Sertakan laboratorium", "Surat Yayasan uji", wati));
        assertThat(perubahan.status(id)).isEqualTo("draf");
        assertThat(pemberitahuan("wati")).last().asString().contains("dikembalikan: Sertakan laboratorium");

        perubahan.tambahItem(id, lagi);
        sebagai(wati, () -> persetujuan.ajukan(id));
        assertThat(persetujuan.langkah(id)).filteredOn(l -> l.putaran() == 2)
            .extracting(LayananPersetujuan.LangkahTercatat::keputusan).containsOnlyNulls();
        assertThat(persetujuan.langkah(id)).filteredOn(l -> l.putaran() == 1)
            .extracting(LayananPersetujuan.LangkahTercatat::keputusan).containsExactly("setuju", "kembalikan");
    }

    @Test
    void ts50RuteCatatSajaHanyaUntukYayasan() {
        UUID ilham = Uuid7.baru();
        Perubahan ketuaBaru = new Perubahan(null, "Ketua Yayasan baru", LocalDate.of(2027, 1, 1), "hari", "bukti_lain",
            "Akta yayasan uji", "catat_saja");
        List<ItemPerubahan> yayasan = List.of(
            new ItemPerubahan.CatatOrang(ilham, "eksternal", "Ilham Contoh", "ilham@contoh.invalid", "000-0000-0000",
                null, null, null, null),
            new ItemPerubahan.Akhiri(h.id("ketua_ytc"), h.id("hadi")),
            new ItemPerubahan.Angkat(h.id("ketua_ytc"), ilham, "definitif", null));
        UUID id = perubahan.berlakukanLangsung(ketuaBaru, yayasan);
        assertThat(perubahan.status(id)).isEqualTo("diberlakukan");
        assertThat(persetujuan.langkah(id)).isEmpty();

        List<ItemPerubahan> campur = List.of(new ItemPerubahan.UbahGelar(ilham, "Dr.", null),
            new ItemPerubahan.GantiNamaUnit(h.id("sdm"), "SDM", "Bagian Kepegawaian"));
        ditolak("catat_saja_bukan_yayasan", () -> perubahan.berlakukanLangsung(
            new Perubahan(null, "Campuran", LocalDate.of(2027, 2, 1), "hari", "bukti_lain", "Akta uji", "catat_saja"), campur));
    }

    @Test
    void ts51PemberitahuanSetiapLangkah() {
        Pengguna wati = pengguna("wati", Peran.ADMIN_ORGANISASI);
        db.sql("""
                insert into peran_orang (id, orang_id, peran, diberikan_pada, alasan_beri)
                values (?, ?, 'admin_organisasi', now(), 'Uji')""").params(Uuid7.baru(), h.id("wati")).update();
        Pengguna rina = pengguna("rina");
        UUID id = drafSdm();
        sebagai(wati, () -> persetujuan.ajukan(id));
        assertThat(pemberitahuan("rina")).singleElement().asString().contains("menunggu usulan Ketua");

        sebagai(rina, () -> persetujuan.putuskan(id, "setuju", null, null, rina));
        assertThat(pemberitahuan("wati")).singleElement().asString()
            .contains("menunggu putusan Ketua Yayasan Tazkia Cendekia").contains("atas nama");

        sebagai(wati, () -> persetujuan.putuskan(id, "setuju", null, "SK Yayasan uji", wati));
        assertThat(perubahan.status(id)).isEqualTo("diberlakukan");
        assertThat(pemberitahuan("wati")).last().asString().contains("disetujui dan diberlakukan");
        LayananPersetujuan.LangkahTercatat putusan = persetujuan.langkah(id).getLast();
        assertThat(putusan.atasNama()).isTrue();
        assertThat(putusan.sebagai()).isEqualTo("Ketua Yayasan Tazkia Cendekia");
        assertThat(putusan.rujukan()).isEqualTo("SK Yayasan uji");

        UUID tolak = drafSdm();
        sebagai(wati, () -> persetujuan.ajukan(tolak));
        sebagai(rina, () -> persetujuan.putuskan(tolak, "tolak", "Tidak sesuai SOTK", null, rina));
        assertThat(perubahan.status(tolak)).isEqualTo("ditolak");
        assertThat(pemberitahuan("wati")).last().asString().contains("ditolak: Tidak sesuai SOTK");
    }

    @Test
    void rujukanWajibUntukSenatDanAtasNama() {
        Pengguna wati = pengguna("wati", Peran.ADMIN_ORGANISASI);
        Pengguna rina = pengguna("rina");
        UUID id = drafSdm();
        sebagai(wati, () -> persetujuan.ajukan(id));
        sebagai(rina, () -> persetujuan.putuskan(id, "setuju", null, null, rina));
        ditolak("rujukan_wajib", () -> sebagai(wati, () -> persetujuan.putuskan(id, "setuju", null, null, wati)));
        Pengguna eko = pengguna("eko");
        ditolak("bukan_giliran", () -> sebagai(eko, () -> persetujuan.putuskan(id, "setuju", null, "SK", eko)));
    }

    @Test
    void pengajuMenarikPengajuan() {
        Pengguna wati = pengguna("wati", Peran.ADMIN_ORGANISASI);
        UUID id = drafSdm();
        sebagai(wati, () -> persetujuan.ajukan(id));
        ditolak("hanya_pengaju_menarik", () -> persetujuan.tarik(id, pemasang()));
        sebagai(wati, () -> persetujuan.tarik(id, wati));
        assertThat(perubahan.status(id)).isEqualTo("ditarik");
        assertThat(persetujuan.tugas(pengguna("rina"))).isEmpty();
    }

    @Test
    void ruteBelumAdaMenolakPengajuan() {
        db.sql("delete from rute_persetujuan where jenis_item = 'ganti_nama_unit'").update();
        UUID id = drafSdm();
        ditolak("rute_tidak_ada", () -> persetujuan.ajukan(id));
        ditolak("perlu_persetujuan", () -> perubahan.berlakukan(id));
    }

    @Test
    void ruteDiubahMelaluiPerubahan() {
        uji.berlakukan(new Perubahan(null, "Rute rename tanpa yayasan", LocalDate.of(2026, 12, 1), "hari", "sk",
                "Statuta perubahan uji", "persetujuan"),
            List.of(new ItemPerubahan.TetapkanRute(List.of("ganti_nama_unit"), null, h.id("ketua"), null, h.id("ketua"))));
        assertThat(persetujuan.ruteHariIni(drafSdm())).extracting(l -> l.peran() + ":" + l.jabatan())
            .containsExactly("usul:Ketua", "putusan:Ketua");
        ditolak("rute_jenis_item_tidak_dikenal", () -> uji.berlakukan(new Perubahan(null, "Rute salah",
                LocalDate.of(2026, 12, 2), "hari", "sk", "uji", "persetujuan"),
            List.of(new ItemPerubahan.TetapkanRute(List.of("bukan_butir"), null, h.id("ketua"), null, h.id("ketua")))));
    }
}
