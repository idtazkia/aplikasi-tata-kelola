package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.BatasBaca;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Who works on a unit's sheets (design section 4): its officials and recorders and those of the units
 * above. A published sheet is read by every employee; a draft by them and by whoever asks for data.
 */
@Component
public class AksesLembar implements BatasBaca {

    private final JdbcClient db;
    private final HakAkses hak;
    private final Clock jam;

    AksesLembar(JdbcClient db, HakAkses hak, Clock jam) {
        this.db = db;
        this.hak = hak;
        this.jam = jam;
    }

    public boolean mengisi(UUID akun, UUID unit) {
        return db.sql("select a.instalasi or (a.orang_id is not null and boleh_catat_kegiatan(?, a.orang_id, ?)) from akun a where a.id = ?")
            .params(unit, LocalDate.now(jam), akun).query(Boolean.class).single();
    }

    /** Exercises the head position of the unit today, whose signature or confirmation a sheet rests on (E4). */
    public boolean kepala(UUID akun, UUID unit) {
        LocalDate t = LocalDate.now(jam);
        return db.sql("""
                select exists (select 1 from akun a join pelaksana_jabatan(kepala_unit_pada(?, ?), ?) x on x.orang_id = a.orang_id
                               where a.id = ?)""").params(unit, t, t, akun).query(Boolean.class).single();
    }

    public boolean pengelola(UUID akun) {
        return hak.boleh(akun, Izin.KELOLA_BAHAN);
    }

    @Override
    public boolean boleh(UUID akun, Rujukan.Bagian b) {
        if (!b.jenis().equals("lembar")) {
            return true;
        }
        return db.sql("select p.unit_id from lembar l join topik_rujukan p on p.id = l.topik_id where l.id = ? and l.terbit_pada is null")
            .param(b.id()).query(UUID.class).optional().map(unit -> pengelola(akun) || mengisi(akun, unit)).orElse(true);
    }
}
