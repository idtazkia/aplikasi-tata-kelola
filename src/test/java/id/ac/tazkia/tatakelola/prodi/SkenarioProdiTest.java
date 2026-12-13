package id.ac.tazkia.tatakelola.prodi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananJenisKegiatan;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.organisasi.PersetujuanUji;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import id.ac.tazkia.tatakelola.register.LayananAgenda;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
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
 * The Study programs scenarios TP-01 to TP-42 (docs/modules/06-study-programs/test-scenarios.md) on
 * the fabricated history, with invented accreditors and decrees: TI and SI operating with their
 * accreditation, the institution's accreditation, and a proposal KB submitted through SIAGA. Wati
 * Contoh is the administrator; the clock stands at 11 January 2027.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
class SkenarioProdiTest {

    static final byte[] PDF = "%PDF-1.4\n% keputusan uji\n".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    JdbcClient db;
    @Autowired
    ImporSejarah imporSejarah;
    @Autowired
    ImporRegister imporRegister;
    @Autowired
    LayananJenisKegiatan jenis;
    @Autowired
    LayananPerubahan perubahan;
    @Autowired
    LayananPersetujuan persetujuan;
    @Autowired
    LayananAkses akses;
    @Autowired
    LayananKeputusan keputusan;
    @Autowired
    LayananAgenda agenda;
    @Autowired
    LayananProdi layanan;
    @Autowired
    KueriProdi kueri;
    @Autowired
    KueriKegiatan kueriKegiatan;
    @Autowired
    PemeriksaProdi pemeriksa;
    @Autowired
    id.ac.tazkia.tatakelola.beranda.KalenderInstitusi kalender;

    ImporSejarah.Hasil h;
    PersetujuanUji uji;
    UUID ti;
    UUID si;
    UUID kb;
    UUID siMinimum;
    UUID siBaik;
    UUID institusiLama;

    @BeforeEach
    void mulai() throws IOException {
        DataUji.kosongkan(db);
        DataUji.pasangPelaku(db);
        h = imporSejarah.impor(sumber("/organisasi/sejarah-contoh.yaml"));
        imporRegister.impor(sumber("/register/register-contoh.yaml"));
        jenis.impor(sumber("/kegiatan/jenis-kegiatan.yaml").readAllBytes());
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Administrator data organisasi uji");
        JamUji.pada(LocalDateTime.of(2027, 1, 11, 9, 0));
        uji = new PersetujuanUji(db, perubahan, persetujuan);
        sebagai("wati");
        layanan.tambahLembaga("lam_contoh", "LAM Informatika Contoh", t("2003-01-01"));
        layanan.tambahLembaga("ban_contoh", "Badan Akreditasi Contoh", t("2003-01-01"));

        ti = layanan.catatTerpasang(new LayananProdi.Terpasang("S1", "Teknik Informatika", "S.Kom.", "Ilmu Komputer",
            h.id("ti"), sk("001/IZIN/2003", "Izin Teknik Informatika", "2003-06-10", null), t("2003-06-10")));
        si = layanan.catatTerpasang(new LayananProdi.Terpasang("S1", "Sistem Informasi", "S.Kom.", "Ilmu Komputer",
            h.id("si"), sk("002/IZIN/2023", "Izin Sistem Informasi", "2023-08-01", null), t("2023-08-01")));
        layanan.tetapkanPenanggung(ti, "lam_contoh", t("2003-06-10"));
        layanan.tetapkanPenanggung(si, "lam_contoh", t("2023-08-01"));
        siMinimum = akreditasi(h.id("si"), "lam_contoh", "090/AKMIN/2024", "Akreditasi Minimum", "2024-07-01", "2029-06-30", null);
        siBaik = akreditasi(h.id("si"), "lam_contoh", "296/AK/2026", "Baik", "2026-06-26", "2027-12-31", siMinimum);
        UUID tiMinimum = akreditasi(h.id("ti"), "lam_contoh", "078/AKMIN/2024", "Akreditasi Minimum", "2024-06-01", "2029-05-31", null);
        akreditasi(h.id("ti"), "lam_contoh", "286/AK/2026", "Baik", "2026-06-12", "2027-12-31", tiMinimum);
        institusiLama = akreditasi(h.id("stmik"), "ban_contoh", "1034/BAK/2024", "Baik", "2024-05-15", "2026-05-14", null);
        akreditasi(h.id("stmik"), "ban_contoh", "184/BAK/2026", "Terakreditasi", "2026-04-14", "2027-04-14", institusiLama);

        kb = layanan.usulkan(new LayananProdi.Usulan("S1", "Kecerdasan Buatan", "S.Kom.", "Ilmu Komputer", null, h.id("stmik"),
            h.id("fajar"), List.of(h.id("agus")), t("2026-10-01")));
        layanan.ajukan(kb, "siaga", "90001", t("2026-11-20"));
    }

