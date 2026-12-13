package id.ac.tazkia.tatakelola.akreditasi;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Label;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.TanggalBerpresisi;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Batches and rounds (AKR-20 to AKR-22), the evidence of each item and the decision on it
 * (AKR-10 to AKR-15). Readiness is never written: it follows from what is recorded here and from
 * the cited records (C5).
 */
@Service
public class LayananAkreditasi {

    /** The order of a round's stages; the decision is a record of Module 6. */
    static final List<String> TAHAP = List.of("pendaftaran", "penyerahan", "asesmen_kecukupan", "asesmen_lapangan");

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final KueriAkreditasi kueri;
    private final KeadaanBukti keadaan;
    private final KueriStrategi strategi;
    private final LayananKegiatan kegiatan;
    private final Label label;

    LayananAkreditasi(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, KueriAkreditasi kueri, KeadaanBukti keadaan,
                      KueriStrategi strategi, LayananKegiatan kegiatan, Label label) {
        this.label = label;
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.kueri = kueri;
        this.keadaan = keadaan;
        this.strategi = strategi;
        this.kegiatan = kegiatan;
    }

    // --- Batches and rounds

    /**
     * Opens a batch under an instrument with the period it reviews and, per banded indicator of the
     * instrument, the period its figure is taken from. The institution-wide items are opened with it.
     */
    public UUID bukaGelombang(String kode, UUID instrumen, LocalDate mulai, LocalDate sampai, Map<String, String> periodeFigur) {
        return jalankan(() -> {
            wajibPengelola();
            wajib(kode, "gelombang_kode_isi", "Kode gelombang wajib diisi.");
            if (mulai == null || sampai == null || sampai.isBefore(mulai)) {
                throw new PerubahanDitolak("gelombang_tinjauan_sah", "Periode yang ditinjau wajib diisi, dan tanggal akhirnya tidak mendahului tanggal mulainya.");
            }
            KueriAkreditasi.Instrumen i = kueri.instrumen(instrumen);
            UUID id = Uuid7.baru();
            db.sql("insert into gelombang (id, kode, instrumen_id, tinjauan) values (?, ?, ?, daterange(?::date, ?::date))")
                .params(id, kode.strip(), instrumen, mulai, sampai.plusDays(1)).update();
            List<KueriAkreditasi.Indikator> berpita = kueri.indikator(instrumen).stream().filter(x -> x.kunci().equals("pita")).toList();
            for (KueriAkreditasi.Indikator x : berpita) {
                String periode = periodeFigur == null ? null : periodeFigur.get(x.kode());
                wajib(periode, "periode_figur_wajib", "Periode angka untuk indikator " + x.kode() + " wajib diisi.");
                strategi.periode(x.indikatorKode(), periode.strip());
                db.sql("insert into periode_figur (gelombang_id, indikator_id, periode) values (?, ?, ?)")
                    .params(id, x.id(), periode.strip()).update();
            }
            bukaButir(id, null, instrumen, "institusi");
            jejak.catat("buka_gelombang_akreditasi", "penjaminan_mutu", "gelombang", id,
                "Membuka gelombang %s dengan %s versi %s".formatted(kode.strip(), i.kode(), i.versi()));
            return id;
        });
    }

    /** Adds a unit's round to a batch: a program or the institution (AKR-20). */
    public UUID tambahPengajuan(UUID gelombang, UUID unit) {
        return jalankan(() -> {
            wajibPengelola();
            KueriAkreditasi.Gelombang g = kueri.gelombang(gelombang);
            if (!db.sql("select exists (select 1 from unit u join jenis_unit j on j.id = u.jenis_unit_id where u.id = ? and j.kode in ('institusi', 'prodi'))")
                    .param(unit).query(Boolean.class).single()) {
                throw new PerubahanDitolak("akreditasi_unit", "Hanya program studi dan institusi yang diakreditasi.");
            }
            UUID id = Uuid7.baru();
            db.sql("insert into pengajuan (id, gelombang_id, unit_id) values (?, ?, ?)").params(id, gelombang, unit).update();
            bukaButir(gelombang, id, g.instrumenId(), "prodi");
            jejak.catat("tambah_pengajuan_akreditasi", "penjaminan_mutu", "pengajuan", id,
                "Menambah pengajuan " + kueri.pengajuan(id).unit() + " pada gelombang " + g.kode());
            return id;
        });
    }

