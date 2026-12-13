package id.ac.tazkia.tatakelola.surat;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Pola;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Lists and choices of the letter pages, as far as the person may read (L9). */
@Service
public class KueriSurat {

    public record Unit(UUID id, String nama) {
    }

    public record Penerbit(String kode, String nama) {
    }

    /** {@code tanggal}: of the letter, or the day the draft was started. */
    public record Ringkas(UUID id, JenisSurat jenis, String nomor, String perihal, boolean tertutup, String unit, String status,
                          LocalDate tanggal, boolean kembali) {
    }

    record Kembali(UUID id, JenisSurat jenis, String perihal, String alasan) {
    }

    public record Masuk(UUID id, JenisSurat jenis, String nomor, String perihal, boolean tertutup, String dari, LocalDate tanggal,
                        OffsetDateTime diterima, boolean dicabut) {
    }

    public record Lampiran(UUID id, String judul, String nama) {
    }

    public record NamaTujuan(String peran, String nama) {
    }

    private final JdbcClient db;
    private final Clock jam;

    KueriSurat(JdbcClient db, Clock jam) {
        this.db = db;
        this.jam = jam;
    }

    /** The units the person writes for: every one for the administrator (L5). */
    public List<Unit> unit(Pengguna p) {
        return db.sql("""
                select u.id, n.nama from unit u join unit_nama n on n.unit_id = u.id and n.berlaku @> :t::date
                where u.berlaku @> :t::date
                  and (cast(:admin as boolean) or boleh_catat_kegiatan(u.id, cast(:orang as uuid), :t::date))
                order by n.nama""")
            .param("t", hariIni()).param("admin", p.boleh(Izin.KELOLA_SURAT_SEMUA)).param("orang", p.orangId()).query(Unit.class).list();
    }

    /** Issuers of the type for a unit: officials of the unit and of those above it; any for the administrator. */
    public List<Penerbit> penerbit(UUID unit, JenisSurat jenis, Pengguna p) {
        return db.sql("""
                select p.kode, n.nama from penerbit p join jabatan_nama n on n.jabatan_id = p.jabatan_id and n.berlaku @> :t::date
                where p.berlaku @> :t::date
                  and (exists (select 1 from jenis_naskah j where j.kode = :jenis and j.semua_penerbit)
                       or exists (select 1 from izin_penerbit i where i.jenis = :jenis and i.penerbit = p.kode))
                  and (cast(:admin as boolean) or exists (
                       select 1 from jabatan_unit ju join jalur_unit(:unit, :t::date) x on x.unit_id = ju.unit_id
                       where ju.jabatan_id = p.jabatan_id and ju.berlaku @> :t::date))
                order by n.nama""")
            .param("t", hariIni()).param("jenis", jenis.name()).param("unit", unit).param("admin", p.boleh(Izin.KELOLA_SURAT_SEMUA))
            .query(Penerbit.class).list();
    }

    /** The letters by where they stand: {@link #TERBIT}, {@link #PROSES}, {@link #DRAF}, {@link #DICABUT}. */
    static final String TERBIT = "ditandatangani";
    static final String PROSES = "proses";
    static final String DRAF = "draf";
    static final String DICABUT = "dicabut";
    private static final String KELOMPOK =
        "case when s.status in ('diajukan', 'menunggu_tanda_tangan') then 'proses' else s.status end";

    /** Letters of the person's units; every one for the administrator. */
    private static final String MILIK = """
                s.status <> 'dibatalkan'
                and (cast(:admin as boolean) or boleh_catat_kegiatan(s.unit_id, cast(:orang as uuid), :t::date))
        """;

    private static final String RINGKAS = """
                select s.id, s.jenis, s.nomor_teks as nomor, s.perihal, s.tertutup,
                       (select nama from nama_unit_pada(s.unit_id, :t::date)) as unit, s.status,
                       coalesce(s.tanggal, (s.dibuat_pada at time zone :zona)::date) as tanggal,
                       s.status = 'draf' and s.alasan_kembali is not null as kembali
                from surat s where""" + " " + MILIK;

    private Map<String, Object> milik(Pengguna p) {
        Map<String, Object> m = new HashMap<>();
        m.put("t", hariIni());
        m.put("zona", jam.getZone().getId());
        m.put("admin", p.boleh(Izin.KELOLA_SURAT_SEMUA));
        m.put("orang", p.orangId());
        return m;
    }

    /** Letters of the person's units, the latest first. {@code status}, {@code jenis}, {@code teks}: null for any. */
    public List<Ringkas> daftar(Pengguna p, String status, String jenis, String teks) {
        Map<String, Object> m = milik(p);
        StringBuilder sql = new StringBuilder(RINGKAS);
        tambah(sql, m, "s.status = :status", "status", status);
        saring(sql, m, jenis, teks);
        return db.sql(sql.append(" order by s.dibuat_pada desc, s.id desc limit 200").toString()).params(m).query(Ringkas.class).list();
    }

    public Halaman<Ringkas> halaman(Pengguna p, String kelompok, String jenis, String teks, Integer tahun, Integer hal) {
        Map<String, Object> m = milik(p);
        StringBuilder sql = new StringBuilder(RINGKAS);
        tambah(sql, m, KELOMPOK + " = :kelompok", "kelompok", kelompok);
        saring(sql, m, jenis, teks);
        tambah(sql, m, "extract(year from " + TANGGAL + ") = :tahun", "tahun", tahun);
        return Halaman.ambil(db, sql.append(" order by " + TANGGAL + " desc, s.dibuat_pada desc, s.id desc").toString(), m, Ringkas.class, hal);
    }

