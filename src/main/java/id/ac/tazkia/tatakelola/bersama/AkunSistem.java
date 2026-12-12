package id.ac.tazkia.tatakelola.bersama;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Accounts that act for another application, with no person behind them (Module 4 design
 * section 2): Tawqi's webhook and the poll write as {@code sistem:tawqi}, the daily checks of
 * activities as {@code sistem:penjadwal}, another application as {@code sistem:app:<code>}. Created on
 * first use.
 * Google subjects never start with "sistem:", so the account cannot sign in.
 */
@Component
public class AkunSistem {

    private final JdbcClient db;
    private final Clock jam;

    AkunSistem(JdbcClient db, Clock jam) {
        this.db = db;
        this.jam = jam;
    }

    public UUID tawqi() {
        return akun("tawqi");
    }

    /** The scheduler's daily checks (Module 5 design section 5). */
    public UUID penjadwal() {
        return akun("penjadwal");
    }

    /** The account another application acts through (Module 11 design section 1). */
    public UUID aplikasi(String kode) {
        return akun("app:" + kode);
    }

    private UUID akun(String nama) {
        db.sql("""
                insert into akun (id, subjek, orang_id, instalasi, sistem, dibuat_pada)
                values (?, ?, null, false, ?, ?) on conflict (subjek) do nothing""")
            .params(Uuid7.baru(), "sistem:" + nama, nama, OffsetDateTime.now(jam)).update();
        return db.sql("select id from akun where sistem = ?").param(nama).query(UUID.class).single();
    }
}
