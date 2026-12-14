package id.ac.tazkia.tatakelola.strategi;

import id.ac.tazkia.tatakelola.bersama.CatatanTidakAda;
import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Reading plans, links, indicators, findings, and attainment (STR-13, STR-50 to STR-52; design
 * sections 1 to 4). Findings of the second tier are computed on reading, never stored.
 */
@Service
public class KueriStrategi {

    public record Rencana(UUID id, String jenis, UUID unitId, String unit, String kode, String judul, LocalDate mulai,
                          LocalDate sampai, UUID versiBerlakuId, UUID versiDrafId) {
    }

    public record Versi(UUID id, UUID rencanaId, String rencanaKode, String jenis, UUID unitId, String unit, String judul,
                        int nomor, String status, LocalDate berlakuMulai, LocalDate berlakuSampai, UUID keputusanId,
                        String keputusan, String disetujuiOleh, LocalDate disetujuiPada, String catatanKembali, boolean arsip,
                        LocalDate periodeMulai, LocalDate periodeSampai) {

        public boolean draf() {
            return status.equals("draf");
        }
    }

    public record Pernyataan(UUID id, UUID versiId, String jenis, String kode, String teks, int urutan, UUID jabatanId,
                             String jabatan, LocalDate mulai, LocalDate selesai) {
    }

    public record Turunan(UUID id, UUID pernyataanId, String bawahKode, UUID atasRencanaId, String atasRencanaKode,
                          String atasKode, String atasTeks, UUID versiDikonfirmasiId, String kontribusi, boolean basi,
                          boolean dalamRencana) {
    }

    public record Indikator(UUID id, String kode, String nama, String definisi, String satuan, String skalaKode, String arah,
                            String metode, String pengukur, String parameter, String sumberLuar, String rujukanLuar,
                            String jenisPeriode, UUID jabatanId, String fungsi, String penanggung, String agregasi,
                            String bobotIndikator, boolean arsip, LocalDate mulai, LocalDate sampai) {
    }

    public record IndikatorRencana(UUID pernyataanId, String pernyataanKode, String indikatorKode, String indikatorNama,
                                   String klasifikasi) {
    }

    public record Target(UUID id, UUID versiId, String rencanaKode, String indikatorKode, UUID unitId, String unit,
                         String periode, BigDecimal nilai, Integer nilaiPeringkat) {
    }

    /**
     * A realization: {@code asal} lapor, baseline, hitung (live), hitung_beku (closed period), or
     * agregasi; the references counted; units whose value is missing for an aggregate; a note when there is none.
     */
    public record Nilai(BigDecimal nilai, Integer peringkat, String asal, List<String> rujukan, List<String> kurang,
                        String catatan, UUID capaianId) {

        public boolean ada() {
            return nilai != null || peringkat != null;
        }
    }

    public record Capaian(UUID id, String indikatorKode, UUID unitId, String unit, String periode, BigDecimal nilai,
                          Integer nilaiPeringkat, String asal, List<String> bukti, String berkasNama, String berkasSha256,
                          UUID menggantikanId, String alasan, boolean berlaku) {
    }

    /**
     * A finding of the second tier; {@code menghalangi} findings block adoption (STR-14).
     * {@code periode} is null for one that is not about a year or semester.
     */
    public record Temuan(String jenis, String rujukan, String pesan, boolean menghalangi, String periode) {

        Temuan(String jenis, String rujukan, String pesan, boolean menghalangi) {
            this(jenis, rujukan, pesan, menghalangi, null);
        }
    }

    /**
     * The findings of a version as a table: a row for each statement or indicator with a gap, a column
     * for each kind found, and in the cell the periods it holds for ("" when it is not about a period).
     */
    public record Matriks(List<String> jenis, List<BarisMatriks> baris) {
    }

    public record BarisMatriks(String kode, String teks, String halaman, Map<String, String> sel) {
    }

    /** One finding with the statement or indicator it is about. */
    public record RincianTemuan(String jenis, String kode, String teks, String halaman, String pesan) {
    }

    /** How many findings of each kind a version has; the overview of all plans. */
    public record RingkasanTemuan(Versi versi, Map<String, Long> jumlah, long menghalangi) {
    }

    /**
     * A suspected finding. A dismissal holds until a text it names changes ({@code status} then reads
     * {@code terbuka}); an accepted one stays accepted, with {@code teksBerubah} showing the fix.
     */
    public record Dugaan(UUID id, String jenis, List<String> subjek, String alasan, String sumber, String status,
                         String statusTersimpan, boolean teksBerubah, String diputuskanOleh, LocalDate diputuskanPada,
                         String catatanPutusan) {

        public boolean terbuka() {
            return status.equals("terbuka");
        }
    }

    public record Simpul(int kedalaman, UUID pernyataanId, String jenis, String kode, String teks, String rencanaKode,
                         String status, String kontribusi, List<BarisCapaian> indikator, List<KegiatanRingkas> kegiatan) {
    }

    public record KegiatanRingkas(UUID id, String judul, LocalDate mulai, String kelengkapan) {
    }

    public record Jejak(Pernyataan pernyataan, String rencanaKode, Simpul diri, List<Simpul> atas, List<Simpul> bawah) {
    }

    public record BarisCapaian(String indikatorKode, String indikatorNama, String klasifikasi, String rencanaKode, UUID unitId,
                               String unit, String periode, BigDecimal target, Integer targetPeringkat, Nilai nilai,
                               Boolean tercapai, String metode, String skalaKode) {
    }

    public record Kutipan(UUID id, UUID rencanaId, String kode, String dokumen) {
    }

    private static final Map<String, Integer> PERINGKAT_RENCANA = Map.of("vmts", 0, "rip", 1, "renstra", 2, "standar", 2, "renop", 3);
    private static final Set<String> TANPA_INDUK_BEBAS = Set.of("nilai", "fase", "standar");

    private final JdbcClient db;
    private final HakAkses hak;
    private final Clock jam;
    private final Map<String, Pengukur> pengukur;
    private final ObjectMapper json;

    KueriStrategi(JdbcClient db, Clock jam, List<Pengukur> pengukur, ObjectMapper json, HakAkses hak) {
        this.hak = hak;
        this.db = db;
        this.jam = jam;
        this.pengukur = pengukur.stream().collect(Collectors.toMap(Pengukur::kode, Function.identity()));
        this.json = json;
    }

    LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    Map<String, Pengukur> pengukur() {
        return pengukur;
    }

    // --- Plans and versions

    private static final String RENCANA = """
            select r.id, r.jenis, r.unit_id, (select nama from nama_unit_pada(r.unit_id, :t)) as unit, r.kode, r.judul,
                   lower(r.periode) as mulai, (upper(r.periode) - 1) as sampai,
                   (select v.id from versi_rencana v where v.rencana_id = r.id and v.berlaku @> :t::date) as versi_berlaku_id,
                   (select v.id from versi_rencana v where v.rencana_id = r.id and v.status in ('draf', 'diajukan')) as versi_draf_id
            from rencana r""";

    public List<Rencana> rencana() {
        return db.sql(RENCANA + " order by array_position(array['vmts','rip','renstra','renop']::varchar[], r.jenis), r.kode")
            .param("t", hariIni()).query(Rencana.class).list();
    }

    public Rencana rencana(UUID id) {
        return db.sql(RENCANA + " where r.id = :id").param("t", hariIni()).param("id", id).query(Rencana.class).optional()
            .orElseThrow(() -> new CatatanTidakAda("rencana tidak ada: " + id));
    }

    public Optional<Rencana> rencanaKode(String kode) {
        return db.sql(RENCANA + " where r.kode = :kode").param("t", hariIni()).param("kode", kode).query(Rencana.class).optional();
    }

    private static final String VERSI = """
            select v.id, v.rencana_id, r.kode as rencana_kode, r.jenis, r.unit_id,
                   (select nama from nama_unit_pada(r.unit_id, :t)) as unit, r.judul, v.nomor, v.status,
                   lower(v.berlaku) as berlaku_mulai, (upper(v.berlaku) - 1) as berlaku_sampai, v.keputusan_id,
                   (select coalesce(k.nomor_teks, 'Draf') || ' tentang ' || k.tentang from keputusan k where k.id = v.keputusan_id) as keputusan,
                   (select o.nama from orang o where o.id = v.disetujui_oleh) as disetujui_oleh, v.disetujui_pada,
                   v.catatan_kembali, v.arsip, lower(r.periode) as periode_mulai, (upper(r.periode) - 1) as periode_sampai
            from versi_rencana v join rencana r on r.id = v.rencana_id""";

