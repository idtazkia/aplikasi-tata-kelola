package id.ac.tazkia.tatakelola.ringkasan;

import id.ac.tazkia.tatakelola.kewajiban.KueriKewajiban;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * The figures of a year for every employee (Module 13, UI-20, UI-21), from the reports that hold
 * them. Nothing here is a text someone wrote about a unit, or a name of a person. Indicators,
 * surveys, and audits belong to the year their period ends in: the year itself, and the academic
 * year that ends in it with its semesters. Obligations belong to the year they are due.
 */
@Component
public class KueriRingkasan {

    /** An indicator; {@code ditahan}: its value comes from a survey with too few respondents. */
    public record Indikator(KueriStrategi.BarisCapaian baris, boolean ditahan) {
    }

    /** Units with a final report, and findings per category with how many are closed. */
    public record Audit(UUID auditId, UUID unitId, String unit, int mayor, int minor, int observasi, int praktikBaik, int ditutup) {

        public int perluTindakan() {
            return mayor + minor + observasi;
        }
    }

    public record Survei(UUID kegiatanId, String kelompok, String periode, BigDecimal tingkat, BigDecimal minimum) {

        public boolean kurang() {
            return minimum != null && tingkat.compareTo(minimum) < 0;
        }
    }

    /** A survey with the indicators whose values cite it: the index per aspect (QC-41). */
    public record HasilSurvei(Survei survei, List<KueriStrategi.BarisCapaian> aspek) {
    }

    public record Akreditasi(String unit, String instrumen, String tahap, LocalDate tanggal, String keputusan) {
    }

    public record Kewajiban(UUID unitId, String unit, int terpenuhi, int terlambat, int terlewat, int berjalan) {
    }

    public record Ringkasan(int tahun, List<Indikator> indikator, List<Audit> audit, List<HasilSurvei> survei, List<Akreditasi> akreditasi,
                     List<Kewajiban> kewajiban) {
    }

    private final JdbcClient db;
    private final Clock jam;
    private final KueriStrategi strategi;
    private final KueriKewajiban kewajiban;

    KueriRingkasan(JdbcClient db, Clock jam, KueriStrategi strategi, KueriKewajiban kewajiban) {
        this.db = db;
        this.jam = jam;
        this.strategi = strategi;
        this.kewajiban = kewajiban;
    }

    public Ringkasan ringkasan(int tahun) {
        LocalDate awal = LocalDate.of(tahun, 1, 1);
        LocalDate akhir = LocalDate.of(tahun, 12, 31);
        LocalDate hariIni = LocalDate.now(jam);
        List<String> periode = periode(tahun);
        // The report takes the start of a period; the plans are those in force at the end of the year, or today.
        LocalDate rencana = akhir.isBefore(hariIni) ? akhir : hariIni;
        List<KueriStrategi.BarisCapaian> baris = Stream.of(tahun - 1, tahun)
            .flatMap(t -> strategi.laporan(String.valueOf(t), rencana).stream()).filter(b -> periode.contains(b.periode()))
            .sorted(Comparator.comparing(KueriStrategi.BarisCapaian::indikatorNama)).toList();
        List<HasilSurvei> survei = survei(periode).stream().map(s -> {
            Set<String> rujukan = rujukan(s);
            return new HasilSurvei(s, baris.stream().filter(b -> mengutip(b, rujukan)).toList());
        }).toList();
        Set<KueriStrategi.BarisCapaian> ditahan = new HashSet<>();
        survei.stream().filter(s -> s.survei().kurang()).forEach(s -> ditahan.addAll(s.aspek()));
        return new Ringkasan(tahun, baris.stream().map(b -> new Indikator(b, ditahan.contains(b))).toList(), audit(tahun), survei,
            akreditasi(awal, akhir), kewajiban(awal, akhir));
    }

    static String tahunAkademik(int tahun) {
        return (tahun - 1) + "/" + tahun;
    }

    /** The periods that end in the year, as {@link id.ac.tazkia.tatakelola.strategi.PeriodeIndikator} writes them. */
    private static List<String> periode(int tahun) {
        return List.of(String.valueOf(tahun), tahunAkademik(tahun), (tahun - 1) + "1", (tahun - 1) + "2");
    }

    private List<Survei> survei(List<String> periode) {
        return db.sql("""
                select s.kegiatan_id, s.kelompok, s.periode, round(100.0 * s.responden / s.populasi, 2) as tingkat,
                       (select tingkat_minimum from kebijakan_survei p where p.kelompok = s.kelompok and p.berlaku @> k.mulai) as minimum
                from survei s join kegiatan k on k.id = s.kegiatan_id
                where k.dibatalkan_pada is null and s.periode = any(?) order by s.periode, s.kelompok, k.mulai""")
            .param(periode.toArray(String[]::new)).query(Survei.class).list();
    }

