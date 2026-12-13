package id.ac.tazkia.tatakelola.bersama;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Whether an account may read the record a reference names (Module 13, UI-31, UI-32). Whatever shows
 * a reference asks here; a closed record is shown by its kind and number, without a link.
 */
@Service
public class HakBaca {

    private final JdbcClient db;
    private final Clock jam;
    private final List<BatasBaca> batas;

    HakBaca(JdbcClient db, Clock jam, List<BatasBaca> batas) {
        this.db = db;
        this.jam = jam;
        this.batas = batas;
    }

    public boolean boleh(UUID akun, String rujukan) {
        return boleh(akun, Rujukan.urai(rujukan));
    }

    public boolean boleh(UUID akun, Rujukan.Bagian b) {
        return b.jenis().equals("tindak_lanjut") && pemilik(akun, b.id()) || batas.stream().allMatch(x -> x.boleh(akun, b));
    }

    /** Whoever exercises the position a follow-up is given to reads what they have to do. */
    private boolean pemilik(UUID akun, UUID tindakLanjut) {
        LocalDate t = LocalDate.now(jam);
        return db.sql("""
                select exists (select 1 from tindak_lanjut tl cross join lateral pelaksana_jabatan(tl.jabatan_id, ?) x
                               join akun a on a.orang_id = x.orang_id where tl.id = ? and a.id = ?)""")
            .params(t, tindakLanjut, akun).query(Boolean.class).single();
    }
}