    private void bukaButir(UUID gelombang, UUID pengajuan, UUID instrumen, String lingkup) {
        for (UUID b : db.sql("select id from butir_instrumen where instrumen_id = ? and lingkup = ? order by nomor").params(instrumen, lingkup)
                .query(UUID.class).list()) {
            db.sql("insert into isian_butir (id, butir_id, gelombang_id, pengajuan_id) values (?, ?, ?, ?)")
                .params(Uuid7.baru(), b, gelombang, pengajuan).update();
        }
    }

    /** Records a stage, or corrects its date or activity. A stage does not precede an earlier one. */
    public void catatTahap(UUID pengajuan, String tahap, LocalDate tanggal, UUID kegiatanId) {
        jalankan(() -> {
            wajibPengelola();
            KueriAkreditasi.Pengajuan p = kueri.pengajuan(pengajuan);
            int urutan = TAHAP.indexOf(tahap);
            if (urutan < 0) {
                throw new PerubahanDitolak("tahap_pengajuan_sah", "Tahap " + tahap + " tidak dikenal.");
            }
            if (tanggal == null) {
                throw new PerubahanDitolak("tahap_tanggal_wajib", "Tanggal tahap wajib diisi.");
            }
            for (KueriAkreditasi.Tahap t : kueri.tahap(pengajuan)) {
                int lain = TAHAP.indexOf(t.tahap());
                if ((lain < urutan && t.tanggal().isAfter(tanggal)) || (lain > urutan && t.tanggal().isBefore(tanggal))) {
                    throw new PerubahanDitolak("tahap_berurutan",
                        "Tahap " + label.akreditasi(t.tahap()).toLowerCase(Locale.ROOT) + " sudah dicatat pada " + TanggalBerpresisi.format(t.tanggal(), "hari") + ".");
                }
            }
            if (kegiatanId != null && db.sql("select exists (select 1 from kegiatan where id = ? and dibatalkan_pada is null)")
                    .param(kegiatanId).query(Boolean.class).single().equals(false)) {
                throw new PerubahanDitolak("tahap_kegiatan_tidak_ada", "Kegiatan tahap tidak ada atau sudah dibatalkan.");
            }
            db.sql("""
                    insert into tahap_pengajuan (pengajuan_id, tahap, tanggal, kegiatan_id) values (?, ?, ?, ?)
                    on conflict (pengajuan_id, tahap) do update set tanggal = excluded.tanggal, kegiatan_id = excluded.kegiatan_id, """ + Pelaku.UBAH)
                .params(pengajuan, tahap, tanggal, kegiatanId).update();
            jejak.catat("tahap_akreditasi", "penjaminan_mutu", "pengajuan", pengajuan, "%s: %s pada %s".formatted(p.unit(), tahap, tanggal));
            return null;
        });
    }

    /** Ends the round with the accreditor's decision, a record of Module 6 (AKR-22). */
    public void catatKeputusan(UUID pengajuan, UUID akreditasi) {
        jalankan(() -> {
            wajibPengelola();
            KueriAkreditasi.Pengajuan p = kueri.pengajuan(pengajuan);
            if (p.diputuskan()) {
                throw new PerubahanDitolak("pengajuan_sudah_diputuskan", "Pengajuan ini sudah diputuskan: " + p.keputusan() + ".");
            }
            boolean cocok = db.sql("""
                    select exists (select 1 from akreditasi a where a.id = ? and a.unit_id = ?
                                   and a.lembaga = (select lembaga from instrumen where id = ?))""")
                .params(akreditasi, p.unitId(), p.instrumenId()).query(Boolean.class).single();
            if (!cocok) {
                throw new PerubahanDitolak("keputusan_akreditasi_lain",
                    "Keputusan yang dipilih bukan keputusan lembaga instrumen ini untuk " + p.unit() + ".");
            }
            db.sql("update pengajuan set " + Pelaku.UBAH + ", akreditasi_id = ? where id = ?").params(akreditasi, pengajuan).update();
            jejak.catat("keputusan_akreditasi", "penjaminan_mutu", "pengajuan", pengajuan,
                p.unit() + " diputuskan: " + kueri.pengajuan(pengajuan).keputusan());
            return null;
        });
    }

