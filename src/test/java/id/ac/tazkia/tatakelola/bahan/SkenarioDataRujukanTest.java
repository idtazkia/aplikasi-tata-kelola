package id.ac.tazkia.tatakelola.bahan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.ac.tazkia.tatakelola.akreditasi.KeadaanBukti;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananNaskahKegiatan;
import id.ac.tazkia.tatakelola.keputusan.TawqiUji;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

/** Module 14 test scenarios TB-01 to TB-25: sheets of reference data and requests for them. */
class SkenarioDataRujukanTest extends DasarBahan {

    /** TB-01. */
    @Test
    void memoDitandatanganiMenerbitkanLembar() throws Exception {
        UUID l = drafLab("2027-01-08");
        UUID n = memo(l);
        assertThat(status(l)).isEqualTo("draf");
        TawqiUji.Dokumen d = ajukan(n);
        assertThat(d.jenisDokumen()).isEqualTo("MEMO_TATA_KELOLA");
        assertThat(status(l)).isEqualTo("menunggu_tanda_tangan");

        KueriKegiatan.Naskah x = kueriKegiatan.naskah(n);
        assertThat(x.nomorTeks()).isEqualTo("001/MEMO-LAB/SP/STMIK-TZK/2027");
        try (var pdf = Loader.loadPDF(oleh("tono", () -> naskah.berkas(n, false)))) {
            assertThat(new PDFTextStripper().getText(pdf)).contains("Data rujukan Laboratorium komputer", "8 Januari 2027", "Jumlah komputer",
                "40 unit", "Kapasitas ruang", "30 kursi", "Kepala Laboratorium Komputer");
        }

        assertThat(kirim(TawqiUji.tandatanganiOleh(d, "kabag.lab"), "SIGNED")).isEqualTo(200);
        KueriLembar.Lembar terbit = kueri.lembar(l);
        assertThat(terbit.status()).isEqualTo("terbit");
        assertThat(terbit.nomor()).isEqualTo(1);
        assertThat(terbit.sumber()).isEqualTo("naskah:" + n);
        assertThat(terbit.sumberJudul()).contains("001/MEMO-LAB/SP/STMIK-TZK/2027");
        assertThat(kueri.terbit("jumlah KOMPUTER")).extracting(KueriLembar.Lembar::id).containsExactly(l);
        assertThat(kueri.terbit("perpustakaan")).isEmpty();
        // The activity registered for the memo holds it as final evidence.
        assertThat(kueriKegiatan.ringkas(x.kegiatanId()).orElseThrow().kelengkapan()).isEqualTo("lengkap");
    }

    /** TB-02. */
    @Test
    void hanyaUnitItuYangMengisi() {
        UUID l = drafLab("2027-01-08");
        UUID topik = kueri.lembar(l).topikId();
        for (String orang : List.of("eko", "dedi")) {
            sebagai(orang);
            ditolak("bukan_perekam_unit", () -> lembar.tambahTopik(h.id("lab"), "Ruang server"));
            ditolak("bukan_perekam_unit", () -> lembar.mulaiVersi(topik, t("2027-01-08")));
            ditolak("bukan_perekam_unit", () -> lembar.simpan(l, t("2027-01-08"), isiLab("1", "1")));
            ditolak("bukan_perekam_unit", () -> lembar.buatMemo(l, new LayananLembar.Memo(null, "Kota Contoh", "SP")));
        }
    }

    /** TB-03, TB-04. */
    @Test
    void lembarTerkunciSelamaMemoMenunggu() {
        UUID l = drafLab("2027-01-08");
        UUID n = memo(l);
        TawqiUji.Dokumen d = ajukan(n);
        ditolak("lembar_menunggu_tanda_tangan", () -> lembar.simpan(l, t("2027-01-08"), isiLab("41", "30")));
        ditolak("lembar_menunggu_tanda_tangan", () -> lembar.buatMemo(l, new LayananLembar.Memo(null, "Kota Contoh", "SP")));

        assertThat(kirim(TawqiUji.tolakOleh(d, "kabag.lab", "CONTENT_ERROR", "Jumlah komputer 41"), "REJECTED")).isEqualTo(200);
        assertThat(status(l)).isEqualTo("draf");
        assertThat(kueri.lembar(l).alasanKembali()).contains("Jumlah komputer 41");
        lembar.simpan(l, t("2027-01-08"), isiLab("41", "30"));
        tandatangani(n);
        assertThat(kueri.lembar(l)).satisfies(x -> {
            assertThat(x.status()).isEqualTo("terbit");
            assertThat(x.alasanKembali()).isNull();
        });
        assertThat(kueri.baris(l).getFirst().nilai()).isEqualTo("41");
    }

