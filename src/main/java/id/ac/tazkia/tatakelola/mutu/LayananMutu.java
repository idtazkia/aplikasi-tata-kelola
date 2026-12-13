package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.strategi.LayananStrategi;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Monitoring (QC-10, QC-11), satisfaction surveys (QC-40 to QC-42), and the management review
 * (QC-50 to QC-52, B6). Each is an activity of Module 5; this service adds what Module 5 does not hold.
 */
@Service
public class LayananMutu {

    /** The activity of a monitoring report, a survey, or an RTM: held by a unit, run by a person. */
    public record IsianKegiatan(UUID unitId, String judul, LocalDate mulai, LocalDate selesai, String tempat, String moda,
                                UUID penanggungJawab, List<UUID> peserta, String asal, String alasanTerlambat) {
    }

    public record IsianSurvei(String kelompok, String periode, Integer populasi, Integer responden) {
    }

    private static final Set<String> PUTUSAN = Set.of("terima_rtl", "perpanjang", "eskalasi");

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final KueriMutu kueri;
    private final KueriKegiatan kueriKegiatan;
    private final LayananKegiatan kegiatan;
    private final LayananStrategi strategi;
    private final MasukanRtm masukan;
    private final PengaturanMutu pengaturan;

    LayananMutu(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, KueriMutu kueri, KueriKegiatan kueriKegiatan,
                LayananKegiatan kegiatan, LayananStrategi strategi, MasukanRtm masukan, PengaturanMutu pengaturan) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.kueri = kueri;
        this.kueriKegiatan = kueriKegiatan;
        this.kegiatan = kegiatan;
        this.strategi = strategi;
        this.masukan = masukan;
        this.pengaturan = pengaturan;
    }

    // --- Monitoring (QC-10, QC-11)

    /** The monitoring report of a period: an activity of the monev type. */
    public UUID buatMonev(IsianKegiatan i, String periode) {
        return jalankan(() -> {
            wajibPengelola();
            wajib(periode, "monev_periode_wajib", "Periode monev wajib diisi.");
            UUID k = daftarkan(i, pengaturan.jenisKegiatan().monev(), "tatakelola.mutu.jenis-kegiatan.monev");
            db.sql("insert into monev (kegiatan_id, periode) values (?, ?)").params(k, periode.strip()).update();
            return k;
        });
    }

    /** Judges a row not carried out as prescribed, with the reason (QC-10); {@code menyimpang} false withdraws it. */
    public void nilaiMenyimpang(String indikator, UUID unit, String periode, boolean menyimpang, String alasan) {
        jalankan(() -> {
            wajibPengelola();
            if (menyimpang) {
                wajib(alasan, "penilaian_menyimpang_beralasan", "Alasan penilaian menyimpang wajib diisi.");
            }
            db.sql("""
                    insert into penilaian_monev (id, indikator_kode, unit_id, periode, menyimpang, alasan_menyimpang)
                    values (?, ?, ?, ?, ?, ?)
                    on conflict (indikator_kode, unit_id, periode) do update
                        set menyimpang = excluded.menyimpang, alasan_menyimpang = excluded.alasan_menyimpang, """ + Pelaku.UBAH)
                .params(Uuid7.baru(), indikator, unit, periode, menyimpang, menyimpang ? alasan.strip() : null).update();
            jejak.catat("nilai_monev", "penjaminan_mutu", "indikator", null,
                "%s %s %s: %s".formatted(indikator, unit, periode, menyimpang ? "menyimpang, " + alasan.strip() : "tidak menyimpang"));
            return null;
        });
    }

    /** The analysis of a row and its follow-up, a follow-up of the monitoring activity owned by a position (QC-10, ACT-40). */
    public UUID analisis(UUID kegiatanMonev, String indikator, UUID unit, String analisis, String tindakan, UUID jabatan, LocalDate tenggat) {
        return jalankan(() -> {
            wajibPengelola();
            String periode = db.sql("select periode from monev where kegiatan_id = ?").param(kegiatanMonev).query(String.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("monev_tidak_ada", "Kegiatan " + kegiatanMonev + " bukan laporan monev."));
            KueriMutu.BarisMonev b = kueri.monev(periode).stream()
                .filter(x -> x.indikatorKode().equals(indikator) && x.unitId().equals(unit) && x.periode().equals(periode)).findFirst()
                .orElseThrow(() -> new PerubahanDitolak("monev_baris_tidak_ada",
                    "Indikator " + indikator + " tidak memiliki target untuk unit ini pada " + periode + "."));
            if (!b.perluTindakan()) {
                throw new PerubahanDitolak("monev_tidak_perlu_tindakan", "Indikator " + indikator + " mencapai target dan tidak dinilai menyimpang, sehingga tidak memerlukan analisis.");
            }
            if (b.tindakLanjutId() != null) {
                throw new PerubahanDitolak("monev_sudah_ditindaklanjuti", "Indikator " + indikator + " sudah memiliki tindak lanjut.");
            }
            wajib(analisis, "monev_analisis_wajib", "Analisis wajib diisi.");
            UUID tl = kegiatan.catatTindakLanjutUntuk(kegiatanMonev, tindakan, jabatan, tenggat, "indikator:" + indikator, "penjaminan_mutu");
            db.sql("""
                    insert into penilaian_monev (id, indikator_kode, unit_id, periode, menyimpang, analisis, tindak_lanjut_id)
                    values (?, ?, ?, ?, false, ?, ?)
                    on conflict (indikator_kode, unit_id, periode) do update
                        set analisis = excluded.analisis, tindak_lanjut_id = excluded.tindak_lanjut_id, """ + Pelaku.UBAH)
                .params(Uuid7.baru(), indikator, unit, periode, analisis.strip(), tl).update();
            return tl;
        });
    }

    // --- Surveys (QC-40 to QC-42)

    /** A satisfaction survey: the activity and its group, period, population and respondents. No response is stored (QC-40). */
    public UUID catatSurvei(IsianKegiatan i, IsianSurvei s) {
        return jalankan(() -> {
            wajibPengelola();
            wajib(s.kelompok(), "survei_kelompok_wajib", "Kelompok responden wajib dipilih.");
            wajib(s.periode(), "survei_periode_wajib", "Periode survei wajib diisi.");
            if (s.populasi() == null || s.responden() == null) {
                throw new PerubahanDitolak("survei_jumlah_wajib", "Populasi dan jumlah responden wajib diisi.");
            }
            UUID k = daftarkan(i, pengaturan.jenisKegiatan().survei(), "tatakelola.mutu.jenis-kegiatan.survei");
            db.sql("insert into survei (kegiatan_id, kelompok, periode, populasi, responden) values (?, ?, ?, ?, ?)")
                .params(k, s.kelompok(), s.periode().strip(), s.populasi(), s.responden()).update();
            return k;
        });
    }

    // --- RTM (QC-50 to QC-52, B6)

    public UUID buatRtm(IsianKegiatan i, LocalDate tinjauanMulai, LocalDate tinjauanSampai) {
        return jalankan(() -> {
            wajibPengelola();
            if (tinjauanMulai == null || tinjauanSampai == null || tinjauanSampai.isBefore(tinjauanMulai)) {
                throw new PerubahanDitolak("rtm_tinjauan_wajib", "Isi awal dan akhir periode yang ditinjau. Tanggal akhir tidak boleh mendahului tanggal awal.");
            }
            UUID k = daftarkan(i, pengaturan.jenisKegiatan().rtm(), "tatakelola.mutu.jenis-kegiatan.rtm");
            db.sql("insert into rtm (kegiatan_id, tinjauan) values (?, daterange(?::date, ?::date, '[]'))")
                .params(k, tinjauanMulai, tinjauanSampai).update();
            return k;
        });
    }

    /** Freezes the inputs (B6) by the LPM's action; the daily check does it when the meeting starts. */
    public void bekukan(UUID kegiatanRtm) {
        jalankan(() -> {
            wajibPengelola();
            bekukanSekarang(kegiatanRtm);
            return null;
        });
    }

    void bekukanSekarang(UUID kegiatanRtm) {
        MasukanRtm.Rtm r = masukan.rtm(kegiatanRtm);
        if (r.dibekukanPada() != null) {
            throw new PerubahanDitolak("rtm_sudah_dibekukan", "Masukan RTM sudah dibekukan.");
        }
        for (String[] x : masukan.pasanganStandar()) {
            if (masukan.periode(r).contains(x[1])) {
                strategi.tutupPeriodeUntukRtm(x[0], x[1]);
            }
        }
        masukan.simpan(kegiatanRtm, masukan.hitung(r));
        db.sql("update rtm set " + Pelaku.UBAH + ", dibekukan_pada = ? where kegiatan_id = ?").params(OffsetDateTime.now(jam), kegiatanRtm).update();
        jejak.catat("bekukan_rtm", "penjaminan_mutu", "kegiatan", kegiatanRtm, "Membekukan masukan " + r.judul());
    }

    /** A decision of the RTM (QC-51): a follow-up of the RTM activity, with the input it answers. */
    public UUID catatPutusan(UUID kegiatanRtm, String uraian, UUID jabatan, LocalDate tenggat, String menjawab) {
        return jalankan(() -> {
            wajibPengelola();
            masukan.rtm(kegiatanRtm);
            if (menjawab != null && !menjawab.isBlank()) {
                periksaRujukan(menjawab.strip());
            }
            return kegiatan.catatTindakLanjutUntuk(kegiatanRtm, uraian, jabatan, tenggat,
                menjawab == null || menjawab.isBlank() ? null : menjawab.strip(), "penjaminan_mutu");
        });
    }

    /** A decision on a finding (QC-51): accept the RTL, extend its due date (beyond the category's maximum only here), or escalate. */
    public UUID putuskanTemuan(UUID kegiatanRtm, UUID temuan, String putusan, LocalDate tenggatBaru, String catatan) {
        return jalankan(() -> {
            wajibPengelola();
            MasukanRtm.Rtm r = masukan.rtm(kegiatanRtm);
            KueriMutu.Temuan t = kueri.temuan(temuan);
            if (putusan == null || !PUTUSAN.contains(putusan)) {
                throw new PerubahanDitolak("putusan_rtm_sah", "Putusan atas temuan tidak dikenal: " + putusan + ".");
            }
            wajib(catatan, "putusan_rtm_catatan_isi", "Catatan putusan wajib diisi.");
            if (putusan.equals("perpanjang")) {
                if (t.tindakLanjutId() == null) {
                    throw new PerubahanDitolak("rtl_belum_ada", "Temuan " + t.kode() + " belum memiliki RTL untuk diperpanjang.");
                }
                wajib(tenggatBaru, "putusan_rtm_perpanjang", "Tenggat baru wajib diisi.");
                kegiatan.ubahTenggat(t.tindakLanjutId(), tenggatBaru, catatan, "kegiatan:" + kegiatanRtm, "penjaminan_mutu");
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into putusan_rtm_temuan (id, kegiatan_id, temuan_id, putusan, tenggat_baru, catatan)
                    values (?, ?, ?, ?, ?, ?)""")
                .params(id, kegiatanRtm, temuan, putusan, putusan.equals("perpanjang") ? tenggatBaru : null, catatan.strip()).update();
            jejak.catat("putusan_rtm_temuan", "penjaminan_mutu", "temuan_audit", temuan,
                "%s memutuskan %s atas %s: %s".formatted(r.judul(), putusan, t.kode(), catatan.strip()));
            return id;
        });
    }

    public record PutusanTemuan(UUID id, UUID temuanId, String temuanKode, String putusan, LocalDate tenggatBaru, String catatan) {
    }

    public List<PutusanTemuan> putusanTemuan(UUID kegiatanRtm) {
        return db.sql("""
                select p.id, p.temuan_id, t.kode as temuan_kode, p.putusan, p.tenggat_baru, p.catatan
                from putusan_rtm_temuan p join temuan_audit t on t.id = p.temuan_id where p.kegiatan_id = ? order by t.kode""")
            .param(kegiatanRtm).query(PutusanTemuan.class).list();
    }

    // --- Helpers

    /** What a decision answers (QC-51): an indicator by code, or a record by {@code jenis:uuid}. */
    private void periksaRujukan(String rujukan) {
        if (rujukan.startsWith("indikator:")) {
            String kode = rujukan.substring("indikator:".length());
            if (!db.sql("select exists (select 1 from indikator where kode = ?)").param(kode).query(Boolean.class).single()) {
                throw new PerubahanDitolak("indikator_tidak_ada", "Indikator " + kode + " tidak ada.");
            }
            return;
        }
        try {
            kueriKegiatan.status(rujukan);
        } catch (IllegalArgumentException e) {
            throw new PerubahanDitolak("rujukan_tidak_sah", "Rujukan " + rujukan + " tidak dikenal: " + e.getMessage());
        }
    }

    private UUID daftarkan(IsianKegiatan i, String jenis, String kunci) {
        if (!db.sql("select exists (select 1 from jenis_kegiatan where kode = ?)").param(jenis).query(Boolean.class).single()) {
            throw new PerubahanDitolak("jenis_kegiatan_mutu_tidak_ada",
                "Jenis kegiatan " + jenis + " (" + kunci + ") belum ada di daftar jenis kegiatan.");
        }
        wajib(i.asal(), "kegiatan_asal_wajib", "Asal pencatatan kegiatan wajib diisi.");
        return kegiatan.daftarkanUntuk(new LayananKegiatan.Daftar(i.unitId(), jenis, i.judul(), i.mulai(), i.selesai(), i.tempat(),
            i.moda(), null, i.penanggungJawab(), i.peserta() == null ? List.of() : i.peserta(), List.of(), i.alasanTerlambat(), i.asal(), false),
            "penjaminan_mutu");
    }

    private void wajibPengelola() {
        if (!kueri.pengelola(Pelaku.wajib())) {
            throw new PerubahanDitolak("bukan_pengelola_mutu", "Tindakan ini hanya untuk penjaminan mutu dan administrator.");
        }
    }

    private static void wajib(Object v, String aturan, String pesan) {
        if (v == null || (v instanceof String s && s.isBlank())) {
            throw new PerubahanDitolak(aturan, pesan);
        }
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
