package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Reads of the Quality cycle module: audits, checklists, answers, findings, and the consolidated report (QC-30). */
@Component
public class KueriMutu {

    public record Audit(UUID id, String kode, String tahunAkademik, String tujuan, LocalDate tinjauanMulai, LocalDate tinjauanSampai,
                        UUID rencanaStandarId, String rencanaStandarKode, String status, String catatanKembali, String disetujuiOleh,
                        LocalDate disetujuiPada, UUID keputusanTimId, String keputusanTim, boolean arsip) {
    }

    public record Auditi(UUID id, UUID auditId, UUID unitId, String unit, String unitKode, LocalDate mulai, LocalDate selesai,
                         List<String> standar, String tempat, String moda, UUID kegiatanId, LocalDate laporanFinalPada) {
    }

    public record Auditor(UUID orangId, String nama, String peran) {

        public boolean ketua() {
            return peran.equals("ketua");
        }
    }

    public record Butir(UUID id, UUID auditId, String kode, String pernyataanKode, String pertanyaan, String jenisBukti, String pencari,
                        String parameter, String uraianBukti) {
    }

    public record Jawaban(UUID butirId, String butirKode, String pernyataanKode, String pertanyaan, String jenisBukti,
                          String uraianBukti, Boolean terpenuhi, String catatan, List<String> bukti, String berkasSha256,
                          String berkasNama, boolean diliput, String hasil, String dijawabOleh, String dinilaiOleh) {
    }

    public record Temuan(UUID id, UUID auditiId, UUID auditId, String auditKode, String unit, String kode, String pernyataanKode,
                         String kategori, String kondisi, String akarPenyebab, String akibat, String rekomendasi, List<String> bukti,
                         String statusKonfirmasi, String alasanSanggah, String putusanSanggah, UUID tindakLanjutId,
                         String tindakLanjut, String statusTindakLanjut, LocalDate tenggat, LocalDate laporanFinalPada) {

        /** Open until its follow-up is closed (and verified, for a nonconformity); good practice is never open. */
        public boolean terbuka() {
            return !kategori.equals("praktik_baik") && !"selesai".equals(statusTindakLanjut);
        }
    }

    /** The consolidated report of an audit (QC-30). */
    public record Konsolidasi(Map<String, Integer> perKategori, Map<String, Map<String, Integer>> perUnit,
                              Map<String, Map<String, Integer>> perStandar, Map<String, Integer> perHasil,
                              List<String> standarTanpaButir, List<Temuan> praktikBaik, int temuan, int ditutup) {
    }

    private final JdbcClient db;
    private final HakAkses hak;
    private final Clock jam;
    private final KueriStrategi strategi;
    private final List<PencariBukti> pencari;
    private final AksesMutu akses;

    KueriMutu(JdbcClient db, Clock jam, KueriStrategi strategi, List<PencariBukti> pencari, HakAkses hak, AksesMutu akses) {
        this.akses = akses;
        this.hak = hak;
        this.db = db;
        this.jam = jam;
        this.strategi = strategi;
        this.pencari = pencari;
    }

    public List<String> namaPencari() {
        return pencari.stream().map(PencariBukti::kode).sorted().toList();
    }

    public record Buku(String kode, String judul) {
    }

    public List<Buku> bukuStandar() {
        return db.sql("select kode, judul from rencana where jenis = 'standar' order by kode").query(Buku.class).list();
    }

    public record Kebijakan(String kategori, int batasHari, LocalDate mulai, LocalDate sampai) {
    }

    public List<Kebijakan> kebijakanTemuan() {
        return db.sql("""
                select kategori, batas_hari, lower(berlaku) as mulai, upper(berlaku) - 1 as sampai from kebijakan_temuan
                order by kategori, lower(berlaku)""").query(Kebijakan.class).list();
    }

    public record LaporanMonev(UUID kegiatanId, String judul, String periode, LocalDate mulai, String kelengkapan) {
    }

    /** Periods that the standards' indicators have targets for, newest first. */
    public List<String> periodeMonev() {
        return db.sql("""
                select distinct t.periode from target_indikator t join versi_rencana v on v.id = t.versi_rencana_id
                join rencana r on r.id = v.rencana_id where r.jenis = 'standar' and v.status <> 'batal' order by 1 desc""")
            .query(String.class).list();
    }