    public Versi versi(UUID id) {
        return db.sql(VERSI + " where v.id = :id").param("t", hariIni()).param("id", id).query(Versi.class).optional()
            .orElseThrow(() -> new CatatanTidakAda("versi rencana tidak ada: " + id));
    }

    public List<Versi> versiRencana(UUID rencana) {
        return db.sql(VERSI + " where v.rencana_id = :r order by v.nomor").param("t", hariIni()).param("r", rencana)
            .query(Versi.class).list();
    }

    public List<Versi> versiKeputusan(UUID keputusan) {
        return db.sql(VERSI + " where v.keputusan_id = :k").param("t", hariIni()).param("k", keputusan).query(Versi.class).list();
    }

    public Optional<UUID> versiBerlaku(UUID rencana, LocalDate t) {
        return db.sql("select id from versi_rencana where rencana_id = ? and berlaku @> ?::date").params(rencana, t)
            .query(UUID.class).optional();
    }

    // --- Statements and links

    public List<Pernyataan> pernyataan(UUID versi) {
        return db.sql("""
                select p.id, p.versi_rencana_id as versi_id, p.jenis, p.kode, p.teks, p.urutan, p.jabatan_id,
                       (select nama from nama_jabatan_pada(p.jabatan_id, :t)) as jabatan, p.mulai, p.selesai
                from pernyataan p where p.versi_rencana_id = :v order by p.urutan, p.kode""")
            .param("t", hariIni()).param("v", versi).query(Pernyataan.class).list();
    }

    public Pernyataan satuPernyataan(UUID id) {
        return db.sql("""
                select p.id, p.versi_rencana_id as versi_id, p.jenis, p.kode, p.teks, p.urutan, p.jabatan_id,
                       (select nama from nama_jabatan_pada(p.jabatan_id, :t)) as jabatan, p.mulai, p.selesai
                from pernyataan p where p.id = :id""")
            .param("t", hariIni()).param("id", id).query(Pernyataan.class).optional()
            .orElseThrow(() -> new CatatanTidakAda("pernyataan tidak ada: " + id));
    }

    private static final String TURUNAN = """
            select t.id, t.pernyataan_id, p.kode as bawah_kode, t.atas_rencana_id, ra.kode as atas_rencana_kode, t.atas_kode,
                   (select x.teks from pernyataan x where x.versi_rencana_id = t.versi_dikonfirmasi_id and x.kode = t.atas_kode) as atas_teks,
                   t.versi_dikonfirmasi_id, t.kontribusi,
                   case when t.atas_rencana_id = v.rencana_id then false
                        else coalesce((select b.teks is distinct from
                                              (select x.teks from pernyataan x
                                               where x.versi_rencana_id = t.versi_dikonfirmasi_id and x.kode = t.atas_kode)
                                       from versi_rencana vb
                                       left join pernyataan b on b.versi_rencana_id = vb.id and b.kode = t.atas_kode
                                       where vb.rencana_id = t.atas_rencana_id and vb.berlaku @> :t::date), false) end as basi,
                   t.atas_rencana_id = v.rencana_id as dalam_rencana
            from turunan t
            join pernyataan p on p.id = t.pernyataan_id
            join versi_rencana v on v.id = p.versi_rencana_id
            join rencana ra on ra.id = t.atas_rencana_id
            where not exists (select 1 from turunan n where n.menggantikan_id = t.id)""";

    /** The current links of a version's statements (a re-confirmed link replaces the one it re-confirms). */
    public List<Turunan> turunan(UUID versi) {
        return db.sql(TURUNAN + " and p.versi_rencana_id = :v order by p.urutan, p.kode, ra.kode, t.atas_kode")
            .param("t", hariIni()).param("v", versi).query(Turunan.class).list();
    }

    public List<Turunan> turunanPernyataan(UUID pernyataan) {
        return db.sql(TURUNAN + " and t.pernyataan_id = :p order by ra.kode, t.atas_kode")
            .param("t", hariIni()).param("p", pernyataan).query(Turunan.class).list();
    }

    public Turunan satuTurunan(UUID id) {
        return db.sql(TURUNAN.replace("where not exists (select 1 from turunan n where n.menggantikan_id = t.id)", "where t.id = :id"))
            .param("t", hariIni()).param("id", id).query(Turunan.class).optional()
            .orElseThrow(() -> new CatatanTidakAda("turunan tidak ada: " + id));
    }

    /** The version a link to a plan names: the plan's own draft for a link inside it, else its version in force, else its open draft. */
    Optional<UUID> versiAcuan(UUID rencana) {
        return db.sql("""
                select id from versi_rencana where rencana_id = ? and (berlaku @> ?::date or status in ('draf', 'diajukan'))
                order by (status in ('draf', 'diajukan')) limit 1""").params(rencana, hariIni()).query(UUID.class).optional();
    }

    // --- Indicators, targets, realization

    private static final String INDIKATOR = """
            select i.id, i.kode, i.nama, i.definisi, i.satuan, i.skala_kode, i.arah, i.metode, i.pengukur, i.parameter::text as parameter,
                   i.sumber_luar, i.rujukan_luar, i.jenis_periode, i.jabatan_id, i.fungsi,
                   coalesce((select nama from nama_jabatan_pada(i.jabatan_id, :t)), (select f.nama from fungsi f where f.kode = i.fungsi)) as penanggung,
                   i.agregasi, i.bobot_indikator, i.arsip, lower(i.berlaku) as mulai, (upper(i.berlaku) - 1) as sampai
            from indikator i""";

    public List<Indikator> indikator(LocalDate t) {
        return db.sql(INDIKATOR + " where i.berlaku @> :t::date order by i.kode").param("t", t).query(Indikator.class).list();
    }

    /** The indicators in force on {@code t}: {@code teks} in the code, name or person in charge; {@code metode} "tanpa" for none. */
    public Halaman<Indikator> cariIndikator(LocalDate t, String teks, String metode, Integer hal) {
        Map<String, Object> p = new java.util.HashMap<>();
        p.put("t", t);
        StringBuilder q = new StringBuilder("select * from (" + INDIKATOR + " where i.berlaku @> :t::date) x where true");
        if (teks != null && !teks.isBlank()) {
            q.append(" and x.kode || ' ' || x.nama || ' ' || coalesce(x.penanggung, '') ilike '%' || :teks || '%'");
            p.put("teks", teks.strip());
        }
        if ("tanpa".equals(metode)) {
            q.append(" and x.metode is null");
        } else if (metode != null && !metode.isBlank()) {
            q.append(" and x.metode = :metode");
            p.put("metode", metode);
        }
        return Halaman.ambil(db, q + " order by x.kode", p, Indikator.class, hal);
    }

    public Optional<Indikator> indikatorKode(String kode, LocalDate t) {
        return db.sql(INDIKATOR + " where i.kode = :k and i.berlaku @> :t::date").param("t", t).param("k", kode)
            .query(Indikator.class).optional();
    }

    public Indikator indikatorId(UUID id) {
        return db.sql(INDIKATOR + " where i.id = :id").param("t", hariIni()).param("id", id).query(Indikator.class).optional()
            .orElseThrow(() -> new CatatanTidakAda("indikator tidak ada: " + id));
    }

    public List<Indikator> riwayatIndikator(String kode) {
        return db.sql(INDIKATOR + " where i.kode = :k order by lower(i.berlaku)").param("t", hariIni()).param("k", kode)
            .query(Indikator.class).list();
    }

    /** The definition used for a period: in force on its end, else today, else the latest. */
    Indikator definisi(String kode, LocalDate akhir) {
        return indikatorKode(kode, akhir).or(() -> indikatorKode(kode, hariIni()))
            .or(() -> riwayatIndikator(kode).stream().reduce((a, b) -> b))
            .orElseThrow(() -> new PerubahanDitolak("indikator_tidak_ada", "Indikator " + kode + " tidak ada."));
    }

    public List<IndikatorRencana> indikatorRencana(UUID versi) {
        return db.sql("""
                select ir.pernyataan_id, p.kode as pernyataan_kode, ir.indikator_kode,
                       (select i.nama from indikator i where i.kode = ir.indikator_kode order by lower(i.berlaku) desc limit 1) as indikator_nama,
                       ir.klasifikasi
                from indikator_rencana ir join pernyataan p on p.id = ir.pernyataan_id
                where ir.versi_rencana_id = ? order by p.urutan, p.kode, ir.indikator_kode""").param(versi)
            .query(IndikatorRencana.class).list();
    }

