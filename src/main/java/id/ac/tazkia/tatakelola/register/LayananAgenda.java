package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Pola;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Incoming documents with their agenda numbers (REG-30) and controlled documents with their
 * codes and revisions (REG-31). Both sequences take a transaction-scoped lock per sequence, so
 * two entries at the same moment never get the same number (design, section 8).
 */
@Service
public class LayananAgenda {

    public record Masuk(String nomorAsli, String pengirim, LocalDate tanggalNaskah, LocalDate diterima, String perihal,
                        String rujukanDokumen) {
    }

    public record BarisMasuk(UUID id, String agenda, String nomorAsli, String pengirim, LocalDate tanggalNaskah,
                             LocalDate diterima, String perihal) {
    }

    public record Dokumen(UUID id, String kode, String judul, int rev, String nomorTerakhir) {
    }

    public record Revisi(int rev, String nomor, LocalDate tanggal) {
    }

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;

    LayananAgenda(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
    }

    /** Records an incoming document; returns its agenda number, e.g. {@code M-2027-004}. */
    public String catatMasuk(Masuk m) {
        if (m.diterima() == null || m.diterima().isAfter(LocalDate.now(jam))) {
            throw new PerubahanDitolak("tanggal_masa_depan", "Isi tanggal diterima, hari ini atau sebelumnya.");
        }
        wajib(m.pengirim(), "pengirim_wajib", "Isi pengirim naskah.");
        wajib(m.perihal(), "perihal_wajib", "Isi perihal naskah.");
        return jalankan(() -> {
            int tahun = m.diterima().getYear();
            db.sql("select pg_advisory_xact_lock(hashtext('naskah_masuk'), ?)").param(tahun).query().singleRow();
            int urut = db.sql("select coalesce(max(urut), 0) + 1 from naskah_masuk where tahun = ?").param(tahun)
                .query(Integer.class).single();
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into naskah_masuk (id, tahun, urut, nomor_asli, pengirim, tanggal_naskah, diterima, perihal,
                                              rujukan_dokumen)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, tahun, urut, kosongNull(m.nomorAsli()), m.pengirim().strip(), m.tanggalNaskah(), m.diterima(),
                    m.perihal().strip(), kosongNull(m.rujukanDokumen()))
                .update();
            String agenda = agenda(tahun, urut);
            jejak.catat("catat_naskah_masuk", Peran.ADMIN_ORGANISASI, "naskah_masuk", id,
                agenda + ": " + m.pengirim().strip() + ", " + m.perihal().strip());
            return agenda;
        });
    }

    public List<BarisMasuk> masuk(int tahun) {
        return db.sql("""
                select id, 'M-' || tahun || '-' || lpad(urut::text, 3, '0') as agenda, nomor_asli, pengirim,
                       tanggal_naskah, diterima, perihal
                from naskah_masuk where tahun = ? order by urut desc""").param(tahun).query(BarisMasuk.class).list();
    }

    /** The agenda, the newest first; {@code teks} matches agenda number, sender, number, or subject. */
    public Halaman<BarisMasuk> masuk(String teks, Integer tahun, Integer hal) {
        Map<String, Object> p = new HashMap<>();
        StringBuilder sql = new StringBuilder("""
                select * from (select id, 'M-' || tahun || '-' || lpad(urut::text, 3, '0') as agenda, nomor_asli, pengirim,
                                      tanggal_naskah, diterima, perihal, tahun, urut from naskah_masuk) m where true""");
        if (tahun != null) {
            sql.append(" and tahun = :tahun");
            p.put("tahun", tahun);
        }
        if (teks != null && !teks.isBlank()) {
            sql.append(" and concat_ws(' ', agenda, nomor_asli, pengirim, perihal) ilike :teks");
            p.put("teks", Pola.memuat(teks));
        }
        return Halaman.ambil(db, sql.append(" order by tahun desc, urut desc").toString(), p, BarisMasuk.class, hal);
    }

    public List<Integer> tahunMasuk() {
        return db.sql("select distinct tahun from naskah_masuk order by tahun desc").query(Integer.class).list();
    }

    static String agenda(int tahun, int urut) {
        return "M-%d-%03d".formatted(tahun, urut);
    }

    /** A new controlled document at {@code rev 00}, put into force by a decree's number. */
    public String dokumenBaru(String jenis, String klas, String judul, UUID nomorKeputusan) {
        wajib(judul, "judul_wajib", "Isi judul dokumen.");
        return jalankan(() -> {
            LocalDate tanggal = tanggalKeputusan(nomorKeputusan);
            kodeBerlaku("jenis_dokumen", jenis, tanggal, "Jenis dokumen");
            kodeBerlaku("klasifikasi", klas, tanggal, "Klasifikasi");
            db.sql("select pg_advisory_xact_lock(hashtext('dokumen_terkendali'), hashtext(? || '-' || ?))")
                .params(jenis, klas).query().singleRow();
            int nn = db.sql("select coalesce(max(nn), 0) + 1 from dokumen_terkendali where jenis = ? and klas = ?")
                .params(jenis, klas).query(Integer.class).single();
            UUID id = Uuid7.baru();
            db.sql("insert into dokumen_terkendali (id, jenis, klas, nn, judul) values (?, ?, ?, ?, ?)")
                .params(id, jenis, klas, nn, judul.strip()).update();
            db.sql("insert into revisi_dokumen (id, dokumen_id, rev, nomor_id) values (?, ?, 0, ?)")
                .params(Uuid7.baru(), id, nomorKeputusan).update();
            String kode = kode(jenis, klas, nn, 0);
            jejak.catat("dokumen_terkendali_baru", Peran.ADMIN_ORGANISASI, "dokumen_terkendali", id, kode + " " + judul.strip());
            return kode;
        });
    }

    /** The next revision, put into force by a decree's number. */
    public String revisi(UUID dokumen, UUID nomorKeputusan) {
        return jalankan(() -> {
            tanggalKeputusan(nomorKeputusan);
            record D(String jenis, String klas, int nn) {}
            D d = db.sql("select jenis, klas, nn from dokumen_terkendali where id = ? for update").param(dokumen)
                .query(D.class).single();
            int rev = db.sql("select max(rev) + 1 from revisi_dokumen where dokumen_id = ?").param(dokumen)
                .query(Integer.class).single();
            db.sql("insert into revisi_dokumen (id, dokumen_id, rev, nomor_id) values (?, ?, ?, ?)")
                .params(Uuid7.baru(), dokumen, rev, nomorKeputusan).update();
            String kode = kode(d.jenis(), d.klas(), d.nn(), rev);
            jejak.catat("revisi_dokumen", Peran.ADMIN_ORGANISASI, "dokumen_terkendali", dokumen, kode);
            return kode;
        });
    }

    private static final String DOKUMEN = """
                select d.id, d.jenis || '-' || d.klas || '-' || lpad(d.nn::text, 2, '0') as kode, d.judul, r.rev,
                       n.teks as nomor_terakhir
                from dokumen_terkendali d
                join lateral (select rev, nomor_id from revisi_dokumen where dokumen_id = d.id order by rev desc limit 1) r on true
                join nomor n on n.id = r.nomor_id
                where true""";
    private static final String URUTAN_DOKUMEN = " order by d.jenis, d.klas, d.nn";

    public List<Dokumen> dokumen() {
        return db.sql(DOKUMEN + URUTAN_DOKUMEN).query(Dokumen.class).list();
    }

    public Halaman<Dokumen> dokumen(String teks, String jenis, Integer hal) {
        Map<String, Object> p = new HashMap<>();
        StringBuilder sql = new StringBuilder(DOKUMEN);
        if (jenis != null && !jenis.isBlank()) {
            sql.append(" and d.jenis = :jenis");
            p.put("jenis", jenis);
        }
        if (teks != null && !teks.isBlank()) {
            sql.append(" and concat_ws(' ', d.jenis || '-' || d.klas || '-' || lpad(d.nn::text, 2, '0'), d.judul, n.teks) ilike :teks");
            p.put("teks", Pola.memuat(teks));
        }
        return Halaman.ambil(db, sql.append(URUTAN_DOKUMEN).toString(), p, Dokumen.class, hal);
    }

    public List<Revisi> riwayatRevisi(UUID dokumen) {
        return db.sql("""
                select r.rev, n.teks as nomor, n.tanggal from revisi_dokumen r join nomor n on n.id = r.nomor_id
                where r.dokumen_id = ? order by r.rev""").param(dokumen).query(Revisi.class).list();
    }

    static String kode(String jenis, String klas, int nn, int rev) {
        return "%s-%s-%02d rev %02d".formatted(jenis, klas, nn, rev);
    }

    /** Each revision is put into force by a decree (REG-31); a cancelled number puts nothing in force. */
    private LocalDate tanggalKeputusan(UUID nomor) {
        record K(String jenis, String status, LocalDate tanggal, String teks) {}
        K k = db.sql("""
                select r.jenis, n.status, n.tanggal, n.teks from nomor n join register r on r.id = n.register_id
                where n.id = ?""").param(nomor).query(K.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("nomor_tidak_ada", "Nomor keputusan tidak ada."));
        if (!k.jenis().equals("SK")) {
            throw new PerubahanDitolak("revisi_bukan_keputusan", k.teks() + " bukan keputusan; dokumen terkendali diberlakukan dengan keputusan.");
        }
        if (k.status().equals("batal")) {
            throw new PerubahanDitolak("revisi_keputusan_batal", k.teks() + " batal.");
        }
        return k.tanggal();
    }

    private void kodeBerlaku(String tabel, String kode, LocalDate tanggal, String nama) {
        Boolean berlaku = db.sql("select berlaku @> ?::date from " + tabel + " where kode = ?").params(tanggal, kode)
            .query(Boolean.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("kode_tidak_dikenal", "%s %s tidak dikenal.".formatted(nama, kode)));
        if (!berlaku) {
            throw new PerubahanDitolak("kode_tidak_berlaku", "%s %s tidak berlaku pada %s.".formatted(nama, kode, tanggal));
        }
    }

    private static void wajib(String nilai, String aturan, String pesan) {
        if (nilai == null || nilai.isBlank()) {
            throw new PerubahanDitolak(aturan, pesan);
        }
    }

    private static String kosongNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
