package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.SumberPeran;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** An auditor is a member of the team of an audit; on which units, {@link LayananAudit} checks. */
@Component
class PeranMutu implements SumberPeran {

    private final JdbcClient db;

    PeranMutu(JdbcClient db) {
        this.db = db;
    }

    @Override
    public Set<Peran> peran(UUID orang, LocalDate t) {
        return db.sql("select exists (select 1 from auditor_auditi where orang_id = ?)").param(orang).query(Boolean.class).single()
            ? Set.of(Peran.AUDITOR) : Set.of();
    }
}