    // --- Findings of the assessments (AKR-21)

    public UUID catatTemuan(UUID pengajuan, String tahap, String kriteria, String uraian) {
        return jalankan(() -> {
            wajibPengelola();
            KueriAkreditasi.Pengajuan p = kueri.pengajuan(pengajuan);
            wajib(uraian, "temuan_asesmen_uraian_isi", "Uraian temuan wajib diisi.");
            if (kueri.kriteria(p.instrumenId()).stream().noneMatch(k -> k.kode().equals(kriteria))) {
                throw new PerubahanDitolak("temuan_kriteria_tidak_ada", "Instrumen tidak memiliki kriteria " + kriteria + ".");
            }
            if (kueri.tahap(pengajuan).stream().noneMatch(t -> t.tahap().equals(tahap))) {
                throw new PerubahanDitolak("temuan_tahap_belum", "Tahap asesmen untuk temuan ini belum dicatat pada pengajuan.");
            }
            UUID id = Uuid7.baru();
            db.sql("insert into temuan_asesmen (id, pengajuan_id, tahap, kriteria_kode, uraian) values (?, ?, ?, ?, ?)")
                .params(id, pengajuan, tahap, kriteria, uraian.strip()).update();
            jejak.catat("temuan_akreditasi", "penjaminan_mutu", "temuan_asesmen", id, p.unit() + " kriteria " + kriteria + ": " + uraian.strip());
            return id;
        });
    }

    /** The finding's follow-up: a follow-up of the assessment's activity, owned by a position (ACT-40). */
    public UUID tindakLanjuti(UUID temuan, String tindakan, UUID jabatan, LocalDate tenggat) {
        return jalankan(() -> {
            wajibPengelola();
            KueriAkreditasi.TemuanAsesmen t = kueri.satuTemuan(temuan);
            if (t.tindakLanjutId() != null) {
                throw new PerubahanDitolak("temuan_asesmen_sudah_ditindaklanjuti", "Temuan ini sudah memiliki tindak lanjut.");
            }
            UUID k = kueri.tahap(t.pengajuanId()).stream().filter(x -> x.tahap().equals(t.tahap())).findFirst()
                .map(KueriAkreditasi.Tahap::kegiatanId)
                .orElseThrow(() -> new PerubahanDitolak("temuan_tahap_tanpa_kegiatan",
                    "Tindak lanjut dicatat pada kegiatan asesmen. Pilih kegiatan tahap ini terlebih dahulu."));
            UUID tl = kegiatan.catatTindakLanjutUntuk(k, tindakan, jabatan, tenggat, "temuan_asesmen:" + temuan, "penjaminan_mutu");
            db.sql("update temuan_asesmen set " + Pelaku.UBAH + ", tindak_lanjut_id = ? where id = ?").params(tl, temuan).update();
            return tl;
        });
    }

    // --- Evidence and the decision on it

    public void kutip(UUID isian, String rujukan) {
        jalankan(() -> {
            KueriAkreditasi.Isian i = wajibKutip(isian);
            if (i.absenAlasan() != null) {
                throw new PerubahanDitolak("butir_absen", "Butir ini dicatat absen struktural. Cabut catatan itu terlebih dahulu.");
            }
            wajib(rujukan, "bukti_rujukan_wajib", "Catatan yang dikutip wajib dipilih.");
            String r = rujukan.strip();
            KeadaanBukti.Keadaan k = keadaan.baca(r, i.unitId(), kueri.gelombang(i.gelombangId()).tinjauanSampai());
            UUID akun = Pelaku.wajib();
            if (!keadaan.bolehBaca(r, akun)) {
                throw new PerubahanDitolak("bukti_tidak_terbaca",
                    "Catatan ini hanya dapat dikutip oleh orang yang boleh membaca filenya.");
            }
            db.sql("insert into bukti_butir (isian_id, rujukan, dikutip_oleh, dikutip_pada) values (?, ?, ?, ?)")
                .params(isian, r, akun, OffsetDateTime.now(jam)).update();
            jejak.catat("kutip_bukti_akreditasi", kapasitas(akun), "isian_butir", isian, "Butir " + i.butir().nomor() + " mengutip " + k.judul());
            return null;
        });
    }