    /** TB-05, TB-06, TB-07. */
    @Test
    void versiBerikutnyaMenyalinUraianTanpaNilai() {
        UUID satu = terbitLab("2027-01-08");
        UUID topik = kueri.lembar(satu).topikId();
        ditolak("lembar_sudah_terbit", () -> lembar.simpan(satu, t("2027-01-08"), isiLab("50", "30")));

        pada("2027-06-10");
        UUID dua = lembar.mulaiVersi(topik, t("2027-06-10"));
        ditolak("lembar_draf_tunggal", () -> lembar.mulaiVersi(topik, t("2027-06-10")));
        assertThat(kueri.baris(dua)).containsExactly(baris("Jumlah komputer", null, "unit"), baris("Kapasitas ruang", null, "kursi"));
        assertThat(kueri.sebelumnya(kueri.lembar(dua)).orElseThrow().id()).isEqualTo(satu);

        lembar.simpan(dua, t("2027-06-10"), isiLab("45", null));
        assertThatThrownBy(() -> lembar.buatMemo(dua, new LayananLembar.Memo(null, "Kota Contoh", "SP")))
            .isInstanceOf(PerubahanDitolak.class).hasMessage("Nilai belum diisi: Kapasitas ruang.");
        lembar.simpan(dua, t("2027-06-10"), isiLab("45", "30"));
        UUID n = memo(dua);
        // Emptied again after the memo was drafted: refused when it is sent.
        lembar.simpan(dua, t("2027-06-10"), isiLab("45", null));
        ditolak("lembar_nilai_wajib", () -> naskah.ajukan(n));
        lembar.simpan(dua, t("2027-06-10"), isiLab("45", "30"));
        tandatangani(n);

        assertThat(kueri.lembar(dua).nomor()).isEqualTo(2);
        assertThat(kueri.lembar(satu).status()).isEqualTo("terbit");
        assertThat(kueri.baris(satu).getFirst().nilai()).isEqualTo("40");
        assertThat(kueri.terbit(null)).extracting(KueriLembar.Lembar::id).containsExactly(dua);
    }

    /** TB-08. */
    @Test
    void sumberYangSudahAdaDikonfirmasiKepala() {
        UUID berlaku = sk("12/YTC/2026", null);
        UUID berakhir = sk("13/YTC/2026", "2026-12-31");
        UUID l = drafLab("2027-01-08");
        ditolak("bukan_kepala_unit", () -> lembar.terbitkan(l, "keputusan:" + berlaku));
        sebagai("joko");
        ditolak("sumber_belum_final", () -> lembar.terbitkan(l, "keputusan:" + berakhir));
        ditolak("sumber_jenis_sah", () -> lembar.terbitkan(l, "lembar:" + l));
        ditolak("rujukan_tidak_sah", () -> lembar.terbitkan(l, "tidak dikenal"));
        // Given as the address of the page, as copied from the browser.
        lembar.terbitkan(l, "http://localhost/keputusan/" + berlaku);
        assertThat(kueri.lembar(l).sumber()).isEqualTo("keputusan:" + berlaku);
        assertThat(status(l)).isEqualTo("terbit");
    }

    /** TB-09. */
    @Test
    void memoDicabutMenggugurkanLembar() {
        UUID l = terbitLab("2027-01-08");
        KeadaanBukti.Keadaan k = keadaan.baca("lembar:" + l, h.id("ti"), t("2027-08-31"));
        assertThat(k.akhir()).isTrue();
        assertThat(k.berkas()).hasSize(1);

        naskah.cabut(kueri.lembar(l).naskahId(), "Salah hitung");
        assertThat(status(l)).isEqualTo("sumber_gugur");
        k = keadaan.baca("lembar:" + l, h.id("ti"), t("2027-08-31"));
        assertThat(k.akhir()).isFalse();
        assertThat(k.keadaan()).isEqualTo("sumber_gugur");
    }

