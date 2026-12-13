package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Pola;
import id.ac.tazkia.tatakelola.bersama.Peran;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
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
     * number is null unless the viewer is the administrator or its signer. The viewer's two
     * parameters come first ({@link #pembaca}).
     */
    private static final String BARIS = """
        select n.id, n.teks, n.tanggal, case when b.terbaca then n.perihal end as perihal, b.status,
               o.nama as penandatangan, n.penandatangan_sebagai, n.asal, b.terbaca
        from nomor n join register r on r.id = n.register_id left join orang o on o.id = n.penandatangan_orang_id
        cross join lateral (select not n.perihal_tertutup or ?::boolean
                                or coalesce(n.penandatangan_orang_id = ?::uuid, false) as terbaca,
                                   case when n.dicabut_pada is null then n.status else 'dicabut' end as status) b
        """;

    private static List<Object> pembaca(Pengguna p) {
        return new ArrayList<>(java.util.Arrays.asList(p.boleh(Izin.LIHAT_NOMOR_TERTUTUP), p.orangId()));
    }

    public List<Baris> cari(Filter f, Pengguna pengguna) {
        StringBuilder sql = new StringBuilder(BARIS).append(" where true");
        List<Object> p = pembaca(pengguna);
        if (f.teks() != null && !f.teks().isBlank()) {
            sql.append(" and (n.teks ilike ? or (b.terbaca and n.perihal ilike ?))");
            p.add(Pola.memuat(f.teks()));
            p.add(Pola.memuat(f.teks()));
        }
        tambah(sql, p, "r.jenis", f.jenis());
        tambah(sql, p, "r.penerbit", f.penerbit());
        tambah(sql, p, "n.klas", f.klas());
        tambah(sql, p, "b.status", f.status());
        if (f.dari() != null) {
            sql.append(" and n.tanggal >= ?");
            p.add(f.dari());
        }
        if (f.sampai() != null) {
            sql.append(" and n.tanggal <= ?");
            p.add(f.sampai());
        }
        sql.append(" order by n.tanggal desc, r.jenis, r.penerbit, n.urut desc, n.sisipan desc nulls last limit 200");
        return db.sql(sql.toString()).params(p).query(Baris.class).list();
    }

    private static void tambah(StringBuilder sql, List<Object> p, String kolom, String nilai) {
        if (nilai != null && !nilai.isBlank()) {
            sql.append(" and ").append(kolom).append(" = ?");
            p.add(nilai);
        }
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
        List<Object> p = pembaca(pengguna);
        p.add(id);
        return db.sql(BARIS + " where n.merujuk_nomor_id = ? order by n.tanggal").params(p).query(Baris.class).list();
    }

    /** The application that asked for a numbered document (INT-29), if one did. */
    public java.util.Optional<String> aplikasiPengirim(UUID nomor) {
        return db.sql("""
                select a.nama from permintaan_naskah p join aplikasi a on a.id = p.aplikasi_id where p.nomor_id = ?""")
            .param(nomor).query(String.class).optional();
    }

    /** Reserved numbers without a file past the configured number of days (REG-22). */
    public List<Baris> cadanganTerlambat(Pengguna pengguna) {
        List<Object> p = pembaca(pengguna);
        p.add(LocalDate.now(jam).minusDays(pengaturan.batasCadanganHari()));
        return db.sql(BARIS + " where n.status = 'dicadangkan' and n.tanggal < ? order by n.tanggal")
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
}
