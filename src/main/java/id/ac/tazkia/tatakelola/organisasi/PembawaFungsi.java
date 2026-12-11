package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Who carries a function for a unit on a date (ORG-09e), for workflows of other modules: the
 * assignment whose scope is nearest above the unit, resolved to persons. Nobody is an error, never
 * an empty answer: it is logged, the administrators are told, and the caller gets
 * {@link TanpaPembawa}.
 */
@Component
public class PembawaFungsi {

    private static final Logger LOG = LoggerFactory.getLogger(PembawaFungsi.class);

    /** No assignment of the function covers the unit on the date, or it resolves to nobody. */
    public static class TanpaPembawa extends RuntimeException {
        public TanpaPembawa(String pesan) {
            super(pesan);
        }
    }

    private final JdbcClient db;
    private final KueriOrganisasi kueri;
    private final Pemberitahuan pemberitahuan;

    PembawaFungsi(JdbcClient db, KueriOrganisasi kueri, Pemberitahuan pemberitahuan) {
        this.db = db;
        this.kueri = kueri;
        this.pemberitahuan = pemberitahuan;
    }

    public List<UUID> pembawa(String fungsi, UUID unit, LocalDate t) {
        List<UUID> orang = db.sql("select orang_id from pembawa_fungsi(?, ?, ?)").params(fungsi, unit, t)
            .query(UUID.class).list();
        if (orang.isEmpty()) {
            String namaUnit = kueri.namaPada(unit, t).orElse(unit.toString());
            String pesan = "Tidak ada yang membawa fungsi %s untuk %s pada %s.".formatted(fungsi.replace('_', ' '), namaUnit, t);
            LOG.error(pesan);
            for (UUID admin : db.sql("select orang_id from peran_orang where peran = 'admin_organisasi' and dicabut_pada is null")
                    .query(UUID.class).list()) {
                pemberitahuan.kirimRujukan(admin, pesan + " Tugaskan fungsi itu lewat perubahan struktur.", null);
            }
            throw new TanpaPembawa(pesan);
        }
        return orang;
    }
}