    private static final String TANGGAL = "coalesce(s.tanggal, (s.dibuat_pada at time zone :zona)::date)";

    private static void saring(StringBuilder sql, Map<String, Object> m, String jenis, String teks) {
        tambah(sql, m, "s.jenis = :jenis", "jenis", jenis);
        tambah(sql, m, "(s.perihal ilike :teks or s.nomor_teks ilike :teks)", "teks", teks == null ? null : Pola.memuat(teks));
    }

    private static void tambah(StringBuilder sql, Map<String, Object> m, String syarat, String nama, Object nilai) {
        if (nilai != null) {
            sql.append(" and ").append(syarat);
            m.put(nama, nilai);
        }
    }

    /** How many stand in each group; a group without letters is absent. */
    public Map<String, Long> jumlah(Pengguna p) {
        Map<String, Long> hasil = new HashMap<>();
        db.sql("select " + KELOMPOK + " as k, count(*) as n from surat s where " + MILIK + " group by 1")
            .param("t", hariIni()).param("admin", p.boleh(Izin.KELOLA_SURAT_SEMUA)).param("orang", p.orangId())
            .query((rs, i) -> hasil.put(rs.getString("k"), rs.getLong("n"))).list();
        return hasil;
    }

    public List<Integer> tahun(Pengguna p) {
        return db.sql("select distinct extract(year from " + TANGGAL + ")::int from surat s where " + MILIK + " order by 1 desc")
            .params(milik(p)).query(Integer.class).list();
    }

    private static final String MASUK = """
                select s.id, s.jenis, s.nomor_teks as nomor, s.perihal, s.tertutup, s.penandatangan_sebutan as dari, s.tanggal,
                       s.ditandatangani_pada as diterima, s.status = 'dicabut' as dicabut
                from surat s
                where s.status in ('ditandatangani', 'dicabut') and %s""".formatted(AksesSurat.diterima());
    private static final String URUTAN_MASUK = " order by s.ditandatangani_pada desc, s.id desc";

    /** What was addressed to the person, the latest first. */
    public List<Masuk> masuk(Pengguna p, String teks) {
        Map<String, Object> m = new HashMap<>();
        m.put("orang", p.orangId());
        StringBuilder sql = new StringBuilder(MASUK);
        saring(sql, m, null, teks);
        return db.sql(sql.append(URUTAN_MASUK + " limit 200").toString()).params(m).query(Masuk.class).list();
    }

    public Halaman<Masuk> masuk(Pengguna p, String teks, String jenis, Integer tahun, Integer hal) {
        Map<String, Object> m = new HashMap<>();
        m.put("orang", p.orangId());
        StringBuilder sql = new StringBuilder(MASUK);
        saring(sql, m, jenis, teks);
        tambah(sql, m, "extract(year from s.tanggal) = :tahun", "tahun", tahun);
        return Halaman.ambil(db, sql.append(URUTAN_MASUK).toString(), m, Masuk.class, hal);
    }

    public List<Integer> tahunMasuk(Pengguna p) {
        return db.sql("select distinct extract(year from tanggal)::int from (" + MASUK + ") m order by 1 desc")
            .param("orang", p.orangId()).query(Integer.class).list();
    }

    /** Every letter the person may read that contains the text. */
    List<Ringkas> cari(Pengguna p, String teks, int batas) {
        return db.sql("""
                select s.id, s.jenis, s.nomor_teks as nomor, s.perihal, s.tertutup,
                       (select nama from nama_unit_pada(s.unit_id, :t::date)) as unit, s.status,
                       coalesce(s.tanggal, (s.dibuat_pada at time zone :zona)::date) as tanggal, false as kembali
                from surat s
                where s.status <> 'dibatalkan' and (cast(:admin as boolean) or %s) and (s.perihal ilike :teks or s.nomor_teks ilike :teks)
                order by s.dibuat_pada desc, s.id desc limit :batas""".formatted(AksesSurat.TERBACA))
            .param("t", hariIni()).param("zona", jam.getZone().getId()).param("admin", p.boleh(Izin.KELOLA_SURAT_SEMUA))
            .param("orang", p.orangId()).param("teks", Pola.memuat(teks)).param("batas", batas).query(Ringkas.class).list();
    }

    /** Drafts that came back to whoever submitted them. */
    List<Kembali> kembali(Pengguna p) {
        return db.sql("""
                select s.id, s.jenis, s.perihal, s.alasan_kembali as alasan from surat s where s.status = 'draf' and s.alasan_kembali is not null and s.diajukan_oleh = ? order by s.diubah_pada""")
            .param(p.akunId()).query(Kembali.class).list();
    }

    public List<Lampiran> lampiran(UUID surat) {
        return db.sql("select id, judul, berkas_nama as nama from lampiran_surat where surat_id = ? order by urutan").param(surat)
            .query(Lampiran.class).list();
    }

    public List<NamaTujuan> tujuan(UUID surat, LocalDate t) {
        return db.sql("select x.peran, " + LayananSurat.NAMA_TUJUAN + " as nama from tujuan_surat x where x.surat_id = :id order by x.urutan")
            .param("t", t).param("id", surat).query(NamaTujuan.class).list();
    }

    /** Who received it at the signature. */
    public List<String> penerima(UUID surat) {
        return db.sql("select o.nama from penerima_surat p join orang o on o.id = p.orang_id where p.surat_id = ? order by o.nama")
            .param(surat).query(String.class).list();
    }

    public String namaUnit(UUID unit) {
        return db.sql("select nama from nama_unit_pada(?, ?)").params(unit, hariIni()).query(String.class).single();
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }
}