    public List<LaporanMonev> daftarMonev() {
        return db.sql("""
                select m.kegiatan_id, k.judul, m.periode, k.mulai, kelengkapan_kegiatan(k.id, ?) as kelengkapan
                from monev m join kegiatan k on k.id = m.kegiatan_id where k.dibatalkan_pada is null order by k.mulai desc""")
            .param(hariIni()).query(LaporanMonev.class).list();
    }

    public record Survei(UUID kegiatanId, String judul, String kelompok, String periode, int populasi, int responden,
                         java.math.BigDecimal tingkat, java.math.BigDecimal minimum) {

        public boolean kurang() {
            return minimum != null && tingkat.compareTo(minimum) < 0;
        }
    }

    public List<Survei> daftarSurvei() {
        return db.sql("""
                select s.kegiatan_id, k.judul, s.kelompok, s.periode, s.populasi, s.responden,
                       round(100.0 * s.responden / s.populasi, 2) as tingkat,
                       (select tingkat_minimum from kebijakan_survei p where p.kelompok = s.kelompok and p.berlaku @> k.mulai) as minimum
                from survei s join kegiatan k on k.id = s.kegiatan_id where k.dibatalkan_pada is null order by k.mulai desc, s.kelompok""")
            .query(Survei.class).list();
    }

    /** {@link #daftarSurvei} by respondent group and by part of the title or period. */
    public Halaman<Survei> cariSurvei(String kelompok, String teks, Integer hal) {
        StringBuilder sql = new StringBuilder("""
                select s.kegiatan_id, k.judul, s.kelompok, s.periode, s.populasi, s.responden,
                       round(100.0 * s.responden / s.populasi, 2) as tingkat,
                       (select tingkat_minimum from kebijakan_survei p where p.kelompok = s.kelompok and p.berlaku @> k.mulai) as minimum
                from survei s join kegiatan k on k.id = s.kegiatan_id where k.dibatalkan_pada is null""");
        Map<String, Object> q = new LinkedHashMap<>();
        if (kelompok != null) {
            sql.append(" and s.kelompok = :kelompok");
            q.put("kelompok", kelompok);
        }
        if (teks != null) {
            sql.append(" and (k.judul ilike :teks or s.periode ilike :teks)");
            q.put("teks", "%" + teks + "%");
        }
        return Halaman.ambil(db, sql + " order by k.mulai desc, s.kelompok, s.kegiatan_id", q, Survei.class, hal);
    }

    /** A statement of a standards book version with what Module 8 does not show (QC-02, QC-04, QC-60). */
    public record PernyataanStandar(UUID id, String kode, String teks, String jenis, String indukKode, String kelompok, String audience,
                                    String behavior, String condition, String degree, List<String> rujukan, List<String> alasan) {
    }

    public List<PernyataanStandar> standarVersi(UUID versi) {
        return db.sql("""
                select p.id, p.kode, p.teks, p.jenis, p.induk_kode, p.kelompok, p.abcd->>'audience' as audience, p.abcd->>'behavior' as behavior,
                       p.abcd->>'condition' as condition, p.abcd->>'degree' as degree,
                       array(select r.jenis || ': ' || r.rujukan from rujukan_standar r where r.pernyataan_id = p.id order by 1) as rujukan,
                       array(select a.rujukan || coalesce(' (' || a.catatan || ')', '') from alasan_revisi a where a.pernyataan_id = p.id
                             order by 1) as alasan
                from pernyataan p where p.versi_rencana_id = ? and p.jenis in ('standar', 'butir_standar') order by p.urutan, p.kode""")
            .param(versi)
            .query((rs, i) -> new PernyataanStandar(rs.getObject("id", UUID.class), rs.getString("kode"), rs.getString("teks"),
                rs.getString("jenis"), rs.getString("induk_kode"), rs.getString("kelompok"), rs.getString("audience"), rs.getString("behavior"),
                rs.getString("condition"), rs.getString("degree"), teks(rs.getArray("rujukan")), teks(rs.getArray("alasan"))))
            .list();
    }

