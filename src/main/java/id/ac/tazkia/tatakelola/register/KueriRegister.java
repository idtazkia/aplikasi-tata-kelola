package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Pola;
import id.ac.tazkia.tatakelola.bersama.Peran;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Reading the register: search (REG-40), warnings (REG-22), report (REG-41), lists for forms. */
@Component
public class KueriRegister {

    public record Baris(UUID id, String teks, LocalDate tanggal, String perihal, String status, String penandatangan,
                        String penandatanganSebagai, String asal, boolean terbaca) {
    }

    public record Arsip(UUID id, String teks, LocalDate tanggal, String perihal, String sumber, String masalah,
                        Integer kelompokKonflik) {
    }

    public record Kode(String kode, String nama) {
    }

    public record KodeRiwayat(String kode, String nama, LocalDate mulai, LocalDate sampai) {
    }

    public record PenerbitRiwayat(String kode, String jabatan, LocalDate mulai, LocalDate sampai) {
    }

    public record Koreksi(String kolom, String nilaiLama, String nilaiBaru, String alasan, java.time.OffsetDateTime waktu,
                          String oleh) {
    }

    /** One register's anomalies (REG-41). */
    public record Filter(String teks, String jenis, String penerbit, String klas, String status, LocalDate dari,
                         LocalDate sampai) {
    }

    private final JdbcClient db;
    private final Clock jam;
    private final PengaturanRegister pengaturan;

    KueriRegister(JdbcClient db, Clock jam, PengaturanRegister pengaturan) {
        this.db = db;
        this.jam = jam;
        this.pengaturan = pengaturan;
    }

    /**
     * Numbers as one viewer may read them (Module 11 design section 3): the subject of a closed
     * number is null unless the viewer is the administrator or its signer ({@link #pembaca}).
     */
    private static final String BARIS = """
        select n.id, n.teks, n.tanggal, case when b.terbaca then n.perihal end as perihal, b.status,
               o.nama as penandatangan, n.penandatangan_sebagai, n.asal, b.terbaca
        from nomor n join register r on r.id = n.register_id left join orang o on o.id = n.penandatangan_orang_id
        cross join lateral (select not n.perihal_tertutup or :semua
                                or coalesce(n.penandatangan_orang_id = cast(:orang as uuid), false) as terbaca,
                                   case when n.dicabut_pada is null then n.status else 'dicabut' end as status) b
        """;

    private static Map<String, Object> pembaca(Pengguna p) {
        Map<String, Object> m = new HashMap<>();
        m.put("semua", p.boleh(Izin.LIHAT_NOMOR_TERTUTUP));
        m.put("orang", p.orangId());
        return m;
    }

    public List<Baris> cari(Filter f, Pengguna pengguna) {
        Map<String, Object> p = pembaca(pengguna);
        return db.sql(saring(f, p) + " limit 200").params(p).query(Baris.class).list();
    }

    public Halaman<Baris> halaman(Filter f, Pengguna pengguna, Integer hal) {
        Map<String, Object> p = pembaca(pengguna);
        return Halaman.ambil(db, saring(f, p), p, Baris.class, hal);
    }

    private static String saring(Filter f, Map<String, Object> p) {
        StringBuilder sql = new StringBuilder(BARIS).append(" where true");
        if (f.teks() != null && !f.teks().isBlank()) {
            sql.append(" and (n.teks ilike :teks or (b.terbaca and n.perihal ilike :teks))");
            p.put("teks", Pola.memuat(f.teks()));
        }
        tambah(sql, p, "r.jenis", "jenis", f.jenis());
        tambah(sql, p, "r.penerbit", "penerbit", f.penerbit());
        tambah(sql, p, "n.klas", "klas", f.klas());
        tambah(sql, p, "b.status", "status", f.status());
        if (f.dari() != null) {
            sql.append(" and n.tanggal >= :dari");
            p.put("dari", f.dari());
        }
        if (f.sampai() != null) {
            sql.append(" and n.tanggal <= :sampai");
            p.put("sampai", f.sampai());
        }
        return sql.append(" order by n.tanggal desc, r.jenis, r.penerbit, n.urut desc, n.sisipan desc nulls last, n.id").toString();
    }