    private static final String TARGET = """
            select t.id, t.versi_rencana_id as versi_id, r.kode as rencana_kode, t.indikator_kode, t.unit_id,
                   (select nama from nama_unit_pada(t.unit_id, :t)) as unit, t.periode, t.nilai, t.nilai_peringkat
            from target_indikator t join versi_rencana v on v.id = t.versi_rencana_id join rencana r on r.id = v.rencana_id
            """;

    public List<Target> target(UUID versi) {
        return db.sql(TARGET + " where t.versi_rencana_id = :v order by t.indikator_kode, t.periode, unit")
            .param("t", hariIni()).param("v", versi).query(Target.class).list();
    }

    /** Targets of an indicator in versions in force or open drafts. */
    public List<Target> targetIndikator(String kode) {
        return db.sql(TARGET + """
                 where t.indikator_kode = :k and (v.berlaku @> :t::date or v.status in ('draf', 'diajukan'))
                order by t.periode, unit, r.kode""").param("t", hariIni()).param("k", kode).query(Target.class).list();
    }

    public List<Capaian> capaian(String kode) {
        return db.sql("""
                select c.id, c.indikator_kode, c.unit_id, (select nama from nama_unit_pada(c.unit_id, :t)) as unit, c.periode,
                       c.nilai, c.nilai_peringkat, c.asal, c.bukti, c.berkas_nama, c.berkas_sha256, c.menggantikan_id, c.alasan,
                       not exists (select 1 from capaian_indikator n where n.menggantikan_id = c.id) as berlaku
                from capaian_indikator c where c.indikator_kode = :k order by c.periode, unit, c.dibuat_pada""")
            .param("t", hariIni()).param("k", kode)
            .query((rs, i) -> new Capaian(rs.getObject("id", UUID.class), rs.getString("indikator_kode"),
                rs.getObject("unit_id", UUID.class), rs.getString("unit"), rs.getString("periode"), rs.getBigDecimal("nilai"),
                (Integer) rs.getObject("nilai_peringkat"), rs.getString("asal"),
                List.of((String[]) rs.getArray("bukti").getArray()), rs.getString("berkas_nama"),
                rs.getString("berkas_sha256"), rs.getObject("menggantikan_id", UUID.class), rs.getString("alasan"),
                rs.getBoolean("berlaku")))
            .list();
    }

    public Capaian capaianSatu(UUID id) {
        String kode = db.sql("select indikator_kode from capaian_indikator where id = ?").param(id).query(String.class).optional()
            .orElseThrow(() -> new CatatanTidakAda("capaian tidak ada: " + id));
        return capaian(kode).stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }

    public boolean periodeTertutup(String kode, String periode) {
        return db.sql("select exists (select 1 from periode_tertutup where indikator_kode = ? and periode = ?)")
            .params(kode, periode).query(Boolean.class).single();
    }

    public List<String> periodeTertutup(String kode) {
        return db.sql("select periode from periode_tertutup where indikator_kode = ? order by periode").param(kode)
            .query(String.class).list();
    }

    public PeriodeIndikator periode(String kode, String periode) {
        Indikator i = riwayatIndikator(kode).stream().reduce((a, b) -> b)
            .orElseThrow(() -> new PerubahanDitolak("indikator_tidak_ada", "Indikator " + kode + " tidak ada."));
        return PeriodeIndikator.dari(db, i.jenisPeriode(), periode);
    }

    /** The realization of an indicator for a unit and period (STR-21 to STR-24; A4). */
    public Nilai nilai(String kode, UUID unit, String periode) {
        return nilai(kode, unit, periode, new HashSet<>());
    }

    private Nilai nilai(String kode, UUID unit, String periode, Set<String> dilalui) {
        if (!dilalui.add(kode + "|" + unit + "|" + periode)) {
            throw new IllegalStateException("agregasi berputar: " + kode);
        }
        PeriodeIndikator p = periode(kode, periode);
        Indikator ind = definisi(kode, p.akhir());
        Optional<Nilai> tersimpan = db.sql("""
                select c.id, c.nilai, c.nilai_peringkat, c.asal, c.bukti from capaian_indikator c
                where c.indikator_kode = ? and c.unit_id = ? and c.periode = ?
                  and not exists (select 1 from capaian_indikator n where n.menggantikan_id = c.id)
                order by c.dibuat_pada desc limit 1""").params(kode, unit, periode)
            .query((rs, i) -> new Nilai(rs.getBigDecimal("nilai"), (Integer) rs.getObject("nilai_peringkat"), rs.getString("asal"),
                List.of((String[]) rs.getArray("bukti").getArray()), List.of(), null, rs.getObject("id", UUID.class)))
            .optional();
        if (tersimpan.isPresent()) {
            return tersimpan.get();
        }
        if (periodeTertutup(kode, periode)) {
            return new Nilai(null, null, "hitung_beku", List.of(), List.of(), "Periode ditutup tanpa nilai untuk unit ini.", null);
        }
        if ("hitung".equals(ind.metode())) {
            Pengukur u = pengukur.get(ind.pengukur());
            if (u == null) {
                throw new IllegalStateException("pengukur tidak dikenal: " + ind.pengukur());
            }
            if (u.berlakuUntuk(unit, p.akhir())) {
                Pengukur.Hasil h = u.hitung(parameter(ind), unit, p.mulai(), p.akhir(), hariIni());
                return new Nilai(h.nilai(), h.peringkat(), "hitung", h.rujukan(), List.of(), h.catatan(), null);
            }
        }
        if (ind.agregasi().equals("tidak_ada")) {
            return new Nilai(null, null, null, List.of(), List.of(), "Belum ada capaian.", null);
        }
        List<UUID> anak = anakTerlibat(ind, unit, periode, p.akhir());
        if (anak.isEmpty()) {
            return new Nilai(null, null, null, List.of(), List.of(), "Belum ada capaian dan tidak ada unit di bawahnya yang terlibat.", null);
        }
        List<String> kurang = new ArrayList<>();
        List<String> rujukan = new ArrayList<>();
        Map<UUID, Nilai> nilaiAnak = new LinkedHashMap<>();
        for (UUID a : anak) {
            Nilai n = nilai(kode, a, periode, dilalui);
            if (!n.ada()) {
                kurang.add(namaUnit(a, p.akhir()));
            } else {
                nilaiAnak.put(a, n);
                rujukan.addAll(n.rujukan());
            }
        }
        if (!kurang.isEmpty()) {
            return new Nilai(null, null, "agregasi", List.of(), kurang, "Capaian unit di bawahnya belum lengkap.", null);
        }
        return switch (ind.agregasi()) {
            case "jumlah" -> new Nilai(nilaiAnak.values().stream().map(Nilai::nilai).reduce(BigDecimal.ZERO, BigDecimal::add),
                null, "agregasi", rujukan, List.of(), null, null);
            case "minimum" -> ind.satuan().equals("peringkat")
                ? new Nilai(null, nilaiAnak.values().stream().map(Nilai::peringkat).min(Integer::compare).orElseThrow(), "agregasi",
                    rujukan, List.of(), null, null)
                : new Nilai(nilaiAnak.values().stream().map(Nilai::nilai).min(BigDecimal::compareTo).orElseThrow(), null,
                    "agregasi", rujukan, List.of(), null, null);
            case "rata_tertimbang" -> {
                BigDecimal jumlah = BigDecimal.ZERO;
                BigDecimal bobot = BigDecimal.ZERO;
                for (Map.Entry<UUID, Nilai> e : nilaiAnak.entrySet()) {
                    Nilai w = nilai(ind.bobotIndikator(), e.getKey(), periode, new HashSet<>());
                    if (!w.ada()) {
                        kurang.add(namaUnit(e.getKey(), p.akhir()) + " (bobot " + ind.bobotIndikator() + ")");
                        continue;
                    }
                    jumlah = jumlah.add(e.getValue().nilai().multiply(w.nilai()));
                    bobot = bobot.add(w.nilai());
                }
                if (!kurang.isEmpty() || bobot.signum() == 0) {
                    yield new Nilai(null, null, "agregasi", List.of(), kurang, "Bobot unit di bawahnya belum lengkap.", null);
                }
                yield new Nilai(jumlah.divide(bobot, 1, RoundingMode.HALF_UP), null, "agregasi", rujukan, List.of(), null, null);
            }
            default -> throw new IllegalStateException("agregasi tidak dikenal: " + ind.agregasi());
        };
    }

