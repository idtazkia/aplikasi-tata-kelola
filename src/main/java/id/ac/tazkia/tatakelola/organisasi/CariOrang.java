package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Pola;
import id.ac.tazkia.tatakelola.bersama.SumberCari;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Search: people by name, with the positions they hold today. Personal data is not searched. */
@Component
class CariOrang implements SumberCari {

    private final JdbcClient db;
    private final KueriOrganisasi kueri;
    private final Clock jam;

    CariOrang(JdbcClient db, KueriOrganisasi kueri, Clock jam) {
        this.db = db;
        this.kueri = kueri;
        this.jam = jam;
    }

    @Override
    public Jenis jenis() {
        return Jenis.orang;
    }

    @Override
    public List<Hasil> cari(Pengguna p, String teks, int batas) {
        if (!p.boleh(Izin.LIHAT_ORANG)) {
            return List.of();
        }
        record Orang(UUID id, String nama) {
        }
        return db.sql("select id, nama from orang where nama ilike ? order by nama limit ?").params(Pola.memuat(teks), batas)
            .query(Orang.class).list().stream()
            .map(o -> new Hasil(o.nama(), kueri.jabatanOrangPada(o.id(), LocalDate.now(jam)).stream()
                .map(KueriOrganisasi.JabatanOrang::nama).collect(Collectors.joining(", ")), "/organisasi/orang/" + o.id()))
            .toList();
    }
}