    public String persetujuanYayasan(UUID versi) {
        return db.sql("select persetujuan_yayasan from versi_rencana where id = ?").param(versi).query(String.class).optional().orElse(null);
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Audits

    private static final String AUDIT = """
            select a.id, a.kode, a.tahun_akademik, a.tujuan, lower(a.tinjauan) as tinjauan_mulai, (upper(a.tinjauan) - 1) as tinjauan_sampai,
                   a.rencana_standar_id, r.kode as rencana_standar_kode, a.status, a.catatan_kembali,
                   (select o.nama from orang o where o.id = a.disetujui_oleh) as disetujui_oleh, a.disetujui_pada, a.keputusan_tim_id,
                   (select coalesce(k.nomor_teks, 'Draf') || ' tentang ' || k.tentang from keputusan k where k.id = a.keputusan_tim_id) as keputusan_tim,
                   a.arsip
            from audit_mutu a join rencana r on r.id = a.rencana_standar_id""";

    public Audit audit(UUID id) {
        return db.sql(AUDIT + " where a.id = ?").param(id).query(Audit.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("audit_tidak_ada", "Audit " + id + " tidak ada."));
    }

    public List<Audit> daftarAudit() {
        return db.sql(AUDIT + " order by a.tahun_akademik desc, a.kode").query(Audit.class).list();
    }

    /** Audit plans by academic year and state. */
    public Halaman<Audit> cariAudit(String tahun, String status, Integer hal) {
        StringBuilder sql = new StringBuilder(AUDIT + " where true");
        Map<String, Object> q = new LinkedHashMap<>();
        if (tahun != null) {
            sql.append(" and a.tahun_akademik = :tahun");
            q.put("tahun", tahun);
        }
        if (status != null) {
            sql.append(" and a.status = :status");
            q.put("status", status);
        }
        return Halaman.ambil(db, sql + " order by a.tahun_akademik desc, a.kode, a.id", q, Audit.class, hal);
    }

    public List<String> tahunAudit() {
        return db.sql("select distinct tahun_akademik from audit_mutu order by 1 desc").query(String.class).list();
    }

    private static final String AUDITI = """
            select x.id, x.audit_id, x.unit_id, (select nama from nama_unit_pada(x.unit_id, x.mulai)) as unit,
                   (select kode from nama_unit_pada(x.unit_id, x.mulai)) as unit_kode, x.mulai, x.selesai, x.standar, x.tempat, x.moda,
                   x.kegiatan_id, x.laporan_final_pada
            from auditi x""";

    private static Auditi auditi(ResultSet rs) throws SQLException {
        return new Auditi(rs.getObject("id", UUID.class), rs.getObject("audit_id", UUID.class), rs.getObject("unit_id", UUID.class),
            rs.getString("unit"), rs.getString("unit_kode"), rs.getObject("mulai", LocalDate.class), rs.getObject("selesai", LocalDate.class),
            teks(rs.getArray("standar")), rs.getString("tempat"), rs.getString("moda"), rs.getObject("kegiatan_id", UUID.class),
            rs.getObject("laporan_final_pada", LocalDate.class));
    }

    public Auditi auditi(UUID id) {
        return db.sql(AUDITI + " where x.id = ?").param(id).query((rs, i) -> auditi(rs)).optional()
            .orElseThrow(() -> new PerubahanDitolak("auditi_tidak_ada", "Unit yang diaudit " + id + " tidak ada."));
    }

    public List<Auditi> daftarAuditi(UUID audit) {
        return db.sql(AUDITI + " where x.audit_id = ? order by x.mulai, unit").param(audit).query((rs, i) -> auditi(rs)).list();
    }

    public List<Auditor> tim(UUID auditi) {
        return db.sql("""
                select t.orang_id, o.nama, t.peran from auditor_auditi t join orang o on o.id = t.orang_id
                where t.auditi_id = ? order by t.peran desc, o.nama""").param(auditi).query(Auditor.class).list();
    }

    public Butir butir(UUID id) {
        return db.sql("""
                select id, audit_id, kode, pernyataan_kode, pertanyaan, jenis_bukti, pencari, parameter::text as parameter, uraian_bukti
                from butir_periksa where id = ?""").param(id).query(Butir.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("butir_periksa_tidak_ada", "Butir " + id + " tidak ada."));
    }

    public List<Butir> daftarButir(UUID audit) {
        return db.sql("""
                select id, audit_id, kode, pernyataan_kode, pertanyaan, jenis_bukti, pencari, parameter::text as parameter, uraian_bukti
                from butir_periksa where audit_id = ? order by kode""").param(audit).query(Butir.class).list();
    }

    /** The items of an auditee's scope (its standards and their statements) with their answers. */
    public List<Jawaban> jawaban(UUID auditi) {
        Auditi x = auditi(auditi);
        Audit a = audit(x.auditId());
        String[] std = x.standar().toArray(String[]::new);
        return db.sql("""
                select b.id as butir_id, b.kode, b.pernyataan_kode, b.pertanyaan, b.jenis_bukti, b.uraian_bukti, j.terpenuhi, j.catatan,
                       j.bukti, j.berkas_sha256, j.berkas_nama, coalesce(j.diliput, false) as diliput, j.hasil,
                       (select nama from orang where id = j.dijawab_oleh) as dijawab_oleh,
                       (select nama from orang where id = j.dinilai_oleh) as dinilai_oleh
                from butir_periksa b left join jawaban_periksa j on j.butir_id = b.id and j.auditi_id = ?
                where b.audit_id = ? and b.pernyataan_kode in (
                        select p.kode from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id
                        where v.rencana_id = ? and (p.kode = any(?) or p.induk_kode = any(?)))
                order by b.kode""")
            .params(auditi, a.id(), a.rencanaStandarId(), std, std)
            .query((rs, i) -> new Jawaban(rs.getObject("butir_id", UUID.class), rs.getString("kode"), rs.getString("pernyataan_kode"),
                rs.getString("pertanyaan"), rs.getString("jenis_bukti"), rs.getString("uraian_bukti"),
                (Boolean) rs.getObject("terpenuhi"), rs.getString("catatan"), teks(rs.getArray("bukti")), rs.getString("berkas_sha256"),
                rs.getString("berkas_nama"), rs.getBoolean("diliput"), rs.getString("hasil"), rs.getString("dijawab_oleh"),
                rs.getString("dinilai_oleh")))
            .list();
    }

    // --- Findings

    private static final String TEMUAN = """
            select t.id, t.auditi_id, x.audit_id, a.kode as audit_kode, (select nama from nama_unit_pada(x.unit_id, x.mulai)) as unit,
                   t.kode, t.pernyataan_kode, t.kategori, t.kondisi, t.akar_penyebab, t.akibat, t.rekomendasi, t.bukti, t.status_konfirmasi,
                   t.alasan_sanggah, t.putusan_sanggah, t.tindak_lanjut_id, tl.uraian as tindak_lanjut, tl.status as status_tindak_lanjut,
                   tl.tenggat, x.laporan_final_pada
            from temuan_audit t join auditi x on x.id = t.auditi_id join audit_mutu a on a.id = x.audit_id
            left join tindak_lanjut tl on tl.id = t.tindak_lanjut_id
            """;

    private static Temuan temuan(ResultSet rs) throws SQLException {
        return new Temuan(rs.getObject("id", UUID.class), rs.getObject("auditi_id", UUID.class), rs.getObject("audit_id", UUID.class),
            rs.getString("audit_kode"), rs.getString("unit"), rs.getString("kode"), rs.getString("pernyataan_kode"), rs.getString("kategori"),
            rs.getString("kondisi"), rs.getString("akar_penyebab"), rs.getString("akibat"), rs.getString("rekomendasi"),
            teks(rs.getArray("bukti")), rs.getString("status_konfirmasi"), rs.getString("alasan_sanggah"), rs.getString("putusan_sanggah"),
            rs.getObject("tindak_lanjut_id", UUID.class), rs.getString("tindak_lanjut"), rs.getString("status_tindak_lanjut"),
            rs.getObject("tenggat", LocalDate.class), rs.getObject("laporan_final_pada", LocalDate.class));
    }

    public Temuan temuan(UUID id) {
        return db.sql(TEMUAN + " where t.id = ?").param(id).query((rs, i) -> temuan(rs)).optional()
            .orElseThrow(() -> new PerubahanDitolak("temuan_tidak_ada", "Temuan " + id + " tidak ada."));
    }

    public List<Temuan> temuanAuditi(UUID auditi) {
        return db.sql(TEMUAN + " where t.auditi_id = ? order by t.kode").param(auditi).query((rs, i) -> temuan(rs)).list();
    }

    public List<Temuan> temuanAudit(UUID audit) {
        return db.sql(TEMUAN + " where x.audit_id = ? order by t.kode").param(audit).query((rs, i) -> temuan(rs)).list();
    }

    /** Findings of final reports that the account reads (QC-71, UI-30); filtered by audit, unit, category. */
    public List<Temuan> daftarTemuan(UUID akun, UUID audit, UUID unit, String kategori) {
        return daftarTemuan(akun, audit, unit, kategori, null);
    }

    /** {@code rtl}: {@code belum_ada}, {@code belum_selesai}, or {@code selesai}; good practice has none of the three. */
    public List<Temuan> daftarTemuan(UUID akun, UUID audit, UUID unit, String kategori, String rtl) {
        StringBuilder sql = new StringBuilder(TEMUAN + " where x.laporan_final_pada is not null");
        Map<String, Object> q = new LinkedHashMap<>();
        if (!akses.semua(akun)) {
            sql.append("""
                \sand (x.unit_id = any(:unitSaya)
                      or exists (select 1 from auditor_auditi o join akun a2 on a2.orang_id = o.orang_id where o.auditi_id = x.id and a2.id = :akun)
                      or\s""").append(AksesMutu.PEMILIK).append(')');
            q.put("unitSaya", akses.unit(akun).toArray(UUID[]::new));
            q.put("akun", akun);
            q.put("t", hariIni());
        }
        if (audit != null) {
            sql.append(" and x.audit_id = :audit");
            q.put("audit", audit);
        }
        if (unit != null) {
            sql.append(" and x.unit_id = :unit");
            q.put("unit", unit);
        }
        if (kategori != null) {
            sql.append(" and t.kategori = :kategori");
            q.put("kategori", kategori);
        }
        if (rtl != null) {
            sql.append(switch (rtl) {
                case "belum_ada" -> " and t.kategori <> 'praktik_baik' and tl.id is null";
                case "belum_selesai" -> " and tl.status <> 'selesai'";
                case "selesai" -> " and tl.status = 'selesai'";
                default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "rtl " + rtl);
            });
        }
        sql.append(" order by t.kode");
        return db.sql(sql.toString()).params(q).query((rs, i) -> temuan(rs)).list();
    }