    /**
     * Child units that take part in a parent's aggregate: those with a target for the period, a stored
     * realization, or for which the indicator's measure computes a value.
     */
    private List<UUID> anakTerlibat(Indikator ind, UUID unit, String periode, LocalDate akhir) {
        List<UUID> anak = db.sql("select unit_id from unit_induk where induk_id = ? and berlaku @> ?::date order by unit_id")
            .params(unit, akhir).query(UUID.class).list();
        List<UUID> hasil = new ArrayList<>();
        Pengukur u = "hitung".equals(ind.metode()) ? pengukur.get(ind.pengukur()) : null;
        for (UUID a : anak) {
            boolean ada = db.sql("""
                    select exists (select 1 from target_indikator t join versi_rencana v on v.id = t.versi_rencana_id
                                   where t.indikator_kode = :k and t.unit_id = :u and t.periode = :p and v.status <> 'batal')
                        or exists (select 1 from capaian_indikator c where c.indikator_kode = :k and c.unit_id = :u and c.periode = :p)""")
                .param("k", ind.kode()).param("u", a).param("p", periode).query(Boolean.class).single();
            if (ada || (u != null && u.berlakuUntuk(a, akhir))) {
                hasil.add(a);
            }
        }
        return hasil;
    }

    private JsonNode parameter(Indikator i) {
        return i.parameter() == null ? null : json.readTree(i.parameter());
    }

    String namaUnit(UUID unit, LocalDate t) {
        return db.sql("select nama from nama_unit_pada(?, ?)").params(unit, t).query(String.class).optional()
            .orElseGet(() -> db.sql("select nama from unit_nama where unit_id = ? order by lower(berlaku) desc limit 1").param(unit)
                .query(String.class).single());
    }

    /** Whether a realization meets its target, by the indicator's direction; null when either is missing. */
    static Boolean tercapai(String arah, BigDecimal target, Integer targetPeringkat, Nilai n) {
        if (n == null || !n.ada() || (target == null && targetPeringkat == null)) {
            return null;
        }
        int c = target != null ? n.nilai().compareTo(target) : Integer.compare(n.peringkat(), targetPeringkat);
        return arah.equals("naik") ? c >= 0 : c <= 0;
    }

    // --- Attainment report (STR-52)

    /** Every target of the plans in force on {@code t} for periods starting with {@code periode}, with its realization. */
    public List<BarisCapaian> laporan(String periode, LocalDate t) {
        List<Target> semua = db.sql(TARGET + """
                 where v.berlaku @> :t::date and t.periode like :p
                order by t.indikator_kode, t.periode, r.kode, unit""").param("t", t).param("p", periode + "%")
            .query(Target.class).list();
        List<BarisCapaian> hasil = new ArrayList<>();
        for (Target x : semua) {
            hasil.add(baris(x, null));
        }
        return hasil;
    }

    BarisCapaian baris(Target x, String klasifikasi) {
        Indikator ind = riwayatIndikator(x.indikatorKode()).stream().reduce((a, b) -> b).orElse(null);
        if (ind == null) {
            return new BarisCapaian(x.indikatorKode(), "(indikator tidak ada)", klasifikasi, x.rencanaKode(), x.unitId(), x.unit(),
                x.periode(), x.nilai(), x.nilaiPeringkat(), null, null, null, null);
        }
        Nilai n;
        try {
            n = nilai(x.indikatorKode(), x.unitId(), x.periode());
        } catch (PerubahanDitolak e) {
            n = new Nilai(null, null, null, List.of(), List.of(), e.getMessage(), null);
        }
        return new BarisCapaian(x.indikatorKode(), ind.nama(), klasifikasi, x.rencanaKode(), x.unitId(), x.unit(), x.periode(),
            x.nilai(), x.nilaiPeringkat(), n, tercapai(ind.arah(), x.nilai(), x.nilaiPeringkat(), n), ind.metode(), ind.skalaKode());
    }

    /** The name of a rank on a scale, for pages; a rank the scale does not have is an error. */
    public String namaPeringkat(String skala, Integer peringkat) {
        String nama = skala(skala).get(peringkat);
        if (nama == null) {
            throw new IllegalStateException("peringkat " + peringkat + " tidak ada pada skala " + skala);
        }
        return nama;
    }

    public Map<Integer, String> skala(String kode) {
        Map<Integer, String> m = new LinkedHashMap<>();
        db.sql("select peringkat, nama from nilai_skala where skala_kode = ? order by peringkat").param(kode)
            .query((rs, i) -> m.put(rs.getInt(1), rs.getString(2))).list();
        return m;
    }

    // --- Findings, second tier (STR-13)

    /** The findings of a version, computed now. */
    public List<Temuan> temuan(UUID versiId) {
        Versi v = versi(versiId);
        LocalDate t = hariIni();
        List<Temuan> hasil = new ArrayList<>();
        UUID lembaga = lembaga(t);
        List<Pernyataan> daftar = pernyataan(versiId);
        List<Turunan> tautan = turunan(versiId);
        Set<UUID> berinduk = tautan.stream().map(Turunan::pernyataanId).collect(Collectors.toSet());
        for (Pernyataan p : daftar) {
            boolean akar = p.jenis().equals("visi") && v.jenis().equals("vmts") && v.unitId().equals(lembaga);
            if (!akar && !TANPA_INDUK_BEBAS.contains(p.jenis()) && !berinduk.contains(p.id())) {
                hasil.add(new Temuan("tanpa_induk", "pernyataan:" + p.id(),
                    p.kode() + " tidak diturunkan dari pernyataan di atasnya.", true));
            }
        }
        for (Turunan x : tautan) {
            if (x.basi()) {
                hasil.add(new Temuan("turunan_basi", "pernyataan:" + x.pernyataanId(),
                    x.bawahKode() + " diturunkan dari " + x.atasRencanaKode() + " " + x.atasKode()
                        + ", yang teksnya berubah atau tidak ada lagi pada versi yang berlaku; konfirmasi ulang.", true));
            }
        }
        if (v.unitId().equals(lembaga)) {
            for (Pernyataan p : daftar) {
                if (Set.of("misi", "tujuan", "fokus", "sasaran").contains(p.jenis()) && !adaTurunan(v.rencanaId(), p.kode())) {
                    hasil.add(new Temuan("tanpa_turunan", "pernyataan:" + p.id(),
                        "Belum ada pernyataan yang diturunkan dari " + p.kode() + ".", false));
                }
            }
        }
        if (v.jenis().equals("renstra")) {
            for (Pernyataan p : daftar) {
                if (!p.jenis().equals("program")) {
                    continue;
                }
                for (int tahun = v.periodeMulai().getYear(); tahun <= Math.min(v.periodeSampai().getYear(), t.getYear()); tahun++) {
                    if (!adaButir(v.rencanaId(), p.kode(), tahun)) {
                        hasil.add(new Temuan("program_tanpa_butir", "pernyataan:" + p.id(),
                            "Program " + p.kode() + " tidak memiliki butir pada rencana operasional mana pun tahun " + tahun + ".", false, String.valueOf(tahun)));
                    }
                }
            }
        }
        if (v.periodeMulai() != null) {
            for (Pernyataan p : daftar) {
                if (p.mulai() != null && (p.mulai().isBefore(v.periodeMulai()) || p.selesai().isAfter(v.periodeSampai()))) {
                    hasil.add(new Temuan("di_luar_periode", "pernyataan:" + p.id(),
                        p.kode() + " bertanggal di luar periode rencana " + v.periodeMulai().getYear() + "–" + v.periodeSampai().getYear() + ".",
                        true));
                }
            }
        }
        List<Target> target = target(versiId);
        for (Target x : target) {
            int tahun = Integer.parseInt(x.periode().substring(0, 4));
            if (v.periodeMulai() != null && (tahun < v.periodeMulai().getYear() || tahun > v.periodeSampai().getYear())) {
                hasil.add(new Temuan("di_luar_periode", "indikator:" + x.indikatorKode(),
                    "Target " + x.indikatorKode() + " " + x.unit() + " " + x.periode() + " di luar periode rencana.", true, x.periode()));
            }
        }
        temuanTarget(v, target, hasil);
        Set<String> dikutip = new HashSet<>();
        indikatorRencana(versiId).forEach(x -> dikutip.add(x.indikatorKode()));
        target.forEach(x -> dikutip.add(x.indikatorKode()));
        for (String kode : dikutip.stream().sorted().toList()) {
            List<Indikator> r = riwayatIndikator(kode);
            if (r.isEmpty()) {
                hasil.add(new Temuan("indikator_tidak_ada", "indikator:" + kode, "Indikator " + kode + " tidak ada.", true));
            } else if (r.getLast().metode() == null) {
                hasil.add(new Temuan("indikator_tanpa_metode", "indikator:" + r.getLast().id(),
                    "Indikator " + kode + " belum memiliki metode pengukuran.", true));
            }
        }
        if (v.status().equals("berlaku") || v.status().equals("digantikan")) {
            for (Target x : target) {
                if (riwayatIndikator(x.indikatorKode()).isEmpty()) {
                    continue;
                }
                PeriodeIndikator p;
                try {
                    p = periode(x.indikatorKode(), x.periode());
                } catch (PerubahanDitolak e) {
                    hasil.add(new Temuan("capaian_kosong", "indikator:" + x.indikatorKode(), e.getMessage(), false, x.periode()));
                    continue;
                }
                if (!p.akhir().isBefore(t)) {
                    continue;
                }
                BarisCapaian b = baris(x, null);
                if (b.nilai() == null || !b.nilai().ada()) {
                    hasil.add(new Temuan("capaian_kosong", "indikator:" + x.indikatorKode(),
                        x.indikatorKode() + " " + x.unit() + " " + x.periode() + " belum memiliki capaian.", false, x.periode()));
                } else if (Boolean.FALSE.equals(b.tercapai())) {
                    hasil.add(new Temuan("capaian_di_bawah_target", "indikator:" + x.indikatorKode(),
                        x.indikatorKode() + " " + x.unit() + " " + x.periode() + " tidak mencapai target.", false, x.periode()));
                }
            }
            for (Pernyataan p : daftar) {
                if (p.jenis().equals("butir") && p.selesai().isBefore(t) && !adaKegiatan(v.rencanaId(), p.kode())) {
                    hasil.add(new Temuan("butir_tanpa_kegiatan", "pernyataan:" + p.id(),
                        "Butir " + p.kode() + " belum dilaksanakan kegiatan apa pun.", false));
                }
            }
        }
        if (v.jenis().equals("standar")) {
            temuanStandar(v, daftar, hasil);
        }
        return hasil;
    }

