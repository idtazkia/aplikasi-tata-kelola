package id.ac.tazkia.tatakelola.kewajiban;

import id.ac.tazkia.tatakelola.bersama.CatatanTidakAda;
import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Pola;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Reading obligations and occurrences (OBL-40 to OBL-42; design section 6). Every employee reads
 * them; the state of an occurrence is computed on the date asked (A4).
 */
@Component
public class KueriKewajiban {

    /** An obligation version, its owner, scope, and schedule in words. */
    public record Kewajiban(UUID id, String kode, String judul, String sumber, String jenisKegiatan, String pemilik,
                            String cakupan, String jadwal, int hariSebelum, int hariIngat, LocalDate mulai, LocalDate sampai,
                            String alasanTutup) {
    }

    public record JatuhTempo(UUID id, UUID kewajibanId, String kode, String judul, String jenisKegiatan, UUID unitId,
                             String unit, String periode, LocalDate tanggal, UUID kegiatanId, String status,
                             LocalDate ditutupTanggal, String alasanTutup, String asal) {
        public String rujukan() {
            return Rujukan.dari("kewajiban", id);
        }
    }

    /** Per obligation and unit, the count of occurrences in each state (OBL-41). */
    public record Baris(String kode, String judul, UUID unitId, String unit, int terpenuhi, int terlambat, int terlewat, int ditutup,
                        int berjalan) {
    }

    public record Kalender(String tahunAkademik, LocalDate berlakuSejak, UUID naskahId, UUID kegiatanId,
                           Map<String, Map<String, LocalDate>> tanggal) {
    }

    private static final String JATUH_TEMPO = """
        select j.id, j.kewajiban_id, j.kode, w.judul, w.jenis_kegiatan, j.unit_id,
               (select nama from nama_unit_pada(j.unit_id, j.tanggal)) as unit, j.periode, j.tanggal, j.kegiatan_id,
               status_jatuh_tempo(j.id, :t) as status, j.ditutup_tanggal, j.alasan_tutup, j.asal
        from jatuh_tempo j join kewajiban w on w.id = j.kewajiban_id
        """;

    private final JdbcClient db;
    private final Clock jam;

    private final KueriKegiatan kegiatan;