    public void lepas(UUID isian, String rujukan) {
        jalankan(() -> {
            KueriAkreditasi.Isian i = wajibKutip(isian);
            if (db.sql("delete from bukti_butir where isian_id = ? and rujukan = ?").params(isian, rujukan).update() == 0) {
                throw new PerubahanDitolak("bukti_butir_tidak_ada", "Catatan ini tidak dikutip pada butir ini.");
            }
            jejak.catat("lepas_bukti_akreditasi", kapasitas(Pelaku.wajib()), "isian_butir", isian,
                "Butir " + i.butir().nomor() + " tidak lagi mengutip " + rujukan);
            return null;
        });
    }

    /** Accepts the evidence as it stands now (R1); refused while a cited record is not final. */
    public void terima(UUID isian) {
        putuskan(isian, "diterima", null);
    }

    public void kembalikan(UUID isian, String catatan) {
        wajib(catatan, "isian_kembali_beralasan", "Catatan pengembalian wajib diisi.");
        putuskan(isian, "dikembalikan", catatan.strip());
    }

    private void putuskan(UUID isian, String putusan, String catatan) {
        jalankan(() -> {
            wajibPengelola();
            KueriAkreditasi.Isian i = wajibTerbuka(isian);
            if (i.bukti().isEmpty()) {
                throw new PerubahanDitolak("butir_tanpa_bukti", "Butir " + i.butir().nomor() + " belum memiliki bukti untuk dinilai.");
            }
            if (putusan.equals("diterima") && i.status().equals("belum_final")) {
                List<String> belum = i.bukti().stream().filter(k -> !k.akhir()).map(KeadaanBukti.Keadaan::judul).toList();
                throw new PerubahanDitolak("bukti_belum_final", "belum final " + String.join("; ", belum) + ".");
            }
            db.sql("update isian_butir set " + Pelaku.UBAH + """
                    , putusan = ?, putusan_oleh = ?, putusan_pada = ?, putusan_hash = ?, catatan_kembali = ?
                    where id = ?""")
                .params(putusan, Pelaku.wajib(), OffsetDateTime.now(jam), i.hash(), catatan, isian).update();
            jejak.catat("putusan_bukti_akreditasi", "penjaminan_mutu", "isian_butir", isian,
                "Butir " + i.butir().nomor() + " " + putusan + (catatan == null ? "" : ": " + catatan));
            return null;
        });
    }

    /** Records that the item has no evidence for a structural reason (AKR-12); a null reason withdraws it. */
    public void catatAbsen(UUID isian, String alasan) {
        wajib(alasan, "absen_beralasan", "Alasan absen struktural wajib diisi.");
        aturAbsen(isian, alasan.strip());
    }

    public void cabutAbsen(UUID isian) {
        aturAbsen(isian, null);
    }

    private void aturAbsen(UUID isian, String alasan) {
        jalankan(() -> {
            wajibPengelola();
            KueriAkreditasi.Isian i = wajibTerbuka(isian);
            if (alasan != null && !i.bukti().isEmpty()) {
                throw new PerubahanDitolak("absen_berbukti", "Butir yang sudah mengutip bukti tidak dapat dicatat absen struktural.");
            }
            if (alasan == null && i.absenAlasan() == null) {
                throw new PerubahanDitolak("absen_belum_dicatat", "Butir ini belum dicatat absen struktural.");
            }
            db.sql("update isian_butir set " + Pelaku.UBAH + ", absen_alasan = ? where id = ?").params(alasan, isian).update();
            jejak.catat("absen_akreditasi", "penjaminan_mutu", "isian_butir", isian, "Butir " + i.butir().nomor()
                + (alasan == null ? ": catatan absen dicabut" : " absen struktural: " + alasan));
            return null;
        });
    }