    /** Findings an RTM reviews (QC-50): reports final by the end of the period, reported in it or still open. */
    public List<Temuan> temuanUntukRtm(LocalDate mulai, LocalDate sampai) {
        return db.sql(TEMUAN + """
                 where x.laporan_final_pada <= ? and (x.laporan_final_pada >= ? or (t.kategori <> 'praktik_baik'
                       and (tl.status is null or tl.status <> 'selesai')))
                 order by t.kode""")
            .params(sampai, mulai).query((rs, i) -> temuan(rs)).list();
    }

    /** Nonconformities and observations of final reports with no RTL after the time allowed (QC-28). */
    public List<Temuan> tanpaRtl(LocalDate batasLaporan) {
        return db.sql(TEMUAN + """
                 where x.laporan_final_pada is not null and x.laporan_final_pada < ? and t.kategori <> 'praktik_baik'
                   and t.tindak_lanjut_id is null and not a.arsip order by t.kode""")
            .param(batasLaporan).query((rs, i) -> temuan(rs)).list();
    }

    /** The consolidated report (QC-30), computed from the auditee reports. */
    public Konsolidasi konsolidasi(UUID audit) {
        Audit a = audit(audit);
        List<Temuan> semua = temuanAudit(audit);
        Map<String, Integer> perKategori = new LinkedHashMap<>();
        Map<String, Map<String, Integer>> perUnit = new LinkedHashMap<>();
        Map<String, Map<String, Integer>> perStandar = new LinkedHashMap<>();
        for (Temuan t : semua) {
            perKategori.merge(t.kategori(), 1, Integer::sum);
            perUnit.computeIfAbsent(t.unit(), k -> new LinkedHashMap<>()).merge(t.kategori(), 1, Integer::sum);
            perStandar.computeIfAbsent(standarDari(a.rencanaStandarId(), t.pernyataanKode()), k -> new LinkedHashMap<>())
                .merge(t.kategori(), 1, Integer::sum);
        }
        Map<String, Integer> perHasil = new LinkedHashMap<>();
        db.sql("""
                select j.hasil, count(*) from jawaban_periksa j join auditi x on x.id = j.auditi_id
                where x.audit_id = ? and j.hasil is not null group by j.hasil order by j.hasil""").param(audit)
            .query((rs, i) -> perHasil.put(rs.getString(1), rs.getInt(2))).list();
        List<String> lingkup = db.sql("select distinct unnest(standar) from auditi where audit_id = ? order by 1").param(audit)
            .query(String.class).list();
        List<String> tanpaButir = new ArrayList<>();
        for (String s : lingkup) {
            boolean ada = db.sql("""
                    select exists (select 1 from butir_periksa b where b.audit_id = ?
                                   and (b.pernyataan_kode = ? or b.pernyataan_kode like ? || '.%'))""")
                .params(audit, s, s).query(Boolean.class).single();
            if (!ada) {
                tanpaButir.add(s);
            }
        }
        List<Temuan> ditindak = semua.stream().filter(t -> !t.kategori().equals("praktik_baik")).toList();
        return new Konsolidasi(perKategori, perUnit, perStandar, perHasil, tanpaButir,
            semua.stream().filter(t -> t.kategori().equals("praktik_baik")).toList(), ditindak.size(),
            (int) ditindak.stream().filter(t -> !t.terbuka()).count());
    }

