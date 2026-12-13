package id.ac.tazkia.tatakelola.akreditasi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.bersama.HakBaca;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;

/** Module 10 test scenarios TA-01 to TA-56 (docs/modules/10-accreditation/test-scenarios.md). */
@SpringBootTest
class SkenarioAkreditasiTest extends DasarAkreditasi {

    @Autowired
    AksesAkreditasi baca;
    @Autowired
    HakBaca hakBaca;

    @org.springframework.beans.factory.annotation.Autowired
    id.ac.tazkia.tatakelola.beranda.KalenderInstitusi kalender;

    // --- Instruments

    @Test
    void ta01MuatInstrumen() {
        assertThat(kueri.kriteria(contoh)).extracting(KueriAkreditasi.Kriteria::kode).containsExactly("K1", "K2");
        assertThat(kueri.indikator(contoh)).extracting(KueriAkreditasi.Indikator::kode).containsExactly("1.a", "2.a", "2.b");
        assertThat(kueri.indikator(contoh)).extracting(KueriAkreditasi.Indikator::institusi).containsExactly(true, false, false);
        assertThat(kueri.butir(contoh)).extracting(KueriAkreditasi.Butir::nomor).containsExactly(1, 2, 3, 4);
        assertThat(kueri.indikator(contoh).get(1).pita()).extracting(Pita::teks)
            .containsExactly("mulai 45", "mulai 35, di bawah 45", "mulai 20, hingga 30");
    }

    void muat(String yaml) {
        instrumen.muat(yaml.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void ta02SemuaKesalahanDisebut() throws IOException {
        String salah = naskah("maks: 45, maks_termasuk: false", "maks: 45, maks_termasuk: true", "pencari: kegiatan_lengkap", "pencari: tebak",
            "{nomor: 3, indikator: 2.a", "{nomor: 3, indikator: 9.z");
        assertThatThrownBy(() -> muat(salah)).isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
            assertThat(e.getAturan()).isEqualTo("instrumen_tidak_sah");
            assertThat(e.getMessage()).contains("pita skor 4 dan 3 tumpang tindih", "pencarian tebak yang tidak ada",
                "butir 3 menyebut indikator 9.z yang tidak ada");
        });
        assertThat(kueri.daftarInstrumen()).hasSize(1);
        ditolak("instrumen_tidak_sah", () -> muat("kode: X"));
        ditolak("instrumen_tidak_terbaca", () -> muat("kode: [tidak ditutup"));
    }

    @Test
    void ta03KodeVersiSama() {
        ditolak("instrumen_unik", () -> instrumen.muat(sumber("/akreditasi/instrumen-contoh.yaml").readAllBytes()));
    }

    @Test
    void ta04ButirDijawabPernyataan() {
        UUID butir = kueri.butir(contoh).getFirst().id();
        instrumen.jawabDenganPernyataan(butir, "RENSTRA-2027", "S1");
        assertThat(kueri.butir(contoh)).filteredOn(b -> b.pernyataan().isEmpty()).extracting(KueriAkreditasi.Butir::nomor).containsExactly(2, 3, 4);
        ditolak("butir_pernyataan_pkey", () -> instrumen.jawabDenganPernyataan(butir, "RENSTRA-2027", "S1"));
        ditolak("pernyataan_rencana_tidak_ada", () -> instrumen.jawabDenganPernyataan(butir, "RENSTRA-2027", "S99"));
        instrumen.lepasPernyataan(butir, "RENSTRA-2027", "S1");
        assertThat(kueri.butir(contoh).getFirst().pernyataan()).isEmpty();
        ditolak("butir_pernyataan_tidak_ada", () -> instrumen.lepasPernyataan(butir, "RENSTRA-2027", "S1"));
    }

    @Test
    void ta05BukanPengelola() {
        sebagai("eko");
        ditolak("bukan_pengelola_mutu", () -> muat(naskah()));
        ditolak("bukan_pengelola_mutu", () -> akreditasi.tambahPengajuan(gelombang, h.id("stmik")));
        ditolak("bukan_pengelola_mutu", () -> paket.ekspor(ti));
    }

    @Test
    void ta06FigurTidakDikenal() {
        assertThatThrownBy(() -> muat(naskah("IND-SERTIFIKASI", "IND-TIDAK-ADA"))).hasMessageContaining("IND-TIDAK-ADA yang tidak ada");
    }

