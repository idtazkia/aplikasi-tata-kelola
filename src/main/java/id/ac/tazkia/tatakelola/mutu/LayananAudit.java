package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Label;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.TanggalBerpresisi;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Internal audits (QC-20 to QC-31; design B3 to B5): the plan and its team, the checklist, the
 * auditee's self-assessment, outcomes, findings and their confirmation, the auditee's report, the
 * RTL, and verification of a closed nonconformity. A refusal is a {@link PerubahanDitolak} with its
 * rule; there are no defaults.
 */
@Service
public class LayananAudit {

    /** An audit plan. {@code arsip}: a past audit recorded as it happened (QC-81). */
    public record IsianAudit(String kode, String tahunAkademik, String tujuan, String rencanaStandarKode, LocalDate tinjauanMulai,
                             LocalDate tinjauanSampai, Boolean arsip) {
    }

    public record IsianAuditi(UUID unitId, LocalDate mulai, LocalDate selesai, List<String> standar, String tempat, String moda) {
    }

    /** A checklist item (QC-23): {@code aplikasi} with a search and its parameters (JSON), or {@code unggah} with a description. */
    public record IsianButir(String kode, String pernyataanKode, String pertanyaan, String jenisBukti, String pencari,
                             String parameter, String uraianBukti) {
    }

    public record Berkas(String nama, byte[] isi) {
    }

    public record IsianTemuan(String pernyataanKode, String kategori, String kondisi, String akarPenyebab, String akibat,
                              String rekomendasi, List<String> bukti) {
    }

    private static final Set<String> HASIL = Set.of("melampaui", "mencapai", "belum_mencapai", "menyimpang");
    private static final Set<String> KATEGORI = Set.of("kts_mayor", "kts_minor", "observasi", "praktik_baik");

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final KueriMutu kueri;
    private final KueriKegiatan kueriKegiatan;
    private final LayananKegiatan kegiatan;
    private final Pemberitahuan pemberitahuan;
    private final PenyimpananBerkas penyimpanan;
    private final ObjectMapper json;
    private final PengaturanMutu pengaturan;
    private final Label label;
    private final Map<String, PencariBukti> pencari;

    LayananAudit(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, KueriMutu kueri, KueriKegiatan kueriKegiatan,
                 LayananKegiatan kegiatan, Pemberitahuan pemberitahuan, PenyimpananBerkas penyimpanan, ObjectMapper json,
                 PengaturanMutu pengaturan, List<PencariBukti> pencari, Label label) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.kueri = kueri;
        this.kueriKegiatan = kueriKegiatan;
        this.kegiatan = kegiatan;
        this.pemberitahuan = pemberitahuan;
        this.penyimpanan = penyimpanan;
        this.json = json;
        this.pengaturan = pengaturan;
        this.label = label;
        this.pencari = pencari.stream().collect(Collectors.toMap(PencariBukti::kode, Function.identity()));
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    private static String hari(LocalDate d) {
        return TanggalBerpresisi.format(d, "hari");
    }

    // --- The plan and its team (QC-20 to QC-22, B3)