    /** TB-10. */
    @Test
    void barisTanpaDataPribadi() {
        UUID l = drafLab("2027-01-08");
        String enamBelas = "12".repeat(8);
        for (String nilai : List.of(enamBelas, enamBelas.replaceAll("(.{4})(?!$)", "$1 "), "kontak: lab@contoh.invalid")) {
            assertThatThrownBy(() -> lembar.simpan(l, t("2027-01-08"), List.of(baris("Penanggung jawab", nilai, null))))
                .isInstanceOfSatisfying(PerubahanDitolak.class, e -> {
                    assertThat(e.getAturan()).isEqualTo("lembar_data_pribadi");
                    assertThat(e.getMessage()).contains("Penanggung jawab");
                });
        }
        lembar.simpan(l, t("2027-01-08"), List.of(baris("Nilai perangkat", "1".repeat(15), "rupiah")));
        ditolak("baris_lembar_label_unik", () -> lembar.simpan(l, t("2027-01-08"), List.of(baris("Meja", "1", null), baris("MEJA", "2", null))));
        ditolak("baris_lembar_label_isi", () -> lembar.simpan(l, t("2027-01-08"), List.of(baris(" ", "1", null))));
        ditolak("baris_lembar_panjang", () -> lembar.simpan(l, t("2027-01-08"), List.of(baris("Meja", "x".repeat(301), null))));
        ditolak("lembar_tanggal_sah", () -> lembar.simpan(l, t("2027-01-11"), List.of(baris("Meja", "1", null))));
        // A refused save leaves the lines as they were.
        assertThat(kueri.baris(l)).hasSize(1);
    }

    /** TB-11. */
    @Test
    void unitTanpaKepalaMenunggu() {
        UUID l = drafLab("2027-01-08");
        sebagaiPemasang(() -> perubahan.berlakukanLangsung(new Perubahan(null, "Masa jabatan berakhir", t("2027-01-09"), "hari", "sk", "SK", "impor"),
            List.of(new ItemPerubahan.Akhiri(h.id("kabag_lab"), h.id("joko")))));
        ditolak("unit_tanpa_kepala", () -> lembar.buatMemo(l, new LayananLembar.Memo(null, "Kota Contoh", "SP")));
        assertThat(status(l)).isEqualTo("draf");
        assertThat(kueri.lembar(l).naskahId()).isNull();
    }

    /** TB-12. */
    @Test
    void drafTertutupBagiPegawaiLain() {
        UUID l = drafLab("2027-01-08");
        assertThat(hakBaca.boleh(akun("eko"), "lembar:" + l)).isFalse();
        assertThat(hakBaca.boleh(akun("fajar"), "lembar:" + l)).isTrue();
        assertThat(hakBaca.boleh(akun("tono"), "lembar:" + l)).isTrue();
        tandatangani(memo(l));
        assertThat(hakBaca.boleh(akun("eko"), "lembar:" + l)).isTrue();
    }

    /** The memo is written on the sheet: another signer, another unit's activity, or a second memo are refused. */
    @Test
    void memoHanyaDariLembarnya() {
        UUID l = drafLab("2027-01-08");
        UUID n = memo(l);
        UUID k = kueriKegiatan.naskah(n).kegiatanId();
        Map<String, Object> isi = Map.of("tempat", "Kota Contoh", "lembar", l.toString());
        UUID lain = naskah.buatDraf(k, new LayananNaskahKegiatan.Draf("memo_data", isi, "LAB", "SP", List.of(h.id("kabag_lab"))));
        ditolak("memo_bukan_milik_lembar", () -> naskah.ajukan(lain));
        naskah.ubahDraf(n, new LayananNaskahKegiatan.Draf("memo_data", isi, "LAB", "SP", List.of(h.id("kabag_lab"), h.id("ketua"))));
        ditolak("memo_penanda_kepala_unit", () -> naskah.ajukan(n));
        // Made again from the sheet, the same draft has its signer back.
        assertThat(memo(l)).isEqualTo(n);
        tandatangani(n);
        assertThat(status(l)).isEqualTo("terbit");
        ditolak("lembar_tidak_ada", () -> naskah.buatDraf(k, new LayananNaskahKegiatan.Draf("memo_data",
            Map.of("tempat", "Kota Contoh", "lembar", "bukan id"), "LAB", "SP", List.of(h.id("kabag_lab")))));
    }