    // --- Evidence and readiness

    @Test
    void ta10BuktiInstitusiSekali() {
        UUID k = sk("11/YC/2026", "Kebijakan Mutu Contoh", null);
        assertThat(status(ti, 1)).isEqualTo("tanpa_bukti");
        assertThat(kueri.saran(satu(ti, 1))).extracting(KeadaanBukti.Keadaan::rujukan).containsExactly("keputusan:" + k);
        akreditasi.kutip(isian(ti, 1), "keputusan:" + k);
        assertThat(isian(ti, 1)).isEqualTo(isian(si, 1));
        assertThat(status(ti, 1)).isEqualTo("ditinjau");
        assertThat(status(si, 1)).isEqualTo("ditinjau");
        assertThat(kueri.saran(satu(ti, 1))).isEmpty();
        ditolak("bukti_butir_pkey", () -> akreditasi.kutip(isian(ti, 1), "keputusan:" + k));
    }

    @Test
    void ta11SaranKegiatan() {
        UUID lengkap = pkm("ti", "PkM lengkap");
        laporan(lengkap, "v1", null);
        UUID belum = pkm("ti", "PkM belum lengkap");
        assertThat(kueri.saran(satu(ti, 4))).extracting(KeadaanBukti.Keadaan::rujukan).containsExactly("kegiatan:" + lengkap);
        assertThat(kueri.saran(satu(si, 4))).isEmpty();
        sebagai("dedi");
        akreditasi.kutip(isian(ti, 4), "kegiatan:" + belum);
        assertThat(status(ti, 4)).isEqualTo("belum_final");
    }

    @Test
    void ta12HakMengutip() {
        UUID k = sk("12/YC/2026", "Keputusan terbuka", null);
        sebagai("dedi");
        akreditasi.kutip(isian(ti, 4), "keputusan:" + k);
        ditolak("bukan_pengisi_butir", () -> akreditasi.kutip(isian(ti, 1), "keputusan:" + k));
        ditolak("bukan_pengisi_butir", () -> akreditasi.kutip(isian(si, 4), "keputusan:" + k));
        sebagai("eko");
        ditolak("bukan_pengisi_butir", () -> akreditasi.lepas(isian(ti, 4), "keputusan:" + k));
    }

    @Test
    void ta20HanyaPembacaMengutip() {
        UUID k = oleh("wati", () -> keputusan.catatEksternal(new LayananKeputusan.Eksternal("Yayasan Contoh", "25/YC/2026", t("2026-10-01"),
            t("2026-10-01"), t("2026-10-01"), null, "Keputusan untuk Dedi", null,
            List.of(new LayananKeputusan.Pembaca("orang", h.id("dedi"))), "sk.pdf", pdf("25"))));
        ditolak("bukti_tidak_terbaca", () -> akreditasi.kutip(isian(ti, 4), "keputusan:" + k));
        sebagai("dedi");
        akreditasi.kutip(isian(ti, 4), "keputusan:" + k);
        assertThat(status(ti, 4)).isEqualTo("ditinjau");
    }

    UUID pkmDikutip() {
        UUID k = pkm("ti", "PkM TI");
        laporan(k, "v1", null);
        oleh("dedi", () -> {
            akreditasi.kutip(isian(ti, 4), "kegiatan:" + k);
            return null;
        });
        return k;
    }

    @Test
    void ta13Penerimaan() {
        pkmDikutip();
        sebagai("dedi");
        ditolak("bukan_pengelola_mutu", () -> akreditasi.terima(isian(ti, 4)));
        UUID belum = pkm("ti", "PkM belum lengkap");
        akreditasi.kutip(isian(ti, 3), "kegiatan:" + belum);
        sebagai("fajar");
        ditolak("bukti_belum_final", () -> akreditasi.terima(isian(ti, 3)));
        ditolak("butir_tanpa_bukti", () -> akreditasi.terima(isian(ti, 2)));
        akreditasi.terima(isian(ti, 4));
        assertThat(satu(ti, 4)).satisfies(i -> {
            assertThat(i.status()).isEqualTo("diterima");
            assertThat(i.putusanOleh()).isEqualTo("Fajar Contoh");
            assertThat(i.putusanPada()).isNotNull();
        });
    }

