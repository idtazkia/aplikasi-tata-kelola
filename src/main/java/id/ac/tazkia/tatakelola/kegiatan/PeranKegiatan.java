package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.SumberPeran;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** A recorder by grant, and the person in charge of an activity, who has no position to act through. */
@Component
class PeranKegiatan implements SumberPeran {

    private final JdbcClient db;

    PeranKegiatan(JdbcClient db) {
        this.db = db;
    }

    @Override
    public Set<Peran> peran(UUID orang, LocalDate t) {
        return db.sql("""
                select 'perekam' where exists (select 1 from perekam_unit where orang_id = :orang and dicabut_pada is null)
                union select 'pejabat' where exists (select 1 from kegiatan where penanggung_jawab = :orang
                                                     and dibatalkan_pada is null)""")
            .param("orang", orang).query(String.class).list().stream().map(Peran::dari).collect(Collectors.toSet());
    }
}
