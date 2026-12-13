package id.ac.tazkia.tatakelola.bersama;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Writes the audit trail (ACC-21 to ACC-24), in the caller's transaction: an action that is
 * rolled back leaves no entry. {@code uraian} describes the action with the names of that moment,
 * since names change later. The trail is append-only; the database refuses any update or delete.
 */
@Component
public class Jejak {

    private final JdbcClient db;
    private final Clock jam;

    Jejak(JdbcClient db, Clock jam) {
        this.db = db;
        this.jam = jam;
    }

    /** An action by the account acting on this thread ({@link Pelaku}), in a capacity. */
    public void catat(String aksi, String kapasitas, String objek, UUID objekId, String uraian) {
        tulis(Pelaku.wajib(), null, kapasitas, aksi, objek, objekId, uraian);
    }

    public void catat(String aksi, Peran kapasitas, String objek, UUID objekId, String uraian) {
        catat(aksi, kapasitas.kode(), objek, objekId, uraian);
    }

    /** An action by a named account, outside a request's actor (sign-in, sign-out). */
    public void catatOleh(UUID akun, String aksi, String uraian) {
        tulis(akun, null, null, aksi, null, null, uraian);
    }

    /** A refused sign-in: there is no account, only the email given. */
    public void catatDitolak(String email, String uraian) {
        tulis(null, email, null, "masuk_ditolak", null, null, uraian);
    }

    /** An action taken by the installation's configuration (ACC-15). */
    public void catatKonfigurasi(String aksi, String objek, UUID objekId, String uraian) {
        tulis(null, null, "konfigurasi", aksi, objek, objekId, uraian);
    }

    private void tulis(UUID akun, String email, String kapasitas, String aksi, String objek, UUID objekId,
                       String uraian) {
        db.sql("""
                insert into jejak (id, waktu, akun_id, email, kapasitas, aksi, objek, objek_id, uraian, token)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
            .params(Uuid7.baru(), OffsetDateTime.now(jam), akun, email, kapasitas, aksi, objek, objekId, uraian,
                Pelaku.token().orElse(null))
            .update();
    }
}