    @Test
    void ta14BuktiDigantiSesudahDiterima() {
        UUID k = pkm("ti", "PkM TI");
        UUID v1 = laporan(k, "v1", null);
        oleh("dedi", () -> {
            akreditasi.kutip(isian(ti, 4), "kegiatan:" + k);
            return null;
        });
        akreditasi.terima(isian(ti, 4));
        String alamat = satu(ti, 4).bukti().getFirst().berkas().getFirst().alamat();
        laporan(k, "v2", v1);
        assertThat(status(ti, 4)).isEqualTo("ditinjau");
        assertThat(satu(ti, 4).bukti().getFirst().berkas()).singleElement()
            .satisfies(f -> assertThat(f.alamat()).as("alamat tetap").isEqualTo(alamat).isEqualTo("bukti-" + v1 + ".pdf"));
    }

    @Test
    void ta15TambahLaluLepas() {
        pkmDikutip();
        akreditasi.terima(isian(ti, 4));
        UUID k = sk("13/YC/2026", "Keputusan tambahan", null);
        akreditasi.kutip(isian(ti, 4), "keputusan:" + k);
        assertThat(status(ti, 4)).isEqualTo("ditinjau");
        akreditasi.lepas(isian(ti, 4), "keputusan:" + k);
        assertThat(status(ti, 4)).isEqualTo("diterima");
        ditolak("bukti_butir_tidak_ada", () -> akreditasi.lepas(isian(ti, 4), "keputusan:" + k));
    }

    @Test
    void ta16Pengembalian() {
        pkmDikutip();
        assertThat(tugasBeranda("fajar")).anyMatch(x -> x.startsWith("Nilai bukti akreditasi Teknik Informatika CONTOH-2027-1"));
        assertThat(tugasBeranda("dedi")).noneMatch(x -> x.contains("bukti akreditasi"));
        ditolak("isian_kembali_beralasan", () -> akreditasi.kembalikan(isian(ti, 4), " "));
        akreditasi.kembalikan(isian(ti, 4), "Lampirkan daftar hadir");
        assertThat(satu(ti, 4)).satisfies(i -> {
            assertThat(i.status()).isEqualTo("dikembalikan");
            assertThat(i.catatanKembali()).isEqualTo("Lampirkan daftar hadir");
        });
        assertThat(tugasBeranda("dedi")).contains("Perbaiki bukti akreditasi Teknik Informatika CONTOH-2027-1 | Menunggu tindakan");
        assertThat(tugasBeranda("sari")).noneMatch(x -> x.contains("Teknik Informatika"));
        akreditasi.kutip(isian(ti, 4), "keputusan:" + sk("14/YC/2026", "Daftar hadir", null));
        assertThat(status(ti, 4)).isEqualTo("ditinjau");
        akreditasi.terima(isian(ti, 4));
        assertThat(satu(ti, 4).catatanKembali()).isNull();
    }

    @Test
    void ta17AbsenStruktural() {
        ditolak("absen_beralasan", () -> akreditasi.catatAbsen(isian(ti, 2), ""));
        akreditasi.catatAbsen(isian(ti, 2), "Siklus audit eksternal pertama belum berjalan");
        assertThat(status(si, 2)).isEqualTo("absen");
        UUID k = sk("15/YC/2026", "Keputusan", null);
        ditolak("butir_absen", () -> akreditasi.kutip(isian(ti, 2), "keputusan:" + k));
        akreditasi.cabutAbsen(isian(ti, 2));
        ditolak("absen_belum_dicatat", () -> akreditasi.cabutAbsen(isian(ti, 2)));
        akreditasi.kutip(isian(ti, 2), "keputusan:" + k);
        ditolak("absen_berbukti", () -> akreditasi.catatAbsen(isian(ti, 2), "Alasan"));
    }

    @Test
    void ta18RujukanDitolak() {
        UUID i = isian(ti, 2);
        ditolak("rujukan_tidak_sah", () -> akreditasi.kutip(i, "keputusan:" + UUID.randomUUID()));
        ditolak("rujukan_tidak_sah", () -> akreditasi.kutip(i, "sembarang"));
        ditolak("bukti_rujukan_wajib", () -> akreditasi.kutip(i, " "));
        ditolak("rujukan_bukan_bukti", () -> akreditasi.kutip(i, "akreditasi:" + ti));
        ditolak("rujukan_tidak_sah", () -> akreditasi.kutip(i, "indikator:IND-SERTIFIKASI"));
        ditolak("indikator_tidak_ada", () -> akreditasi.kutip(i, "indikator:IND-LAIN:2027"));
    }

