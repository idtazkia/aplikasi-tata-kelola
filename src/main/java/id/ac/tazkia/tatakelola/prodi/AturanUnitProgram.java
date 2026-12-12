package id.ac.tazkia.tatakelola.prodi;

import id.ac.tazkia.tatakelola.organisasi.PemeriksaOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PenjagaPembubaran;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * What a study program and its unit owe each other: the unit is founded on the day the program
 * starts operating and dissolved by the day it closes, and not while students remain. Both sides
 * can break this, so it runs at the end of a change set (Organization) and after a program is
 * linked or changes stage ({@link LayananProdi}).
 */
@Component
class AturanUnitProgram implements PemeriksaOrganisasi, PenjagaPembubaran {

    private record Aturan(String nama, String pelanggaran) {
    }

    private static final String PROGRAM_DAN_UNIT = """
        from tahap_program t join program_studi p on p.id = t.program_id
        left join unit u on u.id = p.unit_id left join jenis_unit j on j.id = u.jenis_unit_id
        """;

    private static final List<Aturan> ATURAN = List.of(
        new Aturan("program_tanpa_unit", "select format('program %s %s tanpa unit', p.id, t.tahap) " + PROGRAM_DAN_UNIT
            + "where t.tahap in ('beroperasi', 'ditutup') and p.unit_id is null"),
        new Aturan("program_unit_bukan_prodi", "select format('unit %s bukan program studi', u.id) " + PROGRAM_DAN_UNIT
            + "where t.tahap in ('beroperasi', 'ditutup') and j.kode <> 'prodi'"),
        new Aturan("program_unit_tanggal_izin",
            "select format('unit %s didirikan %s, sedangkan program beroperasi sejak %s', u.id, lower(u.berlaku), t.mulai) "
            + PROGRAM_DAN_UNIT + "where t.tahap = 'beroperasi' and lower(u.berlaku) <> t.mulai"),
        new Aturan("program_unit_belum_bubar", "select format('unit %s belum dibubarkan pada %s', u.id, t.mulai) "
            + PROGRAM_DAN_UNIT + "where t.tahap = 'ditutup' and (upper(u.berlaku) is null or upper(u.berlaku) > t.mulai)"));

    private final JdbcClient db;

    AturanUnitProgram(JdbcClient db) {
        this.db = db;
    }

    @Override
    public void periksa() {
        for (Aturan a : ATURAN) {
            db.sql(a.pelanggaran() + " limit 1").query(String.class).optional().ifPresent(pesan -> {
                throw new PerubahanDitolak(a.nama(), pesan);
            });
        }
    }

    /** PRG-41: the latest count of remaining students decides. */
    @Override
    public void periksa(UUID unit) {
        db.sql("""
                select s.jumlah from program_studi p join sisa_mahasiswa s on s.program_id = p.id
                where p.unit_id = ? order by s.tanggal desc limit 1""").param(unit).query(Integer.class).optional()
            .filter(sisa -> sisa > 0)
            .ifPresent(sisa -> {
                throw new PerubahanDitolak("prodi_masih_bermahasiswa",
                    "unit %s masih memiliki %d mahasiswa; dibubarkan setelah mahasiswa terakhir selesai".formatted(unit, sisa));
            });
    }
}
