package id.ac.tazkia.tatakelola.akses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananPeran.Nilai;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.PemeriksaIzin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Roles, permissions, and the menu (docs/modules/13-user-interface/test-scenarios.md, step 1), on
 * the imported history: Rina is Ketua, Budi and Sari Wakil Ketua, Dedi heads TI, Fajar the LPM, Dewi
 * is its secretary, Gita chairs the Senate, Eko has no position.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
class SkenarioPeranTest {

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah impor;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;
    @Autowired
    LayananAkses akses;
    @Autowired
    LayananPeran layanan;
    @Autowired
    HakAkses hak;
    @Autowired
    MenuPengguna menu;
    @Autowired
    PemeriksaIzin pemeriksa;
    @Autowired
    PlatformTransactionManager tm;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        try (InputStream in = getClass().getResourceAsStream("/organisasi/sejarah-contoh.yaml")) {
            h = impor.impor(in);
        }
        perubahan.berlakukanLangsung(new Perubahan(null, "Kepala TI", LocalDate.of(2024, 2, 1), "hari", "sk", "SOTK", "impor"),
            List.of(new ItemPerubahan.TetapkanKepalaUnit(h.id("ti"), h.id("kps_ti"))));
        // The history records the other heads of units from 1 January 2027.
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        akses.beriPeran(h.id("tono"), Peran.ADMIN_SISTEM, "Pengelola akses");
        Pelaku.tetapkan(akun("tono"));
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
    }

    private UUID akun(String ref) {
        return uji.akun(h.id(ref));
    }

    private java.util.Set<Peran> peran(String ref) {
        return hak.peran(akun(ref));
    }

    private List<Izin> entri(String ref) {
        java.util.Set<Peran> p = peran(ref);
        return menu.untuk(new Pengguna(akun(ref), h.id(ref), ref, null, p, hak.izin(p)), "/", null).stream()
            .flatMap(g -> g.entri().stream()).map(MenuPengguna.Entri::izin).toList();
    }

    private void ubah(Peran peran, Izin izin, Nilai dari, Nilai ke) {
        Map<Izin, Nilai> semula = new EnumMap<>(Izin.class);
        Map<Izin, Nilai> baru = new EnumMap<>(Izin.class);
        semula.put(izin, dari);
        baru.put(izin, ke);
        layanan.simpan(peran, semula, baru);
    }

    private void ditolak(String aturan, Runnable kerja) {
        assertThatThrownBy(kerja::run).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).isEqualTo(aturan));
    }

    // --- Roles

    @Test
    void tu01PeranMengikutiJabatan() {
        assertThat(peran("eko")).containsExactly(Peran.PEGAWAI);
        assertThat(peran("rina")).containsExactlyInAnyOrder(Peran.PEGAWAI, Peran.PEJABAT, Peran.PEREKAM, Peran.KEPALA_UNIT, Peran.KETUA);
        assertThat(peran("budi")).containsExactlyInAnyOrder(Peran.PEGAWAI, Peran.PEJABAT, Peran.PEREKAM, Peran.WAKIL_KETUA);
        assertThat(peran("dedi")).containsExactlyInAnyOrder(Peran.PEGAWAI, Peran.PEJABAT, Peran.PEREKAM, Peran.KEPALA_UNIT);
        assertThat(peran("fajar")).contains(Peran.KEPALA_UNIT, Peran.PENJAMINAN_MUTU);
        // The function is carried by the unit: everyone with a position there carries it, and only one heads it.
        assertThat(peran("dewi")).contains(Peran.PENJAMINAN_MUTU).doesNotContain(Peran.KEPALA_UNIT);
        assertThat(peran("tono")).contains(Peran.ADMIN_SISTEM).doesNotContain(Peran.ADMIN_ORGANISASI);
    }

    @Test
    void tu02Plh() {
        // The absence of May 2026 is before the date the head of the institution is recorded from.
        db.sql("update kepala_unit set berlaku = daterange('2026-01-01', null) where unit_id = ?").param(h.id("stmik")).update();
        JamUji.pada(LocalDateTime.of(2026, 5, 12, 9, 0));
        assertThat(peran("budi")).contains(Peran.KETUA);
        assertThat(peran("rina")).doesNotContain(Peran.KETUA);
        JamUji.pada(LocalDateTime.of(2026, 5, 16, 9, 0));
        assertThat(peran("budi")).doesNotContain(Peran.KETUA);
        assertThat(peran("rina")).contains(Peran.KETUA);
    }

    @Test
    void tu03KetuaSenatBukanWakilKetua() {
        assertThat(peran("gita")).contains(Peran.PEJABAT).doesNotContain(Peran.WAKIL_KETUA, Peran.KEPALA_UNIT);
    }

    @Test
    void tu04FungsiSejakTanggalBerlaku() {
        JamUji.pada(LocalDateTime.of(2024, 2, 14, 9, 0));
        assertThat(peran("fajar")).doesNotContain(Peran.PENJAMINAN_MUTU);
        JamUji.pada(LocalDateTime.of(2024, 2, 15, 9, 0));
        assertThat(peran("fajar")).contains(Peran.PENJAMINAN_MUTU);
    }

    // --- The menu

    @Test
    void tu20JumlahEntri() {
        assertThat(entri("eko")).containsExactly(Izin.BERANDA, Izin.LIHAT_RINGKASAN, Izin.LIHAT_SURAT, Izin.LIHAT_BAHAN, Izin.LIHAT_ORANG, Izin.LIHAT_STRUKTUR, Izin.LIHAT_NOMOR,
            Izin.LIHAT_DOKUMEN_TERKENDALI, Izin.LIHAT_KEPUTUSAN, Izin.LIHAT_KEGIATAN, Izin.LIHAT_VMTS, Izin.LIHAT_DATA_RUJUKAN, Izin.LIHAT_KALENDER);
        assertThat(entri("dedi")).hasSize(32);
        assertThat(entri("rina")).hasSize(36);
        assertThat(entri("budi")).hasSize(37);
        assertThat(entri("fajar")).hasSize(40);
    }

    @Test
    void tu21KetuaTidakMerekam() {
        assertThat(entri("rina")).doesNotContain(Izin.SUSUN_KEPUTUSAN);
        assertThat(entri("dedi")).contains(Izin.SUSUN_KEPUTUSAN, Izin.CATAT_KEGIATAN);
        assertThat(hak.boleh(akun("rina"), Izin.SUSUN_KEPUTUSAN)).isTrue();
        assertThat(hak.boleh(akun("rina"), Izin.CATAT_KEGIATAN)).isTrue();
    }

    @Test
    void tu22FungsiTanpaPembawa() {
        // The LPM carries quality assurance; nobody carries planning.
        assertThat(entri("wati")).contains(Izin.LIHAT_INDIKATOR).doesNotContain(Izin.LIHAT_MONEV, Izin.LIHAT_RTM);
        JamUji.pada(LocalDateTime.of(2024, 2, 14, 9, 0));
        assertThat(entri("wati")).contains(Izin.LIHAT_INDIKATOR, Izin.LIHAT_MONEV, Izin.LIHAT_RTM);
        assertThat(hak.boleh(akun("wati"), Izin.LIHAT_MONEV)).isTrue();
    }

    @Test
    void tu23KelompokDanEntriKini() {
        java.util.Set<Peran> p = peran("eko");
        List<MenuPengguna.Grup> grup = menu.untuk(new Pengguna(akun("eko"), h.id("eko"), "Eko", null, p, hak.izin(p)),
            "/keputusan/abc", null);
        assertThat(grup).extracting(MenuPengguna.Grup::nama).containsExactly("", "Cari");
        assertThat(grup.getLast().entri()).filteredOn(MenuPengguna.Entri::kini).extracting(MenuPengguna.Entri::izin)
            .containsExactly(Izin.LIHAT_KEPUTUSAN);
        assertThat(MenuPengguna.kini("/strategi", "standar")).contains(Izin.LIHAT_STANDAR);
        assertThat(MenuPengguna.kini("/strategi", null)).contains(Izin.LIHAT_RENCANA);
        assertThat(MenuPengguna.kini("/mutu/auditi/x", null)).contains(Izin.LIHAT_AUDIT);
        assertThat(MenuPengguna.kini("/saya", null)).isEmpty();
    }

    // --- Changing a permission. Each test puts back what it changed: the table is not test data.

    @Test
    void tu10UbahIzin() {
        assertThat(hak.boleh(akun("eko"), Izin.LIHAT_RTM)).isTrue();
        ubah(Peran.PEGAWAI, Izin.LIHAT_RTM, Nilai.BOLEH, Nilai.MENU);
        try {
            assertThat(entri("eko")).contains(Izin.LIHAT_RTM);
            ubah(Peran.PEGAWAI, Izin.LIHAT_RTM, Nilai.MENU, Nilai.TIDAK);
            assertThat(hak.boleh(akun("eko"), Izin.LIHAT_RTM)).isFalse();
        } finally {
            ubah(Peran.PEGAWAI, Izin.LIHAT_RTM, layanan.matriks().get(Izin.LIHAT_RTM).get(Peran.PEGAWAI), Nilai.BOLEH);
        }
        assertThat(db.sql("select uraian from jejak where aksi = 'ubah_izin_peran' order by waktu, id").query(String.class).list())
            .containsExactly("Pegawai, izin Rapat tinjauan manajemen: boleh menjadi boleh, di menu",
                "Pegawai, izin Rapat tinjauan manajemen: boleh, di menu menjadi –",
                "Pegawai, izin Rapat tinjauan manajemen: – menjadi boleh");
    }

    @Test
    void tu11IzinTetap() {
        ditolak("izin_tetap", () -> ubah(Peran.ADMIN_SISTEM, Izin.KELOLA_PERAN, Nilai.MENU, Nilai.TIDAK));
        ditolak("izin_tetap", () -> ubah(Peran.ADMIN_SISTEM, Izin.KELOLA_AKSES, Nilai.MENU, Nilai.TIDAK));
    }

    @Test
    void tu12PeranTerakhir() {
        ditolak("izin_peran_terakhir", () -> ubah(Peran.ADMIN_ORGANISASI, Izin.IMPOR_SEJARAH, Nilai.MENU, Nilai.TIDAK));
        ditolak("izin_tanpa_halaman", () -> ubah(Peran.KETUA, Izin.KELOLA_MUTU, Nilai.TIDAK, Nilai.MENU));
        assertThat(pemeriksa.periksa()).isEmpty();
    }

    /** One value of the form is out of date: the other one is not saved either. */
    @Test
    void tu13SudahDiubahOrangLain() {
        Map<Izin, Nilai> semula = new EnumMap<>(Map.of(Izin.LIHAT_MONEV, Nilai.BOLEH, Izin.LIHAT_RTM, Nilai.TIDAK));
        Map<Izin, Nilai> baru = new EnumMap<>(Map.of(Izin.LIHAT_MONEV, Nilai.MENU, Izin.LIHAT_RTM, Nilai.MENU));
        ditolak("izin_berubah", () -> layanan.simpan(Peran.PEGAWAI, semula, baru));
        assertThat(layanan.matriks().get(Izin.LIHAT_MONEV).get(Peran.PEGAWAI)).isEqualTo(Nilai.BOLEH);
    }

    @Test
    void tu14HanyaAdminSistem() {
        Pelaku.tetapkan(akun("wati"));
        ditolak("bukan_admin_sistem", () -> ubah(Peran.PEGAWAI, Izin.LIHAT_RTM, Nilai.BOLEH, Nilai.MENU));
    }

    @Test
    void tu15TabelTidakCocok() {
        assertThat(salah("insert into peran_izin values ('pegawai', 'TERBANG', false)")).containsExactly("izin TERBANG tidak dikenal");
        assertThat(salah("insert into peran_izin values ('rektor', 'BERANDA', false)")).containsExactly("peran rektor tidak dikenal");
        assertThat(salah("delete from peran_izin where izin = 'IMPOR_SEJARAH'"))
            .containsExactly("izin IMPOR_SEJARAH tidak dimiliki peran mana pun");
        assertThat(salah("insert into peran_izin values ('ketua', 'KELOLA_MUTU', true)"))
            .containsExactly("izin KELOLA_MUTU tidak punya halaman, tetapi dipasang di menu ketua");
        assertThat(salah("update peran_izin set peran = 'ketua' where izin = 'KELOLA_PERAN'"))
            .containsExactly("izin KELOLA_PERAN harus dimiliki admin_sistem");
    }

    /** What the check at startup would say after {@code sql}, which is rolled back. */
    private List<String> salah(String sql) {
        return new TransactionTemplate(tm).execute(s -> {
            s.setRollbackOnly();
            db.sql(sql).update();
            try {
                pemeriksa.afterPropertiesSet();
                return List.<String>of();
            } catch (IllegalStateException e) {
                return List.of(e.getMessage().replace("Tabel peran_izin tidak cocok dengan kode: ", "").split("; "));
            }
        });
    }
}