    @Test
    void ta18RujukanTanpaBerkas() {
        akreditasi.kutip(isian(ti, 3), "indikator:IND-SERTIFIKASI:2027");
        assertThat(status(ti, 3)).isEqualTo("belum_final");
        sertifikasi("ti", "50");
        assertThat(satu(ti, 3)).satisfies(i -> {
            assertThat(i.status()).isEqualTo("ditinjau");
            assertThat(i.bukti().getFirst().keadaan()).isEqualTo("50");
        });
        UUID versi = kueriStrategi.versiRencana(kueriStrategi.rencanaKode("RENSTRA-2027").orElseThrow().id()).getFirst().id();
        akreditasi.kutip(isian(ti, 3), "versi:" + versi);
        assertThat(status(ti, 3)).as("rencana masih draf").isEqualTo("belum_final");
    }

    @Test
    void ta19KeputusanBerakhir() {
        akreditasi.kutip(isian(ti, 1), "keputusan:" + sk("16/YC/2026", "Kebijakan Mutu sementara", "2027-03-31"));
        akreditasi.terima(isian(ti, 1));
        pada("2027-04-15");
        assertThat(status(ti, 1)).isEqualTo("belum_final");
    }

    @Test
    void ta19KeputusanDibacaPadaTinjauanLampau() {
        UUID k = sk("17/YC/2026", "Kebijakan Mutu lama", "2027-03-31");
        UUID lama = akreditasi.bukaGelombang("CONTOH-2026-2", contoh, t("2026-07-01"), t("2026-12-31"), Map.of("2.a", "2026"));
        UUID p = akreditasi.tambahPengajuan(lama, h.id("ti"));
        pada("2027-04-15");
        akreditasi.kutip(isian(p, 1), "keputusan:" + k);
        assertThat(status(p, 1)).as("berlaku pada akhir tinjauan").isEqualTo("ditinjau");
    }

    // --- Score

    @Test
    void ta30Perkiraan() {
        sertifikasi("ti", "50");
        akreditasi.nilai(ti, "1.a", 4, null);
        akreditasi.nilai(ti, "2.b", 3, "Dua kegiatan per tahun");
        KueriAkreditasi.Perkiraan p = kueri.perkiraan(ti);
        assertThat(p.skor()).extracting(KueriAkreditasi.Skor::skor).containsExactly(4, 4, 3);
        assertThat(p.skor().get(1)).satisfies(s -> {
            assertThat(s.figur()).isEqualByComparingTo("50");
            assertThat(s.periode()).isEqualTo("2027");
            assertThat(s.pita()).isEqualTo("mulai 45");
            assertThat(s.asal()).isEqualTo("lapor");
        });
        assertThat(p.total()).isEqualByComparingTo("375");
        assertThat(p.totalMaks()).isEqualByComparingTo("400");
        assertThat(p.peringkat()).isEqualTo("Contoh Utama");
        assertThat(kueri.perkiraan(si).skor().getFirst().skor()).as("indikator institusi dinilai sekali").isEqualTo(4);
        assertThat(kueri.perkiraan(si).skor().get(2).skor()).isNull();
    }

    @Test
    void ta31DiLuarPita() {
        sertifikasi("si", "32");
        akreditasi.nilai(si, "1.a", 4, null);
        akreditasi.nilai(si, "2.b", 3, null);
        KueriAkreditasi.Perkiraan p = kueri.perkiraan(si);
        assertThat(p.total()).isNull();
        assertThat(p.kurang()).containsExactly("2.a: angka 32 di luar semua rentang skor");
    }

    @Test
    void ta32TanpaAngka() {
        KueriAkreditasi.Skor s = kueri.perkiraan(ti).skor().get(1);
        assertThat(s.figur()).isNull();
        assertThat(s.skor()).isNull();
        assertThat(s.kurang()).contains("IND-SERTIFIKASI");
    }

