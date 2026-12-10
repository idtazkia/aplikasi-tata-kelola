package id.ac.tazkia.tatakelola.register;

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
                        String penandatanganSebagai, String asal) {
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

    public record PengelolaRiwayat(UUID id, String jenis, String penerbit, String pengelola, LocalDate mulai,
                                   LocalDate sampai, String keterangan) {
    }

    public record Koreksi(String kolom, String nilaiLama, String nilaiBaru, String alasan, java.time.OffsetDateTime waktu,
                          String oleh) {
    }

    /** One register's anomalies (REG-41). */
    public record Laporan(String register, int jumlah, List<String> celah, List<String> tanggalMundur) {
        public boolean bersih() {
            return celah.isEmpty() && tanggalMundur.isEmpty();
        }
    }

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

    private static final String BARIS = """
        select n.id, n.teks, n.tanggal, n.perihal, n.status, o.nama as penandatangan, n.penandatangan_sebagai, n.asal
        from nomor n join register r on r.id = n.register_id left join orang o on o.id = n.penandatangan_orang_id
        """;

    public List<Baris> cari(Filter f) {
        StringBuilder sql = new StringBuilder(BARIS).append(" where true");
        List<Object> p = new ArrayList<>();
        if (f.teks() != null && !f.teks().isBlank()) {
            sql.append(" and (n.teks ilike ? or n.perihal ilike ?)");
            p.add("%" + f.teks().strip() + "%");
            p.add("%" + f.teks().strip() + "%");
        }
        tambah(sql, p, "r.jenis", f.jenis());
        tambah(sql, p, "r.penerbit", f.penerbit());
        tambah(sql, p, "n.klas", f.klas());
        tambah(sql, p, "n.status", f.status());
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
        String pola = "%" + teks.strip() + "%";
        return db.sql("""
                select id, teks, tanggal, perihal, sumber, masalah, kelompok_konflik from nomor_arsip
                where teks ilike ? or perihal ilike ? order by tanggal nulls last, teks""")
            .params(pola, pola).query(Arsip.class).list();
    }

    public List<Baris> dirujukOleh(UUID id) {
        return db.sql(BARIS + " where n.merujuk_nomor_id = ? order by n.tanggal").param(id).query(Baris.class).list();
    }

    /** Reserved numbers without a file past the configured number of days (REG-22). */
    public List<Baris> cadanganTerlambat() {
        return db.sql(BARIS + " where n.status = 'dicadangkan' and n.tanggal < ? order by n.tanggal")
            .param(LocalDate.now(jam).minusDays(pengaturan.batasCadanganHari())).query(Baris.class).list();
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

    /**
     * Gaps without a cancelled number, and ordinary numbers dated before the one before them
     * (REG-41). Duplicates and unknown codes cannot be stored, so they are not searched for.
     */
    public List<Laporan> laporan() {
        record R(UUID id, String jenis, String penerbit, int tahun) {}
        record N(int urut, String sisipan, LocalDate tanggal, String teks) {}
        List<Laporan> hasil = new ArrayList<>();
        for (R r : db.sql("select id, jenis, penerbit, tahun from register order by tahun desc, jenis, penerbit")
                .query(R.class).list()) {
            List<N> semua = db.sql("select urut, sisipan, tanggal, teks from nomor where register_id = ? order by urut, sisipan nulls first")
                .param(r.id()).query(N.class).list();
            List<String> celah = new ArrayList<>();
            List<String> mundur = new ArrayList<>();
            int harap = 1;
            N sebelum = null;
            for (N n : semua) {
                if (n.sisipan() != null) {
                    continue;
                }
                for (int u = harap; u < n.urut(); u++) {
                    celah.add("%03d".formatted(u));
                }
                harap = n.urut() + 1;
                if (sebelum != null && n.tanggal().isBefore(sebelum.tanggal())) {
                    mundur.add("%s (%s) sesudah %s (%s)".formatted(n.teks(), n.tanggal(), sebelum.teks(), sebelum.tanggal()));
                }
                sebelum = n;
            }
            hasil.add(new Laporan("%s-%s %d".formatted(r.jenis(), r.penerbit(), r.tahun()), semua.size(), celah, mundur));
        }
        return hasil;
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

    public List<PengelolaRiwayat> riwayatPengelola() {
        return db.sql("""
                select id, jenis, penerbit, pengelola, lower(berlaku) as mulai, upper(berlaku) - 1 as sampai, keterangan
                from pengelola_register order by jenis, penerbit nulls first, lower(berlaku)""")
            .query(PengelolaRiwayat.class).list();
    }
}
