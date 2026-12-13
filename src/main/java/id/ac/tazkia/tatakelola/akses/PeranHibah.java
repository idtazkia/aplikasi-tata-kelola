package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.SumberPeran;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** The two roles a system administrator grants (ACC-05). */
@Component
class PeranHibah implements SumberPeran {

    private final JdbcClient db;

    PeranHibah(JdbcClient db) {
        this.db = db;
    }

    @Override
    public Set<Peran> peran(UUID orang, LocalDate t) {
        return db.sql("select peran from peran_orang where orang_id = ? and dicabut_pada is null").param(orang)
            .query(String.class).list().stream().map(Peran::dari).collect(Collectors.toSet());
    }
}