    /** The consolidated report as the account may read it: its counts are open, the good practices told in words are not. */
    public Konsolidasi konsolidasiUntuk(UUID akun, UUID audit) {
        Konsolidasi k = konsolidasi(audit);
        return new Konsolidasi(k.perKategori(), k.perUnit(), k.perStandar(), k.perHasil(), k.standarTanpaButir(),
            k.praktikBaik().stream().filter(t -> akses.bolehAuditi(akun, t.auditiId())).toList(), k.temuan(), k.ditutup());
    }

    private String standarDari(UUID rencana, String kode) {
        return db.sql("""
                select coalesce(p.induk_kode, p.kode) from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id
                where v.rencana_id = ? and p.kode = ? limit 1""").params(rencana, kode).query(String.class).optional().orElse(kode);
    }

    // --- Monitoring (QC-10)

    /** A row of the monitoring report: Module 8's attainment for an indicator of a standards book, with the judgment of QC-10. */
    public record BarisMonev(String indikatorKode, String indikatorNama, String rencanaKode, UUID unitId, String unit, String periode,
                             java.math.BigDecimal target, Integer targetPeringkat, java.math.BigDecimal nilai, Integer peringkat,
                             String hasil, boolean menyimpang, String alasanMenyimpang, String analisis, UUID tindakLanjutId,
                             String statusTindakLanjut) {

        /** Below target, or judged not carried out as prescribed: needs an analysis and a follow-up. */
        public boolean perluTindakan() {
            return "belum_mencapai".equals(hasil) || menyimpang;
        }
    }

