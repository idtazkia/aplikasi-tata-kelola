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
 * Who opens interview material (E13): staff material every employee, that of lecturers and students
 * quality assurance and the head of the program. Others than quality assurance only while it is
 * published, not withdrawn, and its last day has not passed (E12).
 */
@Component
public class AksesBahan implements BatasBaca {

    private record Pembaca(String kelompok, UUID unitId) {
    }

    private final JdbcClient db;
    private final Clock jam;
    private final HakAkses hak;
    private final AksesLembar akses;

    AksesBahan(JdbcClient db, Clock jam, HakAkses hak, AksesLembar akses) {
        this.db = db;
        this.jam = jam;
        this.hak = hak;
        this.akses = akses;
    }

    @Override
    public boolean boleh(UUID akun, Rujukan.Bagian b) {
        return !b.jenis().equals("bahan") || boleh(akun, b.id());
    }

    public boolean boleh(UUID akun, UUID bahan) {
        if (akses.pengelola(akun)) {
            return true;
        }
        return db.sql("""
                select b.kelompok, p.unit_id from bahan b left join program_studi p on p.id = b.program_id
                where b.id = ? and b.ditarik_pada is null and exists (
                    select 1 from versi_bahan v where v.bahan_id = b.id and v.selesai >= ?
                      and v.nomor = (select max(x.nomor) from versi_bahan x where x.bahan_id = b.id))""")
            .params(bahan, LocalDate.now(jam)).query(Pembaca.class).optional()
            .filter(x -> x.kelompok().equals("tendik") ? hak.boleh(akun, Izin.LIHAT_BAHAN)
                : x.unitId() != null && akses.kepala(akun, x.unitId())).isPresent();
    }
}