    /** {@link #temuan} of every plan in force or in draft that has any. */
    public List<RingkasanTemuan> ringkasanTemuan() {
        return rencana().stream()
            .flatMap(r -> Stream.of(r.versiBerlakuId(), r.versiDrafId()).filter(Objects::nonNull))
            .map(v -> {
                List<Temuan> t = temuan(v);
                return new RingkasanTemuan(versi(v), t.stream().collect(Collectors.groupingBy(Temuan::jenis, Collectors.counting())),
                    t.stream().filter(Temuan::menghalangi).count());
            })
            .filter(r -> !r.jumlah().isEmpty()).toList();
    }

    /** The findings about statements, or those about indicators ({@code subjek} "pernyataan" or "indikator"). */
    public Matriks matriks(UUID versiId, List<Temuan> temuan, String subjek) {
        Map<UUID, Pernyataan> pernyataan = pernyataan(versiId).stream().collect(Collectors.toMap(Pernyataan::id, p -> p));
        Map<String, Map<String, List<String>>> perSubjek = new LinkedHashMap<>();
        Set<String> jenis = new LinkedHashSet<>();
        for (Temuan t : temuan) {
            String[] r = t.rujukan().split(":", 2);
            if (!r[0].equals(subjek)) {
                continue;
            }
            jenis.add(t.jenis());
            List<String> periode = perSubjek.computeIfAbsent(kunci(r[0], r[1]), k -> new HashMap<>())
                .computeIfAbsent(t.jenis(), k -> new ArrayList<>());
            if (t.periode() != null && !periode.contains(t.periode())) {
                periode.add(t.periode());
            }
        }
        List<BarisMatriks> baris = perSubjek.entrySet().stream().map(e -> {
            Map<String, String> sel = new HashMap<>();
            e.getValue().forEach((k, v) -> sel.put(k, String.join(", ", v)));
            Subjek s = subjek(subjek, e.getKey(), pernyataan);
            return new BarisMatriks(s.kode(), s.teks(), s.halaman(), sel);
        }).toList();
        return new Matriks(List.copyOf(jenis), baris);
    }

    /** One page of the findings of one kind, or with {@link #MENGHALANGI} of those that block adoption. */
    public Halaman<RincianTemuan> rincianTemuan(UUID versiId, List<Temuan> temuan, String jenis, Integer hal) {
        Map<UUID, Pernyataan> pernyataan = pernyataan(versiId).stream().collect(Collectors.toMap(Pernyataan::id, p -> p));
        Halaman<Temuan> h = Halaman.dari(temuan.stream()
            .filter(t -> jenis.equals(MENGHALANGI) ? t.menghalangi() : t.jenis().equals(jenis)).toList(), hal);
        return new Halaman<>(h.isi().stream().map(t -> {
            String[] r = t.rujukan().split(":", 2);
            Subjek s = subjek(r[0], kunci(r[0], r[1]), pernyataan);
            return new RincianTemuan(t.jenis(), s.kode(), s.teks(), s.halaman(), t.pesan());
        }).toList(), h.nomor(), h.jumlah());
    }

    public static final String MENGHALANGI = "menghalangi";

    private record Subjek(String kode, String teks, String halaman) {
    }

    /** What a finding is about; an indicator that does not exist has only its code. */
    private Subjek subjek(String jenis, String kunci, Map<UUID, Pernyataan> pernyataan) {
        if (jenis.equals("pernyataan")) {
            Pernyataan p = pernyataan.get(UUID.fromString(kunci));
            return new Subjek(p.kode(), p.teks(), "/strategi/pernyataan/" + p.id());
        }
        List<Indikator> i = riwayatIndikator(kunci);
        return new Subjek(kunci, i.isEmpty() ? null : i.getLast().nama(), i.isEmpty() ? null : "/strategi/indikator/" + kunci);
    }

    /** An indicator is named by its code; a finding about one definition names the row. */
    private String kunci(String subjek, String nilai) {
        return subjek.equals("indikator") && nilai.matches("[0-9a-f]{8}-[0-9a-f-]{27}") ? indikatorId(UUID.fromString(nilai)).kode() : nilai;
    }

    /**
     * Gaps of a standards version (Module 9 QC-05), reported without blocking adoption: a statement
     * without an indicator; a standard no checklist item covers in an audit year of this book; an
     * indicator of a statement with no realization in the last full year.
     */
    private void temuanStandar(Versi v, List<Pernyataan> daftar, List<Temuan> hasil) {
        Set<UUID> berindikator = indikatorRencana(v.id()).stream().map(IndikatorRencana::pernyataanId).collect(Collectors.toSet());
        for (Pernyataan p : daftar) {
            if (p.jenis().equals("butir_standar") && !berindikator.contains(p.id())) {
                hasil.add(new Temuan("butir_tanpa_indikator", "pernyataan:" + p.id(),
                    p.kode() + " belum diukur indikator apa pun.", false));
            }
        }
        List<Map<String, Object>> tahun = db.sql("""
                select distinct a.tahun_akademik from audit_mutu a where a.rencana_standar_id = ? and a.status = 'disetujui'
                order by a.tahun_akademik""").param(v.rencanaId()).query().listOfRows();
        for (Map<String, Object> th : tahun) {
            String ta = (String) th.get("tahun_akademik");
            for (Pernyataan p : daftar) {
                if (!p.jenis().equals("standar")) {
                    continue;
                }
                boolean diliput = db.sql("""
                        select exists (select 1 from butir_periksa b join audit_mutu a on a.id = b.audit_id
                                       where a.rencana_standar_id = ? and a.tahun_akademik = ? and a.status = 'disetujui'
                                         and (b.pernyataan_kode = ? or b.pernyataan_kode like ? || '.%'))""")
                    .params(v.rencanaId(), ta, p.kode(), p.kode()).query(Boolean.class).single();
                if (!diliput) {
                    hasil.add(new Temuan("standar_tanpa_butir_periksa", "pernyataan:" + p.id(),
                        "Standar " + p.kode() + " tidak diperiksa butir audit mana pun pada tahun akademik " + ta + ".", false, ta));
                }
            }
        }
        if (v.status().equals("berlaku")) {
            String lalu = String.valueOf(hariIni().getYear() - 1);
            for (IndikatorRencana x : indikatorRencana(v.id())) {
                boolean ada = db.sql("select exists (select 1 from capaian_indikator where indikator_kode = ? and periode like ? || '%')")
                    .params(x.indikatorKode(), lalu).query(Boolean.class).single();
                if (!ada) {
                    hasil.add(new Temuan("indikator_tanpa_capaian_tahun", "indikator:" + x.indikatorKode(),
                        x.indikatorKode() + " tidak memiliki capaian tahun " + lalu + ".", false, lalu));
                }
            }
        }
    }