    public UUID buatAudit(IsianAudit i) {
        return jalankan(() -> {
            wajibPengelola();
            wajib(i.kode(), "audit_kode_wajib", "Kode audit wajib diisi.");
            wajib(i.tahunAkademik(), "audit_tahun_wajib", "Tahun akademik audit wajib diisi.");
            wajib(i.tujuan(), "audit_tujuan_wajib", "Tujuan audit wajib diisi.");
            wajib(i.rencanaStandarKode(), "audit_standar_wajib", "Buku standar yang diaudit wajib diisi.");
            wajib(i.arsip(), "audit_arsip_wajib", "Nyatakan apakah audit dicatat dari arsip.");
            if (i.tinjauanMulai() == null || i.tinjauanSampai() == null || i.tinjauanSampai().isBefore(i.tinjauanMulai())) {
                throw new PerubahanDitolak("audit_tinjauan_wajib", "Isi awal dan akhir periode yang diaudit. Tanggal akhir tidak boleh mendahului tanggal awal.");
            }
            UUID rencana = db.sql("select id from rencana where kode = ? and jenis = 'standar'").param(i.rencanaStandarKode().strip())
                .query(UUID.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("audit_standar_tidak_ada", "Buku standar " + i.rencanaStandarKode() + " tidak ada."));
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into audit_mutu (id, kode, tahun_akademik, tujuan, tinjauan, rencana_standar_id, status, arsip)
                    values (?, ?, ?, ?, daterange(?::date, ?::date, '[]'), ?, 'draf', ?)""")
                .params(id, i.kode().strip(), i.tahunAkademik().strip(), i.tujuan().strip(), i.tinjauanMulai(), i.tinjauanSampai(),
                    rencana, i.arsip())
                .update();
            jejak.catat("buat_audit", "penjaminan_mutu", "audit_mutu", id, "Membuat rencana audit " + i.kode().strip());
            return id;
        });
    }

    public UUID tambahAuditi(UUID audit, IsianAuditi i) {
        return jalankan(() -> {
            KueriMutu.Audit a = wajibDraf(audit);
            if (i.unitId() == null || i.mulai() == null || i.selesai() == null) {
                throw new PerubahanDitolak("auditi_lengkap", "Unit dan tanggal audit wajib diisi.");
            }
            wajib(i.tempat(), "auditi_lengkap", "Tempat audit wajib diisi.");
            wajib(i.moda(), "auditi_lengkap", "Moda audit wajib dipilih.");
            if (i.standar() == null || i.standar().isEmpty()) {
                throw new PerubahanDitolak("auditi_standar_wajib", "Standar yang diaudit pada unit ini wajib dipilih.");
            }
            for (String s : i.standar()) {
                if (!kueri.adaPernyataanStandar(a.rencanaStandarId(), s)) {
                    throw new PerubahanDitolak("auditi_standar_tidak_ada", "Standar " + s + " tidak ada pada buku standar " + a.rencanaStandarKode() + ".");
                }
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into auditi (id, audit_id, unit_id, mulai, selesai, standar, tempat, moda)
                    values (?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, audit, i.unitId(), i.mulai(), i.selesai(), i.standar().toArray(String[]::new), i.tempat().strip(), i.moda())
                .update();
            return id;
        });
    }

    /** Puts a person on an auditee's team (QC-21: refused, naming both, when the person may not audit the unit). */
    public void tetapkanAuditor(UUID auditi, UUID orang, String peran) {
        jalankan(() -> {
            KueriMutu.Auditi x = kueri.auditi(auditi);
            KueriMutu.Audit a = wajibDraf(x.auditId());
            wajib(peran, "auditor_peran_wajib", "Peran auditor (ketua atau anggota) wajib diisi.");
            if (!a.arsip()) {
                periksaIndependen(x, orang);
            }
            db.sql("""
                    insert into auditor_auditi (auditi_id, orang_id, peran) values (?, ?, ?)
                    on conflict (auditi_id, orang_id) do update set peran = excluded.peran, """ + Pelaku.UBAH).params(auditi, orang, peran).update();
            return null;
        });
    }

    public void hapusAuditor(UUID auditi, UUID orang) {
        jalankan(() -> {
            wajibDraf(kueri.auditi(auditi).auditId());
            db.sql("delete from auditor_auditi where auditi_id = ? and orang_id = ?").params(auditi, orang).update();
            return null;
        });
    }

    /** The decree appointing the team (QC-20). */
    public void namaiKeputusanTim(UUID audit, UUID keputusan) {
        jalankan(() -> {
            wajibPengelola();
            if (!db.sql("select exists (select 1 from keputusan where id = ?)").param(keputusan).query(Boolean.class).single()) {
                throw new PerubahanDitolak("keputusan_tidak_ada", "Keputusan " + keputusan + " tidak ada.");
            }
            db.sql("update audit_mutu set " + Pelaku.UBAH + ", keputusan_tim_id = ? where id = ?").params(keputusan, audit).update();
            jejak.catat("keputusan_tim_audit", "penjaminan_mutu", "audit_mutu", audit, "Menautkan keputusan tim audit");
            return null;
        });
    }

    public void ajukan(UUID audit) {
        jalankan(() -> {
            KueriMutu.Audit a = wajibDraf(audit);
            if (a.arsip()) {
                throw new PerubahanDitolak("audit_arsip_dicatat", "Audit arsip dicatat, tidak diajukan.");
            }
            periksaRencana(a);
            db.sql("update audit_mutu set " + Pelaku.UBAH + ", status = 'diajukan', catatan_kembali = null where id = ?").param(audit).update();
            for (UUID o : kueri.pelaksanaKetua(hariIni())) {
                pemberitahuan.kirimRujukan(o, "Rencana audit " + a.kode() + " menunggu persetujuan.", "audit:" + audit);
            }
            jejak.catat("ajukan_audit", "penjaminan_mutu", "audit_mutu", audit, "Mengajukan rencana audit " + a.kode());
            return null;
        });
    }

    /** The Ketua approves (B3): the rules again, the notice, an AMI activity per auditee, and notices to the auditees' heads. */
    public void setujui(UUID audit) {
        jalankan(() -> {
            KueriMutu.Audit a = wajibKetua(audit);
            periksaRencana(a);
            LocalDate t = hariIni();
            for (KueriMutu.Auditi x : kueri.daftarAuditi(audit)) {
                if (ChronoUnit.DAYS.between(t, x.mulai()) < pengaturan.hariPemberitahuan()) {
                    throw new PerubahanDitolak("audit_pemberitahuan_kurang", "Audit " + x.unit() + " pada " + hari(x.mulai())
                        + " terlalu dekat. Jarak minimal dari persetujuan " + pengaturan.hariPemberitahuan() + " hari.");
                }
            }
            db.sql("update audit_mutu set " + Pelaku.UBAH + ", status = 'disetujui', disetujui_oleh = ?, disetujui_pada = ? where id = ?")
                .params(orang(), t, audit).update();
            daftarkanKegiatan(a, "dicatat");
            for (KueriMutu.Auditi x : kueri.daftarAuditi(audit)) {
                for (UUID o : kueri.pelaksanaKepala(x.unitId(), t)) {
                    pemberitahuan.kirimRujukan(o, "Unit %s diaudit (%s) %s. Isi evaluasi diri sebelum kunjungan."
                        .formatted(x.unit(), a.kode(), x.mulai().equals(x.selesai()) ? hari(x.mulai()) : hari(x.mulai()) + " – " + hari(x.selesai())), "audit:" + audit);
                }
            }
            jejak.catat("setujui_audit", "ketua", "audit_mutu", audit, "Menyetujui rencana audit " + a.kode());
            return null;
        });
    }

    public void kembalikan(UUID audit, String catatan) {
        jalankan(() -> {
            KueriMutu.Audit a = wajibKetua(audit);
            wajib(catatan, "audit_kembali_beralasan", "Catatan pengembalian wajib diisi.");
            db.sql("update audit_mutu set " + Pelaku.UBAH + ", status = 'draf', catatan_kembali = ? where id = ?").params(catatan.strip(), audit).update();
            for (UUID o : kueri.pembawaMutu(hariIni())) {
                pemberitahuan.kirimRujukan(o, "Rencana audit " + a.kode() + " dikembalikan: " + catatan.strip(), "audit:" + audit);
            }
            jejak.catat("kembalikan_audit", "ketua", "audit_mutu", audit, "Mengembalikan rencana audit " + a.kode() + ": " + catatan.strip());
            return null;
        });
    }

    /** A past audit recorded as it happened (QC-81): neither the team rule, the notice, nor the RTL time applies. */
    public void catatArsip(UUID audit) {
        jalankan(() -> {
            KueriMutu.Audit a = wajibDraf(audit);
            if (!a.arsip()) {
                throw new PerubahanDitolak("audit_bukan_arsip", "Hanya audit arsip yang dicatat tanpa persetujuan.");
            }
            if (kueri.daftarAuditi(audit).isEmpty()) {
                throw new PerubahanDitolak("audit_tanpa_auditi", "Audit belum memiliki unit yang diaudit.");
            }
            db.sql("update audit_mutu set " + Pelaku.UBAH + ", status = 'disetujui', disetujui_pada = ? where id = ?").params(hariIni(), audit).update();
            daftarkanKegiatan(a, "arsip");
            jejak.catat("catat_audit_arsip", "penjaminan_mutu", "audit_mutu", audit, "Mencatat audit arsip " + a.kode());
            return null;
        });
    }

    private void daftarkanKegiatan(KueriMutu.Audit a, String asal) {
        String jenis = jenisAmi();
        for (KueriMutu.Auditi x : kueri.daftarAuditi(a.id())) {
            List<KueriMutu.Auditor> tim = kueri.tim(x.id());
            UUID ketua = tim.stream().filter(KueriMutu.Auditor::ketua).map(KueriMutu.Auditor::orangId).findFirst()
                .orElseThrow(() -> new PerubahanDitolak("auditi_tanpa_ketua", "Unit " + x.unit() + " belum memiliki ketua auditor."));
            UUID k = kegiatan.daftarkanUntuk(new LayananKegiatan.Daftar(x.unitId(), jenis, "AMI " + a.kode() + " " + x.unit(),
                x.mulai(), x.selesai(), x.tempat(), x.moda(), a.tujuan(), ketua, tim.stream().map(KueriMutu.Auditor::orangId).toList(),
                List.of(new LayananKegiatan.Dasar("regulasi", "Rencana audit " + a.kode() + " (SOP AMI)", null, a.keputusanTimId())), null, asal,
                false), "penjaminan_mutu");
            db.sql("update auditi set " + Pelaku.UBAH + ", kegiatan_id = ? where id = ?").params(k, x.id()).update();
        }
    }

    private void periksaRencana(KueriMutu.Audit a) {
        List<KueriMutu.Auditi> daftar = kueri.daftarAuditi(a.id());
        if (daftar.isEmpty()) {
            throw new PerubahanDitolak("audit_tanpa_auditi", "Audit belum memiliki unit yang diaudit.");
        }
        for (KueriMutu.Auditi x : daftar) {
            List<KueriMutu.Auditor> tim = kueri.tim(x.id());
            if (tim.stream().noneMatch(KueriMutu.Auditor::ketua)) {
                throw new PerubahanDitolak("auditi_tanpa_ketua", "Unit " + x.unit() + " belum memiliki ketua auditor.");
            }
            if (tim.size() < 2) {
                throw new PerubahanDitolak("auditi_auditor_tunggal",
                    "Tim audit " + x.unit() + " baru satu orang. Tim terdiri atas ketua dan minimal satu anggota (SOP AMI).");
            }
            for (KueriMutu.Auditor o : tim) {
                periksaIndependen(x, o.orangId());
            }
        }
    }

    private void periksaIndependen(KueriMutu.Auditi x, UUID orang) {
        for (LocalDate d = x.mulai(); !d.isAfter(x.selesai()); d = d.plusDays(1)) {
            String konflik = db.sql("select konflik_auditor(?, ?, ?)").params(orang, x.unitId(), d).query(String.class).optional().orElse(null);
            if (konflik != null) {
                throw new PerubahanDitolak("auditor_tidak_independen", kueri.namaOrang(orang) + " tidak dapat mengaudit " + x.unit()
                    + ": " + konflik + " pada " + hari(d) + ".");
            }
        }
    }

    // --- Checklist and self-assessment (QC-23 to QC-25, B4)

    public UUID tambahButir(UUID audit, IsianButir i) {
        return jalankan(() -> {
            KueriMutu.Audit a = kueri.audit(audit);
            wajibPengelola();
            wajib(i.kode(), "butir_periksa_kode_wajib", "Kode butir wajib diisi.");
            wajib(i.pernyataanKode(), "butir_periksa_pernyataan_wajib", "Pernyataan standar butir wajib diisi.");
            wajib(i.pertanyaan(), "butir_periksa_pertanyaan_wajib", "Pertanyaan butir wajib diisi.");
            wajib(i.jenisBukti(), "butir_periksa_jenis_wajib", "Jenis bukti wajib dipilih.");
            if (!kueri.adaPernyataanStandar(a.rencanaStandarId(), i.pernyataanKode().strip())) {
                throw new PerubahanDitolak("butir_periksa_pernyataan_tidak_ada",
                    "Pernyataan " + i.pernyataanKode() + " tidak ada pada buku standar " + a.rencanaStandarKode() + ".");
            }
            String parameter = null;
            if (i.jenisBukti().equals("aplikasi")) {
                wajib(i.pencari(), "butir_periksa_pencari_wajib", "Pencarian bukti wajib dipilih.");
                PencariBukti p = pencariAda(i.pencari().strip());
                wajib(i.parameter(), "pencari_parameter_sah", "Parameter pencarian wajib diisi.");
                p.periksaParameter(bacaJson(i.parameter()));
                parameter = i.parameter();
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into butir_periksa (id, audit_id, kode, pernyataan_kode, pertanyaan, jenis_bukti, pencari, parameter, uraian_bukti)
                    values (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?)""")
                .params(id, audit, i.kode().strip(), i.pernyataanKode().strip(), i.pertanyaan().strip(), i.jenisBukti(),
                    i.jenisBukti().equals("aplikasi") ? i.pencari().strip() : null, parameter,
                    i.jenisBukti().equals("unggah") ? kosong(i.uraianBukti()) : null)
                .update();
            return id;
        });
    }

    /** The records an auditee may cite for an item of the first kind (QC-23). */
    public List<String> cocok(UUID auditi, UUID butir) {
        KueriMutu.Auditi x = kueri.auditi(auditi);
        KueriMutu.Butir b = kueri.butir(butir);
        if (!b.jenisBukti().equals("aplikasi")) {
            return List.of();
        }
        KueriMutu.Audit a = kueri.audit(x.auditId());
        return pencariAda(b.pencari()).cari(bacaJson(b.parameter()), x.unitId(), a.tinjauanMulai(), a.tinjauanSampai());
    }

    /** The auditee's answer (QC-24): references for an item of the first kind, a file for the second. */
    public void jawab(UUID auditi, UUID butir, Boolean terpenuhi, String catatan, List<String> bukti, Berkas berkas) {
        String hash = berkas == null ? null : simpanPdf(berkas);
        jalankan(() -> {
            KueriMutu.Auditi x = wajibAuditiTerbuka(auditi);
            if (!kueri.kepala(Pelaku.wajib(), x.unitId())) {
                throw new PerubahanDitolak("bukan_auditi", "Evaluasi diri diisi kepala unit yang diaudit.");
            }
            KueriMutu.Butir b = kueri.butir(butir);
            wajib(terpenuhi, "jawaban_terpenuhi_wajib", "Nyatakan apakah butir terpenuhi.");
            List<String> rujukan = bukti == null ? List.of() : bukti.stream().map(String::strip).distinct().toList();
            if (b.jenisBukti().equals("aplikasi")) {
                if (berkas != null) {
                    throw new PerubahanDitolak("jawaban_berkas_ditolak",
                        "Bukti butir " + b.kode() + " dipilih dari catatan aplikasi, tidak diunggah.");
                }
                List<String> boleh = cocok(auditi, butir);
                for (String r : rujukan) {
                    if (!boleh.contains(r)) {
                        throw new PerubahanDitolak("jawaban_bukti_tidak_cocok", "Bukti " + r + " tidak termasuk hasil pencarian butir " + b.kode() + ".");
                    }
                }
            } else if (!rujukan.isEmpty()) {
                throw new PerubahanDitolak("jawaban_rujukan_ditolak", "Bukti butir " + b.kode() + " berupa file PDF yang diunggah.");
            }
            db.sql("""
                    insert into jawaban_periksa (id, butir_id, auditi_id, terpenuhi, catatan, bukti, berkas_sha256, berkas_nama,
                                                 dijawab_oleh, dijawab_pada, diliput)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, false)
                    on conflict (butir_id, auditi_id) do update set terpenuhi = excluded.terpenuhi, catatan = excluded.catatan,
                        bukti = excluded.bukti, berkas_sha256 = excluded.berkas_sha256, berkas_nama = excluded.berkas_nama,
                        dijawab_oleh = excluded.dijawab_oleh, dijawab_pada = excluded.dijawab_pada, """ + Pelaku.UBAH)
                .params(Uuid7.baru(), butir, auditi, terpenuhi, kosong(catatan), rujukan.toArray(String[]::new), hash,
                    berkas == null ? null : berkas.nama(), orang(), OffsetDateTime.now(jam))
                .update();
            jejak.catat("jawab_butir", "kepala_unit", "auditi", auditi, "Menjawab butir " + b.kode());
            return null;
        });
    }

    /** The auditor marks an item to cover on site (QC-24). */
    public void tandaiLiput(UUID auditi, UUID butir, boolean diliput) {
        jalankan(() -> {
            wajibAuditor(wajibAuditiTerbuka(auditi), false);
            baris(auditi, butir);
            db.sql("update jawaban_periksa set " + Pelaku.UBAH + ", diliput = ? where butir_id = ? and auditi_id = ?").params(diliput, butir, auditi).update();
            return null;
        });
    }

    /** The auditor's outcome on an item after the visit (QC-25). */
    public void nilai(UUID auditi, UUID butir, String hasil) {
        jalankan(() -> {
            wajibAuditor(wajibAuditiTerbuka(auditi), false);
            if (hasil == null || !HASIL.contains(hasil)) {
                throw new PerubahanDitolak("jawaban_hasil_sah", "Hasil butir tidak dikenal: " + hasil + ".");
            }
            baris(auditi, butir);
            db.sql("update jawaban_periksa set " + Pelaku.UBAH + ", hasil = ?, dinilai_oleh = ?, dinilai_pada = ? where butir_id = ? and auditi_id = ?")
                .params(hasil, orang(), OffsetDateTime.now(jam), butir, auditi).update();
            return null;
        });
    }

    /** An item has a row once answered; an item never answered gets an empty one, so the auditor can still mark it. */
    private void baris(UUID auditi, UUID butir) {
        KueriMutu.Butir b = kueri.butir(butir);
        if (!b.auditId().equals(kueri.auditi(auditi).auditId())) {
            throw new PerubahanDitolak("butir_bukan_audit_ini", "Butir " + b.kode() + " bukan butir audit ini.");
        }
        db.sql("""
                insert into jawaban_periksa (id, butir_id, auditi_id, bukti, diliput) values (?, ?, ?, '{}', false)
                on conflict (butir_id, auditi_id) do nothing""").params(Uuid7.baru(), butir, auditi).update();
    }

    // --- Findings (QC-26 to QC-31, B5)

    public UUID catatTemuan(UUID auditi, IsianTemuan i) {
        return jalankan(() -> {
            KueriMutu.Auditi x = wajibAuditiTerbuka(auditi);
            wajibAuditor(x, false);
            KueriMutu.Audit a = kueri.audit(x.auditId());
            wajib(i.kategori(), "temuan_kategori_wajib", "Kategori temuan wajib dipilih.");
            if (!KATEGORI.contains(i.kategori())) {
                throw new PerubahanDitolak("temuan_kategori_sah", "Kategori temuan tidak dikenal: " + i.kategori() + ".");
            }
            wajib(i.pernyataanKode(), "temuan_pernyataan_wajib", "Pernyataan standar (kriteria) temuan wajib diisi.");
            wajib(i.kondisi(), "temuan_kondisi_isi", "Kondisi temuan wajib diisi.");
            if (!kueri.adaPernyataanStandar(a.rencanaStandarId(), i.pernyataanKode().strip())) {
                throw new PerubahanDitolak("temuan_pernyataan_tidak_ada", "Pernyataan " + i.pernyataanKode() + " tidak ada pada buku standar.");
            }
            String kode = "%d-AMI-%s-%02d".formatted(x.mulai().getYear(), x.unitKode(),
                db.sql("select count(*) + 1 from temuan_audit where auditi_id = ?").param(auditi).query(Integer.class).single());
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into temuan_audit (id, auditi_id, kode, pernyataan_kode, kategori, kondisi, akar_penyebab, akibat, rekomendasi,
                                              bukti, status_konfirmasi, dicatat_oleh)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'diusulkan', ?)""")
                .params(id, auditi, kode, i.pernyataanKode().strip(), i.kategori(), i.kondisi().strip(), kosong(i.akarPenyebab()),
                    kosong(i.akibat()), kosong(i.rekomendasi()), (i.bukti() == null ? List.<String>of() : i.bukti()).toArray(String[]::new),
                    orang())
                .update();
            jejak.catat("catat_temuan", "auditor", "temuan_audit", id, "Mencatat temuan " + kode + " (" + i.kategori() + ")");
            return id;
        });
    }

    /** The auditee's head accepts a finding at the closing meeting (QC-27). */
    public void terimaTemuan(UUID temuan) {
        jalankan(() -> {
            KueriMutu.Temuan t = wajibTemuanDiusulkan(temuan);
            db.sql("update temuan_audit set " + Pelaku.UBAH + ", status_konfirmasi = 'diterima' where id = ?").param(temuan).update();
            jejak.catat("terima_temuan", "kepala_unit", "temuan_audit", temuan, "Menerima temuan " + t.kode());
            return null;
        });
    }

    public void sanggahTemuan(UUID temuan, String alasan) {
        jalankan(() -> {
            KueriMutu.Temuan t = wajibTemuanDiusulkan(temuan);
            wajib(alasan, "temuan_sanggah_beralasan", "Alasan sanggahan wajib diisi.");
            db.sql("update temuan_audit set " + Pelaku.UBAH + ", status_konfirmasi = 'disanggah', alasan_sanggah = ? where id = ?").params(alasan.strip(), temuan).update();
            for (UUID o : kueri.pembawaMutu(hariIni())) {
                pemberitahuan.kirimRujukan(o, "Temuan " + t.kode() + " disanggah: " + alasan.strip(), "temuan:" + temuan);
            }
            jejak.catat("sanggah_temuan", "kepala_unit", "temuan_audit", temuan, "Menyanggah temuan " + t.kode() + ": " + alasan.strip());
            return null;
        });
    }

    /** Quality assurance decides a disputed finding (QC-27): the finding stands as recorded, with the decision kept. */
    public void putuskanSanggah(UUID temuan, String putusan) {
        jalankan(() -> {
            wajibPengelola();
            KueriMutu.Temuan t = kueri.temuan(temuan);
            if (!t.statusKonfirmasi().equals("disanggah")) {
                throw new PerubahanDitolak("temuan_tidak_disanggah", "Temuan " + t.kode() + " tidak sedang disanggah.");
            }
            wajib(putusan, "temuan_putusan_lengkap", "Putusan atas sanggahan wajib diisi.");
            db.sql("update temuan_audit set " + Pelaku.UBAH + ", status_konfirmasi = 'diputuskan', putusan_sanggah = ? where id = ?").params(putusan.strip(), temuan).update();
            jejak.catat("putuskan_sanggah", "penjaminan_mutu", "temuan_audit", temuan, "Memutuskan sanggahan " + t.kode() + ": " + putusan.strip());
            return null;
        });
    }

    /** The auditee's report is final when every item has an outcome and every finding is accepted or decided (QC-27). */
    public void finalkanLaporan(UUID auditi) {
        jalankan(() -> {
            KueriMutu.Auditi x = wajibAuditiTerbuka(auditi);
            wajibAuditor(x, true);
            finalkan(x, hariIni());
            return null;
        });
    }

    /** A past auditee's report, final on its own date (QC-81). */
    public void finalkanLaporanArsip(UUID auditi, LocalDate tanggal) {
        jalankan(() -> {
            KueriMutu.Auditi x = wajibAuditiTerbuka(auditi);
            wajibPengelola();
            if (!kueri.audit(x.auditId()).arsip()) {
                throw new PerubahanDitolak("audit_bukan_arsip", "Tanggal laporan ditentukan sendiri hanya untuk audit arsip.");
            }
            wajib(tanggal, "laporan_tanggal_wajib", "Tanggal laporan wajib diisi.");
            db.sql("update temuan_audit set " + Pelaku.UBAH + ", status_konfirmasi = 'diterima' where auditi_id = ? and status_konfirmasi = 'diusulkan'")
                .param(auditi).update();
            db.sql("update auditi set " + Pelaku.UBAH + ", laporan_final_pada = ? where id = ?").params(tanggal, auditi).update();
            return null;
        });
    }

    private void finalkan(KueriMutu.Auditi x, LocalDate tanggal) {
        List<String> tanpaHasil = db.sql("""
                select b.kode from butir_periksa b
                where b.audit_id = ? and b.pernyataan_kode in (
                        select p.kode from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id
                        where v.rencana_id = ? and (p.kode = any(?) or p.induk_kode = any(?)))
                  and not exists (select 1 from jawaban_periksa j where j.butir_id = b.id and j.auditi_id = ? and j.hasil is not null)
                order by b.kode""")
            .params(x.auditId(), kueri.audit(x.auditId()).rencanaStandarId(), x.standar().toArray(String[]::new),
                x.standar().toArray(String[]::new), x.id())
            .query(String.class).list();
        if (!tanpaHasil.isEmpty()) {
            throw new PerubahanDitolak("laporan_butir_tanpa_hasil", "Butir " + String.join(", ", tanpaHasil) + " belum dinilai.");
        }
        List<String> belum = db.sql("""
                select kode from temuan_audit where auditi_id = ? and status_konfirmasi in ('diusulkan', 'disanggah') order by kode""")
            .param(x.id()).query(String.class).list();
        if (!belum.isEmpty()) {
            throw new PerubahanDitolak("laporan_temuan_belum_dikonfirmasi",
                "Temuan " + String.join(", ", belum) + " belum diterima unit atau belum diputuskan.");
        }
        db.sql("update auditi set " + Pelaku.UBAH + ", laporan_final_pada = ? where id = ?").params(tanggal, x.id()).update();
        jejak.catat("finalkan_laporan_audit", "auditor", "auditi", x.id(), "Laporan audit " + x.unit() + " final");
    }

    /** The auditee's RTL (QC-28): the follow-up of the finding, owned by the head position, due within the category's maximum. */
    public UUID catatRtl(UUID temuan, String tindakan, LocalDate tenggat) {
        return jalankan(() -> {
            KueriMutu.Temuan t = kueri.temuan(temuan);
            KueriMutu.Auditi x = kueri.auditi(t.auditiId());
            KueriMutu.Audit a = kueri.audit(x.auditId());
            if (!a.arsip() && !kueri.kepala(Pelaku.wajib(), x.unitId())) {
                throw new PerubahanDitolak("bukan_auditi", "RTL diisi kepala unit yang diaudit.");
            }
            if (a.arsip()) {
                wajibPengelola();
            }
            if (x.laporanFinalPada() == null) {
                throw new PerubahanDitolak("laporan_belum_final", "RTL diisi sesudah laporan audit " + x.unit() + " final.");
            }
            if (t.kategori().equals("praktik_baik")) {
                throw new PerubahanDitolak("praktik_baik_tanpa_rtl", "Praktik baik tidak memerlukan RTL.");
            }
            if (t.tindakLanjutId() != null) {
                throw new PerubahanDitolak("rtl_sudah_ada", "Temuan " + t.kode() + " sudah memiliki RTL.");
            }
            wajib(tindakan, "tindak_lanjut_uraian_wajib", "Tindakan RTL wajib diisi.");
            wajib(tenggat, "tindak_lanjut_lengkap", "Tenggat RTL wajib diisi.");
            if (!a.arsip()) {
                periksaBatas(t, x, tenggat);
            }
            UUID jabatan = db.sql("select kepala_unit_pada(?, ?)").params(x.unitId(), hariIni()).query(UUID.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("auditi_tanpa_kepala", "Unit " + x.unit() + " tidak memiliki kepala hari ini."));
            UUID tl = kegiatan.catatTindakLanjutUntuk(x.kegiatanId(), "RTL " + t.kode() + ": " + tindakan.strip(), jabatan, tenggat,
                "temuan:" + temuan, a.arsip() ? "penjaminan_mutu" : "kepala_unit");
            db.sql("update temuan_audit set " + Pelaku.UBAH + ", tindak_lanjut_id = ? where id = ?").params(tl, temuan).update();
            return tl;
        });
    }

    /** The maximum due date of a finding (QC-31): the standard's own limit, else the policy, both on the report's date. */
    public LocalDate batasTenggat(UUID temuan) {
        KueriMutu.Temuan t = kueri.temuan(temuan);
        KueriMutu.Auditi x = kueri.auditi(t.auditiId());
        return x.laporanFinalPada().plusDays(batasHari(t, x));
    }

    private void periksaBatas(KueriMutu.Temuan t, KueriMutu.Auditi x, LocalDate tenggat) {
        LocalDate batas = x.laporanFinalPada().plusDays(batasHari(t, x));
        if (tenggat.isAfter(batas)) {
            throw new PerubahanDitolak("rtl_melewati_batas", "Tenggat RTL " + t.kode() + " paling lambat " + hari(batas) + ", "
                + batasHari(t, x) + " hari untuk " + label.mutu(t.kategori()) + ". Perpanjangan diputuskan di RTM.");
        }
    }

    private int batasHari(KueriMutu.Temuan t, KueriMutu.Auditi x) {
        KueriMutu.Audit a = kueri.audit(x.auditId());
        String induk = db.sql("""
                select coalesce(p.induk_kode, p.kode) from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id
                where v.rencana_id = ? and p.kode = ? limit 1""").params(a.rencanaStandarId(), t.pernyataanKode())
            .query(String.class).optional().orElse(t.pernyataanKode());
        return db.sql("""
                select batas_hari from batas_temuan_standar
                where rencana_id = ? and pernyataan_kode in (?, ?) and kategori = ? and berlaku @> ?::date
                order by (pernyataan_kode = ?) desc limit 1""")
            .params(a.rencanaStandarId(), t.pernyataanKode(), induk, t.kategori(), x.laporanFinalPada(), t.pernyataanKode())
            .query(Integer.class).optional()
            .or(() -> db.sql("select batas_hari from kebijakan_temuan where kategori = ? and berlaku @> ?::date")
                .params(t.kategori(), x.laporanFinalPada()).query(Integer.class).optional())
            .orElseThrow(() -> new PerubahanDitolak("kebijakan_temuan_tidak_ada",
                "Batas hari untuk " + label.mutu(t.kategori()) + " pada " + hari(x.laporanFinalPada()) + " belum ditetapkan."));
    }

    /** The auditee moves an RTL's due date within the category's maximum; beyond it only the RTM decides (QC-51). */
    public void ubahTenggatRtl(UUID temuan, LocalDate tenggat, String alasan) {
        jalankan(() -> {
            KueriMutu.Temuan t = kueri.temuan(temuan);
            KueriMutu.Auditi x = kueri.auditi(t.auditiId());
            if (!kueri.kepala(Pelaku.wajib(), x.unitId())) {
                throw new PerubahanDitolak("bukan_auditi", "RTL diubah kepala unit yang diaudit.");
            }
            if (t.tindakLanjutId() == null) {
                throw new PerubahanDitolak("rtl_belum_ada", "Temuan " + t.kode() + " belum memiliki RTL.");
            }
            wajib(alasan, "tenggat_alasan_wajib", "Alasan perubahan tenggat wajib diisi.");
            periksaBatas(t, x, tenggat);
            kegiatan.ubahTenggat(t.tindakLanjutId(), tenggat, alasan, "temuan:" + temuan, "kepala_unit");
            return null;
        });
    }

    /**
     * Verifies a closed nonconformity (QC-29, B5): the lead auditor of that audit; whoever carries
     * quality assurance when the lead auditor exercises no position on the day (no longer with the institution).
     */
    public void verifikasi(UUID temuan, boolean diterima, String catatan) {
        jalankan(() -> {
            KueriMutu.Temuan t = kueri.temuan(temuan);
            if (!t.kategori().startsWith("kts_") || t.tindakLanjutId() == null) {
                throw new PerubahanDitolak("temuan_tanpa_verifikasi", "Hanya penutupan KTS yang diverifikasi.");
            }
            UUID saya = orang();
            UUID ketua = kueri.tim(t.auditiId()).stream().filter(KueriMutu.Auditor::ketua).map(KueriMutu.Auditor::orangId).findFirst()
                .orElseThrow();
            if (!verifikator(saya, ketua)) {
                throw new PerubahanDitolak("bukan_verifikator",
                    "Penutupan " + t.kode() + " diverifikasi " + (ketuaAktif(ketua) ? "ketua auditor." : "penjaminan mutu."));
            }
            kegiatan.putuskanVerifikasi(t.tindakLanjutId(), diterima, catatan, saya.equals(ketua) ? "auditor" : "penjaminan_mutu");
            return null;
        });
    }

    private boolean verifikator(UUID orang, UUID ketua) {
        return orang != null && (orang.equals(ketua) || (!ketuaAktif(ketua) && kueri.pembawaMutuOrang(orang, hariIni())));
    }

    private boolean ketuaAktif(UUID ketua) {
        return db.sql("select exists (select 1 from jabatan_berwenang(?, ?))").params(ketua, hariIni()).query(Boolean.class).single();
    }

    /** Whether the person may decide on the closing of this finding now ({@link #verifikasi}). */
    public boolean bolehVerifikasi(KueriMutu.Temuan t, UUID orang) {
        return t.kategori().startsWith("kts_") && "menunggu_verifikasi".equals(t.statusTindakLanjut())
            && kueri.tim(t.auditiId()).stream().filter(KueriMutu.Auditor::ketua).findFirst().map(o -> verifikator(orang, o.orangId()))
                .orElse(false);
    }

    // --- Policy (QC-31)

    /** A new maximum for a category from a date; the one before ends the day before (ADR-0005). */
    public void ubahKebijakanTemuan(String kategori, int batasHari, LocalDate mulai) {
        jalankan(() -> {
            wajibPengelola();
            wajib(kategori, "temuan_kategori_wajib", "Kategori wajib dipilih.");
            wajib(mulai, "kebijakan_mulai_wajib", "Tanggal berlaku wajib diisi.");
            db.sql("update kebijakan_temuan set " + Pelaku.UBAH + """
                    , berlaku = daterange(lower(berlaku), ?::date)
                    where kategori = ? and berlaku @> ?::date and lower(berlaku) < ?::date""").params(mulai, kategori, mulai, mulai).update();
            db.sql("insert into kebijakan_temuan (kategori, batas_hari, berlaku) values (?, ?, daterange(?::date, null))")
                .params(kategori, batasHari, mulai).update();
            jejak.catat("ubah_kebijakan_temuan", "penjaminan_mutu", "kebijakan_temuan", null,
                "Batas " + kategori + " menjadi " + batasHari + " hari mulai " + mulai);
            return null;
        });
    }

    /** A standard's own limit for a category (QC-31: K3L D.9.5). */
    public void aturBatasStandar(String rencanaKode, String pernyataanKode, String kategori, int batasHari, LocalDate mulai) {
        jalankan(() -> {
            wajibPengelola();
            UUID rencana = db.sql("select id from rencana where kode = ? and jenis = 'standar'").param(rencanaKode).query(UUID.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("audit_standar_tidak_ada", "Buku standar " + rencanaKode + " tidak ada."));
            if (!kueri.adaPernyataanStandar(rencana, pernyataanKode)) {
                throw new PerubahanDitolak("butir_standar_induk_tidak_ada", "Standar " + pernyataanKode + " tidak ada pada " + rencanaKode + ".");
            }
            db.sql("""
                    insert into batas_temuan_standar (id, rencana_id, pernyataan_kode, kategori, batas_hari, berlaku)
                    values (?, ?, ?, ?, ?, daterange(?::date, null))""")
                .params(Uuid7.baru(), rencana, pernyataanKode, kategori, batasHari, mulai).update();
            return null;
        });
    }

    // --- Helpers

    private KueriMutu.Audit wajibDraf(UUID audit) {
        wajibPengelola();
        KueriMutu.Audit a = kueri.audit(audit);
        if (!a.status().equals("draf")) {
            throw new PerubahanDitolak("audit_bukan_draf", "Rencana audit " + a.kode() + " tidak lagi berupa draf.");
        }
        return a;
    }

    private KueriMutu.Audit wajibKetua(UUID audit) {
        KueriMutu.Audit a = kueri.audit(audit);
        if (!a.status().equals("diajukan")) {
            throw new PerubahanDitolak("audit_belum_diajukan", "Rencana audit " + a.kode() + " tidak sedang diajukan.");
        }
        if (!kueri.pelaksanaKetua(hariIni()).contains(orang())) {
            throw new PerubahanDitolak("bukan_ketua", "Persetujuan rencana audit hanya untuk Ketua.");
        }
        return a;
    }

    private KueriMutu.Auditi wajibAuditiTerbuka(UUID auditi) {
        KueriMutu.Auditi x = kueri.auditi(auditi);
        if (!kueri.audit(x.auditId()).status().equals("disetujui")) {
            throw new PerubahanDitolak("audit_belum_disetujui", "Rencana audit belum disetujui.");
        }
        if (x.laporanFinalPada() != null) {
            throw new PerubahanDitolak("laporan_sudah_final", "Laporan audit " + x.unit() + " sudah final.");
        }
        return x;
    }

    private void wajibAuditor(KueriMutu.Auditi x, boolean ketua) {
        if (kueri.audit(x.auditId()).arsip() && kueri.pengelola(Pelaku.wajib())) {
            return;
        }
        UUID saya = orang();
        boolean ada = kueri.tim(x.id()).stream().anyMatch(o -> o.orangId().equals(saya) && (!ketua || o.ketua()));
        if (!ada) {
            throw new PerubahanDitolak("bukan_auditor", "Tindakan ini hanya untuk " + (ketua ? "ketua auditor " : "tim auditor ") + x.unit() + ".");
        }
    }

    private KueriMutu.Temuan wajibTemuanDiusulkan(UUID temuan) {
        KueriMutu.Temuan t = kueri.temuan(temuan);
        KueriMutu.Auditi x = wajibAuditiTerbuka(t.auditiId());
        if (!kueri.kepala(Pelaku.wajib(), x.unitId())) {
            throw new PerubahanDitolak("bukan_auditi", "Temuan dikonfirmasi kepala unit yang diaudit.");
        }
        if (!t.statusKonfirmasi().equals("diusulkan")) {
            throw new PerubahanDitolak("temuan_sudah_dikonfirmasi", "Temuan " + t.kode() + " sudah dikonfirmasi.");
        }
        return t;
    }

    private void wajibPengelola() {
        if (!kueri.pengelola(Pelaku.wajib())) {
            throw new PerubahanDitolak("bukan_pengelola_mutu", "Tindakan ini hanya untuk penjaminan mutu dan administrator.");
        }
    }

    private PencariBukti pencariAda(String kode) {
        PencariBukti p = pencari.get(kode);
        if (p == null) {
            throw new PerubahanDitolak("pencari_tidak_ada", "Pencarian bukti " + kode + " tidak ada. Yang tersedia: "
                + String.join(", ", pencari.keySet().stream().sorted().toList()) + ".");
        }
        return p;
    }

    private String jenisAmi() {
        String jenis = pengaturan.jenisKegiatan().ami();
        if (!db.sql("select exists (select 1 from jenis_kegiatan where kode = ?)").param(jenis).query(Boolean.class).single()) {
            throw new PerubahanDitolak("jenis_kegiatan_mutu_tidak_ada",
                "Jenis kegiatan " + jenis + " (tatakelola.mutu.jenis-kegiatan.ami) belum ada pada daftar jenis kegiatan.");
        }
        return jenis;
    }

    private String simpanPdf(Berkas b) {
        if (b.isi() == null || b.isi().length < 5 || !new String(b.isi(), 0, 5, java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-")) {
            throw new PerubahanDitolak("jawaban_berkas_pdf", "File bukti harus berupa PDF.");
        }
        wajib(b.nama(), "jawaban_berkas_pdf", "Nama file wajib diisi.");
        return penyimpanan.simpan(b.isi());
    }

    private JsonNode bacaJson(String s) {
        try {
            return json.readTree(s);
        } catch (RuntimeException e) {
            throw new PerubahanDitolak("pencari_parameter_sah", "Parameter bukan JSON yang sah: " + e.getMessage());
        }
    }

    private UUID orang() {
        return db.sql("select orang_id from akun where id = ?").param(Pelaku.wajib()).query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("akun_tanpa_orang", "Akun ini tidak terhubung dengan orang."));
    }

    private static String kosong(String s) {
        return s == null || s.isBlank() ? null : s.strip();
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
