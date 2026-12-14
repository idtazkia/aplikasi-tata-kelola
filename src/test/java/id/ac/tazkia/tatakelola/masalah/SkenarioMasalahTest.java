package id.ac.tazkia.tatakelola.masalah;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.beranda.DaftarTugas;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.SumberMasalah.Jenis;
import id.ac.tazkia.tatakelola.masalah.LayananMasalah.Baris;
import id.ac.tazkia.tatakelola.masalah.LayananMasalah.Rinci;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.Akhiri;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan.Angkat;
import id.ac.tazkia.tatakelola.organisasi.LayananKoreksi;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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
 * The scenarios TM-01 to TM-11 of docs/modules/16-discrepancies/test-scenarios.md, on the example
 * history and archive register. Wati administers the data; Lina is given a problem.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
class SkenarioMasalahTest {

    static final LocalDate HARI_INI = LocalDate.of(2027, 1, 11);

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah imporSejarah;
    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;
    @Autowired
    LayananKoreksi koreksi;
    @Autowired
    LayananMasalah layanan;
    @Autowired
    DaftarTugas beranda;
    @Autowired
    Pemberitahuan pemberitahuan;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;
    Pengguna wati;
    Pengguna lina;

    @BeforeEach
    void mulai() {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        imporRegister.impor(sumber("/register/arsip-contoh.yaml"));
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        wati = uji.pengguna(h.id("wati"), Peran.PEGAWAI, Peran.ADMIN_ORGANISASI);
        lina = uji.pengguna(h.id("lina"), Peran.PEGAWAI);
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
    }

    static InputStream sumber(String jalur) {
        return SkenarioMasalahTest.class.getResourceAsStream(jalur);
    }

    List<Baris> jenis(Jenis j) {
        return layanan.terbuka().stream().filter(b -> b.masalah().jenis() == j).toList();
    }

    Baris satu(Jenis j) {
        return jenis(j).getFirst();
    }

    boolean ada(String kunci) {
        return layanan.terbuka().stream().anyMatch(b -> b.masalah().kunci().equals(kunci));
    }

