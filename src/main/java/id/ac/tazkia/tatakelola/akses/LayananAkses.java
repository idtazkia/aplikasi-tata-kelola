package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Label;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The system administrator's actions (ACC-05, ACC-12): roles and sign-in blocks, each with a
 * reason and a history. Effective on the user's next request, since rights are read per request.
 */
@Service
public class LayananAkses {

    /** A role's name inside a sentence of the audit trail. */
    static String namaPeran(String peran) {
        return Label.PERAN.get(peran).toLowerCase(java.util.Locale.ROOT);
    }

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Jejak jejak;
    private final Clock jam;

    LayananAkses(JdbcClient db, PlatformTransactionManager tm, Jejak jejak, Clock jam) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jejak = jejak;
        this.jam = jam;
    }

    public UUID beriPeran(UUID orang, String peran, String alasan) {
        return jalankan(() -> {
            String nama = namaPegawai(orang, "peran_bukan_pegawai");
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into peran_orang (id, orang_id, peran, diberikan_pada, diberikan_oleh, alasan_beri)
                    values (?, ?, ?, ?, ?, ?)""")
                .params(id, orang, peran, OffsetDateTime.now(jam), Pelaku.wajib(), alasan).update();
            jejak.catat("beri_peran", Peran.ADMIN_SISTEM, "peran_orang", id,
                "Memberi peran " + namaPeran(peran) + " kepada " + nama + ". Alasan: " + alasan);
            return id;
        });
    }

    public void cabutPeran(UUID hibah, String alasan) {
        jalankan(() -> {
            int n = db.sql("""
                    update peran_orang set dicabut_pada = ?, dicabut_oleh = ?, alasan_cabut = ?
                    where id = ? and dicabut_pada is null""")
                .params(OffsetDateTime.now(jam), Pelaku.wajib(), alasan, hibah).update();
            if (n == 0) {
                throw new PerubahanDitolak("peran_sudah_dicabut", "hibah peran " + hibah + " tidak aktif");
            }
            String uraian = db.sql("select o.nama || ' sebagai ' || p.peran from peran_orang p join orang o on o.id = p.orang_id where p.id = ?")
                .param(hibah).query(String.class).single();
            jejak.catat("cabut_peran", Peran.ADMIN_SISTEM, "peran_orang", hibah,
                "Mencabut peran " + uraian + ". Alasan: " + alasan);
            return null;
        });
    }

    public UUID blokir(UUID orang, String alasan) {
        return jalankan(() -> {
            String nama = namaPegawai(orang, "blokir_bukan_pegawai");
            UUID id = Uuid7.baru();
            db.sql("insert into blokir_masuk (id, orang_id, dari, oleh, alasan) values (?, ?, ?, ?, ?)")
                .params(id, orang, OffsetDateTime.now(jam), Pelaku.wajib(), alasan).update();
            jejak.catat("blokir", Peran.ADMIN_SISTEM, "blokir_masuk", id, "Memblokir " + nama + ". Alasan: " + alasan);
            return id;
        });
    }

    public void bukaBlokir(UUID blokir, String alasan) {
        jalankan(() -> {
            int n = db.sql("""
                    update blokir_masuk set sampai = ?, dibuka_oleh = ?, alasan_buka = ?
                    where id = ? and sampai is null""")
                .params(OffsetDateTime.now(jam), Pelaku.wajib(), alasan, blokir).update();
            if (n == 0) {
                throw new PerubahanDitolak("blokir_sudah_dibuka", "blokir " + blokir + " tidak aktif");
            }
            String nama = db.sql("select o.nama from blokir_masuk b join orang o on o.id = b.orang_id where b.id = ?")
                .param(blokir).query(String.class).single();
            jejak.catat("buka_blokir", Peran.ADMIN_SISTEM, "blokir_masuk", blokir,
                "Membuka blokir " + nama + ". Alasan: " + alasan);
            return null;
        });
    }

    private String namaPegawai(UUID orang, String aturan) {
        return db.sql("select nama from orang where id = ? and jenis = 'pegawai'").param(orang).query(String.class)
            .optional().orElseThrow(() -> new PerubahanDitolak(aturan, "orang " + orang + " bukan pegawai"));
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