    // --- Scores judged by a person (C7)

    public void nilai(UUID pengajuan, String indikatorKode, int skor, String catatan) {
        jalankan(() -> {
            wajibPengelola();
            KueriAkreditasi.Pengajuan p = kueri.pengajuan(pengajuan);
            if (p.diputuskan()) {
                throw diputuskan();
            }
            KueriAkreditasi.Indikator i = kueri.indikator(p.instrumenId()).stream().filter(x -> x.kode().equals(indikatorKode)).findFirst()
                .orElseThrow(() -> new PerubahanDitolak("indikator_instrumen_tidak_ada", "Instrumen tidak memiliki indikator " + indikatorKode + "."));
            int maks = kueri.instrumen(p.instrumenId()).skorMaks();
            switch (i.kunci()) {
                case "pita" -> throw new PerubahanDitolak("skor_pita_dihitung",
                    "Skor indikator " + i.kode() + " dihitung dari angka " + i.indikatorKode() + " dan tidak diisi.");
                case "terpenuhi" -> {
                    if (skor != 1 && skor != maks) {
                        throw new PerubahanDitolak("skor_terpenuhi", "Indikator " + i.kode() + " hanya terpenuhi (" + maks + ") atau tidak (1).");
                    }
                }
                case "rubrik" -> {
                    if (skor < 1 || skor > maks) {
                        throw new PerubahanDitolak("skor_rubrik", "Skor indikator " + i.kode() + " harus 1 hingga " + maks + ".");
                    }
                }
                default -> throw new IllegalStateException("kunci tidak dikenal: " + i.kunci());
            }
            db.sql("""
                    insert into skor_indikator (id, indikator_id, gelombang_id, pengajuan_id, skor, catatan, dinilai_oleh, dinilai_pada)
                    values (?, ?, ?, ?, ?, ?, ?, ?)
                    on conflict (indikator_id, gelombang_id, pengajuan_id) do update
                        set skor = excluded.skor, catatan = excluded.catatan, dinilai_oleh = excluded.dinilai_oleh,
                            dinilai_pada = excluded.dinilai_pada, """ + Pelaku.UBAH)
                .params(Uuid7.baru(), i.id(), p.gelombangId(), i.institusi() ? null : pengajuan, skor,
                    catatan == null || catatan.isBlank() ? null : catatan.strip(), Pelaku.wajib(), OffsetDateTime.now(jam)).update();
            jejak.catat("nilai_akreditasi", "penjaminan_mutu", "pengajuan", pengajuan, "Indikator " + i.kode() + " dinilai " + skor);
            return null;
        });
    }

    // --- Helpers

    private KueriAkreditasi.Isian wajibKutip(UUID isian) {
        KueriAkreditasi.Isian i = wajibTerbuka(isian);
        if (!kueri.bolehKutip(Pelaku.wajib(), i)) {
            throw new PerubahanDitolak("bukan_pengisi_butir", i.institusi()
                ? "Bukti butir institusi diisi penjaminan mutu." : "Bukti butir ini diisi kepala program studinya atau penjaminan mutu.");
        }
        return i;
    }

    private KueriAkreditasi.Isian wajibTerbuka(UUID isian) {
        KueriAkreditasi.Isian i = kueri.isian(isian);
        if (kueri.tertutup(i)) {
            throw diputuskan();
        }
        return i;
    }

    private static PerubahanDitolak diputuskan() {
        return new PerubahanDitolak("pengajuan_sudah_diputuskan", "Pengajuan sudah diputuskan lembaga akreditasi. Bukti dan skornya tidak dapat diubah.");
    }

    private String kapasitas(UUID akun) {
        return kueri.pengelola(akun) ? "penjaminan_mutu" : "kepala_unit";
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
