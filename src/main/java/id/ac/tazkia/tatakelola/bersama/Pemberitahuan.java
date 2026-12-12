package id.ac.tazkia.tatakelola.bersama;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Notifications kept in the application (Organization design, section 4): one row per person,
 * written in the transaction of the action that causes it. Email goes through the group's
 * notification service once the integration phase builds that client.
 */
@Component
public class Pemberitahuan {

    public record Isi(UUID id, OffsetDateTime waktu, String teks, UUID perubahanId, OffsetDateTime dibacaPada,
                      String rujukan) {

        /** The page of the referenced record; null without a reference. */
        public String tautan() {
            return rujukan == null ? null : Rujukan.halaman(rujukan);
        }
    }

    private final JdbcClient db;
    private final Clock jam;

    Pemberitahuan(JdbcClient db, Clock jam) {
        this.db = db;
        this.jam = jam;
    }

    public void kirim(UUID orang, String teks, UUID perubahan) {
        db.sql("insert into pemberitahuan (id, orang_id, waktu, teks, perubahan_id) values (?, ?, ?, ?, ?)")
            .params(Uuid7.baru(), orang, OffsetDateTime.now(jam), teks, perubahan).update();
    }

    /** A notification about a record of another module: {@code rujukan} such as {@code kegiatan:<id>}. */
    public void kirimRujukan(UUID orang, String teks, String rujukan) {
        db.sql("insert into pemberitahuan (id, orang_id, waktu, teks, rujukan) values (?, ?, ?, ?, ?)")
            .params(Uuid7.baru(), orang, OffsetDateTime.now(jam), teks, rujukan).update();
    }

    /** The person's notifications, latest first. */
    public List<Isi> untuk(UUID orang, int batas) {
        return db.sql("""
                select id, waktu, teks, perubahan_id, dibaca_pada, rujukan from pemberitahuan
                where orang_id = ? order by waktu desc, id desc limit ?""")
            .params(orang, batas).query(Isi.class).list();
    }

    public int belumDibaca(UUID orang) {
        return db.sql("select count(*) from pemberitahuan where orang_id = ? and dibaca_pada is null")
            .param(orang).query(Integer.class).single();
    }

    public void tandaiDibaca(UUID orang) {
        db.sql("update pemberitahuan set " + Pelaku.UBAH + ", dibaca_pada = ? where orang_id = ? and dibaca_pada is null")
            .params(OffsetDateTime.now(jam), orang).update();
    }
}