    private void temuanTarget(Versi v, List<Target> sendiri, List<Temuan> hasil) {
        if (sendiri.isEmpty()) {
            return;
        }
        Set<String> kode = sendiri.stream().map(Target::indikatorKode).collect(Collectors.toSet());
        List<Target> lain = db.sql(TARGET + """
                 where t.indikator_kode = any(:k) and v.id <> :v and v.rencana_id <> :r
                   and (v.berlaku @> :t::date or v.status in ('draf', 'diajukan'))""")
            .param("t", hariIni()).param("k", kode.toArray(String[]::new)).param("v", v.id()).param("r", v.rencanaId())
            .query(Target.class).list();
        Map<String, String> jenisRencana = new HashMap<>();
        for (Target x : lain) {
            jenisRencana.computeIfAbsent(x.rencanaKode(), k -> db.sql("select jenis from rencana where kode = ?").param(k)
                .query(String.class).single());
        }
        int peringkatSendiri = PERINGKAT_RENCANA.get(v.jenis());
        for (Target x : sendiri) {
            for (Target y : lain) {
                if (y.indikatorKode().equals(x.indikatorKode()) && y.unitId().equals(x.unitId()) && y.periode().equals(x.periode())
                        && PERINGKAT_RENCANA.get(jenisRencana.get(y.rencanaKode())) < peringkatSendiri && !samaNilai(x, y)) {
                    hasil.add(new Temuan("target_bentrok", "indikator:" + x.indikatorKode(),
                        "Target " + x.indikatorKode() + " " + x.unit() + " " + x.periode() + " " + teksNilai(x) + " berbeda dengan "
                            + teksNilai(y) + " pada " + y.rencanaKode() + ".", true, x.periode()));
                }
            }
        }
        List<Target> semua = new ArrayList<>(sendiri);
        semua.addAll(lain);
        Map<String, List<Target>> perKunci = semua.stream()
            .collect(Collectors.groupingBy(x -> x.indikatorKode() + "|" + x.periode(), LinkedHashMap::new, Collectors.toList()));
        for (List<Target> kelompok : perKunci.values()) {
            String ik = kelompok.getFirst().indikatorKode();
            List<Indikator> r = riwayatIndikator(ik);
            if (r.isEmpty()) {
                continue;
            }
            Indikator ind = r.getLast();
            if (ind.agregasi().equals("tidak_ada")) {
                continue;
            }
            int tahun = Integer.parseInt(kelompok.getFirst().periode().substring(0, 4));
            LocalDate pada = LocalDate.of(tahun, 1, 1);
            for (Target induk : kelompok) {
                List<Target> anak = kelompok.stream().filter(c -> indukDari(c.unitId(), pada).filter(induk.unitId()::equals).isPresent())
                    .toList();
                if (anak.isEmpty() || !sendiri.contains(induk)) {
                    continue;
                }
                if (!dapatTercapai(ind, induk, anak)) {
                    hasil.add(new Temuan("target_agregasi", "indikator:" + ik,
                        "Target " + ik + " " + induk.unit() + " " + induk.periode() + " " + teksNilai(induk)
                            + " tidak dapat dicapai dari target unit di bawahnya ("
                            + anak.stream().map(c -> c.unit() + " " + teksNilai(c)).collect(Collectors.joining(", ")) + ").", true, induk.periode()));
                }
            }
        }
        Map<String, List<Target>> deret = sendiri.stream()
            .collect(Collectors.groupingBy(x -> x.indikatorKode() + "|" + x.unitId(), LinkedHashMap::new, Collectors.toList()));
        for (List<Target> d : deret.values()) {
            List<Indikator> r = riwayatIndikator(d.getFirst().indikatorKode());
            if (r.isEmpty()) {
                continue;
            }
            String arah = r.getLast().arah();
            List<Target> urut = d.stream().sorted(Comparator.comparing(Target::periode)).toList();
            for (int i = 1; i < urut.size(); i++) {
                int c = banding(urut.get(i), urut.get(i - 1));
                if ((arah.equals("naik") && c < 0) || (arah.equals("turun") && c > 0)) {
                    hasil.add(new Temuan("target_berlawanan_arah", "indikator:" + urut.get(i).indikatorKode(),
                        "Target " + urut.get(i).indikatorKode() + " " + urut.get(i).unit() + " " + urut.get(i).periode() + " "
                            + teksNilai(urut.get(i)) + " bergerak berlawanan arah indikator dari " + urut.get(i - 1).periode() + " "
                            + teksNilai(urut.get(i - 1)) + ".", true, urut.get(i).periode()));
                }
            }
        }
    }

    private boolean dapatTercapai(Indikator ind, Target induk, List<Target> anak) {
        boolean naik = ind.arah().equals("naik");
        return switch (ind.agregasi()) {
            case "minimum" -> anak.stream().allMatch(c -> naik ? banding(c, induk) >= 0 : banding(c, induk) <= 0);
            case "jumlah" -> {
                BigDecimal s = anak.stream().map(Target::nilai).reduce(BigDecimal.ZERO, BigDecimal::add);
                yield naik ? s.compareTo(induk.nilai()) >= 0 : s.compareTo(induk.nilai()) <= 0;
            }
            case "rata_tertimbang" -> naik
                ? anak.stream().anyMatch(c -> banding(c, induk) >= 0)
                : anak.stream().anyMatch(c -> banding(c, induk) <= 0);
            default -> true;
        };
    }

    private static int banding(Target a, Target b) {
        return a.nilai() != null ? a.nilai().compareTo(b.nilai()) : Integer.compare(a.nilaiPeringkat(), b.nilaiPeringkat());
    }

    private static boolean samaNilai(Target a, Target b) {
        return a.nilai() != null ? b.nilai() != null && a.nilai().compareTo(b.nilai()) == 0
            : a.nilaiPeringkat().equals(b.nilaiPeringkat());
    }

    String teksNilai(Target t) {
        if (t.nilai() != null) {
            return t.nilai().stripTrailingZeros().toPlainString();
        }
        String nama = riwayatIndikator(t.indikatorKode()).stream().reduce((a, b) -> b).map(Indikator::skalaKode)
            .map(s -> skala(s).get(t.nilaiPeringkat())).orElse(null);
        return nama == null ? "peringkat " + t.nilaiPeringkat() : nama;
    }

    Optional<UUID> indukDari(UUID unit, LocalDate t) {
        return db.sql("select induk_id from unit_induk where unit_id = ? and berlaku @> ?::date").params(unit, t)
            .query(UUID.class).optional();
    }

    private boolean adaTurunan(UUID rencana, String kode) {
        return db.sql("""
                select exists (select 1 from turunan t join pernyataan p on p.id = t.pernyataan_id
                               join versi_rencana v on v.id = p.versi_rencana_id
                               where t.atas_rencana_id = ? and t.atas_kode = ? and v.rencana_id <> t.atas_rencana_id
                                 and (v.berlaku @> ?::date or v.status in ('draf', 'diajukan'))
                                 and not exists (select 1 from turunan n where n.menggantikan_id = t.id))
                    or exists (select 1 from turunan t join pernyataan p on p.id = t.pernyataan_id
                               join versi_rencana v on v.id = p.versi_rencana_id
                               where t.atas_rencana_id = ? and t.atas_kode = ? and v.rencana_id = t.atas_rencana_id
                                 and (v.berlaku @> ?::date or v.status in ('draf', 'diajukan')))""")
            .params(rencana, kode, hariIni(), rencana, kode, hariIni()).query(Boolean.class).single();
    }

    private boolean adaButir(UUID renstra, String kode, int tahun) {
        return db.sql("""
                select exists (select 1 from turunan t join pernyataan p on p.id = t.pernyataan_id and p.jenis = 'butir'
                               join versi_rencana v on v.id = p.versi_rencana_id join rencana r on r.id = v.rencana_id
                               where t.atas_rencana_id = ? and t.atas_kode = ? and extract(year from lower(r.periode)) = ?
                                 and (v.berlaku @> ?::date or v.status in ('draf', 'diajukan'))
                                 and not exists (select 1 from turunan n where n.menggantikan_id = t.id))""")
            .params(renstra, kode, tahun, hariIni()).query(Boolean.class).single();
    }

