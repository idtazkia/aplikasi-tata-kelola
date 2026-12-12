package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.kewajiban.KueriKewajiban;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ObjectMapper;

/**
 * The inputs of an RTM (QC-50, B6): computed from the records for the review period until the
 * meeting is held, then read from the snapshot taken then.
 */
@Component
public class MasukanRtm {

    public record Rtm(UUID kegiatanId, String judul, UUID unitId, LocalDate mulai, LocalDate tinjauanMulai, LocalDate tinjauanSampai,
                      OffsetDateTime dibekukanPada) {
    }

    public record Survei(UUID kegiatanId, String judul, String kelompok, String periode, int populasi, int responden,
                         java.math.BigDecimal tingkat, java.math.BigDecimal minimum) {

        /** Below the group's minimum response rate (QC-42); the results stay recorded. */
        public boolean kurang() {
            return minimum != null && tingkat.compareTo(minimum) < 0;
        }
    }

    public record Perubahan(String jenis, String uraian, LocalDate tanggal) {
    }

    /** Every input of QC-50; {@code dibekukanPada} null while live. */
    public record Masukan(List<KueriKegiatan.TindakLanjut> putusanSebelumnya, List<KueriMutu.Temuan> temuan,
                          List<KueriMutu.BarisMonev> monev, List<KueriStrategi.BarisCapaian> capaian, List<Survei> survei,
                          List<KueriKewajiban.Baris> kewajiban, List<KueriKegiatan.TindakLanjut> lewatTenggat,
                          List<Perubahan> perubahan, OffsetDateTime dibekukanPada) {
    }

    static final List<String> BAGIAN = List.of("putusan_sebelumnya", "temuan", "monev", "capaian", "survei", "kewajiban",
        "lewat_tenggat", "perubahan");

    private final JdbcClient db;
    private final Clock jam;
    private final KueriMutu kueri;
    private final KueriStrategi strategi;
    private final KueriKegiatan kegiatan;
    private final KueriKewajiban kewajiban;
    private final ObjectMapper json;

    MasukanRtm(JdbcClient db, Clock jam, KueriMutu kueri, KueriStrategi strategi, KueriKegiatan kegiatan, KueriKewajiban kewajiban,
               ObjectMapper json) {
        this.db = db;
        this.jam = jam;
        this.kueri = kueri;
        this.strategi = strategi;
        this.kegiatan = kegiatan;
        this.kewajiban = kewajiban;
        this.json = json;
    }

    public Rtm rtm(UUID kegiatan) {
        return db.sql("""
                select r.kegiatan_id, k.judul, k.unit_id, k.mulai, lower(r.tinjauan) as tinjauan_mulai, upper(r.tinjauan) - 1 as tinjauan_sampai,
                       r.dibekukan_pada
                from rtm r join kegiatan k on k.id = r.kegiatan_id where r.kegiatan_id = ?""").param(kegiatan).query(Rtm.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("rtm_tidak_ada", "RTM " + kegiatan + " tidak ada."));
    }

    public List<Rtm> daftar() {
        return db.sql("""
                select r.kegiatan_id, k.judul, k.unit_id, k.mulai, lower(r.tinjauan) as tinjauan_mulai, upper(r.tinjauan) - 1 as tinjauan_sampai,
                       r.dibekukan_pada
                from rtm r join kegiatan k on k.id = r.kegiatan_id where k.dibatalkan_pada is null order by k.mulai desc""")
            .query(Rtm.class).list();
    }

    /** The RTM held before this one, if any. */
    public java.util.Optional<UUID> sebelumnya(UUID kegiatan) {
        return db.sql("""
                select r.kegiatan_id from rtm r join kegiatan k on k.id = r.kegiatan_id
                where k.dibatalkan_pada is null and k.mulai < (select mulai from kegiatan where id = ?)
                order by k.mulai desc limit 1""").param(kegiatan).query(UUID.class).optional();
    }

    public Masukan masukan(UUID kegiatanRtm) {
        Rtm r = rtm(kegiatanRtm);
        if (r.dibekukanPada() == null) {
            return hitung(r);
        }
        return new Masukan(baca(kegiatanRtm, "putusan_sebelumnya", KueriKegiatan.TindakLanjut.class),
            baca(kegiatanRtm, "temuan", KueriMutu.Temuan.class), baca(kegiatanRtm, "monev", KueriMutu.BarisMonev.class),
            baca(kegiatanRtm, "capaian", KueriStrategi.BarisCapaian.class), baca(kegiatanRtm, "survei", Survei.class),
            baca(kegiatanRtm, "kewajiban", KueriKewajiban.Baris.class), baca(kegiatanRtm, "lewat_tenggat", KueriKegiatan.TindakLanjut.class),
            baca(kegiatanRtm, "perubahan", Perubahan.class), r.dibekukanPada());
    }