    private static void tambah(StringBuilder sql, Map<String, Object> p, String kolom, String nama, String nilai) {
        if (nilai != null && !nilai.isBlank()) {
            sql.append(" and ").append(kolom).append(" = :").append(nama);
            p.put(nama, nilai);
        }
    }

    public long jumlahNomor() {
        return db.sql("select count(*) from nomor").query(Long.class).single();
    }

    public long jumlahArsip() {
        return db.sql("select count(*) from nomor_arsip").query(Long.class).single();
    }

    public List<Integer> tahunArsip() {
        return db.sql("select distinct extract(year from tanggal)::int from nomor_arsip where tanggal is not null order by 1 desc")
            .query(Integer.class).list();
    }

    /** The archive, the newest first; a number whose date could not be read comes last. */
    public Halaman<Arsip> arsip(String teks, Integer tahun, Integer hal) {
        Map<String, Object> p = new HashMap<>();
        StringBuilder sql = new StringBuilder("""
                select id, teks, tanggal, perihal, sumber, masalah, kelompok_konflik from nomor_arsip where true""");
        if (teks != null && !teks.isBlank()) {
            sql.append(" and (teks ilike :teks or perihal ilike :teks)");
            p.put("teks", Pola.memuat(teks));
        }
        if (tahun != null) {
            sql.append(" and extract(year from tanggal) = :tahun");
            p.put("tahun", tahun);
        }
        return Halaman.ambil(db, sql.append(" order by tanggal desc nulls last, teks nulls last, id").toString(), p, Arsip.class, hal);
    }

    /** Numbers of decrees that may put a controlled document into force (REG-31). */
    public List<Baris> keputusan(Pengguna pengguna) {
        return db.sql(BARIS + " where r.jenis = 'SK' and b.status in ('dicadangkan', 'ditetapkan') order by n.tanggal desc, n.urut desc, n.id")
            .params(pembaca(pengguna)).query(Baris.class).list();
    }

    /** Whether the sequence continues after this number, so that another may stand between (REG-15). */
    public boolean adaSesudahnya(UUID id) {
        return db.sql("""
                select exists (select 1 from nomor n join nomor b on b.register_id = n.register_id and b.urut = n.urut + 1
                               and b.sisipan is null where n.id = ?)""").param(id).query(Boolean.class).single();
    }

    public List<Arsip> cariArsip(String teks) {
        if (teks == null || teks.isBlank()) {
            return List.of();
        }
        String pola = Pola.memuat(teks);
        return db.sql("""
                select id, teks, tanggal, perihal, sumber, masalah, kelompok_konflik from nomor_arsip
                where teks ilike ? or perihal ilike ? order by tanggal nulls last, teks""")
            .params(pola, pola).query(Arsip.class).list();
    }

    public List<Baris> dirujukOleh(UUID id, Pengguna pengguna) {
        Map<String, Object> p = pembaca(pengguna);
        p.put("id", id);
        return db.sql(BARIS + " where n.merujuk_nomor_id = :id order by n.tanggal").params(p).query(Baris.class).list();
    }

    /** The application that asked for a numbered document (INT-29), if one did. */
    public java.util.Optional<String> aplikasiPengirim(UUID nomor) {
        return db.sql("""
                select a.nama from permintaan_naskah p join aplikasi a on a.id = p.aplikasi_id where p.nomor_id = ?""")
            .param(nomor).query(String.class).optional();
    }

    /** Reserved numbers without a file past the configured number of days (REG-22). */
    public List<Baris> cadanganTerlambat(Pengguna pengguna) {
        Map<String, Object> p = pembaca(pengguna);
        p.put("batas", LocalDate.now(jam).minusDays(pengaturan.batasCadanganHari()));
        return db.sql(BARIS + " where n.status = 'dicadangkan' and n.tanggal < :batas order by n.tanggal, n.id")
            .params(p).query(Baris.class).list();
    }

    public int jumlahCadanganTerlambat() {
        return db.sql("select count(*) from nomor where status = 'dicadangkan' and tanggal < ?")
            .param(LocalDate.now(jam).minusDays(pengaturan.batasCadanganHari())).query(Integer.class).single();
    }