    @Test
    void ta33TanpaBobot() throws IOException {
        UUID i = instrumen.muat(naskah(", bobot: 200", "", "    bobot: 100\n", "", ", bobot: 100", "").getBytes(StandardCharsets.UTF_8));
        UUID g = akreditasi.bukaGelombang("TANPA-BOBOT", i, t("2026-09-01"), t("2027-08-31"), Map.of("2.a", "2027"));
        UUID p = akreditasi.tambahPengajuan(g, h.id("ti"));
        sertifikasi("ti", "50");
        akreditasi.nilai(p, "1.a", 4, null);
        akreditasi.nilai(p, "2.b", 3, null);
        assertThat(kueri.perkiraan(p).skor()).extracting(KueriAkreditasi.Skor::skor).containsExactly(4, 4, 3);
        assertThat(kueri.perkiraan(p).total()).isNull();
        assertThat(kueri.perkiraan(p).kurang()).containsExactly("instrumen tidak menyatakan bobot untuk 1.a, 2.a, 2.b");
    }

    @Test
    void ta34SkorDitolak() {
        ditolak("skor_pita_dihitung", () -> akreditasi.nilai(ti, "2.a", 4, null));
        ditolak("skor_rubrik", () -> akreditasi.nilai(ti, "2.b", 5, null));
        ditolak("skor_terpenuhi", () -> akreditasi.nilai(ti, "1.a", 3, null));
        ditolak("indikator_instrumen_tidak_ada", () -> akreditasi.nilai(ti, "9.z", 3, null));
    }

    @Test
    void ta35TepatDiAmbang() {
        sertifikasi("ti", "50");
        akreditasi.nilai(ti, "1.a", 1, null);
        akreditasi.nilai(ti, "2.b", 2, null);
        assertThat(kueri.perkiraan(ti).total()).isEqualByComparingTo("200");
        assertThat(kueri.perkiraan(ti).peringkat()).isNull();
    }

    // --- Rounds

    @Test
    void ta40Tahap() {
        akreditasi.catatTahap(ti, "pendaftaran", t("2027-03-02"), null);
        akreditasi.catatTahap(ti, "asesmen_kecukupan", t("2027-03-15"), null);
        ditolak("tahap_berurutan", () -> akreditasi.catatTahap(ti, "asesmen_lapangan", t("2027-03-10"), null));
        ditolak("tahap_berurutan", () -> akreditasi.catatTahap(ti, "penyerahan", t("2027-03-16"), null));
        ditolak("tahap_pengajuan_sah", () -> akreditasi.catatTahap(ti, "keputusan", t("2027-03-16"), null));
        ditolak("tahap_tanggal_wajib", () -> akreditasi.catatTahap(ti, "penyerahan", null, null));
        ditolak("tahap_kegiatan_tidak_ada", () -> akreditasi.catatTahap(ti, "penyerahan", t("2027-03-10"), UUID.randomUUID()));
        akreditasi.catatTahap(ti, "asesmen_kecukupan", t("2027-03-12"), null);
        assertThat(kueri.tahap(ti)).extracting(KueriAkreditasi.Tahap::tanggal).containsExactly(t("2027-03-02"), t("2027-03-12"));
        assertThat(kalender.bulan(java.time.YearMonth.of(2027, 3), h.id("ti"), null).stream().flatMap(List::stream)
            .flatMap(x -> x.baris().stream()).map(b -> b.judul() + " " + b.mulai()))
            .contains("Pendaftaran akreditasi 2027-03-02", "Asesmen kecukupan akreditasi 2027-03-12");
    }