    private Set<String> rujukan(Survei s) {
        return new HashSet<>(db.sql("select 'kegiatan:' || ?::text union all select 'bukti:' || id from bukti where kegiatan_id = ?")
            .params(s.kegiatanId(), s.kegiatanId()).query(String.class).list());
    }

    private static boolean mengutip(KueriStrategi.BarisCapaian b, Set<String> rujukan) {
        return b.nilai() != null && b.nilai().rujukan().stream().anyMatch(rujukan::contains);
    }

    private List<Audit> audit(int tahun) {
        return db.sql("""
                select x.audit_id, x.unit_id, (select nama from nama_unit_pada(x.unit_id, x.mulai)) as unit,
                       count(*) filter (where t.kategori = 'kts_mayor')::int as mayor,
                       count(*) filter (where t.kategori = 'kts_minor')::int as minor,
                       count(*) filter (where t.kategori = 'observasi')::int as observasi,
                       count(*) filter (where t.kategori = 'praktik_baik')::int as praktik_baik,
                       count(*) filter (where t.kategori <> 'praktik_baik' and tl.status = 'selesai')::int as ditutup
                from auditi x join audit_mutu a on a.id = x.audit_id left join temuan_audit t on t.auditi_id = x.id
                left join tindak_lanjut tl on tl.id = t.tindak_lanjut_id
                where a.tahun_akademik = ? and x.laporan_final_pada is not null
                group by x.id, x.audit_id, x.unit_id, x.mulai order by unit, x.mulai""").param(tahunAkademik(tahun)).query(Audit.class).list();
    }

    /** Rounds whose review period or stages touch the year, with the last stage reached in it. */
    private List<Akreditasi> akreditasi(LocalDate awal, LocalDate akhir) {
        return db.sql("""
                select (select nama from nama_unit_pada(p.unit_id, lower(g.tinjauan))) as unit, i.nama as instrumen, t.tahap, t.tanggal,
                       (select k.peringkat from akreditasi k where k.id = p.akreditasi_id) as keputusan
                from pengajuan p join gelombang g on g.id = p.gelombang_id join instrumen i on i.id = g.instrumen_id
                left join lateral (select x.tahap, x.tanggal from tahap_pengajuan x where x.pengajuan_id = p.id and x.tanggal <= :akhir
                                   order by x.tanggal desc, x.tahap desc limit 1) t on true
                where g.tinjauan && daterange(:awal, :akhir, '[]')
                   or exists (select 1 from tahap_pengajuan x where x.pengajuan_id = p.id and x.tanggal between :awal and :akhir)
                order by unit, lower(g.tinjauan)""").param("awal", awal).param("akhir", akhir).query(Akreditasi.class).list();
    }

    private List<Kewajiban> kewajiban(LocalDate awal, LocalDate akhir) {
        Map<UUID, Kewajiban> perUnit = new LinkedHashMap<>();
        kewajiban.laporan(awal, akhir).stream().sorted(Comparator.comparing(KueriKewajiban.Baris::unit))
            .forEach(b -> perUnit.merge(b.unitId(), new Kewajiban(b.unitId(), b.unit(), b.terpenuhi(), b.terlambat(), b.terlewat(), b.berjalan()),
                KueriRingkasan::jumlah));
        return List.copyOf(perUnit.values());
    }

    private static Kewajiban jumlah(Kewajiban a, Kewajiban b) {
        return new Kewajiban(a.unitId(), a.unit(), a.terpenuhi() + b.terpenuhi(), a.terlambat() + b.terlambat(), a.terlewat() + b.terlewat(),
            a.berjalan() + b.berjalan());
    }

    /** The row of the whole institution. */
    static Audit total(List<Audit> audit) {
        return audit.stream().reduce(new Audit(null, null, "Institusi", 0, 0, 0, 0, 0), (a, b) -> new Audit(null, null, a.unit(), a.mayor() + b.mayor(),
            a.minor() + b.minor(), a.observasi() + b.observasi(), a.praktikBaik() + b.praktikBaik(), a.ditutup() + b.ditutup()));
    }

    static Kewajiban totalKewajiban(List<Kewajiban> kewajiban) {
        return kewajiban.stream().reduce(new Kewajiban(null, "Institusi", 0, 0, 0, 0), KueriRingkasan::jumlah);
    }
}
