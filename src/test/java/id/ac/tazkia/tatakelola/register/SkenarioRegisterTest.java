package id.ac.tazkia.tatakelola.register;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The Register scenarios TR-01 to TR-60 (docs/modules/03-register/test-scenarios.md), against the
 * services, on the fabricated history and the sample code lists, with Wati Contoh acting as the
 * administrator of organization data and the clock at 10 January 2027 09:00 Jakarta.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
class SkenarioRegisterTest {

    static final byte[] PDF = "%PDF-1.4\n% contoh berkas bertanda tangan\n".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah imporSejarah;
    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananRegister register;
    @Autowired
    LayananAgenda agenda;
    @Autowired
    LayananKode kode;
    @Autowired
    KueriRegister kueri;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;

    ImporSejarah.Hasil h;
    UUID wati;

    @BeforeEach
    void mulai() {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        JamUji.pada(LocalDateTime.of(2027, 1, 10, 9, 0));
        wati = new PersetujuanUji(db, perubahan, persetujuan).akun(h.id("wati"));
        Pelaku.tetapkan(wati);
    }

    @AfterEach
    void selesai() {
        DataUji.kosongkan(db);
    }

    static InputStream sumber(String jalur) {
        InputStream in = SkenarioRegisterTest.class.getResourceAsStream(jalur);
        if (in == null) {
            throw new UncheckedIOException(new IOException("Tidak ada " + jalur));
        }
        return in;
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    static LocalDate t(String iso) {
        return LocalDate.parse(iso);
    }

    UUID sk(String klas, String tanggal, String perihal) {
        return register.alokasi(new LayananRegister.Permintaan("SK", "KET", klas, null, t(tanggal), perihal, null, null));
    }

    String teks(UUID id) {
        return register.nomor(id).teks();
    }

    UUID kurikulum() {
        return sk("AK", "2027-01-10", "Penetapan kurikulum Program Studi Sistem Informasi 2024");
    }

    // --- Codes and allocation

    @Test
    void tr01AlokasiPertama() {
        Nomor n = register.nomor(kurikulum());
        assertThat(n.teks()).isEqualTo("001/SK-KET/AK/STMIK-TZK/2027");
        assertThat(n.status()).isEqualTo("dicadangkan");
        assertThat(n.penandatangan()).isEqualTo("Rina Contoh");
        assertThat(n.penandatanganSebagai()).isEqualTo("Ketua");
    }

    @Test
    void tr02KlasifikasiTidakMemilihRegister() {
        kurikulum();
        assertThat(teks(sk("KP", "2027-01-10", "Pengangkatan dosen tetap"))).isEqualTo("002/SK-KET/KP/STMIK-TZK/2027");
        UUID surat = register.alokasi(new LayananRegister.Permintaan("S", "SI", "AK", "undangan", t("2027-01-10"),
            "Undangan rapat dosen", null, null));
        assertThat(teks(surat)).isEqualTo("001/S-SI/AK/STMIK-TZK/2027");
    }

    @Test
    void tr03AlokasiBersamaanTidakGanda() throws Exception {
        List<Callable<String>> kerja = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            int ke = i;
            kerja.add(() -> Pelaku.sebagai(wati, () -> teks(sk("AK", "2027-01-10", "Bersamaan " + ke))));
        }
        List<String> nomor = new ArrayList<>();
        try (var pelaksana = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Future<String> f : pelaksana.invokeAll(kerja)) {
                nomor.add(f.get().substring(0, 3));
            }
        }
        assertThat(nomor).containsExactlyInAnyOrder("001", "002", "003", "004", "005", "006", "007", "008", "009", "010");
    }

    @Test
    void tr04TanggalMundurDanMasaDepanDitolak() {
        kurikulum();
        ditolak("tanggal_mundur", () -> sk("AK", "2027-01-09", "Mundur"));
        ditolak("tanggal_masa_depan", () -> sk("AK", "2027-01-11", "Belum tiba"));
    }

    @Test
    void tr05NomorSisipan() {
        UUID satu = kurikulum();
        sk("KP", "2027-01-10", "Pengangkatan dosen tetap");
        UUID sisipan = register.sisipkan(new LayananRegister.Sisipan(satu, "AK", null, t("2027-01-10"),
            "SK susulan kurikulum", null, "SK susulan, ditandatangani pada tanggal yang sama"));
        assertThat(teks(sisipan)).isEqualTo("001A/SK-KET/AK/STMIK-TZK/2027");
        ditolak("sisipan_tanpa_alasan", () -> register.sisipkan(new LayananRegister.Sisipan(satu, "AK", null,
            t("2027-01-10"), "Tanpa alasan", null, " ")));
        ditolak("sisipan_di_luar_tanggal", () -> register.sisipkan(new LayananRegister.Sisipan(satu, "AK", null,
            t("2027-01-09"), "Sebelum 001", null, "Uji")));
    }

    @Test
    void tr06KodeDanKewenanganPenerbit() {
        ditolak("penerbit_tidak_berwenang", () -> register.alokasi(new LayananRegister.Permintaan("SK", "WK1", "AK", null,
            t("2027-01-10"), "SK Wakil Ketua", null, null)));
        ditolak("kode_tidak_dikenal", () -> register.alokasi(new LayananRegister.Permintaan("S", "KET", "XX", "undangan",
            t("2027-01-10"), "Klasifikasi salah", null, null)));
        ditolak("subjenis_hanya_surat", () -> register.alokasi(new LayananRegister.Permintaan("SK", "KET", "AK", "undangan",
            t("2027-01-10"), "SK bersubjenis", null, null)));
    }

    @Test
    void tr07PenandatanganPlh() {
        new PersetujuanUji(db, perubahan, persetujuan).berlakukan(new Perubahan(null, "Ketua cuti; Plh Ketua",
                t("2027-01-18"), "hari", "sk", "SK uji", "persetujuan"),
            List.of(new ItemPerubahan.CatatKetidakhadiran(h.id("ketua"), h.id("rina"), t("2027-01-22")),
                new ItemPerubahan.Angkat(h.id("ketua"), h.id("budi"), "plh", t("2027-01-22"))));
        JamUji.pada(LocalDateTime.of(2027, 1, 20, 9, 0));
        Nomor n = register.nomor(sk("AK", "2027-01-20", "Keputusan selama Ketua cuti"));
        assertThat(n.penandatangan()).isEqualTo("Budi Contoh");
        assertThat(n.penandatanganSebagai()).isEqualTo("Plh. Ketua");
    }

    @Test
    void tr08JabatanTanpaPelaksanaDitolak() {
        UUID jabatan = Uuid7.baru();
        new PersetujuanUji(db, perubahan, persetujuan).berlakukan(new Perubahan(null, "Unit uji", t("2027-01-02"), "hari",
                "sk", "SK uji", "persetujuan"),
            List.of(new ItemPerubahan.DirikanJabatan(jabatan, h.id("stmik"), "KEPALA-UJI", "Kepala Unit Uji", h.id("ketua"),
                null, null)));
        kode.tambahPenerbit("UJI", "KEPALA-UJI", t("2027-01-02"));
        ditolak("penerbit_tanpa_pelaksana", () -> register.alokasi(new LayananRegister.Permintaan("S", "UJI", "TK",
            "pemberitahuan", t("2027-01-10"), "Surat unit uji", null, null)));
    }

    @Test
    void tr09KeputusanSenat() {
        Nomor n = register.nomor(register.alokasi(new LayananRegister.Permintaan("SK", "SEN", "AK", null, t("2027-01-10"),
            "Yudisium semester gasal", null, null)));
        assertThat(n.teks()).isEqualTo("001/SK-SEN/AK/STMIK-TZK/2027");
        assertThat(n.penandatangan()).isEqualTo("Gita Contoh");
        assertThat(n.penandatanganSebagai()).isEqualTo("Ketua Senat");
    }

    // --- Life of a number

    @Test
    void tr10BerkasBertandaTangan() {
        UUID satu = kurikulum();
        UUID dua = sk("KP", "2027-01-10", "Pengangkatan dosen tetap");
        register.lampirkan(satu, "sk-kurikulum.pdf", PDF);
        Nomor n = register.nomor(satu);
        assertThat(n.status()).isEqualTo("ditetapkan");
        assertThat(n.berkasNama()).isEqualTo("sk-kurikulum.pdf");
        assertThat(register.berkas(satu)).isEqualTo(PDF);
        ditolak("berkas_bukan_pdf", () -> register.lampirkan(dua, "catatan.txt", "bukan pdf".getBytes(StandardCharsets.UTF_8)));
        ditolak("nomor_status_final", () -> register.lampirkan(satu, "lagi.pdf", PDF));
    }

    @Test
    void tr11NomorBatalTidakDipakaiUlang() {
        UUID satu = kurikulum();
        UUID dua = sk("KP", "2027-01-10", "Pengangkatan dosen tetap");
        register.batalkan(dua, "SK batal ditandatangani");
        assertThat(register.nomor(dua).status()).isEqualTo("batal");
        ditolak("alasan_batal_wajib", () -> register.batalkan(dua, " "));
        register.lampirkan(satu, "sk.pdf", PDF);
        ditolak("nomor_status_final", () -> register.batalkan(satu, "Terlambat"));
        assertThat(teks(sk("TK", "2027-01-10", "Pembentukan panitia"))).startsWith("003/");
    }

    @Test
    void tr12KoreksiKlasifikasi() {
        kurikulum();
        UUID dua = sk("KP", "2027-01-10", "Pengangkatan dosen tetap");
        register.koreksiKlas(dua, "TK", "Salah klasifikasi");
        Nomor n = register.nomor(dua);
        assertThat(n.teks()).isEqualTo("002/SK-KET/TK/STMIK-TZK/2027");
        assertThat(n.urut()).isEqualTo(2);
        assertThat(kueri.koreksi(dua)).singleElement().satisfies(k -> {
            assertThat(k.nilaiLama()).isEqualTo("002/SK-KET/KP/STMIK-TZK/2027");
            assertThat(k.alasan()).isEqualTo("Salah klasifikasi");
            assertThat(k.oleh()).isEqualTo("Wati Contoh");
        });
        assertThatThrownBy(() -> db.sql("update nomor set perihal = 'Diubah' where id = ?").param(dua).update())
            .hasMessageContaining("nomor_tetap");
        assertThatThrownBy(() -> db.sql("delete from nomor where id = ?").param(dua).update())
            .hasMessageContaining("nomor_tidak_dihapus");
    }

    @Test
    void tr13NomorTanpaBerkasDiperingatkan() {
        UUID satu = kurikulum();
        UUID dua = sk("KP", "2027-01-10", "Pengangkatan dosen tetap");
        register.lampirkan(satu, "sk.pdf", PDF);
        JamUji.pada(LocalDateTime.of(2027, 1, 24, 9, 0));
        assertThat(kueri.cadanganTerlambat()).isEmpty();
        JamUji.pada(LocalDateTime.of(2027, 1, 25, 9, 0));
        assertThat(kueri.cadanganTerlambat()).extracting(KueriRegister.Baris::id).containsExactly(dua);
        assertThat(kueri.jumlahCadanganTerlambat()).isEqualTo(1);
    }

    @Test
    void tr14RalatMerujukNomorAsal() {
        UUID satu = kurikulum();
        UUID ralat = register.alokasi(new LayananRegister.Permintaan("S", "KET", "AK", "ralat", t("2027-01-10"),
            "Ralat salah ketik SK kurikulum", null, satu));
        assertThat(register.nomor(ralat).merujukNomorId()).isEqualTo(satu);
        assertThat(kueri.dirujukOleh(satu)).extracting(KueriRegister.Baris::id).containsExactly(ralat);
    }

    // --- Managers

    @Test
    void tr20RegisterSilincahDicatat() {
        ditolak("register_dikelola_silincah", () -> register.alokasi(new LayananRegister.Permintaan("MEMO", "SI", "AK", null,
            t("2027-01-10"), "Memo dosen", null, null)));
        LayananRegister.Catatan memo = new LayananRegister.Catatan("MEMO", "SI", "AK", null, 1, null, t("2027-01-10"),
            "Memo jadwal UTS", null);
        assertThat(teks(register.catat(memo))).isEqualTo("001/MEMO-SI/AK/STMIK-TZK/2027");
        ditolak("nomor_unik", () -> register.catat(memo));
        ditolak("register_dikelola_aplikasi", () -> register.catat(new LayananRegister.Catatan("SK", "KET", "AK", null, 1,
            null, t("2027-01-10"), "SK dicatat", null)));
    }

    @Test
    void tr21TanpaPengelolaDitolak() {
        db.sql("delete from pengelola_register where jenis = 'ND'").update();
        ditolak("pengelola_tidak_ditetapkan", () -> register.alokasi(new LayananRegister.Permintaan("ND", "SDM", "KP", null,
            t("2027-01-10"), "Nota dinas", null, null)));
    }

    @Test
    void tr22PengelolaBerpindah() {
        register.catat(new LayananRegister.Catatan("MEMO", "SI", "AK", null, 1, null, t("2027-01-10"), "Memo jadwal UTS", null));
        kode.tetapkanPengelola("MEMO", null, "aplikasi", t("2027-02-01"), "SILINCAH memanggil API");
        JamUji.pada(LocalDateTime.of(2027, 2, 1, 9, 0));
        UUID memo = register.alokasi(new LayananRegister.Permintaan("MEMO", "SI", "AK", null, t("2027-02-01"),
            "Memo jadwal UAS", null, null));
        assertThat(teks(memo)).isEqualTo("002/MEMO-SI/AK/STMIK-TZK/2027");
        assertThat(kueri.riwayatPengelola()).filteredOn(p -> p.jenis().equals("MEMO"))
            .extracting(KueriRegister.PengelolaRiwayat::pengelola, KueriRegister.PengelolaRiwayat::sampai)
            .containsExactly(org.assertj.core.groups.Tuple.tuple("silincah", t("2027-01-31")),
                org.assertj.core.groups.Tuple.tuple("aplikasi", null));
    }

    // --- Looking up

    @Test
    void tr30PencarianOlehPegawai() {
        kurikulum();
        List<KueriRegister.Baris> hasil = kueri.cari(new KueriRegister.Filter("kurikulum", null, null, null, null, null, null));
        assertThat(hasil).singleElement().satisfies(b -> {
            assertThat(b.teks()).isEqualTo("001/SK-KET/AK/STMIK-TZK/2027");
            assertThat(b.penandatangan()).isEqualTo("Rina Contoh");
            assertThat(b.status()).isEqualTo("dicadangkan");
        });
        assertThat(kueri.cari(new KueriRegister.Filter(null, "SK", "KET", "KP", null, null, null))).isEmpty();
    }

    @Test
    void tr31LaporanCelah() {
        kurikulum();
        register.catat(new LayananRegister.Catatan("MEMO", "SI", "AK", null, 1, null, t("2027-01-10"), "Memo satu", null));
        register.catat(new LayananRegister.Catatan("MEMO", "SI", "AK", null, 3, null, t("2027-01-10"), "Memo tiga", null));
        List<KueriRegister.Laporan> laporan = kueri.laporan();
        assertThat(laporan).filteredOn(l -> l.register().equals("MEMO-SI 2027")).singleElement()
            .satisfies(l -> assertThat(l.celah()).containsExactly("002"));
        assertThat(laporan).filteredOn(l -> l.register().equals("SK-KET 2027")).singleElement()
            .satisfies(l -> assertThat(l.bersih()).isTrue());
    }

    // --- Old numbers

    @Test
    void tr40ArsipNomorLama() {
        imporRegister.impor(sumber("/register/arsip-contoh.yaml"));
        List<KueriRegister.Arsip> ganda = kueri.cariArsip("003/SK-KET");
        assertThat(ganda).hasSize(2).extracting(KueriRegister.Arsip::perihal)
            .containsExactlyInAnyOrder("Pengangkatan Kepala Laboratorium", "Penetapan kalender akademik");
        assertThat(ganda).extracting(KueriRegister.Arsip::kelompokKonflik).doesNotContainNull().containsOnly(ganda.getFirst().kelompokKonflik());
        assertThat(kueri.cariArsip("wisuda")).singleElement().satisfies(a -> {
            assertThat(a.teks()).isNull();
            assertThat(a.masalah()).contains("stempel");
        });
        ditolak("arsip_sudah_diimpor", () -> imporRegister.impor(sumber("/register/arsip-contoh.yaml")));
    }

    @Test
    void tr41RegisterFormatLamaDesember2026() {
        imporRegister.impor(sumber("/register/register-lama-2026.yaml"));
        JamUji.pada(LocalDateTime.of(2026, 12, 15, 9, 0));
        UUID id = register.alokasi(new LayananRegister.Permintaan("SK", "KET", null, null, t("2026-12-15"),
            "Keputusan Desember", null, null));
        assertThat(teks(id)).isEqualTo("042/SK-KET/STMIK-TZK/XII/2026");
    }

    @Test
    void tr42DaftarTanganJanuari2027() {
        imporRegister.impor(sumber("/register/register-tangan-2027.yaml"));
        assertThat(teks(kurikulum())).isEqualTo("004/SK-KET/AK/STMIK-TZK/2027");
        ditolak("impor_nomor_celah", () -> imporRegister.impor(sumber("/register/register-tangan-celah.yaml")));
        assertThat(kueri.cari(new KueriRegister.Filter(null, "SK", "SEN", null, null, null, null))).isEmpty();
    }

    // --- Incoming and controlled documents

    @Test
    void tr50NaskahMasuk() {
        assertThat(agenda.catatMasuk(new LayananAgenda.Masuk("012/SK-YTC/I/2027", "Yayasan Tazkia Cendekia", t("2027-01-08"),
            t("2027-01-10"), "Penetapan RKAT 2027", null))).isEqualTo("M-2027-001");
        assertThat(agenda.catatMasuk(new LayananAgenda.Masuk("045/MITRA/2027", "Mitra Contoh", t("2027-01-09"),
            t("2027-01-10"), "Permohonan kerja sama", null))).isEqualTo("M-2027-002");
        assertThat(agenda.masuk(2027)).extracting(LayananAgenda.BarisMasuk::nomorAsli)
            .containsExactly("045/MITRA/2027", "012/SK-YTC/I/2027");
    }

    @Test
    void tr51DokumenTerkendali() {
        UUID satu = kurikulum();
        sk("KP", "2027-01-10", "Pengangkatan dosen tetap");
        UUID tiga = sk("PM", "2027-01-10", "Revisi SOP audit mutu internal");
        assertThat(agenda.dokumenBaru("SOP", "PM", "SOP Audit Mutu Internal", satu)).isEqualTo("SOP-PM-01 rev 00");
        UUID sop = agenda.dokumen().getFirst().id();
        assertThat(agenda.revisi(sop, tiga)).isEqualTo("SOP-PM-01 rev 01");
        assertThat(agenda.riwayatRevisi(sop)).extracting(LayananAgenda.Revisi::nomor)
            .containsExactly("001/SK-KET/AK/STMIK-TZK/2027", "003/SK-KET/PM/STMIK-TZK/2027");
        assertThat(agenda.dokumenBaru("SOP", "PM", "SOP Rapat Tinjauan Manajemen", tiga)).isEqualTo("SOP-PM-02 rev 00");
        UUID surat = register.alokasi(new LayananRegister.Permintaan("S", "KET", "PM", "pemberitahuan", t("2027-01-10"),
            "Pemberitahuan", null, null));
        ditolak("revisi_bukan_keputusan", () -> agenda.revisi(sop, surat));
    }

    // --- Audit

    @Test
    void tr60JejakAudit() {
        UUID satu = kurikulum();
        UUID dua = sk("KP", "2027-01-10", "Pengangkatan dosen tetap");
        register.lampirkan(satu, "sk.pdf", PDF);
        register.koreksiKlas(dua, "TK", "Salah klasifikasi");
        register.batalkan(dua, "Tidak jadi");
        record J(String aksi, String kapasitas, String nama) {}
        List<J> jejak = db.sql("""
                select j.aksi, j.kapasitas, o.nama from jejak j join akun a on a.id = j.akun_id join orang o on o.id = a.orang_id
                where j.objek = 'nomor' order by j.waktu, j.id""").query(J.class).list();
        // The test clock stands still, so the entries share one instant: compare without order.
        assertThat(jejak).extracting(J::aksi)
            .containsExactlyInAnyOrder("alokasi_nomor", "alokasi_nomor", "lampirkan_berkas", "koreksi", "batalkan_nomor");
        assertThat(jejak).allSatisfy(j -> {
            assertThat(j.kapasitas()).isEqualTo("admin_organisasi");
            assertThat(j.nama()).isEqualTo("Wati Contoh");
        });
    }
}
