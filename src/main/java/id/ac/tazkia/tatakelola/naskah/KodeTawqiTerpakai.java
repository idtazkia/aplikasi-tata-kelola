package id.ac.tazkia.tatakelola.naskah;

import id.ac.tazkia.tatakelola.organisasi.PenjagaKodeTawqi;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** A code is in use once a document was submitted with it or a holder of its position was sent. */
@Component
class KodeTawqiTerpakai implements PenjagaKodeTawqi {

    private final JdbcClient db;

    KodeTawqiTerpakai(JdbcClient db) {
        this.db = db;
    }

    @Override
    public boolean terpakai(UUID jabatan, String kode) {
        return db.sql("""
                select exists (select 1 from penanda_pengajuan where kode_jabatan = ?)
                    or exists (select 1 from pemegang_tawqi t join pemegang_jabatan p on p.id = t.pemegang_jabatan_id
                               where p.jabatan_id = ? and t.tawqi_id is not null)""")
            .params(kode, jabatan).query(Boolean.class).single();
    }
}