    void berlakukan(String judul, ItemPerubahan... item) {
        uji.berlakukan(new Perubahan(null, judul, HARI_INI, "hari", "sk", "SK uji", "persetujuan"), List.of(item));
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    List<String> jejak(String aksi) {
        return db.sql("select uraian from jejak where aksi = ? order by waktu").param(aksi).query(String.class).list();
    }

    @Test
    void tm01SetiapJenisSekali() {
        assertThat(layanan.terbuka()).extracting(b -> b.masalah().kunci()).doesNotHaveDuplicates();
        assertThat(layanan.terbuka()).extracting(b -> b.masalah().jenis()).contains(Jenis.nomor_ganda, Jenis.salinan_tidak_ada,
            Jenis.sk_belum_dimuat, Jenis.tanpa_sk);
        assertThat(layanan.terbuka()).allSatisfy(b -> assertThat(b.masalah().tautan()).startsWith("/"));
        assertThat(jenis(Jenis.nomor_ganda)).hasSize(db.sql("select count(distinct kelompok_konflik) from nomor_arsip").query(Integer.class).single());
        assertThat(satu(Jenis.nomor_ganda).masalah().uraian()).startsWith("Digunakan 2 naskah: ");
        assertThat(jenis(Jenis.sk_belum_dimuat)).hasSize(db.sql("select count(*) from perubahan where jenis_dasar = 'sk'").query(Integer.class).single());
    }

    @Test
    void tm02DataPegawai() {
        assertThat(jenis(Jenis.data_pegawai)).isEmpty();
        db.sql("update orang set ponsel = 'BELUM DIISI' where id = ?").param(h.id("lina")).update();
        assertThat(satu(Jenis.data_pegawai).masalah().uraian()).isEqualTo("Belum diisi: nomor ponsel.");
        koreksi.koreksi("orang", h.id("lina"), "ponsel", "000-0000-0000", "Data dari pegawai");
        assertThat(jenis(Jenis.data_pegawai)).isEmpty();
    }

    @Test
    void tm03JabatanKosong() {
        String kunci = "jabatan_kosong:" + h.id("kabag_perpus");
        assertThat(ada(kunci)).isFalse();
        berlakukan("Akhiri Kepala Perpustakaan", new Akhiri(h.id("kabag_perpus"), h.id("joko")));
        assertThat(ada(kunci)).isTrue();
        berlakukan("Angkat Kepala Perpustakaan", new Angkat(h.id("kabag_perpus"), h.id("eko"), "definitif", null));
        assertThat(ada(kunci)).isFalse();
    }

    @Test
    void tm04Tugaskan() {
        String kunci = satu(Jenis.nomor_ganda).masalah().kunci();
        int belum = layanan.terbuka().size();
        assertThat(beranda.untuk(wati)).extracting(DaftarTugas.Butir::judul).contains("Tugaskan " + belum + " masalah data");
        layanan.tugaskan(wati, kunci, h.id("lina"), HARI_INI.plusDays(7));
        assertThat(beranda.untuk(wati)).extracting(DaftarTugas.Butir::judul).contains("Tugaskan " + (belum - 1) + " masalah data");
        assertThat(beranda.untuk(lina)).filteredOn(b -> b.judul().startsWith("Bereskan: ")).singleElement()
            .satisfies(b -> assertThat(b.tenggat()).isEqualTo(HARI_INI.plusDays(7)));
        Pemberitahuan.Isi pesan = pemberitahuan.untuk(h.id("lina"), 5).getFirst();
        assertThat(pesan.teks()).startsWith("Masalah data ditugaskan: ");
        UUID id = UUID.fromString(pesan.tautan().substring("/masalah/".length()));
        assertThat(layanan.kunci(id)).contains(kunci);
        assertThat(jejak("tugaskan_masalah")).singleElement().asString().contains("kepada Lina Contoh");
    }

    @Test
    void tm05TugasDitolak() {
        String kunci = satu(Jenis.nomor_ganda).masalah().kunci();
        ditolak("masalah_tenggat", () -> layanan.tugaskan(wati, kunci, h.id("lina"), HARI_INI.minusDays(1)));
        ditolak("masalah_tenggat", () -> layanan.tugaskan(wati, kunci, h.id("lina"), null));
        ditolak("masalah_penanggung", () -> layanan.tugaskan(wati, kunci, null, HARI_INI));
        ditolak("masalah_penanggung", () -> layanan.tugaskan(wati, kunci, UUID.randomUUID(), HARI_INI));
        ditolak("bukan_pengelola_masalah", () -> layanan.tugaskan(lina, kunci, h.id("lina"), HARI_INI));
        ditolak("masalah_tidak_terbuka", () -> layanan.tugaskan(wati, "nomor_ganda:tidak ada", h.id("lina"), HARI_INI));
        assertThat(db.sql("select count(*) from penanganan_masalah").query(Integer.class).single()).isZero();
    }

    @Test
    void tm06TutupLaluBuka() {
        String kunci = satu(Jenis.nomor_ganda).masalah().kunci();
        ditolak("masalah_alasan", () -> layanan.tutup(wati, kunci, " ", null));
        layanan.tutup(wati, kunci, "Dibedakan menurut perihal", "BA contoh 1/2027");
        assertThat(ada(kunci)).isFalse();
        assertThat(layanan.ditutup()).singleElement().satisfies(b -> {
            assertThat(b.penanganan().alasan()).isEqualTo("Dibedakan menurut perihal");
            assertThat(b.penanganan().dokumen()).isEqualTo("BA contoh 1/2027");
            assertThat(b.penanganan().ditutupOleh()).isEqualTo("Wati Contoh");
        });
        ditolak("masalah_tidak_terbuka", () -> layanan.tutup(wati, kunci, "Lagi", null));
        layanan.buka(wati, kunci, "Salah tutup");
        assertThat(ada(kunci)).isTrue();
        assertThat(layanan.ditutup()).isEmpty();
        ditolak("masalah_tidak_ditutup", () -> layanan.buka(wati, kunci, "Lagi"));
        assertThat(jejak("tutup_masalah")).singleElement().asString().contains("Alasan: Dibedakan menurut perihal");
        assertThat(jejak("buka_masalah")).singleElement().asString().contains("Alasan: Salah tutup");
    }

    @Test
    void tm07HarusDiperbaiki() {
        db.sql("update orang set ponsel = 'BELUM DIISI' where id = ?").param(h.id("lina")).update();
        ditolak("masalah_harus_diperbaiki", () -> layanan.tutup(wati, satu(Jenis.data_pegawai).masalah().kunci(), "Biarkan", null));
    }

    @Test
    void tm08HanyaPenanggungJawab() {
        String kunci = satu(Jenis.nomor_ganda).masalah().kunci();
        assertThat(layanan.rinci(lina, kunci)).isEmpty();
        layanan.tugaskan(wati, kunci, h.id("lina"), HARI_INI);
        assertThat(layanan.rinci(lina, kunci)).get().matches(Rinci::terbuka);
        Pengguna eko = uji.pengguna(h.id("eko"), Peran.PEGAWAI);
        assertThat(layanan.rinci(eko, kunci)).isEmpty();
        ditolak("masalah_tidak_terbuka", () -> layanan.tutup(eko, kunci, "Bukan tugasnya", null));
        layanan.tutup(lina, kunci, "Sudah dibedakan", null);
        assertThat(layanan.milik(lina)).isEmpty();
        assertThat(db.sql("select kapasitas from jejak where aksi = 'tutup_masalah'").query(String.class).single()).isEqualTo("penanggung_masalah");
    }

    @Test
    void tm09DicatatManual() {
        ditolak("masalah_judul", () -> layanan.catat(wati, " ", "x"));
        ditolak("masalah_uraian", () -> layanan.catat(wati, "NIP berbeda", ""));
        ditolak("bukan_pengelola_masalah", () -> layanan.catat(lina, "NIP berbeda", "Pada dua SK"));
        String kunci = layanan.catat(wati, "NIP berbeda", "Pada dua SK contoh");
        assertThat(satu(Jenis.catatan).masalah().judul()).isEqualTo("NIP berbeda");
        layanan.tutup(wati, kunci, "NIP yang benar sudah dipastikan", null);
        assertThat(jenis(Jenis.catatan)).isEmpty();
        assertThat(layanan.rinci(wati, kunci)).get().matches(r -> r.baris().ditutup());
    }

    @Test
    void tm11DataSudahBenar() {
        db.sql("update orang set nip = 'BELUM-lina' where id = ?").param(h.id("lina")).update();
        String kunci = satu(Jenis.data_pegawai).masalah().kunci();
        layanan.tugaskan(wati, kunci, h.id("lina"), HARI_INI);
        koreksi.koreksi("orang", h.id("lina"), "nip", "999.001", "Dari SK pengangkatan");
        assertThat(ada(kunci)).isFalse();
        assertThat(layanan.milik(lina)).isEmpty();
        assertThat(layanan.rinci(lina, kunci)).get().matches(r -> !r.ditemukan() && !r.terbuka());
    }
}
