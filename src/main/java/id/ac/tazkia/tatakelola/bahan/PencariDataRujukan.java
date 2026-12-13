package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.mutu.PencariBukti;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** Sheets of a topic published by the unit or below it, the latest version dated in or before the period. */
@Component
class PencariDataRujukan implements PencariBukti {

    private final JdbcClient db;

    PencariDataRujukan(JdbcClient db) {
        this.db = db;
    }

    @Override
    public String kode() {
        return "data_rujukan";
    }

    @Override
    public void periksaParameter(JsonNode p) {
        JsonNode x = p.get("topik");
        if (x == null || !x.isString() || x.asString().isBlank()) {
            throw new PerubahanDitolak("pencari_parameter_sah", "Parameter topik wajib diisi.");
        }
    }

    @Override
    public List<String> cari(JsonNode p, UUID unit, LocalDate mulai, LocalDate sampai) {
        periksaParameter(p);
        return db.sql("""
                select 'lembar:' || l.id from topik_rujukan t join lembar l on l.topik_id = t.id
                where lower(t.nama) = lower(?) and ? in (select unit_id from jalur_unit(t.unit_id, l.per_tanggal))
                  and l.nomor = (select max(x.nomor) from lembar x where x.topik_id = t.id and x.per_tanggal <= ?)
                order by l.per_tanggal, l.id""")
            .params(p.get("topik").asString().strip(), unit, sampai).query(String.class).list();
    }
}