    public List<Koreksi> koreksi(UUID nomor) {
        return db.sql("""
                select k.kolom, k.nilai_lama, k.nilai_baru, k.alasan, k.waktu, coalesce(o.nama, 'Administrator instalasi') as oleh
                from koreksi k join akun a on a.id = k.dibuat_oleh left join orang o on o.id = a.orang_id
                where k.tabel = 'nomor' and k.baris_id = ? and k.kolom = 'teks' order by k.waktu""")
            .param(nomor).query(Koreksi.class).list();
    }

    // --- lists in force today, for the forms

    public List<Kode> jenis() {
        return kodeBerlaku("jenis_naskah");
    }

    public List<Kode> klasifikasi() {
        return kodeBerlaku("klasifikasi");
    }

    public List<Kode> subjenis() {
        return kodeBerlaku("subjenis_surat");
    }

    public List<Kode> jenisDokumen() {
        return kodeBerlaku("jenis_dokumen");
    }

    public List<Kode> penerbit() {
        return db.sql("""
                select p.kode, jn.nama from penerbit p
                join jabatan_nama jn on jn.jabatan_id = p.jabatan_id and jn.berlaku @> ?::date
                where p.berlaku @> ?::date order by p.kode""")
            .params(LocalDate.now(jam), LocalDate.now(jam)).query(Kode.class).list();
    }

    /** Issuers that may issue {@code jenis} today: the ones worth offering in a form. */
    public List<Kode> penerbit(String jenis) {
        return db.sql("""
                select p.kode, jn.nama from penerbit p
                join jabatan_nama jn on jn.jabatan_id = p.jabatan_id and jn.berlaku @> :t::date
                where p.berlaku @> :t::date
                  and ((select semua_penerbit from jenis_naskah where kode = :jenis)
                       or exists (select 1 from izin_penerbit i where i.jenis = :jenis and i.penerbit = p.kode))
                order by p.kode""")
            .param("t", LocalDate.now(jam)).param("jenis", jenis).query(Kode.class).list();
    }

    private List<Kode> kodeBerlaku(String tabel) {
        return db.sql("select kode, nama from " + tabel + " where berlaku @> ?::date order by kode")
            .param(LocalDate.now(jam)).query(Kode.class).list();
    }

    // --- with history, for the code pages

    public List<KodeRiwayat> riwayat(String tabel) {
        if (!List.of("jenis_naskah", "klasifikasi", "subjenis_surat", "jenis_dokumen").contains(tabel)) {
            throw new IllegalArgumentException("Daftar kode tidak dikenal: " + tabel);
        }
        return db.sql("select kode, nama, lower(berlaku) as mulai, upper(berlaku) - 1 as sampai from " + tabel
                + " order by kode").query(KodeRiwayat.class).list();
    }

    public List<PenerbitRiwayat> riwayatPenerbit() {
        return db.sql("""
                select p.kode, jn.nama as jabatan, lower(p.berlaku) as mulai, upper(p.berlaku) - 1 as sampai
                from penerbit p
                join lateral (select nama from jabatan_nama where jabatan_id = p.jabatan_id
                              order by lower(berlaku) desc limit 1) jn on true
                order by p.kode""").query(PenerbitRiwayat.class).list();
    }

    public record IzinPenerbit(String jenis, String nama, List<String> penerbit) {
    }

    /** Document types that only some issuers may issue, with those issuers (REG-04). */
    public List<IzinPenerbit> izin() {
        record B(String jenis, String nama, String penerbit) {}
        Map<String, IzinPenerbit> hasil = new LinkedHashMap<>();
        for (B b : db.sql("""
                select j.kode as jenis, j.nama, i.penerbit from jenis_naskah j left join izin_penerbit i on i.jenis = j.kode
                where not j.semua_penerbit order by j.kode, i.penerbit""").query(B.class).list()) {
            IzinPenerbit i = hasil.computeIfAbsent(b.jenis(), k -> new IzinPenerbit(b.jenis(), b.nama(), new ArrayList<>()));
            if (b.penerbit() != null) {
                i.penerbit().add(b.penerbit());
            }
        }
        return List.copyOf(hasil.values());
    }
}