    @AfterEach
    void selesai() {
        Pelaku.hapus();
        DataUji.kosongkan(db);
    }

    @Autowired
    id.ac.tazkia.tatakelola.beranda.DaftarTugas beranda;

    /** What the person's home page lists (Module 12, TB-20 to TB-25). */
    List<String> tugasBeranda(String ref, Peran... peran) {
        return beranda.untuk(uji.pengguna(h.id(ref), peran)).stream().map(x -> x.judul() + " | " + x.sisa()).toList();
    }

    // --- Helpers

    static InputStream sumber(String jalur) {
        InputStream in = SkenarioProdiTest.class.getResourceAsStream(jalur);
        if (in == null) {
            throw new UncheckedIOException(new IOException("Tidak ada " + jalur));
        }
        return in;
    }

    static LocalDate t(String iso) {
        return LocalDate.parse(iso);
    }

    static void ditolak(String aturan, ThrowingCallable aksi) {
        assertThatThrownBy(aksi).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).as(e.getMessage()).isEqualTo(aturan));
    }

    UUID sebagai(String ref) {
        UUID a = uji.akun(h.id(ref));
        Pelaku.tetapkan(a);
        return a;
    }

    UUID sk(String nomor, String tentang, String berlaku, String sampai) {
        LocalDate b = t(berlaku);
        // A decree taking effect later is set and received today.
        LocalDate ditetapkan = b.isAfter(t("2027-01-11")) ? t("2027-01-11") : b;
        return keputusan.catatEksternal(new LayananKeputusan.Eksternal("Kementerian Contoh", nomor, ditetapkan, ditetapkan, b,
            sampai == null ? null : t(sampai), tentang, null, List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)),
            "sk.pdf", PDF));
    }

    UUID akreditasi(UUID unit, String lembaga, String nomor, String peringkat, String mulai, String sampai, UUID menggantikan) {
        return layanan.catatAkreditasi(new LayananProdi.Akreditasi(unit, lembaga, nomor, peringkat, t(mulai), t(sampai),
            sk(nomor, "Akreditasi " + nomor, mulai, sampai), menggantikan));
    }

    UUID unitProdi(String kode, String nama, String tanggal) {
        UUID id = Uuid7.baru();
        UUID pelaku = Pelaku.wajib();
        DataUji.pasangPelaku(db);
        try {
            perubahan.berlakukanLangsung(new Perubahan(null, "Pendirian " + nama, t(tanggal), "hari", "sk", "Izin", "impor"),
                List.of(new ItemPerubahan.DirikanUnit(id, "prodi", kode, nama, h.id("stmik"), List.of())));
        } finally {
            Pelaku.tetapkan(pelaku);
        }
        return id;
    }

    String tahap(UUID program, String tanggal) {
        return db.sql("select tahap_pada(?, ?)").params(program, t(tanggal)).query(String.class).single();
    }

    List<String> pemberitahuan(String ref) {
        return db.sql("select teks from pemberitahuan where orang_id = ? order by waktu, id").param(h.id(ref))
            .query(String.class).list();
    }

    UUID dkv() {
        return layanan.usulkan(new LayananProdi.Usulan("S1", "Desain Komunikasi Visual", "S.Ds.", "Seni", "Fakultas Desain",
            h.id("stmik"), h.id("fajar"), List.of(h.id("agus"), h.id("nina")), t("2027-01-11")));
    }

    UUID suratMasuk(String perihal) {
        agenda.catatMasuk(new LayananAgenda.Masuk("123/KEM/2027", "Kementerian Contoh", t("2027-01-05"), t("2027-01-06"),
            perihal, null));
        return db.sql("select id from naskah_masuk where perihal = ?").param(perihal).query(UUID.class).single();
    }

    // --- The program and its stage

    @Test
    void tp01Usulan() {
        UUID dkv = dkv();
        assertThat(tahap(dkv, "2027-01-11")).isEqualTo("usulan");
        KueriProdi.Detail d = kueri.detail(dkv);
        assertThat(d.rencanaInduk()).isEqualTo("Fakultas Desain");
        KueriKegiatan.Detail dosir = kueriKegiatan.detail(d.kegiatanUsulanId());
        assertThat(dosir.ringkas().unitId()).isEqualTo(h.id("stmik"));
        assertThat(dosir.artefak()).extracting(KueriKegiatan.Artefak::jenisArtefak)
            .containsExactlyInAnyOrder("siaga_studi_kelayakan", "siaga_kurikulum", "siaga_pernyataan_dosen");
        assertThat(dosir.peserta()).containsExactlyInAnyOrder("Agus Contoh", "Nina Contoh");
    }

    @Test
    void tp02BukanAdmin() {
        sebagai("dewi");
        ditolak("bukan_admin_organisasi", this::dkv);
    }

    @Test
    void tp03Pengajuan() {
        UUID dkv = dkv();
        layanan.putuskanMengajukan(dkv, t("2027-01-11"), "Pertimbangan Senat 11 Januari 2027");
        layanan.ajukan(dkv, "siaga", "90002", t("2027-01-11"));
        assertThat(tahap(dkv, "2027-01-11")).isEqualTo("diajukan");
        UUID lain = layanan.usulkan(new LayananProdi.Usulan("S1", "Film dan Televisi", "S.Sn.", "Seni", null, h.id("stmik"),
            h.id("fajar"), List.of(), t("2027-01-11")));
        ditolak("pengajuan_prodi_portal_unik", () -> layanan.ajukan(lain, "siaga", "90002", t("2027-01-11")));
    }

    @Test
    void tp04Revisi() {
        UUID p = kueri.detail(kb).pengajuan().getFirst().id();
        UUID r1 = layanan.mintaRevisi(p, t("2026-12-01"), "Perbaiki CPL kurikulum", t("2026-12-15"));
        layanan.jawabRevisi(r1, t("2026-12-10"), "Kurikulum diperbarui");
        layanan.mintaRevisi(p, t("2027-01-05"), "Lengkapi pernyataan dosen", t("2027-01-10"));
        assertThat(kueri.detail(kb).revisi()).hasSize(2);
        assertThat(kueri.laporan(t("2027-01-01"), t("2027-12-31")).revisiTerbuka())
            .extracting(KueriProdi.Revisi::permintaan).containsExactly("Lengkapi pernyataan dosen");
        ditolak("revisi_sudah_dijawab", () -> layanan.jawabRevisi(r1, t("2026-12-11"), "Lagi"));
    }

    @Test
    void tp05Ditolak() {
        UUID dkv = dkv();
        layanan.ajukan(dkv, "siaga", "90002", t("2027-01-11"));
        UUID surat = suratMasuk("Penolakan usulan DKV");
        ditolak("tahap_dokumen", () -> layanan.ditolak(dkv, null, t("2027-01-11")));
        layanan.ditolak(dkv, surat, t("2027-01-11"));
        assertThat(tahap(dkv, "2027-01-11")).isEqualTo("ditolak");
        layanan.ajukan(dkv, "siaga", "90003", t("2027-01-11"));
        assertThat(tahap(dkv, "2027-01-11")).isEqualTo("diajukan");
    }

    @Test
    void tp06Tp07Tp10Izin() {
        UUID izin = sk("003/IZIN/2027", "Izin Kecerdasan Buatan", "2027-03-01", null);
        ditolak("program_tanpa_unit", () -> layanan.beroperasi(kb, null, izin));
        UUID unit = unitProdi("KB", "Kecerdasan Buatan", "2027-03-01");
        layanan.beroperasi(kb, unit, izin);
        assertThat(tahap(kb, "2027-02-28")).isEqualTo("diajukan");
        assertThat(tahap(kb, "2027-03-01")).isEqualTo("beroperasi");
        // TP-10: the timeline, each change with its document.
        assertThat(kueri.detail(kb).tahap()).extracting(KueriProdi.Tahap::tahap).containsExactly("usulan", "diajukan", "beroperasi");
        assertThat(kueri.detail(kb).tahap().get(1).dokumen()).contains("90001");
        assertThat(kueri.detail(kb).tahap().get(2).dokumen()).contains("003/IZIN/2027");
    }

    @Test
    void tp08UnitSalah() {
        UUID izin = sk("003/IZIN/2027", "Izin Kecerdasan Buatan", "2027-03-01", null);
        ditolak("program_unit_bukan_prodi", () -> layanan.beroperasi(kb, h.id("lab"), izin));
        UUID unit = unitProdi("KB", "Kecerdasan Buatan", "2027-03-02");
        ditolak("program_unit_tanggal_izin", () -> layanan.beroperasi(kb, unit, izin));
    }

    @Test
    void tp09Urutan() {
        UUID dkv = dkv();
        UUID izin = sk("004/IZIN/2027", "Izin DKV", "2027-03-01", null);
        UUID unit = unitProdi("DKV", "Desain Komunikasi Visual", "2027-03-01");
        ditolak("tahap_urutan", () -> layanan.beroperasi(dkv, unit, izin));
        ditolak("tahap_tanggal_mundur", () -> layanan.ditolak(kb, suratMasuk("Penolakan lama"), t("2026-11-01")));
    }

    @Test
    void tp11GantiNama() {
        UUID dasar = sk("005/SK/2027", "Perubahan nama SI", "2027-09-01", null);
        layanan.gantiNama(si, "Sistem dan Teknologi Informasi", "S.Kom.", "Ilmu Komputer", t("2027-09-01"), dasar);
        assertThat(kueri.ringkas(si, t("2027-08-31")).orElseThrow().nama()).isEqualTo("Sistem Informasi");
        assertThat(kueri.ringkas(si, t("2027-09-01")).orElseThrow().nama()).isEqualTo("Sistem dan Teknologi Informasi");
    }

    @Test
    void tp12KodePddikti() {
        layanan.kodePddikti(si, "57201");
        ditolak("program_kode_pddikti_unik", () -> layanan.kodePddikti(kb, "57201"));
    }

    // --- Dossier readers (A3)

    @Test
    void tp15Tp16PembacaDosir() {
        UUID dosir = kueri.detail(kb).kegiatanUsulanId();
        LocalDate t = t("2027-01-11");
        assertThat(kueriKegiatan.bolehBacaBukti(dosir, uji.akun(h.id("agus")), t)).isTrue();
        assertThat(kueriKegiatan.bolehBacaBukti(dosir, uji.akun(h.id("fajar")), t)).isTrue();
        assertThat(kueriKegiatan.bolehBacaBukti(dosir, uji.akun(h.id("joko")), t)).isTrue();
        assertThat(kueriKegiatan.bolehBacaBukti(dosir, uji.akun(h.id("rina")), t)).isTrue();
        assertThat(kueriKegiatan.bolehBacaBukti(dosir, uji.akun(h.id("eko")), t)).isFalse();
        // TP-16: quality assurance moves to a task force with Eko and without Joko.
        UUID tim = Uuid7.baru();
        DataUji.pasangPelaku(db);
        perubahan.berlakukanLangsung(new Perubahan(null, "Tim mutu", t("2027-02-01"), "hari", "sk", "SK uji", "impor"), List.of(
            new ItemPerubahan.BentukBadan(tim, "tim", "TIM-MUTU", "Tim Mutu", h.id("stmik"), true, false, null, List.of()),
            new ItemPerubahan.TetapkanAnggota(tim, "ketua", null, h.id("eko")),
            new ItemPerubahan.AkhiriFungsi("penjaminan_mutu", h.id("stmik")),
            new ItemPerubahan.TugaskanFungsi("penjaminan_mutu", h.id("stmik"), null, null, tim)));
        assertThat(kueriKegiatan.bolehBacaBukti(dosir, uji.akun(h.id("eko")), t("2027-02-01"))).isTrue();
        assertThat(kueriKegiatan.bolehBacaBukti(dosir, uji.akun(h.id("joko")), t("2027-02-01"))).isFalse();
    }

    // --- Accreditation (A5)

    @Test
    void tp20AkreditasiBerlaku() {
        assertThat(kueri.akreditasiUnit(h.id("si"), t("2025-01-01"))).filteredOn(KueriProdi.Akreditasi::berlaku)
            .singleElement().satisfies(a -> assertThat(a.peringkat()).isEqualTo("Akreditasi Minimum"));
        assertThat(kueri.akreditasiUnit(h.id("si"), t("2026-07-01"))).filteredOn(KueriProdi.Akreditasi::berlaku)
            .singleElement().satisfies(a -> {
                assertThat(a.peringkat()).isEqualTo("Baik");
                assertThat(a.sampai()).isEqualTo(t("2027-12-31"));
            });
    }

    @Test
    void tp21AkreditasiTanpaUnit() {
        ditolak("akreditasi_bukan_prodi_atau_institusi",
            () -> akreditasi(h.id("lab"), "lam_contoh", "999/AK/2027", "Baik", "2027-01-01", "2031-12-31", null));
        ditolak("akreditasi_menggantikan_unik",
            () -> akreditasi(h.id("si"), "lam_contoh", "300/AK/2027", "Baik", "2027-01-01", "2031-12-31", siMinimum));
    }

    @Test
    void tp22Tp24Pengingat() {
        JamUji.pada(LocalDateTime.of(2027, 7, 1, 9, 0));
        assertThat(tugasBeranda("sari")).contains("Siapkan reakreditasi Sistem Informasi | 183 hari lagi");
        assertThat(tugasBeranda("fajar")).contains("Siapkan reakreditasi Teknik Informatika | 183 hari lagi");
        assertThat(tugasBeranda("eko")).isEmpty();
        pemeriksa.periksa();
        pemeriksa.periksa();
        assertThat(pemberitahuan("sari")).filteredOn(x -> x.contains("Sistem Informasi")).hasSize(1)
            .first().asString().contains("6 bulan");
        assertThat(pemberitahuan("fajar")).filteredOn(x -> x.contains("Sistem Informasi")).hasSize(1);
        assertThat(db.sql("select count(*) from pengingat_akreditasi where akreditasi_id = ?").param(siBaik).query(Integer.class)
            .single()).isEqualTo(3);
        assertThat(db.sql("select count(*) from pengingat_akreditasi where akreditasi_id = ?").param(siMinimum)
            .query(Integer.class).single()).isZero();
        // TP-24: TI has no head; its reminder goes to quality assurance, the administrator is told.
        assertThat(pemberitahuan("wati")).anySatisfy(x -> assertThat(x).contains("Teknik Informatika").contains("tidak memiliki kepala"));
        assertThat(pemberitahuan("fajar")).filteredOn(x -> x.contains("Teknik Informatika")).hasSize(1);
    }

    @Test
    void tp23AkreditasiInstitusi() {
        pemeriksa.periksa();
        assertThat(pemberitahuan("rina")).singleElement().asString().contains("STMIK").contains("6 bulan");
        assertThat(pemberitahuan("fajar")).filteredOn(x -> x.contains("STMIK")).hasSize(1);
        JamUji.pada(LocalDateTime.of(2027, 4, 15, 9, 0));
        pemeriksa.periksa();
        pemeriksa.periksa();
        assertThat(pemberitahuan("wati")).filteredOn(x -> x.contains("berakhir 2027-04-14") && x.contains("belum ada"))
            .hasSize(1);
        assertThat(kueri.akreditasiUnit(h.id("stmik"), t("2027-04-15"))).noneMatch(KueriProdi.Akreditasi::berlaku);
        assertThat(institusiLama).isNotNull();
        assertThat(tugasBeranda("wati", Peran.ADMIN_ORGANISASI)).contains("Akreditasi STMIK Tazkia sudah berakhir | Terlambat 1 hari");
        assertThat(tugasBeranda("rina")).contains("Akreditasi STMIK Tazkia sudah berakhir | Terlambat 1 hari");
        assertThat(tugasBeranda("eko")).isEmpty();
        assertThat(kalender.tahun(2027, null, id.ac.tazkia.tatakelola.bersama.SumberAcara.Jenis.akreditasi).get(3).baris()).singleElement()
            .satisfies(b -> assertThat(b.tautan()).isEqualTo("/akreditasi-institusi"));
        assertThat(kalender.tahun(2027, h.id("si"), id.ac.tazkia.tatakelola.bersama.SumberAcara.Jenis.akreditasi).get(11).baris())
            .singleElement().satisfies(b -> assertThat(b.tautan()).isEqualTo("/prodi/" + si));
    }

    @Test
    void tp25Penanggung() {
        layanan.tetapkanPenanggung(si, "ban_contoh", t("2028-01-01"));
        assertThat(kueri.penanggung(si, t("2027-12-31"))).contains("lam_contoh");
        assertThat(kueri.penanggung(si, t("2028-01-01"))).contains("ban_contoh");
    }

    // --- Transfer and closure

    @Test
    void tp30Pindahan() {
        UUID unit = unitProdi("MBS", "Manajemen Bisnis Syariah", "2027-02-01");
        UUID pindah = sk("006/PINDAH/2027", "Pengalihan program studi MBS", "2027-02-01", null);
        UUID mbs = layanan.catatPindahan(new LayananProdi.Terpasang("S1", "Manajemen Bisnis Syariah", "S.E.", "Ekonomi", unit,
            pindah, t("2027-02-01")), new LayananProdi.Pindahan("Institut Contoh", "010/IZIN/2010", "Baik Sekali", 85));
        assertThat(tahap(mbs, "2027-02-01")).isEqualTo("beroperasi");
        assertThat(kueri.detail(mbs).asal()).isEqualTo("pindahan");
    }

    @Test
    void tp31Tp32Penutupan() {
        UUID tutup = sk("007/TUTUP/2027", "Penutupan TI", "2027-08-01", null);
        layanan.tutup(ti, new LayananProdi.Penutupan(tutup, t("2027-08-01"), "Mahasiswa dialihkan ke SI", t("2029-07-31")));
        layanan.sisaMahasiswa(ti, t("2027-08-01"), 40);
        assertThat(tahap(ti, "2027-08-01")).isEqualTo("penutupan");
        assertThat(kueri.laporan(t("2027-01-01"), t("2027-12-31")).penutupan()).isEmpty();
        layanan.sisaMahasiswa(ti, t("2029-06-30"), 12);
        DataUji.pasangPelaku(db);
        ItemPerubahan bubar = new ItemPerubahan.BubarkanUnit(h.id("ti"));
        assertThatThrownBy(() -> perubahan.berlakukanLangsung(new Perubahan(null, "Pembubaran TI", t("2029-08-01"), "hari", "sk",
            "SK uji", "impor"), List.of(bubar))).isInstanceOfSatisfying(PerubahanDitolak.class,
            e -> assertThat(e.getAturan()).isIn("prodi_masih_bermahasiswa", "jabatan_unit_di_luar_unit"));
        sebagai("wati");
        layanan.sisaMahasiswa(ti, t("2029-07-31"), 0);
        assertThat(kueri.detail(ti).sisa()).contains(0);
    }

    // --- Reading, reports, references

    @Test
    void tp40DaftarPadaTanggal() {
        assertThat(kueri.daftar(t("2025-09-01"))).extracting(KueriProdi.Ringkas::nama)
            .containsExactlyInAnyOrder("Sistem Informasi", "Teknik Informatika");
        dkv();
        assertThat(kueri.daftar(t("2027-01-11"))).extracting(KueriProdi.Ringkas::nama, KueriProdi.Ringkas::tahap)
            .contains(org.assertj.core.groups.Tuple.tuple("Kecerdasan Buatan", "diajukan"),
                org.assertj.core.groups.Tuple.tuple("Desain Komunikasi Visual", "usulan"),
                org.assertj.core.groups.Tuple.tuple("Sistem Informasi", "beroperasi"));
        assertThat(kueri.daftar(t("2027-01-11"))).filteredOn(r -> r.nama().equals("Sistem Informasi")).singleElement()
            .satisfies(r -> {
                assertThat(r.kepala()).isEqualTo("Sari Contoh");
                assertThat(r.akreditasiSampai()).isEqualTo(t("2027-12-31"));
            });
    }

    @Test
    void tp41Laporan() {
        dkv();
        KueriProdi.Laporan l = kueri.laporan(t("2027-01-01"), t("2027-12-31"));
        assertThat(l.akreditasiBerakhir()).extracting(KueriProdi.Ringkas::nama)
            .containsExactlyInAnyOrder("Sistem Informasi", "Teknik Informatika");
        assertThat(l.akreditasiInstitusiBerakhir()).extracting(KueriProdi.Akreditasi::nomor).containsExactly("184/BAK/2026");
        assertThat(l.usulanTanpaKeputusan()).extracting(KueriProdi.Ringkas::nama).containsExactly("Desain Komunikasi Visual");
    }

    @Test
    void tp42Rujukan() {
        assertThat(kueri.status(kb).judul()).isEqualTo("Kecerdasan Buatan");
        assertThat(kueri.status(kb).keadaan()).isEqualTo("diajukan");
        assertThatThrownBy(() -> kueri.status(UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
    }
}