    private boolean adaKegiatan(UUID rencana, String kode) {
        return db.sql("""
                select exists (select 1 from dasar_kegiatan d join pernyataan p on p.id = d.pernyataan_id
                               join versi_rencana v on v.id = p.versi_rencana_id join kegiatan k on k.id = d.kegiatan_id
                               where v.rencana_id = ? and p.kode = ? and k.dibatalkan_pada is null)""")
            .params(rencana, kode).query(Boolean.class).single();
    }

    // --- Suspected findings, third tier

    public List<Dugaan> dugaan() {
        return db.sql("select id from dugaan_rantai order by dibuat_pada desc, id").query(UUID.class).list().stream()
            .map(this::satuDugaan).toList();
    }

    public Dugaan satuDugaan(UUID id) {
        return db.sql("""
                select d.id, d.jenis, d.subjek, d.alasan, d.sumber, d.status, d.jejak_teks,
                       (select o.nama from orang o where o.id = d.diputuskan_oleh) as diputuskan_oleh, d.diputuskan_pada,
                       d.catatan_putusan
                from dugaan_rantai d where d.id = ?""").param(id)
            .query((rs, i) -> {
                List<String> subjek = List.of((String[]) rs.getArray("subjek").getArray());
                String tersimpan = rs.getString("status");
                boolean berubah = !tersimpan.equals("terbuka") && !jejakTeks(subjek).equals(rs.getString("jejak_teks"));
                String status = berubah && tersimpan.equals("ditolak") ? "terbuka" : tersimpan;
                java.sql.Date tgl = rs.getDate("diputuskan_pada");
                return new Dugaan(rs.getObject("id", UUID.class), rs.getString("jenis"), subjek, rs.getString("alasan"),
                    rs.getString("sumber"), status, tersimpan, berubah, rs.getString("diputuskan_oleh"), tgl == null ? null : tgl.toLocalDate(),
                    rs.getString("catatan_putusan"));
            })
            .optional().orElseThrow(() -> new CatatanTidakAda("dugaan tidak ada: " + id));
    }

    /** Suspected findings that name a statement, link, or indicator of the version. */
    public List<Dugaan> dugaanVersi(UUID versi) {
        Set<String> subjek = subjekVersi(versi);
        return dugaan().stream().filter(d -> d.subjek().stream().anyMatch(subjek::contains)).toList();
    }

    Set<String> subjekVersi(UUID versi) {
        Set<String> s = new HashSet<>();
        pernyataan(versi).forEach(p -> s.add("pernyataan:" + p.id()));
        turunan(versi).forEach(t -> s.add("turunan:" + t.id()));
        Set<String> kode = new HashSet<>();
        indikatorRencana(versi).forEach(x -> kode.add(x.indikatorKode()));
        target(versi).forEach(x -> kode.add(x.indikatorKode()));
        for (String k : kode) {
            riwayatIndikator(k).forEach(i -> s.add("indikator:" + i.id()));
        }
        return s;
    }