    /** TB-25: the activity of the yearly obligation holds the memo; once signed it is complete, which meets it (Module 7, TK-30). */
    @Test
    void memoDalamKegiatanYangSudahAda() {
        UUID k = oleh("tono", () -> kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("lab"), "penyusunan_data_rujukan", "Data rujukan 2027",
            t("2027-01-10"), t("2027-01-10"), "Kampus", "luring", null, h.id("joko"), List.of(), List.of(), null, "dicatat", false)));
        UUID l = drafLab("2027-01-08");
        assertThat(kueri.kegiatanMemo(h.id("lab"), "penyusunan_data_rujukan")).extracting(KueriKegiatan.PilihanId::id).containsExactly(k);
        UUID n = lembar.buatMemo(l, new LayananLembar.Memo(k, "Kota Contoh", "SP"));
        assertThat(kueriKegiatan.ringkas(k).orElseThrow().kelengkapan()).isEqualTo("belum_lengkap");
        tandatangani(n);
        assertThat(kueriKegiatan.ringkas(k).orElseThrow().kelengkapan()).isEqualTo("lengkap");

        // Another unit's activity cannot hold it.
        UUID lain = oleh("wati", () -> kegiatan.daftarkan(new LayananKegiatan.Daftar(h.id("ti"), "penyusunan_data_rujukan", "Data rujukan TI",
            t("2027-01-10"), t("2027-01-10"), "Kampus", "luring", null, h.id("dedi"), List.of(), List.of(), null, "dicatat", false)));
        UUID server = lembar.mulaiVersi(lembar.tambahTopik(h.id("lab"), "Ruang server"), t("2027-01-08"));
        lembar.simpan(server, t("2027-01-08"), List.of(baris("Jumlah server", "2", "unit")));
        assertThatThrownBy(() -> lembar.buatMemo(server, new LayananLembar.Memo(lain, "Kota Contoh", "SP"))).isInstanceOf(PerubahanDitolak.class);
    }

    /** TB-20, TB-21. */
    @Test
    void permintaanSampaiTerbit() {
        UUID r = oleh("fajar", () -> permintaan.minta(akreditasiTi, h.id("lab"), TOPIK, t("2027-01-20")));
        for (String ref : List.of("joko", "tono")) {
            assertThat(tugas(ref, Peran.PEGAWAI)).singleElement().asString()
                .startsWith("Isi data Laboratorium komputer Laboratorium Komputer | ").endsWith("belum ada");
            assertThat(db.sql("select teks from pemberitahuan where orang_id = ? and rujukan like 'topik:%'").param(h.id(ref)).query(String.class).list())
                .singleElement().asString().contains("paling lambat 20 Januari 2027");
        }
        assertThat(tugas("eko", Peran.PEGAWAI)).isEmpty();
        assertThat(kueri.permintaan(r).status()).isEqualTo("belum_ada");

        UUID l = drafLab("2027-01-08");
        assertThat(kueri.permintaan(r)).satisfies(x -> {
            assertThat(x.lembarId()).isEqualTo(l);
            assertThat(x.status()).isEqualTo("draf");
        });
        UUID n = memo(l);
        TawqiUji.Dokumen d = ajukan(n);
        assertThat(kueri.permintaan(r).status()).isEqualTo("menunggu_tanda_tangan");
        assertThat(tugas("joko", Peran.PEGAWAI)).hasSize(1);
        kirim(TawqiUji.tandatanganiOleh(d, "kabag.lab"), "SIGNED");
        assertThat(kueri.permintaan(r).terpenuhi()).isTrue();
        assertThat(tugas("joko", Peran.PEGAWAI)).isEmpty();
        assertThat(tugas("tono", Peran.PEGAWAI)).isEmpty();
    }

    /** TB-22, TB-23. */
    @Test
    void versiYangDipakaiTetap() {
        UUID satu = terbitLab("2027-01-08");
        UUID ti = oleh("fajar", () -> permintaan.minta(akreditasiTi, h.id("lab"), " laboratorium KOMPUTER ", t("2027-01-20")));
        UUID si = oleh("fajar", () -> permintaan.minta(akreditasiSi, h.id("lab"), TOPIK, t("2027-01-20")));
        assertThat(tugas("tono", Peran.PEGAWAI)).hasSize(2);
        oleh("fajar", () -> permintaan.jawab(ti, satu));
        oleh("fajar", () -> permintaan.jawab(si, satu));
        assertThat(tugas("tono", Peran.PEGAWAI)).isEmpty();
        assertThat(kueri.pemakai(satu)).extracting(KueriLembar.Permintaan::id).containsExactlyInAnyOrder(ti, si);

        pada("2027-06-10");
        UUID dua = terbitLab("2027-06-10");
        assertThat(kueri.permintaan(ti).lembarId()).isEqualTo(satu);
        assertThat(kueri.permintaan(si).lembarId()).isEqualTo(satu);
        // A version of another topic, or one not published, is not an answer.
        UUID lain = lembar.mulaiVersi(lembar.tambahTopik(h.id("lab"), "Ruang server"), t("2027-06-10"));
        sebagai("fajar");
        ditolak("jawaban_versi_terbit", () -> permintaan.jawab(ti, lain));
        permintaan.jawab(ti, dua);
        assertThat(kueri.permintaan(ti).lembarId()).isEqualTo(dua);
    }

    /** A published version whose source falls returns the request to the unit; the next version answers it. */
    @Test
    void sumberGugurMembukaPermintaanLagi() {
        UUID r = oleh("fajar", () -> permintaan.minta(akreditasiTi, h.id("lab"), TOPIK, t("2027-01-20")));
        UUID satu = terbitLab("2027-01-08");
        naskah.cabut(kueri.lembar(satu).naskahId(), "Salah hitung");
        assertThat(tugas("tono", Peran.PEGAWAI)).singleElement().asString().endsWith("sumber tidak berlaku lagi");
        UUID dua = terbitLab("2027-01-09");
        assertThat(kueri.permintaan(r).lembarId()).isEqualTo(dua);
        assertThat(tugas("tono", Peran.PEGAWAI)).isEmpty();
    }

    /** TB-24. */
    @Test
    void permintaanDitolak() {
        ditolak("bukan_penjaminan_mutu", () -> oleh("eko", () -> permintaan.minta(akreditasiTi, h.id("lab"), TOPIK, t("2027-01-20"))));
        sebagai("fajar");
        UUID r = permintaan.minta(akreditasiTi, h.id("lab"), TOPIK, t("2027-01-20"));
        ditolak("permintaan_data_unik", () -> permintaan.minta(akreditasiTi, h.id("lab"), "LABORATORIUM komputer", t("2027-01-20")));
        ditolak("permintaan_tenggat_sah", () -> permintaan.minta(akreditasiTi, h.id("lab"), "Ruang server", t("2027-01-09")));
        ditolak("topik_nama_isi", () -> permintaan.minta(akreditasiTi, h.id("lab"), " ", t("2027-01-20")));
        ditolak("keperluan_sah", () -> permintaan.minta("prodi:" + h.id("ti"), h.id("lab"), TOPIK, t("2027-01-20")));
        ditolak("keperluan_sah", () -> permintaan.minta("audit:" + UUID.randomUUID(), h.id("lab"), TOPIK, t("2027-01-20")));
        ditolak("permintaan_data_batal_beralasan", () -> permintaan.batalkan(r, " "));
        permintaan.batalkan(r, "Salah topik");
        ditolak("permintaan_data_batal", () -> permintaan.batalkan(r, "Lagi"));
        assertThat(tugas("tono", Peran.PEGAWAI)).isEmpty();
        // Cancelled, it can be asked again.
        permintaan.minta(akreditasiTi, h.id("lab"), TOPIK, t("2027-01-20"));
        assertThat(kueri.permintaanKeperluan(akreditasiTi)).hasSize(2);
    }

    /** The evidence search offers the latest version dated within the period to the unit and those above it. */
    @Test
    void pencariBukti(@org.springframework.beans.factory.annotation.Autowired List<id.ac.tazkia.tatakelola.mutu.PencariBukti> semua,
                      @org.springframework.beans.factory.annotation.Autowired tools.jackson.databind.ObjectMapper json) {
        var cari = semua.stream().filter(p -> p.kode().equals("data_rujukan")).findFirst().orElseThrow();
        UUID satu = terbitLab("2027-01-08");
        var p = json.valueToTree(Map.of("topik", "laboratorium komputer"));
        assertThat(cari.cari(p, h.id("lab"), t("2026-09-01"), t("2027-08-31"))).containsExactly("lembar:" + satu);
        assertThat(cari.cari(p, h.id("stmik"), t("2026-09-01"), t("2027-08-31"))).containsExactly("lembar:" + satu);
        assertThat(cari.cari(p, h.id("ti"), t("2026-09-01"), t("2027-08-31"))).isEmpty();
        assertThat(cari.cari(p, h.id("lab"), t("2025-09-01"), t("2026-08-31"))).isEmpty();
        ditolak("pencari_parameter_sah", () -> cari.periksaParameter(json.valueToTree(new java.util.HashMap<>())));
    }

    private void sebagaiPemasang(Runnable aksi) {
        UUID semula = Pelaku.wajib();
        id.ac.tazkia.tatakelola.DataUji.pasangPelaku(db);
        try {
            aksi.run();
        } finally {
            Pelaku.tetapkan(semula);
        }
    }
}
