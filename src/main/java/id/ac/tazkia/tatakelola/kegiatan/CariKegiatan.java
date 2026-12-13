package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Pola;
import id.ac.tazkia.tatakelola.bersama.SumberCari;
import id.ac.tazkia.tatakelola.bersama.FormatTanggal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Search: activities by title, the latest first; the list of activities is open to every employee. */
@Component
class CariKegiatan implements SumberCari {

    private final JdbcClient db;
    private final FormatTanggal tanggal;

    CariKegiatan(JdbcClient db, FormatTanggal tanggal) {
        this.db = db;
        this.tanggal = tanggal;
    }

    @Override
    public Jenis jenis() {
        return Jenis.kegiatan;
    }

    @Override
    public List<Hasil> cari(Pengguna p, String teks, int batas) {
        if (!p.boleh(Izin.LIHAT_KEGIATAN)) {
            return List.of();
        }
        return db.sql("""
                select k.id, k.judul, k.mulai, (select nama from nama_unit_pada(k.unit_id, k.mulai)) as unit from kegiatan k
                where k.judul ilike ? order by k.mulai desc, k.judul limit ?""").params(Pola.memuat(teks), batas)
            .query((rs, i) -> new Hasil(rs.getString("judul"), rs.getString("unit") + ", "
                + tanggal.hari(rs.getObject("mulai", LocalDate.class)), "/kegiatan/" + rs.getObject("id", UUID.class))).list();
    }
}