    Masukan hitung(Rtm r) {
        LocalDate t = LocalDate.now(jam);
        List<KueriKegiatan.TindakLanjut> sebelumnya = sebelumnya(r.kegiatanId()).map(kegiatan::tindakLanjutKegiatan).orElse(List.of());
        List<KueriMutu.BarisMonev> monev = new ArrayList<>();
        List<KueriStrategi.BarisCapaian> capaian = new ArrayList<>();
        for (String p : periode(r)) {
            monev.addAll(kueri.monev(p));
            capaian.addAll(strategi.laporan(p, t));
        }
        return new Masukan(sebelumnya, kueri.temuanUntukRtm(r.tinjauanMulai(), r.tinjauanSampai()), monev, capaian, survei(r),
            kewajiban.laporan(r.tinjauanMulai(), r.tinjauanSampai()), kegiatan.tindakLanjutLewat(t), perubahan(r), null);
    }

    /** Periods of the standards' indicators that overlap the review period. */
    Set<String> periode(Rtm r) {
        Set<String> hasil = new LinkedHashSet<>();
        for (String[] x : pasanganStandar()) {
            id.ac.tazkia.tatakelola.strategi.PeriodeIndikator p = strategi.periode(x[0], x[1]);
            if (!p.akhir().isBefore(r.tinjauanMulai()) && !p.mulai().isAfter(r.tinjauanSampai())) {
                hasil.add(x[1]);
            }
        }
        return hasil;
    }

    /** (indicator, period) pairs with targets in a standards book. */
    List<String[]> pasanganStandar() {
        return db.sql("""
                select distinct t.indikator_kode, t.periode from target_indikator t
                join versi_rencana v on v.id = t.versi_rencana_id join rencana r on r.id = v.rencana_id
                where r.jenis = 'standar' and v.status <> 'batal' order by 1, 2""")
            .query((rs, i) -> new String[] {rs.getString(1), rs.getString(2)}).list();
    }

    private List<Survei> survei(Rtm r) {
        return db.sql("""
                select s.kegiatan_id, k.judul, s.kelompok, s.periode, s.populasi, s.responden,
                       round(100.0 * s.responden / s.populasi, 2) as tingkat,
                       (select tingkat_minimum from kebijakan_survei p where p.kelompok = s.kelompok and p.berlaku @> k.mulai) as minimum
                from survei s join kegiatan k on k.id = s.kegiatan_id
                where k.dibatalkan_pada is null and k.mulai between ? and ? order by k.mulai, s.kelompok""")
            .params(r.tinjauanMulai(), r.tinjauanSampai()).query(Survei.class).list();
    }

    private List<Perubahan> perubahan(Rtm r) {
        return db.sql("""
                select 'standar' as jenis, rc.kode || ' versi ' || v.nomor as uraian, lower(v.berlaku) as tanggal
                from versi_rencana v join rencana rc on rc.id = v.rencana_id
                where rc.jenis = 'standar' and v.berlaku is not null and lower(v.berlaku) between :a and :b
                union all
                select 'unit', 'Unit ' || (select nama from nama_unit_pada(u.id, lower(u.berlaku))) || ' dibentuk', lower(u.berlaku)
                from unit u where lower(u.berlaku) between :a and :b
                union all
                select 'unit', 'Unit ' || (select nama from nama_unit_pada(u.id, upper(u.berlaku) - 1)) || ' berakhir', upper(u.berlaku)
                from unit u where not upper_inf(u.berlaku) and upper(u.berlaku) between :a and :b
                union all
                select 'jabatan', 'Jabatan ' || (select nama from nama_jabatan_pada(j.id, lower(j.berlaku))) || ' dibentuk', lower(j.berlaku)
                from jabatan j where lower(j.berlaku) between :a and :b
                union all
                select 'jabatan', 'Jabatan ' || (select nama from nama_jabatan_pada(j.id, upper(j.berlaku) - 1)) || ' berakhir', upper(j.berlaku)
                from jabatan j where not upper_inf(j.berlaku) and upper(j.berlaku) between :a and :b
                order by 3, 1, 2""")
            .param("a", r.tinjauanMulai()).param("b", r.tinjauanSampai()).query(Perubahan.class).list();
    }

    /** Writes the snapshot (B6). */
    void simpan(UUID kegiatanRtm, Masukan m) {
        List<Object> isi = List.of(m.putusanSebelumnya(), m.temuan(), m.monev(), m.capaian(), m.survei(), m.kewajiban(), m.lewatTenggat(),
            m.perubahan());
        for (int i = 0; i < BAGIAN.size(); i++) {
            db.sql("insert into masukan_rtm (kegiatan_id, bagian, isi) values (?, ?, ?::jsonb)")
                .params(kegiatanRtm, BAGIAN.get(i), json.writeValueAsString(isi.get(i))).update();
        }
    }

    private <T> List<T> baca(UUID kegiatanRtm, String bagian, Class<T> jenis) {
        String isi = db.sql("select isi::text from masukan_rtm where kegiatan_id = ? and bagian = ?").params(kegiatanRtm, bagian)
            .query(String.class).optional()
            .orElseThrow(() -> new IllegalStateException("masukan RTM " + kegiatanRtm + " bagian " + bagian + " tidak tersimpan"));
        JavaType t = json.getTypeFactory().constructCollectionType(List.class, jenis);
        return json.readValue(isi, t);
    }
}