    @Test
    void ta41Ta42Temuan() {
        ditolak("temuan_tahap_belum", () -> akreditasi.catatTemuan(ti, "asesmen_lapangan", "K1", "Target belum ditetapkan"));
        akreditasi.catatTahap(ti, "asesmen_lapangan", t("2027-03-20"), null);
        ditolak("temuan_kriteria_tidak_ada", () -> akreditasi.catatTemuan(ti, "asesmen_lapangan", "K9", "Target belum ditetapkan"));
        UUID temuan = akreditasi.catatTemuan(ti, "asesmen_lapangan", "K1", "Target belum ditetapkan");
        ditolak("temuan_tahap_tanpa_kegiatan", () -> akreditasi.tindakLanjuti(temuan, "Tetapkan target", h.id("kps_ti"), t("2027-06-30")));
        UUID k = asesmen();
        akreditasi.catatTahap(ti, "asesmen_lapangan", t("2027-03-20"), k);
        UUID tl = akreditasi.tindakLanjuti(temuan, "Tetapkan target", h.id("kps_ti"), t("2027-06-30"));
        KueriKegiatan.TindakLanjut x = kueriKegiatan.tindakLanjut(tl);
        assertThat(x.kegiatanId()).isEqualTo(k);
        assertThat(x.menjawab()).isEqualTo("temuan_asesmen:" + temuan);
        assertThat(kueri.satuTemuan(temuan).statusTindakLanjut()).isEqualTo("terbuka");
        assertThat(kueriKegiatan.status("temuan_asesmen:" + temuan).keadaan()).isEqualTo("terbuka");
        ditolak("temuan_asesmen_sudah_ditindaklanjuti", () -> akreditasi.tindakLanjuti(temuan, "Lagi", h.id("kps_ti"), t("2027-06-30")));
    }

    @Test
    void ta43Ta44Keputusan() {
        UUID kTi = keputusanLembaga("ti", "lam_contoh", "301/AK/2027");
        UUID kSi = keputusanLembaga("si", "lam_contoh", "302/AK/2027");
        UUID kLain = keputusanLembaga("ti", "ban_contoh", "303/AK/2027");
        ditolak("keputusan_akreditasi_lain", () -> akreditasi.catatKeputusan(ti, kSi));
        ditolak("keputusan_akreditasi_lain", () -> akreditasi.catatKeputusan(ti, kLain));
        UUID k = sk("18/YC/2026", "Keputusan", null);
        akreditasi.catatKeputusan(ti, kTi);
        assertThat(kueri.pengajuan(ti).keputusan()).isEqualTo("301/AK/2027, Baik");
        assertThat(kueriKegiatan.status("akreditasi:" + ti)).satisfies(s -> {
            assertThat(s.keadaan()).isEqualTo("diputuskan");
            assertThat(s.judul()).contains("CONTOH-2027-1", "Informatika");
        });
        ditolak("pengajuan_sudah_diputuskan", () -> akreditasi.catatKeputusan(ti, kTi));
        ditolak("pengajuan_sudah_diputuskan", () -> akreditasi.kutip(isian(ti, 3), "keputusan:" + k));
        ditolak("pengajuan_sudah_diputuskan", () -> akreditasi.nilai(ti, "2.b", 3, null));
        // Institution items stay open until every round of the batch is decided.
        akreditasi.kutip(isian(ti, 1), "keputusan:" + k);
        akreditasi.catatKeputusan(si, kSi);
        ditolak("pengajuan_sudah_diputuskan", () -> akreditasi.lepas(isian(ti, 1), "keputusan:" + k));
    }

    @Test
    void ta45UnitPengajuan() {
        ditolak("pengajuan_unit_unik", () -> akreditasi.tambahPengajuan(gelombang, h.id("ti")));
        ditolak("akreditasi_unit", () -> akreditasi.tambahPengajuan(gelombang, h.id("lpm")));
        ditolak("gelombang_tidak_ada", () -> akreditasi.tambahPengajuan(UUID.randomUUID(), h.id("ti")));
    }

    @Test
    void ta45Gelombang() {
        ditolak("gelombang_kode_unik", () -> akreditasi.bukaGelombang("CONTOH-2027-1", contoh, t("2026-09-01"), t("2027-08-31"), Map.of("2.a", "2027")));
        ditolak("gelombang_tinjauan_sah", () -> akreditasi.bukaGelombang("G", contoh, t("2027-09-01"), t("2027-08-31"), Map.of("2.a", "2027")));
        ditolak("periode_figur_wajib", () -> akreditasi.bukaGelombang("G", contoh, t("2026-09-01"), t("2027-08-31"), Map.of()));
        assertThatThrownBy(() -> akreditasi.bukaGelombang("G", contoh, t("2026-09-01"), t("2027-08-31"), Map.of("2.a", "2026/2027")))
            .isInstanceOf(PerubahanDitolak.class);
        assertThat(kueri.daftarGelombang()).hasSize(1);
    }

    // --- Packages