    /** A hash of the subjects' current texts (design section 4): a judged finding opens again when it changes. */
    String jejakTeks(List<String> subjek) {
        StringBuilder sb = new StringBuilder();
        for (String r : subjek) {
            sb.append(teksSubjek(r)).append('\u0000');
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(sb.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The current text of a subject; an unknown reference is an error. */
    String teksSubjek(String rujukan) {
        int i = rujukan.indexOf(':');
        if (i < 0) {
            throw new PerubahanDitolak("dugaan_subjek_sah", "Subjek " + rujukan + " tidak dikenal.");
        }
        UUID id;
        try {
            id = UUID.fromString(rujukan.substring(i + 1));
        } catch (IllegalArgumentException e) {
            throw new PerubahanDitolak("dugaan_subjek_sah", "Subjek " + rujukan + " tidak dikenal.");
        }
        Optional<String> teks = switch (rujukan.substring(0, i)) {
            case "pernyataan" -> db.sql("select kode || ' ' || teks from pernyataan where id = ?").param(id).query(String.class).optional();
            case "turunan" -> db.sql("select kontribusi from turunan where id = ?").param(id).query(String.class).optional();
            case "indikator" -> db.sql("""
                    select b.kode || ' ' || b.nama || ' ' || b.definisi from indikator a join indikator b on b.kode = a.kode
                    where a.id = ? order by (b.berlaku @> ?::date) desc, lower(b.berlaku) desc limit 1""")
                .params(id, hariIni()).query(String.class).optional();
            default -> Optional.empty();
        };
        return teks.orElseThrow(() -> new PerubahanDitolak("dugaan_subjek_sah", "Subjek " + rujukan + " tidak ada."));
    }

    String kodeIndikator(UUID id) {
        return db.sql("select kode from indikator where id = ?").param(id).query(String.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("indikator_tidak_ada", "Indikator " + id + " tidak ada."));
    }

    /** The scale name of a rating target of an indicator, for pages. */
    public String namaPeringkatIndikator(String kode, int peringkat) {
        String skala = db.sql("select skala_kode from indikator where kode = ? and skala_kode is not null limit 1").param(kode)
            .query(String.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("indikator_skala_peringkat", "Indikator " + kode + " tidak berskala peringkat."));
        return namaPeringkat(skala, peringkat);
    }

    /** A plain label for a subject, for pages. */
    public String labelSubjek(String rujukan) {
        try {
            return teksSubjek(rujukan);
        } catch (PerubahanDitolak e) {
            return rujukan;
        }
    }

    // --- Trace (STR-51)

    public Jejak jejak(UUID pernyataanId) {
        Pernyataan p = satuPernyataan(pernyataanId);
        Versi v = versi(p.versiId());
        List<Simpul> atas = new ArrayList<>();
        naik(p, 1, atas, new HashSet<>());
        List<Simpul> bawah = new ArrayList<>();
        turun(v.rencanaId(), p.kode(), 1, bawah, new HashSet<>());
        return new Jejak(p, v.rencanaKode(), simpul(0, p, null, true), atas, bawah);
    }

    /** Up from an activity: the plan lines it cites and the statements above them. */
    public List<Simpul> jejakKegiatan(UUID kegiatan) {
        List<Simpul> hasil = new ArrayList<>();
        for (UUID p : db.sql("select pernyataan_id from dasar_kegiatan where kegiatan_id = ? and pernyataan_id is not null")
                .param(kegiatan).query(UUID.class).list()) {
            Pernyataan x = satuPernyataan(p);
            hasil.add(simpul(0, x, null, false));
            naik(x, 1, hasil, new HashSet<>());
        }
        return hasil;
    }

    private void naik(Pernyataan p, int d, List<Simpul> hasil, Set<UUID> dilalui) {
        if (!dilalui.add(p.id())) {
            return;
        }
        for (Turunan t : turunanPernyataan(p.id())) {
            UUID versi = t.dalamRencana() ? p.versiId() : versiBerlaku(t.atasRencanaId(), hariIni()).orElse(t.versiDikonfirmasiId());
            Optional<UUID> atas = db.sql("select id from pernyataan where versi_rencana_id = ? and kode = ?")
                .params(versi, t.atasKode()).query(UUID.class).optional();
            if (atas.isEmpty()) {
                continue;
            }
            Pernyataan x = satuPernyataan(atas.get());
            hasil.add(simpul(d, x, t.kontribusi(), false));
            naik(x, d + 1, hasil, dilalui);
        }
    }

    private void turun(UUID rencana, String kode, int d, List<Simpul> hasil, Set<String> dilalui) {
        if (!dilalui.add(rencana + "|" + kode)) {
            return;
        }
        List<UUID> bawah = db.sql("""
                select p.id from turunan t join pernyataan p on p.id = t.pernyataan_id
                join versi_rencana v on v.id = p.versi_rencana_id join rencana r on r.id = v.rencana_id
                where t.atas_rencana_id = ? and t.atas_kode = ? and v.berlaku @> ?::date
                  and not exists (select 1 from turunan n where n.menggantikan_id = t.id)
                order by array_position(array['vmts','rip','renstra','renop']::varchar[], r.jenis), r.kode, p.urutan""")
            .params(rencana, kode, hariIni()).query(UUID.class).list();
        for (UUID b : bawah) {
            Pernyataan x = satuPernyataan(b);
            String kontribusi = turunanPernyataan(b).stream().filter(t -> t.atasRencanaId().equals(rencana) && t.atasKode().equals(kode))
                .map(Turunan::kontribusi).findFirst().orElse(null);
            hasil.add(simpul(d, x, kontribusi, true));
            Versi v = versi(x.versiId());
            turun(v.rencanaId(), x.kode(), d + 1, hasil, dilalui);
        }
    }

    private Simpul simpul(int d, Pernyataan p, String kontribusi, boolean rinci) {
        Versi v = versi(p.versiId());
        List<BarisCapaian> indikator = new ArrayList<>();
        List<KegiatanRingkas> kegiatan = new ArrayList<>();
        if (rinci || d <= 0) {
            for (IndikatorRencana ir : indikatorRencana(v.id())) {
                if (!ir.pernyataanId().equals(p.id())) {
                    continue;
                }
                List<Target> t = target(v.id()).stream().filter(x -> x.indikatorKode().equals(ir.indikatorKode())).toList();
                if (t.isEmpty()) {
                    indikator.add(new BarisCapaian(ir.indikatorKode(), ir.indikatorNama(), ir.klasifikasi(), v.rencanaKode(), null, null,
                        null, null, null, null, null, null, null));
                }
                for (Target x : t) {
                    indikator.add(baris(x, ir.klasifikasi()));
                }
            }
            if (p.jenis().equals("butir")) {
                kegiatan.addAll(db.sql("""
                        select k.id, k.judul, k.mulai, kelengkapan_kegiatan(k.id, ?) as kelengkapan
                        from dasar_kegiatan d join kegiatan k on k.id = d.kegiatan_id
                        join pernyataan p on p.id = d.pernyataan_id join versi_rencana v on v.id = p.versi_rencana_id
                        where v.rencana_id = ? and p.kode = ? and k.dibatalkan_pada is null order by k.mulai""")
                    .params(hariIni(), v.rencanaId(), p.kode()).query(KegiatanRingkas.class).list());
            }
        }
        return new Simpul(d, p.id(), p.jenis(), p.kode(), p.teks(), v.rencanaKode(), v.status(), kontribusi, indikator, kegiatan);
    }

    // --- Canonical text and quotations (STR-30)

    /** The VMTS of a unit in force on a date. */
    public Optional<Versi> vmts(UUID unit, LocalDate t) {
        return db.sql(VERSI + " where r.jenis = 'vmts' and r.unit_id = :u and v.berlaku @> :d::date")
            .param("t", hariIni()).param("u", unit).param("d", t).query(Versi.class).optional();
    }

    public List<Kutipan> kutipan(UUID rencana) {
        return db.sql("select id, rencana_id, kode, dokumen from kutipan_pernyataan where rencana_id = ? order by kode, dokumen")
            .param(rencana).query(Kutipan.class).list();
    }

    /** Statements of a version whose text differs from the version before it, with the documents quoting them. */
    public Map<String, List<String>> terbitUlang(UUID versi) {
        Versi v = versi(versi);
        Map<String, List<String>> hasil = new LinkedHashMap<>();
        Optional<UUID> sebelum = db.sql("select id from versi_rencana where rencana_id = ? and nomor < ? and status <> 'batal' order by nomor desc limit 1")
            .params(v.rencanaId(), v.nomor()).query(UUID.class).optional();
        if (sebelum.isEmpty()) {
            return hasil;
        }
        Map<String, String> lama = new HashMap<>();
        pernyataan(sebelum.get()).forEach(p -> lama.put(p.kode(), p.teks()));
        for (Pernyataan p : pernyataan(versi)) {
            if (lama.containsKey(p.kode()) && !lama.get(p.kode()).equals(p.teks())) {
                List<String> dok = kutipan(v.rencanaId()).stream().filter(k -> k.kode().equals(p.kode())).map(Kutipan::dokumen).toList();
                hasil.put(p.kode(), dok);
            }
        }
        return hasil;
    }

    // --- Who may do what (A7)

    public UUID lembaga(LocalDate t) {
        return db.sql("""
                select u.id from unit u join jenis_unit ju on ju.id = u.jenis_unit_id
                where ju.kode = 'institusi' and u.berlaku @> ?::date""").param(t).query(UUID.class).optional()
            .orElseThrow(() -> new IllegalStateException("tidak ada unit institusi pada " + t));
    }

    boolean pembawa(UUID akun, String fungsi, LocalDate t) {
        return db.sql("""
                select exists (select 1 from akun a where a.id = ?
                               and a.orang_id in (select orang_id from pembawa_fungsi(?, ?, ?)))""")
            .params(akun, fungsi, lembaga(t), t).query(Boolean.class).single();
    }

    /** Plans, indicators and targets of the institution (R4). */
    public boolean pengelolaLembaga(UUID akun) {
        return hak.boleh(akun, Izin.SUSUN_RENCANA_LEMBAGA);
    }

    public boolean pembawaMutu(UUID akun) {
        return pembawa(akun, "penjaminan_mutu", hariIni());
    }

    /** Whether the person exercises the position heading the unit today. */
    public boolean kepala(UUID akun, UUID unit) {
        return db.sql("""
                select exists (select 1 from akun a where a.id = ?
                               and a.orang_id in (select orang_id from pelaksana_jabatan(kepala_unit_pada(?, ?), ?)))""")
            .params(akun, unit, hariIni(), hariIni()).query(Boolean.class).single();
    }

    /** Maintainers of a plan (A7): the institution's maintainers for its plans; a unit's head for the unit's. */
    public boolean pengelolaRencana(UUID akun, UUID rencana) {
        Rencana r = rencana(rencana);
        if (r.jenis().equals("standar")) {
            return pengelolaStandar(akun);
        }
        return r.unitId().equals(lembaga(hariIni())) ? pengelolaLembaga(akun) : bolehSusunUnit(akun, r.unitId());
    }

    /** The indicator's person in charge, the head of the unit reported, or the administrator. */
    public boolean bolehLapor(UUID akun, Indikator i, UUID unit) {
        if (hak.boleh(akun, Izin.LAPOR_CAPAIAN_SEMUA) || kepala(akun, unit)) {
            return true;
        }
        return i.jabatanId() != null
            ? db.sql("""
                    select exists (select 1 from akun a where a.id = ?
                                   and a.orang_id in (select orang_id from pelaksana_jabatan(?, ?)))""")
                .params(akun, i.jabatanId(), hariIni()).query(Boolean.class).single()
            : db.sql("""
                    select exists (select 1 from akun a where a.id = ?
                                   and a.orang_id in (select orang_id from pembawa_fungsi(?, ?, ?)))""")
                .params(akun, i.fungsi(), unit, hariIni()).query(Boolean.class).single();
    }

    /** A unit's own plan is its head's (A7). */
    public boolean bolehSusunUnit(UUID akun, UUID unit) {
        return kepala(akun, unit) && hak.boleh(akun, Izin.SUSUN_RENCANA_UNIT);
    }

    /** The standards book is maintained by quality assurance and the administrator (Module 9 B7). */
    public boolean pengelolaStandar(UUID akun) {
        return hak.boleh(akun, Izin.KELOLA_MUTU);
    }

    /** Who judges a suspected finding: maintainers of a plan it concerns, or quality assurance (A7). */
    public boolean penilaiDugaan(UUID akun, List<String> subjek) {
        if (pembawaMutu(akun)) {
            return true;
        }
        for (UUID r : rencanaSubjek(subjek)) {
            if (pengelolaRencana(akun, r)) {
                return true;
            }
        }
        return subjek.stream().anyMatch(s -> s.startsWith("indikator:")) && pengelolaLembaga(akun);
    }

    Set<UUID> rencanaSubjek(List<String> subjek) {
        Set<UUID> r = new HashSet<>();
        for (String s : subjek) {
            String id = s.substring(s.indexOf(':') + 1);
            if (s.startsWith("pernyataan:")) {
                r.addAll(db.sql("select v.rencana_id from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id where p.id = ?::uuid")
                    .param(id).query(UUID.class).list());
            } else if (s.startsWith("turunan:")) {
                r.addAll(db.sql("""
                        select v.rencana_id from turunan t join pernyataan p on p.id = t.pernyataan_id
                        join versi_rencana v on v.id = p.versi_rencana_id where t.id = ?::uuid""").param(id).query(UUID.class).list());
            }
        }
        return r;
    }
}
