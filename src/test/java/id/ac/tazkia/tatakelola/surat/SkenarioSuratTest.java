package id.ac.tazkia.tatakelola.surat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akreditasi.KeadaanBukti;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.beranda.DaftarTugas;
import id.ac.tazkia.tatakelola.bersama.HakBaca;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.naskah.Blok;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.register.LayananRegister;
import id.ac.tazkia.tatakelola.register.Nomor;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The scenarios TS-01 to TS-27 of letters and memos (docs/modules/15-letters/test-scenarios.md). Tono
 * records for the study program TI; Tawqi is the stand-in, and its webhook arrives over HTTP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class SkenarioSuratTest {

    @LocalServerPort
    int port;
    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah imporSejarah;
    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananAkses peran;
    @Autowired
    LayananKegiatan kegiatan;
    @Autowired
    LayananSurat layanan;
    @Autowired
    KueriSurat kueri;
    @Autowired
    AksesSurat akses;
    @Autowired
    CariSurat pencarian;
    @Autowired
    PemrosesSurat pemroses;
    @Autowired
    LayananRegister register;
    @Autowired
    HakBaca baca;
    @Autowired
    KeadaanBukti keadaan;
    @Autowired
    KueriKegiatan rujukan;
    @Autowired
    DaftarTugas beranda;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;

    @BeforeEach
    void mulai() {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        peran.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Pengelola data organisasi");
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        kegiatan.beriPerekam(h.id("tono"), h.id("ti"), "Staf administrasi program studi");
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        TawqiUji.kosongkan();
        TawqiUji.posisi("ketua", "Ketua", "Rina Contoh, M.Kom.", "rina@contoh.invalid", true);
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Dr. Budi Contoh, M.Kom.", "budi@contoh.invalid", true);
        TawqiUji.posisi("kaprodi.ti", "Koordinator TI", "Dedi Contoh", "dedi@contoh.invalid", true);
        sebagai("tono");
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
        TawqiUji.kosongkan();
    }

    // --- Helpers

    static InputStream sumber(String jalur) {
        InputStream in = SkenarioSuratTest.class.getResourceAsStream(jalur);
        if (in == null) {
            throw new UncheckedIOException(new IOException("Tidak ada " + jalur));
        }
        return in;
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    UUID akun(String ref) {
        return uji.akun(h.id(ref));
    }

    void sebagai(String ref) {
        Pelaku.tetapkan(akun(ref));
    }

    Tujuan jabatan(String ref) {
        return new Tujuan("jabatan", h.id(ref));
    }

    Tujuan unit(String ref) {
        return new Tujuan("unit", h.id(ref));
    }

    Tujuan orang(String ref) {
        return new Tujuan("orang", h.id(ref));
    }

    static final Tujuan SEMUA = new Tujuan(Tujuan.SEMUA, null);

    static List<Blok> paragraf(String... teks) {
        return Arrays.stream(teks).<Blok>map(Blok.Paragraf::new).toList();
    }

    static TulisanBlok tulis(String tipe, String teks) {
        return new TulisanBlok(tipe, "angka", teks);
    }

    /** A note from the coordinator of TI. */
    LayananSurat.Draf memo(String perihal, List<Tujuan> kepada, List<Tujuan> tembusan) {
        return naskah(JenisSurat.MEMO, "TI", perihal, kepada, tembusan, false);
    }

    LayananSurat.Draf naskah(JenisSurat jenis, String penerbit, String perihal, List<Tujuan> kepada, List<Tujuan> tembusan,
                             boolean tertutup) {
        return new LayananSurat.Draf(h.id("ti"), jenis, null, penerbit, "AK", perihal, "Kota Contoh", paragraf("Isi naskah " + perihal + "."),
            null, kepada, tembusan, null, tertutup);
    }

    LayananSurat.Draf surat(String subjenis, String alamat, List<Tujuan> kepada, List<Blok> blok) {
        return new LayananSurat.Draf(h.id("ti"), JenisSurat.S, subjenis, "WK1", "KS", "Permohonan kunjungan industri", "Kota Contoh", blok, alamat,
            kepada, List.of(), null, false);
    }

    String status(UUID id) {
        return layanan.baris(id).status();
    }

    void webhook(TawqiUji.Webhook w) {
        try {
            assertThat(HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tawqi/webhook"))
                .header("Content-Type", "application/json").header("X-Tawqi-Signature", w.tanda())
                .header("X-Tawqi-Delivery", w.kiriman()).header("X-Tawqi-Event", "SIGNED")
                .POST(HttpRequest.BodyPublishers.ofString(w.isi())).build(), HttpResponse.BodyHandlers.discarding()).statusCode())
                .isEqualTo(200);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    UUID tertanda(LayananSurat.Draf d) {
        UUID id = layanan.buat(d);
        assertThat(layanan.ajukan(id).nomor()).isNotNull();
        webhook(TawqiUji.tandatangani(TawqiUji.dokumen().getLast()));
        assertThat(status(id)).isEqualTo("ditandatangani");
        return id;
    }

    void proses() {
        Pelaku.hapus();
        pemroses.proses();
        sebagai("tono");
    }

    void majukan(int menit) {
        JamUji.pada(LocalDateTime.ofInstant(JamUji.JAM.instant(), JamUji.JAM.getZone()).plusMinutes(menit));
    }

    Nomor nomor(UUID surat) {
        return register.nomor(layanan.baris(surat).nomorId());
    }

    List<String> pemberitahuan(String ref, UUID surat) {
        return db.sql("select teks from pemberitahuan where orang_id = ? and rujukan = ? order by waktu, id")
            .params(h.id(ref), "surat:" + surat).query(String.class).list();
    }

    boolean terbaca(String ref, UUID surat) {
        return akses.membaca(akun(ref), surat);
    }

    int jumlahNomor() {
        return db.sql("select count(*) from nomor").query(Integer.class).single();
    }

    static String teksPdf(byte[] pdf) {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(d);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static int halaman(byte[] pdf) throws IOException {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return d.getNumberOfPages();
        }
    }

    static byte[] pdf(int halaman) throws IOException {
        try (PDDocument d = new PDDocument(); ByteArrayOutputStream keluar = new ByteArrayOutputStream()) {
            for (int i = 0; i < halaman; i++) {
                d.addPage(new PDPage());
            }
            d.save(keluar);
            return keluar.toByteArray();
        }
    }

    // --- Writing

    @Test
    void ts01Pratinjau() {
        int sebelum = jumlahNomor();
        UUID id = layanan.buat(surat("permohonan", "Direktur PT Mitra Contoh\nKota Contoh", List.of(), TulisanBlok.baca(List.of(
            tulis("paragraf", "Kami memohon izin kunjungan, untuk 30 mahasiswa."),
            new TulisanBlok("daftar", "huruf", "Pengenalan produksi\n\nDiskusi dengan tim data"),
            tulis("rincian", "Hari: Senin\nPukul: 09.00"),
            tulis("tabel", "Kelompok | Jumlah\nPertama | 15\nKedua | 15")))));
        assertThat(teksPdf(layanan.pratinjau(id))).contains("Permohonan kunjungan industri", "Direktur PT Mitra Contoh",
            "Kami memohon izin kunjungan, untuk 30 mahasiswa.", "Diskusi dengan tim data", "Senin", "09.00", "Kelompok", "Kedua")
            .doesNotContain("S-WK1");
        assertThat(jumlahNomor()).isEqualTo(sebelum);
        // Opened again, the form has what was typed.
        assertThat(layanan.draf(id).blok().stream().map(TulisanBlok::dari).map(TulisanBlok::teks)).containsExactly(
            "Kami memohon izin kunjungan, untuk 30 mahasiswa.", "Pengenalan produksi\nDiskusi dengan tim data", "Hari: Senin\nPukul: 09.00",
            "Kelompok | Jumlah\nPertama | 15\nKedua | 15");
    }

    @Test
    void ts02PenerbitDanUnit() {
        assertThat(layanan.buat(naskah(JenisSurat.MEMO, "KET", "Dari Ketua", List.of(unit("si")), List.of(), false))).isNotNull();
        ditolak("penerbit_di_luar_unit", () -> layanan.buat(naskah(JenisSurat.MEMO, "SI", "Dari SI", List.of(unit("ti")), List.of(), false)));
        assertThat(kueri.penerbit(h.id("ti"), JenisSurat.MEMO, uji.pengguna(h.id("tono"), Peran.PEREKAM)))
            .extracting(KueriSurat.Penerbit::kode).contains("KET", "WK1", "TI").doesNotContain("SI", "LPM");
        LayananSurat.Draf d = memo("Unit lain", List.of(unit("ti")), List.of());
        ditolak("bukan_perekam_unit", () -> layanan.buat(new LayananSurat.Draf(h.id("si"), d.jenis(), null, "SI", d.klas(), d.perihal(),
            d.tempat(), d.blok(), null, d.kepada(), d.tembusan(), null, false)));
        assertThat(kueri.unit(uji.pengguna(h.id("tono"), Peran.PEREKAM))).extracting(KueriSurat.Unit::id).contains(h.id("ti"))
            .doesNotContain(h.id("si"));
        // The administrator writes for every unit, with every issuer.
        sebagai("wati");
        assertThat(layanan.buat(naskah(JenisSurat.MEMO, "SI", "Dari SI", List.of(unit("ti")), List.of(), false))).isNotNull();
    }

    @Test
    void ts03AturanJenis() {
        ditolak("penerbit_tidak_berwenang",
            () -> layanan.buat(naskah(JenisSurat.SE, "TI", "Edaran", List.of(SEMUA), List.of(), false)));
        LayananSurat.Draf d = memo("Keluar", List.of(unit("ti")), List.of());
        ditolak("surat_luar_hanya_surat", () -> layanan.buat(new LayananSurat.Draf(d.unitId(), d.jenis(), null, d.penerbit(), d.klas(),
            d.perihal(), d.tempat(), d.blok(), "PT Mitra Contoh", d.kepada(), d.tembusan(), null, false)));
        ditolak("subjenis_wajib", () -> layanan.buat(surat(null, "PT Mitra Contoh", List.of(), paragraf("Isi."))));
        ditolak("surat_tanpa_tujuan", () -> layanan.buat(memo("Tanpa tujuan", List.of(), List.of())));
        ditolak("keterangan_tanpa_tujuan", () -> layanan.buat(surat("keterangan", "PT Mitra Contoh", List.of(), paragraf("Isi."))));
        assertThat(layanan.buat(surat("keterangan", null, List.of(), paragraf("Isi.")))).isNotNull();
        ditolak("perihal_wajib", () -> layanan.buat(memo(" ", List.of(unit("ti")), List.of())));
        ditolak("tujuan_unik", () -> layanan.buat(memo("Ganda", List.of(unit("ti")), List.of(unit("ti")))));
        ditolak("surat_jenis_sah", () -> JenisSurat.dari("SK"));
        ditolak("tujuan_jenis_sah", () -> Tujuan.dari("unit:bukan-uuid"));
        ditolak("tujuan_jenis_sah", () -> Tujuan.dari("semua"));
    }

    @Test
    void ts04IsiTidakTerbaca() {
        for (TulisanBlok b : List.of(tulis("rincian", "Hari: Senin\nPukul 09.00"), tulis("tabel", "A | B\nsatu"), tulis("tabel", "A | B"),
                tulis("tabel", "A\nsatu"), tulis("paragraf", " \n "), new TulisanBlok("daftar", "", "satu"), tulis("gambar", "x"))) {
            assertThatThrownBy(() -> TulisanBlok.baca(List.of(tulis("paragraf", "Baik."), b)))
                .isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
                    assertThat(e.getAturan()).isEqualTo("isi_surat_tidak_terbaca");
                    assertThat(e.getMessage()).startsWith("Bagian 2");
                });
        }
        assertThatThrownBy(() -> TulisanBlok.baca(List.of(tulis("rincian", "Pukul 09.00")))).hasMessageContaining("“Pukul 09.00”");
        assertThatThrownBy(() -> TulisanBlok.baca(List.of(tulis("tabel", "A | B\n1 | 2\nsatu")))).hasMessageContaining("baris 3");
        ditolak("isi_surat_kosong", () -> TulisanBlok.baca(List.of()));
        // Cells copied from a spreadsheet may contain a bar.
        assertThat(TulisanBlok.baca(List.of(tulis("tabel", "Nama\tNilai\nA|B\t1,5%"))).getFirst())
            .isInstanceOfSatisfying(Blok.Tabel.class, t -> {
                assertThat(t.baris()).containsExactly(List.of("A|B", "1,5%"));
                assertThat(t.kolom()).extracting(Blok.Kolom::rata).containsExactly("kiri", "kanan");
                assertThat(TulisanBlok.dari(t).teks()).isEqualTo("Nama\tNilai\nA|B\t1,5%");
            });
    }

    @Test
    void ts05SalinUbahHapus() {
        UUID asal = tertanda(memo("Rapat kurikulum", List.of(unit("ti")), List.of(orang("maya"))));
        UUID salinan = layanan.buat(layanan.draf(asal));
        assertThat(layanan.baris(salinan)).satisfies(s -> {
            assertThat(s.status()).isEqualTo("draf");
            assertThat(s.nomorTeks()).isNull();
        });
        assertThat(layanan.draf(salinan)).isEqualTo(layanan.draf(asal));
        layanan.ubah(salinan, memo("Rapat kurikulum kedua", List.of(jabatan("kps_ti")), List.of()));
        assertThat(layanan.draf(salinan).kepada()).containsExactly(jabatan("kps_ti"));
        assertThat(layanan.baris(asal).perihal()).isEqualTo("Rapat kurikulum");
        ditolak("surat_status_lain", () -> layanan.ubah(asal, memo("Diubah", List.of(unit("ti")), List.of())));
        ditolak("surat_status_lain", () -> layanan.hapus(asal));
        ditolak("surat_jenis_tetap", () -> layanan.ubah(salinan, naskah(JenisSurat.ND, "TI", "Nota", List.of(unit("ti")), List.of(), false)));
        layanan.hapus(salinan);
        ditolak("surat_tidak_ada", () -> layanan.baris(salinan));
    }

    @Test
    void ts06Lampiran() throws IOException {
        UUID id = layanan.buat(surat("pengantar", "PT Mitra Contoh", List.of(), paragraf("Terlampir dua berkas.")));
        assertThatThrownBy(() -> layanan.tambahLampiran(id, "Bukan PDF", "a.txt", "teks".getBytes())).isInstanceOf(PerubahanDitolak.class);
        ditolak("judul_wajib", () -> layanan.tambahLampiran(id, " ", "a.pdf", pdf(1)));
        int tanpa = halaman(layanan.pratinjau(id));
        layanan.tambahLampiran(id, "Daftar peserta", "peserta.pdf", pdf(2));
        layanan.tambahLampiran(id, "Jadwal", "jadwal.pdf", pdf(1));
        byte[] p = layanan.pratinjau(id);
        assertThat(halaman(p)).isEqualTo(tanpa + 3);
        assertThat(teksPdf(p)).contains("2 berkas", "Lampiran 1 Surat Wakil Ketua", "Lampiran 2 Surat Wakil Ketua").doesNotContain("Keputusan");
        List<KueriSurat.Lampiran> l = kueri.lampiran(id);
        assertThat(l).extracting(KueriSurat.Lampiran::judul).containsExactly("Daftar peserta", "Jadwal");
        assertThat(halaman(layanan.berkasLampiran(id, l.getFirst().id()))).isEqualTo(2);
        layanan.hapusLampiran(id, l.getFirst().id());
        assertThat(halaman(layanan.pratinjau(id))).isEqualTo(tanpa + 1);
    }

    @Test
    void ts07BukanPenulis() {
        UUID id = layanan.buat(memo("Draf", List.of(orang("eko")), List.of()));
        assertThat(terbaca("eko", id)).isFalse();
        assertThat(terbaca("dedi", id)).isTrue();
        assertThat(terbaca("wati", id)).isTrue();
        sebagai("eko");
        ditolak("bukan_perekam_unit", () -> layanan.buat(memo("Lain", List.of(unit("ti")), List.of())));
        ditolak("bukan_perekam_unit", () -> layanan.ajukan(id));
        assertThat(kueri.unit(uji.pengguna(h.id("eko"), Peran.PEGAWAI))).isEmpty();
    }

    // --- Signing

    @Test
    void ts10DitandatanganiMasukRegister() {
        UUID id = layanan.buat(memo("Rapat kurikulum", List.of(unit("ti")), List.of()));
        assertThat(layanan.ajukan(id)).isEqualTo(new LayananSurat.Hasil("001/MEMO-TI/AK/STMIK-TZK/2027", null, null, true));
        TawqiUji.Dokumen d = TawqiUji.satuDokumen();
        assertThat(d.kodeJabatan()).isEqualTo("kaprodi.ti");
        assertThat(d.jenisDokumen()).isEqualTo("MEMO_TATA_KELOLA");
        assertThat(teksPdf(d.pdf)).contains("MEMO", "Rapat kurikulum", "001/MEMO-TI/AK/STMIK-TZK/2027", "Dedi Contoh").doesNotContain("DRAF");
        assertThat(nomor(id).status()).isEqualTo("dicadangkan");
        assertThat(terbaca("dedi", id)).isTrue();
        ditolak("surat_status_lain", () -> layanan.ajukan(id));
        // The signer's home page names it.
        assertThat(beranda.untuk(uji.pengguna(h.id("dedi"), Peran.PEGAWAI, Peran.PEJABAT))).extracting(DaftarTugas.Butir::judul)
            .anyMatch(j -> j.contains("Memo 001/MEMO-TI/AK/STMIK-TZK/2027"));

        webhook(TawqiUji.tandatangani(d));
        assertThat(status(id)).isEqualTo("ditandatangani");
        assertThat(nomor(id).status()).isEqualTo("ditetapkan");
        assertThat(register.berkas(layanan.baris(id).nomorId())).isEqualTo(layanan.berkas(id));
        // Tono submitted it, and is reached as a recorder of the unit.
        assertThat(pemberitahuan("tono", id)).hasSize(2).anyMatch(t -> t.contains("sudah ditandatangani Dedi Contoh"));
    }

    @Test
    void ts11Ditolak() {
        UUID id = layanan.buat(memo("Rapat kurikulum", List.of(unit("ti")), List.of()));
        layanan.ajukan(id);
        UUID nomor = layanan.baris(id).nomorId();
        webhook(TawqiUji.tolak(TawqiUji.satuDokumen(), "SIGNER_REJECTED", "Tanggal rapat keliru"));
        assertThat(layanan.baris(id)).satisfies(s -> {
            assertThat(s.status()).isEqualTo("draf");
            assertThat(s.alasanKembali()).contains("Tanggal rapat keliru");
            assertThat(s.nomorId()).isNull();
        });
        assertThat(register.nomor(nomor)).satisfies(n -> {
            assertThat(n.status()).isEqualTo("batal");
            assertThat(n.alasanBatal()).contains("Tanggal rapat keliru");
        });
        assertThat(pemberitahuan("tono", id)).anyMatch(t -> t.contains("Tanggal rapat keliru"));
        assertThat(beranda.untuk(uji.pengguna(h.id("tono"), Peran.PEREKAM))).extracting(DaftarTugas.Butir::judul)
            .contains("Perbaiki memo: Rapat kurikulum");
        assertThat(layanan.ajukan(id).nomor()).startsWith("002/MEMO-TI/");
        webhook(TawqiUji.tolak(TawqiUji.dokumen().getLast(), "SIGNER_REJECTED", "Batal rapat"));
        // It was submitted before, so its numbers keep pointing at it; it leaves every list.
        layanan.hapus(id);
        assertThat(status(id)).isEqualTo("dibatalkan");
        assertThat(terbaca("tono", id)).isFalse();
        assertThat(kueri.daftar(uji.pengguna(h.id("tono"), Peran.PEREKAM), null, null, null)).isEmpty();
    }

    @Test
    void ts12PenandaBelumSiap() {
        TawqiUji.posisi("kaprodi.ti", "Koordinator TI", "Dedi Contoh", "dedi@contoh.invalid", false);
        UUID id = layanan.buat(memo("Rapat kurikulum", List.of(unit("ti")), List.of()));
        int sebelum = jumlahNomor();
        LayananSurat.Hasil hasil = layanan.ajukan(id);
        assertThat(hasil.nomor()).isNull();
        assertThat(hasil.menungguKarena()).isNotBlank();
        assertThat(layanan.baris(id)).satisfies(s -> {
            assertThat(s.status()).isEqualTo("diajukan");
            assertThat(s.tertundaKarena()).isEqualTo(hasil.menungguKarena());
        });
        assertThat(jumlahNomor()).isEqualTo(sebelum);
        majukan(30);
        proses();
        assertThat(status(id)).isEqualTo("diajukan");
        TawqiUji.posisi("kaprodi.ti", "Koordinator TI", "Dedi Contoh", "dedi@contoh.invalid", true);
        majukan(30);
        proses();
        assertThat(layanan.baris(id)).satisfies(s -> {
            assertThat(s.status()).isEqualTo("menunggu_tanda_tangan");
            assertThat(s.nomorTeks()).startsWith("001/MEMO-TI/");
            assertThat(s.tertundaKarena()).isNull();
        });
        assertThat(TawqiUji.dokumen()).hasSize(1);
    }

    @Test
    void ts13Tarik() {
        TawqiUji.hapusPosisi("kaprodi.ti");
        UUID id = layanan.buat(memo("Rapat kurikulum", List.of(unit("ti")), List.of()));
        layanan.ajukan(id);
        layanan.tarik(id);
        assertThat(layanan.baris(id)).satisfies(s -> {
            assertThat(s.status()).isEqualTo("draf");
            assertThat(s.tertundaKarena()).isNull();
        });
        ditolak("surat_status_lain", () -> layanan.tarik(id));
        TawqiUji.posisi("kaprodi.ti", "Koordinator TI", "Dedi Contoh", "dedi@contoh.invalid", true);
        layanan.ajukan(id);
        ditolak("naskah_menunggu_tidak_ditarik", () -> layanan.tarik(id));
    }

    @Test
    void ts14TawqiGagal() {
        TawqiUji.gagalkanAjukan(1);
        UUID id = layanan.buat(memo("Rapat kurikulum", List.of(unit("ti")), List.of()));
        LayananSurat.Hasil hasil = layanan.ajukan(id);
        assertThat(hasil.nomor()).startsWith("001/");
        assertThat(hasil.galat()).isNotBlank();
        assertThat(layanan.baris(id).tertundaKarena()).contains("Pengiriman ke Tawqi gagal");
        majukan(30);
        proses();
        assertThat(TawqiUji.dokumen()).hasSize(1);
        assertThat(layanan.baris(id)).satisfies(s -> {
            assertThat(s.nomorTeks()).isEqualTo(hasil.nomor());
            assertThat(s.tertundaKarena()).isNull();
        });

        TawqiUji.gagalkanAjukan(1);
        UUID lain = layanan.buat(memo("Rapat kedua", List.of(unit("ti")), List.of()));
        layanan.ajukan(lain);
        UUID nomor = layanan.baris(lain).nomorId();
        layanan.tarik(lain);
        assertThat(status(lain)).isEqualTo("draf");
        assertThat(register.nomor(nomor).status()).isEqualTo("batal");
    }

    @Test
    void ts15PemegangBerganti() {
        UUID id = layanan.buat(memo("Rapat kurikulum", List.of(unit("ti")), List.of()));
        String nomor = layanan.ajukan(id).nomor();
        TawqiUji.Dokumen lama = TawqiUji.satuDokumen();
        ganti("kps_ti", "dedi", "eko");
        TawqiUji.posisi("kaprodi.ti", "Koordinator TI", "Eko Contoh", "eko@contoh.invalid", true);
        JamUji.pada(LocalDateTime.of(2027, 1, 15, 9, 0));
        webhook(TawqiUji.tolak(lama, "HOLDER_ENDED", "Masa jabatan berakhir"));
        assertThat(TawqiUji.dokumen()).hasSize(2);
        assertThat(teksPdf(TawqiUji.dokumen().getLast().pdf)).contains("Eko Contoh", nomor).doesNotContain("Dedi Contoh");
        assertThat(layanan.baris(id)).satisfies(s -> {
            assertThat(s.nomorTeks()).isEqualTo(nomor);
            assertThat(s.tanggal()).isEqualTo(LocalDate.of(2027, 1, 11));
            assertThat(s.penandatanganNama()).isEqualTo("Eko Contoh");
        });
        webhook(TawqiUji.tandatangani(TawqiUji.dokumen().getLast()));
        assertThat(status(id)).isEqualTo("ditandatangani");
    }

    void ganti(String jabatan, String lama, String baru) {
        Pelaku.tetapkan(akun("wati"));
        perubahan.berlakukanLangsung(new Perubahan(null, "Pergantian pejabat", LocalDate.of(2027, 1, 15), "hari", "sk", "SK uji", "impor"),
            List.of(new ItemPerubahan.Akhiri(h.id(jabatan), h.id(lama)), new ItemPerubahan.Angkat(h.id(jabatan), h.id(baru), "definitif", null)));
        sebagai("tono");
    }

    @Test
    void ts16KlasifikasiBerakhir() {
        UUID id = layanan.buat(memo("Rapat kurikulum", List.of(unit("ti")), List.of()));
        db.sql("update klasifikasi set berlaku = daterange(lower(berlaku), date '2027-01-11') where kode = 'AK'").update();
        ditolak("kode_tidak_berlaku", () -> layanan.ajukan(id));
        assertThat(status(id)).isEqualTo("draf");

        // Ended while the letter waits for its signer: back to its writer, who is told.
        db.sql("update klasifikasi set berlaku = daterange(lower(berlaku), date '2027-01-12') where kode = 'AK'").update();
        TawqiUji.hapusPosisi("kaprodi.ti");
        layanan.ajukan(id);
        JamUji.pada(LocalDateTime.of(2027, 1, 12, 9, 0));
        TawqiUji.posisi("kaprodi.ti", "Koordinator TI", "Dedi Contoh", "dedi@contoh.invalid", true);
        proses();
        assertThat(layanan.baris(id)).satisfies(s -> {
            assertThat(s.status()).isEqualTo("draf");
            assertThat(s.alasanKembali()).contains("AK");
        });
        assertThat(pemberitahuan("tono", id)).singleElement().asString().contains("kembali menjadi draf");
    }

    @Test
    void ts17NotaDinasDanSuratEdaran() {
        layanan.ajukan(layanan.buat(naskah(JenisSurat.ND, "TI", "Permintaan ruang", List.of(jabatan("wk1")), List.of(), false)));
        assertThat(teksPdf(TawqiUji.satuDokumen().pdf)).contains("NOTA DINAS", "001/ND-TI/");
        assertThat(TawqiUji.satuDokumen().jenisDokumen()).isEqualTo("ND_TATA_KELOLA");
        TawqiUji.kosongkan();
        TawqiUji.posisi("wk1", "Wakil Ketua I", "Dr. Budi Contoh, M.Kom.", "budi@contoh.invalid", true);
        layanan.ajukan(layanan.buat(naskah(JenisSurat.SE, "WK1", "Jadwal ujian", List.of(SEMUA), List.of(), false)));
        assertThat(teksPdf(TawqiUji.satuDokumen().pdf)).contains("SURAT EDARAN", "Seluruh pegawai", "001/SE-WK1/");
        assertThat(TawqiUji.satuDokumen().jenisDokumen()).isEqualTo("SE_TATA_KELOLA");
    }

    // --- Reading

    @Test
    void ts20Penerima() {
        UUID id = layanan.buat(memo("Rapat kurikulum", List.of(unit("ti"), jabatan("wk1")), List.of(orang("maya"), jabatan("kps_ti"))));
        assertThat(layanan.penerima(id)).extracting(LayananSurat.Penerima::orangId)
            .contains(h.id("dedi"), h.id("agus"), h.id("tono"), h.id("budi"), h.id("maya"));
        assertThat(terbaca("maya", id)).isFalse();
        layanan.ajukan(id);
        assertThat(terbaca("maya", id)).isFalse();
        webhook(TawqiUji.tandatangani(TawqiUji.satuDokumen()));
        for (String ref : List.of("dedi", "agus", "budi", "maya")) {
            assertThat(terbaca(ref, id)).as(ref).isTrue();
            // Reached twice, as an official of the unit and by the position, but told once.
            assertThat(pemberitahuan(ref, id)).as(ref).singleElement().asString().contains("perihal Rapat kurikulum dari Koordinator");
            assertThat(kueri.masuk(uji.pengguna(h.id(ref), Peran.PEGAWAI), null)).extracting(KueriSurat.Masuk::id).containsExactly(id);
        }
        String nomor = "nomor:" + layanan.baris(id).nomorId();
        assertThat(baca.boleh(akun("maya"), nomor)).isTrue();
        assertThat(terbaca("eko", id)).isFalse();
        assertThat(baca.boleh(akun("eko"), "surat:" + id)).isFalse();
        assertThat(baca.boleh(akun("eko"), nomor)).isFalse();
        assertThat(keadaan.bolehBaca(nomor, akun("eko"))).isFalse();
        assertThat(rujukan.statusUntuk(akun("eko"), nomor).judul()).isEqualTo("Nomor 001/MEMO-TI/AK/STMIK-TZK/2027");
        assertThat(rujukan.statusUntuk(akun("eko"), "surat:" + id).judul()).isEqualTo("Surat atau memo");
        assertThat(rujukan.statusUntuk(akun("maya"), "surat:" + id).judul()).contains("Memo 001/", "Rapat kurikulum");
        assertThat(nomor(id).terbacaOleh(uji.pengguna(h.id("eko"), Peran.PEGAWAI))).isTrue();
    }

    @Test
    void ts21PejabatBergantiSesudahTandaTangan() {
        UUID id = tertanda(memo("Rapat kurikulum", List.of(jabatan("kepala_lpm")), List.of()));
        ganti("kepala_lpm", "fajar", "eko");
        JamUji.pada(LocalDateTime.of(2027, 1, 16, 9, 0));
        assertThat(terbaca("fajar", id)).isTrue();
        assertThat(terbaca("eko", id)).isFalse();
    }

    @Test
    void ts22SemuaPegawai() {
        UUID id = tertanda(naskah(JenisSurat.SE, "WK1", "Jadwal ujian", List.of(SEMUA), List.of(), false));
        assertThat(pemberitahuan("eko", id)).hasSize(1);
        UUID baru = UUID.randomUUID();
        Pelaku.tetapkan(akun("wati"));
        db.sql("insert into orang (id, jenis, nama, email, ponsel, nip) values (?, 'pegawai', 'Baru Contoh', 'baru@contoh.invalid', '000-0000-0000', 'T-0099')").param(baru).update();
        assertThat(akses.membaca(uji.akun(baru), id)).isTrue();
        assertThat(kueri.penerima(id)).contains("Eko Contoh").doesNotContain("Baru Contoh");
    }

    @Test
    void ts23TujuanTanpaPenerima() {
        Pelaku.tetapkan(akun("wati"));
        perubahan.berlakukanLangsung(new Perubahan(null, "Wakil Ketua II berhenti", LocalDate.of(2027, 1, 11), "hari", "sk", "SK uji", "impor"),
            List.of(new ItemPerubahan.Akhiri(h.id("wk2"), h.id("sari"))));
        sebagai("tono");
        UUID id = layanan.buat(memo("Rapat anggaran", List.of(jabatan("wk2"), unit("ti")), List.of()));
        assertThatThrownBy(() -> layanan.ajukan(id)).isInstanceOf(PerubahanDitolak.class).hasMessageContaining("tujuan Wakil Ketua Bidang Sumberdaya dan Kerjasama");
        assertThat(status(id)).isEqualTo("draf");
    }

    @Test
    void ts24Tertutup() {
        UUID id = tertanda(naskah(JenisSurat.MEMO, "TI", "Evaluasi kinerja", List.of(orang("maya")), List.of(), true));
        assertThat(pemberitahuan("maya", id)).singleElement().asString().startsWith("Memo 001/").doesNotContain("Evaluasi");
        assertThat(pemberitahuan("tono", id)).allMatch(t -> !t.contains("Evaluasi"));
        assertThat(nomor(id).terbacaOleh(uji.pengguna(h.id("eko"), Peran.PEGAWAI))).isFalse();
        assertThat(terbaca("maya", id)).isTrue();
        assertThat(TawqiUji.satuDokumen().metadata.toString()).doesNotContain("Evaluasi");
        assertThat(keadaan.baca("surat:" + id, h.id("ti"), LocalDate.of(2027, 1, 11)).akhir()).isFalse();
    }

    @Test
    void ts25Dicabut() {
        UUID id = tertanda(memo("Rapat kurikulum", List.of(orang("maya")), List.of()));
        String nomor = "nomor:" + layanan.baris(id).nomorId();
        LocalDate t = LocalDate.of(2027, 1, 11);
        assertThat(keadaan.baca(nomor, h.id("ti"), t).akhir()).isTrue();
        assertThat(keadaan.baca("surat:" + id, h.id("ti"), t)).satisfies(k -> {
            assertThat(k.akhir()).isTrue();
            assertThat(k.berkas()).hasSize(1);
        });
        ditolak("cabut_alasan_wajib", () -> layanan.cabut(id, " "));
        sebagai("maya");
        ditolak("bukan_perekam_unit", () -> layanan.cabut(id, "Batal"));
        sebagai("tono");
        layanan.cabut(id, "Rapat dibatalkan");
        assertThat(TawqiUji.satuDokumen().alasanCabut).isEqualTo("Rapat dibatalkan");
        assertThat(status(id)).isEqualTo("dicabut");
        assertThat(nomor(id)).satisfies(n -> {
            assertThat(n.status()).isEqualTo("ditetapkan");
            assertThat(n.dicabutPada()).isNotNull();
            assertThat(n.alasanCabut()).isEqualTo("Rapat dibatalkan");
        });
        assertThat(pemberitahuan("maya", id)).hasSize(2).last().asString().contains("dicabut", "Rapat dibatalkan");
        assertThat(keadaan.baca(nomor, h.id("ti"), t).akhir()).isFalse();
        assertThat(keadaan.baca("surat:" + id, h.id("ti"), t).akhir()).isFalse();
        ditolak("surat_status_lain", () -> layanan.cabut(id, "Lagi"));
        ditolak("nomor_status_final", () -> register.cabut(layanan.baris(id).nomorId(), "Lagi"));
    }

    @Test
    void ts27Cari() {
        UUID id = tertanda(memo("Rapat kurikulum", List.of(orang("maya")), List.of()));
        layanan.buat(memo("Rapat belum jadi", List.of(orang("maya")), List.of()));
        assertThat(pencarian.cari(uji.pengguna(h.id("maya"), Peran.PEGAWAI), "rapat", 10)).singleElement()
            .satisfies(x -> assertThat(x.tautan()).isEqualTo("/surat/" + id));
        assertThat(pencarian.cari(uji.pengguna(h.id("eko"), Peran.PEGAWAI), "rapat", 10)).isEmpty();
        assertThat(pencarian.cari(uji.pengguna(h.id("tono"), Peran.PEREKAM, Peran.PEGAWAI), "rapat", 10)).hasSize(2);
        assertThat(kueri.daftar(uji.pengguna(h.id("tono"), Peran.PEREKAM), "draf", "MEMO", "jadi")).hasSize(1);
        assertThat(kueri.daftar(uji.pengguna(h.id("tono"), Peran.PEREKAM), null, "ND", null)).isEmpty();
        assertThat(kueri.masuk(uji.pengguna(h.id("maya"), Peran.PEGAWAI), "001/MEMO")).hasSize(1);
        assertThat(kueri.masuk(uji.pengguna(h.id("maya"), Peran.PEGAWAI), "tidak ada")).isEmpty();
    }
}