    Map<String, byte[]> isi(UUID p) throws IOException {
        Map<String, byte[]> m = new TreeMap<>();
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(paket.unduh(p)))) {
            for (ZipEntry e = z.getNextEntry(); e != null; e = z.getNextEntry()) {
                m.put(e.getName(), z.readAllBytes());
            }
        }
        return m;
    }

    @Test
    void ta50SampaiTa53Paket() throws IOException {
        UUID k = sk("19/YC/2026", "Kebijakan Mutu", null);
        UUID rahasia = sk("20/YC/2026", "Daftar dosen", null);
        akreditasi.kutip(isian(ti, 1), "keputusan:" + k);
        akreditasi.kutip(isian(ti, 2), "keputusan:" + k);
        akreditasi.kutip(isian(ti, 3), "keputusan:" + rahasia);
        for (int n : List.of(1, 2, 3)) {
            akreditasi.terima(isian(ti, n));
        }
        pkmDikutip();
        assertThatThrownBy(() -> paket.ekspor(ti)).isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
            assertThat(e.getAturan()).isEqualTo("zona_belum_ditetapkan");
            assertThat(e.getMessage()).contains("Kebijakan Mutu", "Daftar dosen").doesNotContain("PkM TI");
        });
        paket.tetapkanZona("keputusan:" + k, "publik", null, true);
        paket.tetapkanZona("keputusan:" + rahasia, "terbatas", "Memuat NIDN", false);
        UUID p = paket.ekspor(ti);

        String publik = "publik/keputusan-" + k + ".pdf";
        String terbatas = "terbatas/keputusan-" + rahasia + ".pdf";
        Map<String, byte[]> isi = isi(p);
        assertThat(isi.keySet()).containsExactlyInAnyOrder("indeks.json", publik, terbatas);
        assertThat(isi.get(publik)).isEqualTo(pdf("19/YC/2026"));
        JsonNode indeks = json.readTree(isi.get("indeks.json"));
        JsonNode k1 = indeks.path("kriteria").get(0).path("butir");
        assertThat(k1.get(0).path("bukti").get(0).path("berkas").get(0).asString()).isEqualTo(publik);
        assertThat(k1.get(1).path("bukti").get(0).path("berkas").get(0).asString()).isEqualTo(publik);
        JsonNode butir4 = indeks.path("kriteria").get(1).path("butir").get(1);
        assertThat(butir4.path("status").asString()).isEqualTo("ditinjau");
        assertThat(butir4.path("bukti")).isEmpty();
        assertThat(paket.indeks(p).berkas()).extracting(LayananPaket.BerkasPaket::zona).containsExactlyInAnyOrder("publik", "terbatas");
        ditolak("paket_pertama", () -> paket.selisih(p));
    }

    @Test
    void ta54Selisih() {
        UUID k = pkm("ti", "PkM TI");
        UUID v1 = laporan(k, "v1", null);
        UUID tetap = sk("21/YC/2026", "Tetap", null);
        UUID hapus = sk("22/YC/2026", "Dihapus", null);
        UUID tambah = sk("23/YC/2026", "Ditambah", null);
        sebagai("dedi");
        akreditasi.kutip(isian(ti, 4), "kegiatan:" + k);
        akreditasi.kutip(isian(ti, 4), "keputusan:" + tetap);
        akreditasi.kutip(isian(ti, 4), "keputusan:" + hapus);
        sebagai("fajar");
        akreditasi.terima(isian(ti, 4));
        for (String r : List.of("kegiatan:" + k, "keputusan:" + tetap, "keputusan:" + hapus)) {
            paket.tetapkanZona(r, "publik", null, true);
        }
        paket.ekspor(ti);
        laporan(k, "v2", v1);
        akreditasi.lepas(isian(ti, 4), "keputusan:" + hapus);
        akreditasi.kutip(isian(ti, 4), "keputusan:" + tambah);
        akreditasi.terima(isian(ti, 4));
        paket.tetapkanZona("keputusan:" + tambah, "publik", null, true);
        UUID p2 = paket.ekspor(ti);
        assertThat(paket.paket(p2).nomor()).isEqualTo(2);
        assertThat(paket.selisih(p2)).isEqualTo(new LayananPaket.Selisih(List.of("keputusan-" + tambah + ".pdf"),
            List.of("keputusan-" + hapus + ".pdf"), List.of("bukti-" + v1 + ".pdf")));
    }

    @Test
    void ta55Zona() {
        UUID k = sk("24/YC/2026", "Keputusan", null);
        ditolak("zona_rujukan_tidak_ada", () -> paket.tetapkanZona("keputusan:" + k, "publik", null, true));
        akreditasi.kutip(isian(ti, 1), "keputusan:" + k);
        ditolak("zona_publik_dinyatakan", () -> paket.tetapkanZona("keputusan:" + k, "publik", null, false));
        ditolak("zona_terbatas_beralasan", () -> paket.tetapkanZona("keputusan:" + k, "terbatas", null, false));
        ditolak("zona_sah", () -> paket.tetapkanZona("keputusan:" + k, "umum", null, false));
    }

    // --- Who reads a round (Module 13, UI-35, UI-36)

    List<String> pembaca(java.util.function.Predicate<UUID> boleh) {
        return java.util.stream.Stream.of("dedi", "sari", "budi", "rina", "fajar", "dewi", "wati", "agus", "nina", "lina", "eko")
            .filter(r -> boleh.test(akun(r))).toList();
    }

    @Test
    void tu56PembacaPengajuan() {
        // TI is headed by Dedi and SI, as Plt, by Sari, who is also Wakil Ketua II.
        assertThat(pembaca(a -> baca.paket(a, ti))).containsExactly("dedi", "fajar", "dewi", "wati");
        assertThat(pembaca(a -> baca.kesiapan(a, ti))).containsExactly("dedi", "sari", "budi", "rina", "fajar", "dewi", "wati");
        assertThat(pembaca(a -> baca.kesiapanInstitusi(a, gelombang))).containsExactly("dedi", "sari", "budi", "rina", "fajar", "dewi", "wati");

        // An activity of TI is cited: the officials who may record it own the evidence, and read that round only.
        pkmDikutip();
        assertThat(pembaca(a -> baca.kesiapan(a, ti))).contains("agus").doesNotContain("nina", "lina", "eko");
        assertThat(pembaca(a -> baca.kesiapan(a, si))).doesNotContain("agus", "dedi", "nina", "eko");
        assertThat(pembaca(a -> baca.paket(a, ti))).doesNotContain("agus");

        akreditasi.catatTahap(ti, "asesmen_lapangan", t("2027-03-20"), asesmen());
        UUID temuan = akreditasi.catatTemuan(ti, "asesmen_lapangan", "K1", "Target belum ditetapkan");
        UUID tl = akreditasi.tindakLanjuti(temuan, "Tetapkan target", h.id("kabag_apk"), t("2027-06-30"));
        assertThat(pembaca(a -> hakBaca.boleh(a, "temuan_asesmen:" + temuan))).contains("dedi", "agus").doesNotContain("nina", "eko");
        assertThat(kueriKegiatan.statusUntuk(akun("eko"), "temuan_asesmen:" + temuan).judul()).isEqualTo("Temuan asesmen K1");
        assertThat(pembaca(a -> hakBaca.boleh(a, "tindak_lanjut:" + tl))).contains("nina").doesNotContain("eko");
    }

    @Test
    void ta56UnduhPaket() {
        UUID p = paket.ekspor(ti);
        sebagai("eko");
        ditolak("bukan_pengelola_mutu", () -> paket.unduh(p));
        assertThat(paket.daftar(ti)).hasSize(1);
        ditolak("paket_tidak_ada", () -> paket.indeks(UUID.randomUUID()));
    }

    @Test
    void alamatHalamanMenjadiRujukan() {
        UUID id = UUID.randomUUID();
        assertThat(Rujukan.dariAlamat("https://contoh.invalid/keputusan/" + id + "?x=1")).isEqualTo("keputusan:" + id);
        assertThat(Rujukan.dariAlamat("https://contoh.invalid/kegiatan/naskah/" + id)).isEqualTo("naskah:" + id);
        assertThat(Rujukan.dariAlamat("/kegiatan/" + id + "#bukti")).isEqualTo("kegiatan:" + id);
        assertThat(Rujukan.dariAlamat("keputusan:" + id)).isEqualTo("keputusan:" + id);
        assertThat(Rujukan.dariAlamat("https://contoh.invalid/lain")).isEqualTo("https://contoh.invalid/lain");
    }
}