    KueriKewajiban(JdbcClient db, Clock jam, KueriKegiatan kegiatan) {
        this.kegiatan = kegiatan;
        this.db = db;
        this.jam = jam;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    public List<Kewajiban> daftar(LocalDate t) {
        return db.sql(KEWAJIBAN + " where w.berlaku @> :t order by w.kode").param("t", t).query(Kewajiban.class).list();
    }

    /** Obligations in force on a date, by words of the title or source and by a unit they apply to; a null filter is absent. */
    public Halaman<Kewajiban> cari(LocalDate t, String teks, UUID unit, Integer hal) {
        Map<String, Object> q = new LinkedHashMap<>(Map.of("t", t));
        StringBuilder sql = new StringBuilder(KEWAJIBAN).append(" where w.berlaku @> :t");
        if (teks != null) {
            sql.append(" and (w.judul ilike :teks or w.sumber ilike :teks)");
            q.put("teks", Pola.memuat(teks));
        }
        if (unit != null) {
            sql.append(" and (w.unit_id = :unit or w.jenis_unit_id = (select jenis_unit_id from unit where id = :unit))");
            q.put("unit", unit);
        }
        return Halaman.ambil(db, sql.append(" order by w.judul, w.kode").toString(), q, Kewajiban.class, hal);
    }

    /** The latest version of every obligation not closed, also one that starts later. */
    public List<Kewajiban> belumDitutup() {
        return db.sql(KEWAJIBAN + " where upper(w.berlaku) is null order by w.judul, w.kode").param("t", hariIni())
            .query(Kewajiban.class).list();
    }

    /** Every version of an obligation, oldest first (OBL-03). */
    public List<Kewajiban> riwayat(String kode) {
        return db.sql(KEWAJIBAN + " where w.kode = :kode order by lower(w.berlaku)").param("t", hariIni()).param("kode", kode)
            .query(Kewajiban.class).list();
    }

    public JatuhTempo jatuhTempo(UUID id) {
        return db.sql(JATUH_TEMPO + " where j.id = :id").param("t", hariIni()).param("id", id).query(JatuhTempo.class)
            .optional().orElseThrow(() -> new CatatanTidakAda("rujukan tidak ada: kewajiban:" + id));
    }

    /** An obligation version's raw terms, to fill the change form. */
    public LayananKewajiban.Isian isian(UUID versi) {
        return db.sql("""
                select kode, judul, sumber, jenis_kegiatan, pemilik, jabatan_id, fungsi, unit_id, jenis_unit_id, hari_sebelum,
                       hari_ingat, tempat, moda, jadwal, periode, bulan_ke, hari_ke, acuan, geser_hari, bulan_interval,
                       tanggal_pertama, kewajiban_sebelum, hari_kerja, dijadwalkan_sejak
                from kewajiban where id = ?""").param(versi).query(LayananKewajiban.Isian.class).single();
    }

    /** The occurrences of an obligation, latest first. */
    public List<JatuhTempo> perKode(String kode) {
        return db.sql(PER_KODE).param("t", hariIni()).param("kode", kode).query(JatuhTempo.class).list();
    }

    public Halaman<JatuhTempo> halamanPerKode(String kode, Integer hal) {
        return Halaman.ambil(db, PER_KODE, Map.of("t", hariIni(), "kode", kode), JatuhTempo.class, hal);
    }

    private static final String PER_KODE = JATUH_TEMPO + " where j.kode = :kode order by j.tanggal desc, unit, j.id";

    /**
     * Activities the account may link to an occurrence (the rule of {@link LayananKewajiban#tautkan}): of its
     * type and unit, not cancelled, not yet fulfilling another occurrence.
     */
    public List<KueriKegiatan.Ringkas> dapatDitautkan(JatuhTempo j, UUID akun) {
        Set<UUID> terpakai = Set.copyOf(db.sql("select kegiatan_id from jatuh_tempo where kegiatan_id is not null")
            .query(UUID.class).list());
        return kegiatan.cari(new KueriKegiatan.Kriteria(j.jenisKegiatan(), j.unitId(), false, null, null, null, null, null)).stream()
            .filter(k -> !k.status().equals("batal") && !terpakai.contains(k.id())
                && kegiatan.bolehCatatKegiatan(k.id(), akun, hariIni())).toList();
    }

    public record Fungsi(String kode, String nama) {
    }

    public List<Fungsi> fungsi() {
        return db.sql("select kode, nama from fungsi order by nama").query(Fungsi.class).list();
    }

    /** The names of an occurrence's owners today (R3). */
    public List<String> namaPemilik(UUID jatuhTempo) {
        LocalDate t = hariIni();
        return db.sql("""
                select o.nama from jatuh_tempo j cross join lateral pemilik_kewajiban(j.kewajiban_id, j.unit_id, ?) p
                join orang o on o.id = p.orang_id where j.id = ? order by p.kepala desc, o.nama""").params(t, jatuhTempo)
            .query(String.class).list();
    }

    /** Occurrences due in a range, by unit, owner, and state; any filter may be absent (OBL-40). */
    public List<JatuhTempo> kalender(LocalDate dari, LocalDate sampai, UUID unit, UUID pemilik, String status) {
        Map<String, Object> q = new LinkedHashMap<>();
        return db.sql(susun(dari, sampai, null, unit, pemilik, status, q)).params(q).query(JatuhTempo.class).list();
    }

    public Halaman<JatuhTempo> halamanKalender(LocalDate dari, LocalDate sampai, String kode, UUID unit, String status, Integer hal) {
        Map<String, Object> q = new LinkedHashMap<>();
        return Halaman.ambil(db, susun(dari, sampai, kode, unit, null, status, q), q, JatuhTempo.class, hal);
    }

    /** An obligation by its code, with the title it has now. */
    public record Pilihan(String kode, String judul) {
    }

    public List<Pilihan> pilihan() {
        return db.sql("select distinct on (kode) kode, judul from kewajiban order by kode, lower(berlaku) desc").query(Pilihan.class)
            .list().stream().sorted(Comparator.comparing(Pilihan::judul)).toList();
    }

    /** {@code status} is a state, or {@code belum_selesai} for the two that wait for an activity. */
    private String susun(LocalDate dari, LocalDate sampai, String kode, UUID unit, UUID pemilik, String status, Map<String, Object> q) {
        StringBuilder sql = new StringBuilder(JATUH_TEMPO).append(" where j.tanggal between :dari and :sampai");
        q.put("t", hariIni());
        q.put("dari", dari);
        q.put("sampai", sampai);
        if (kode != null) {
            sql.append(" and j.kode = :kode");
            q.put("kode", kode);
        }
        if (unit != null) {
            sql.append(" and j.unit_id = :unit");
            q.put("unit", unit);
        }
        if (pemilik != null) {
            sql.append(" and :orang in (select orang_id from pemilik_kewajiban(j.kewajiban_id, j.unit_id, :t))");
            q.put("orang", pemilik);
        }
        if ("belum_selesai".equals(status)) {
            sql.append(" and status_jatuh_tempo(j.id, :t) in ('menunggu', 'berjalan')");
        } else if (status != null) {
            sql.append(" and status_jatuh_tempo(j.id, :t) = :status");
            q.put("status", status);
        }
        return sql.append(" order by j.tanggal, w.judul, unit, j.id").toString();
    }

    /** A person's own occurrences not yet settled, and those settled in the last 90 days (OBL-40). */
    public List<JatuhTempo> milik(UUID orang) {
        LocalDate t = hariIni();
        return db.sql(JATUH_TEMPO + """
                 where :orang in (select orang_id from pemilik_kewajiban(j.kewajiban_id, j.unit_id, :t))
                   and (status_jatuh_tempo(j.id, :t) in ('menunggu', 'berjalan', 'terlewat') or j.tanggal >= :batas)
                 order by j.tanggal""").param("t", t).param("orang", orang).param("batas", t.minusDays(90))
            .query(JatuhTempo.class).list();
    }

    /** The report of a period (OBL-41): occurrences due in it, per obligation and unit. */
    public List<Baris> laporan(LocalDate dari, LocalDate sampai) {
        return db.sql("""
                select j.kode, w.judul, j.unit_id,
                       (array_agg((select nama from nama_unit_pada(j.unit_id, j.tanggal)) order by j.tanggal desc))[1] as unit,
                       count(*) filter (where s = 'terpenuhi')::int as terpenuhi,
                       count(*) filter (where s = 'terlambat')::int as terlambat,
                       count(*) filter (where s = 'terlewat')::int as terlewat,
                       count(*) filter (where s = 'ditutup')::int as ditutup,
                       count(*) filter (where s in ('menunggu', 'berjalan'))::int as berjalan
                from jatuh_tempo j join kewajiban w on w.id = j.kewajiban_id
                cross join lateral status_jatuh_tempo(j.id, ?) s
                where j.tanggal between ? and ?
                group by j.kode, w.judul, j.unit_id order by j.kode, unit""").params(hariIni(), dari, sampai)
            .query(Baris.class).list();
    }

    /** Every calendar of every academic year, the version in force of each year first (TK-25). */
    public List<Kalender> kalenderAkademik() {
        return db.sql("""
                select id, tahun_akademik, berlaku_sejak, naskah_id, kegiatan_id
                from kalender_akademik order by tahun_akademik desc, berlaku_sejak desc, id desc""")
            .query((rs, i) -> {
                UUID id = rs.getObject("id", UUID.class);
                Map<String, Map<String, LocalDate>> tanggal = new LinkedHashMap<>();
                db.sql("select semester, acuan, tanggal from tanggal_kalender where kalender_id = ? order by tanggal")
                    .param(id).query((r, j) -> {
                        tanggal.computeIfAbsent(r.getString(1), x -> new LinkedHashMap<>())
                            .put(r.getString(2), r.getObject(3, LocalDate.class));
                        return null;
                    }).list();
                return new Kalender(rs.getString("tahun_akademik"), rs.getObject("berlaku_sejak", LocalDate.class),
                    rs.getObject("naskah_id", UUID.class), rs.getObject("kegiatan_id", UUID.class), tanggal);
            }).list();
    }

    public record Libur(LocalDate tanggal, String keterangan) {
    }

    public record TahunLibur(int tahun, String dasar, List<Libur> hari) {
    }

    public List<TahunLibur> libur() {
        return db.sql("select tahun, dasar from tahun_libur order by tahun desc").query((rs, i) -> new TahunLibur(
            rs.getInt(1), rs.getString(2), db.sql("select tanggal, keterangan from hari_libur where tahun = ? order by tanggal")
                .param(rs.getInt(1)).query(Libur.class).list())).list();
    }

    /** Whoever carries quality assurance for the institution on a date keeps the list (R4). */
    public boolean pembawaMutuInstitusi(UUID akun, LocalDate t) {
        return db.sql("""
                select exists (select 1 from akun a, unit u join jenis_unit ju on ju.id = u.jenis_unit_id
                               where a.id = ? and ju.kode = 'institusi' and u.berlaku @> ?::date
                                 and a.orang_id in (select orang_id from pembawa_fungsi('penjaminan_mutu', u.id, ?)))""")
            .params(akun, t, t).query(Boolean.class).single();
    }

    private static final String KEWAJIBAN = """
        select w.id, w.kode, w.judul, w.sumber, w.jenis_kegiatan,
               case w.pemilik when 'jabatan' then (select nama from jabatan_nama n where n.jabatan_id = w.jabatan_id
                                                   and n.berlaku @> least(:t, coalesce(upper(w.berlaku) - 1, :t)) limit 1)
                              when 'fungsi' then 'Pembawa fungsi ' || (select nama from fungsi f where f.kode = w.fungsi)
                              else 'Kepala unit' end as pemilik,
               case when w.unit_id is not null then (select nama from unit_nama n where n.unit_id = w.unit_id
                                                     order by lower(n.berlaku) desc limit 1)
                    else 'Setiap ' || (select nama from jenis_unit j where j.id = w.jenis_unit_id) end as cakupan,
               case w.jadwal
                   when 'kalender' then case w.periode
                       when 'tahun' then 'Setiap tahun, ' || w.hari_ke || ' ' || (array['Januari', 'Februari', 'Maret', 'April',
                           'Mei', 'Juni', 'Juli', 'Agustus', 'September', 'Oktober', 'November', 'Desember'])[w.bulan_ke]
                       when 'bulan' then 'Setiap bulan, tanggal ' || w.hari_ke
                       else 'Setiap ' || w.periode || ', tanggal ' || w.hari_ke || ' bulan ke-' || w.bulan_ke || ' ' || w.periode end
                   when 'akademik' then
                       (case when w.geser_hari = 0 then 'Pada '
                             else abs(w.geser_hari) || ' hari ' || (case when w.geser_hari < 0 then 'sebelum ' else 'sesudah ' end) end)
                       || (case w.acuan when 'mulai_semester' then 'awal semester' when 'mulai_kuliah' then 'awal perkuliahan'
                                        when 'uts' then 'ujian tengah semester' when 'uas' then 'ujian akhir semester'
                                        else 'akhir semester' end)
                       || ', setiap semester'
                   when 'interval' then 'Setiap ' || w.bulan_interval || ' bulan sesudah terakhir dipenuhi'
                   else w.geser_hari || (case when w.hari_kerja then ' hari kerja' else ' hari' end) || ' sesudah '
                        || (select p.judul from kewajiban p where p.kode = w.kewajiban_sebelum order by lower(p.berlaku) desc limit 1)
                        || ' dipenuhi' end as jadwal,
               w.hari_sebelum, w.hari_ingat, lower(w.berlaku) as mulai, upper(w.berlaku) as sampai, w.alasan_tutup
        from kewajiban w
        """;
}