    public List<BarisMonev> monev(String periode) {
        LocalDate t = hariIni();
        List<String> buku = db.sql("select kode from rencana where jenis = 'standar'").query(String.class).list();
        List<BarisMonev> hasil = new ArrayList<>();
        for (KueriStrategi.BarisCapaian b : strategi.laporan(periode, t)) {
            if (!buku.contains(b.rencanaKode())) {
                continue;
            }
            var p = db.sql("""
                    select m.menyimpang, m.alasan_menyimpang, m.analisis, m.tindak_lanjut_id, tl.status
                    from penilaian_monev m left join tindak_lanjut tl on tl.id = m.tindak_lanjut_id
                    where m.indikator_kode = ? and m.unit_id = ? and m.periode = ?""")
                .params(b.indikatorKode(), b.unitId(), b.periode())
                .query((rs, i) -> new Object[] {rs.getBoolean(1), rs.getString(2), rs.getString(3), rs.getObject(4, UUID.class),
                    rs.getString(5)})
                .optional();
            java.math.BigDecimal nilai = b.nilai() == null ? null : b.nilai().nilai();
            Integer peringkat = b.nilai() == null ? null : b.nilai().peringkat();
            hasil.add(new BarisMonev(b.indikatorKode(), b.indikatorNama(), b.rencanaKode(), b.unitId(), b.unit(), b.periode(), b.target(),
                b.targetPeringkat(), nilai, peringkat, hasilMonev(b, nilai, peringkat),
                p.map(x -> (Boolean) x[0]).orElse(false), p.map(x -> (String) x[1]).orElse(null), p.map(x -> (String) x[2]).orElse(null),
                p.map(x -> (UUID) x[3]).orElse(null), p.map(x -> (String) x[4]).orElse(null)));
        }
        return hasil;
    }

    /** The rows with the judgement, analysis, and follow-up of units the account does not read left out (UI-30); figures stay. */
    public List<BarisMonev> monevUntuk(UUID akun, String periode) {
        List<BarisMonev> semua = monev(periode);
        if (akses.semua(akun)) {
            return semua;
        }
        List<UUID> unit = akses.unit(akun);
        return semua.stream().map(b -> unit.contains(b.unitId()) ? b : new BarisMonev(b.indikatorKode(), b.indikatorNama(), b.rencanaKode(),
            b.unitId(), b.unit(), b.periode(), b.target(), b.targetPeringkat(), b.nilai(), b.peringkat(), b.hasil(), false, null, null, null,
            null)).toList();
    }

    /** melampaui / mencapai / belum_mencapai from target and realization (QC-10); null while nothing is realized. */
    private static String hasilMonev(KueriStrategi.BarisCapaian b, java.math.BigDecimal nilai, Integer peringkat) {
        if (b.tercapai() == null) {
            return null;
        }
        if (!b.tercapai()) {
            return "belum_mencapai";
        }
        boolean sama = (nilai != null && b.target() != null && nilai.compareTo(b.target()) == 0)
            || (peringkat != null && peringkat.equals(b.targetPeringkat()));
        return sama ? "mencapai" : "melampaui";
    }

    // --- Standards

    /** A standard or statement code in any version of the book that is not cancelled. */
    public boolean adaPernyataanStandar(UUID rencana, String kode) {
        return db.sql("""
                select exists (select 1 from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id
                               where v.rencana_id = ? and v.status <> 'batal' and p.kode = ? and p.jenis in ('standar', 'butir_standar'))""")
            .params(rencana, kode).query(Boolean.class).single();
    }

    /** A standard or a statement to choose from, worded as in the newest version that has it. */
    public record PilihanPernyataan(String kode, String jenis, String indukKode, String teks) {
    }

    public List<PilihanPernyataan> pernyataanBuku(UUID rencana) {
        return db.sql("""
                select kode, jenis, induk_kode, teks from (
                    select distinct on (p.kode) p.kode, p.jenis, p.induk_kode, p.teks, p.urutan
                    from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id
                    where v.rencana_id = ? and v.status <> 'batal' and p.jenis in ('standar', 'butir_standar')
                    order by p.kode, v.nomor desc) x
                order by x.urutan, x.kode""").param(rencana).query(PilihanPernyataan.class).list();
    }

    /** A controlled document with a revision, or a topic of reference data, for the parameter of an evidence search. */
    public record PilihanNama(String kode, String nama) {
    }

    public List<PilihanNama> dokumenTerkendali() {
        return db.sql("""
                select d.jenis || '-' || d.klas || '-' || lpad(d.nn::text, 2, '0') as kode, d.judul as nama from dokumen_terkendali d
                where exists (select 1 from revisi_dokumen r where r.dokumen_id = d.id) order by 1""").query(PilihanNama.class).list();
    }

    public List<String> topikRujukan() {
        return db.sql("select nama from topik_rujukan group by nama order by nama").query(String.class).list();
    }

    // --- People and rights

    public boolean pengelola(UUID akun) {
        return hak.boleh(akun, Izin.KELOLA_MUTU);
    }

    public boolean kepala(UUID akun, UUID unit) {
        return strategi.kepala(akun, unit);
    }

    public List<UUID> pelaksanaKetua(LocalDate t) {
        return pelaksanaKepala(strategi.lembaga(t), t);
    }

    public List<UUID> pelaksanaKepala(UUID unit, LocalDate t) {
        return db.sql("select orang_id from pelaksana_jabatan(kepala_unit_pada(?, ?), ?)").params(unit, t, t).query(UUID.class).list();
    }

    public List<UUID> pembawaMutu(LocalDate t) {
        return db.sql("select orang_id from pembawa_fungsi('penjaminan_mutu', ?, ?)").params(strategi.lembaga(t), t).query(UUID.class).list();
    }

    public boolean pembawaMutuOrang(UUID orang, LocalDate t) {
        return pembawaMutu(t).contains(orang);
    }

    public String namaOrang(UUID orang) {
        return db.sql("select nama from orang where id = ?").param(orang).query(String.class).single();
    }

    static List<String> teks(Array a) throws SQLException {
        return a == null ? List.of() : Arrays.asList((String[]) a.getArray());
    }
}
