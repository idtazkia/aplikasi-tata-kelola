package id.ac.tazkia.tatakelola.organisasi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.LocalDate;
import java.util.UUID;
import org.postgresql.util.PSQLException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Builds organization data directly in SQL for schema tests, and checks which database rule
 * refused a write. Names are invented; the tests use no real institution data.
 */
class DataOrganisasi {

    final JdbcTemplate jdbc;
    final UUID perubahan;

    DataOrganisasi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.perubahan = perubahan("Data uji", LocalDate.of(2020, 1, 1));
    }

    UUID perubahan(String judul, LocalDate tanggal) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into perubahan (id, judul, tanggal_berlaku, presisi_tanggal, jenis_dasar,
                                   keterangan_dasar, rute)
            values (?, ?, ?, 'hari', 'sk', 'SK uji', 'persetujuan')""", id, judul, tanggal);
        return id;
    }

    UUID jenis(String kode, UUID... induk) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into jenis_unit (id, kode, nama) values (?, ?, ?)", id, kode, kode);
        for (UUID i : induk) {
            jdbc.update("insert into aturan_induk (id, jenis_unit_id, jenis_induk_id) values (?, ?, ?)",
                UUID.randomUUID(), id, i);
        }
        return id;
    }

    /** A unit with one name and, unless {@code induk} is null, one parent, for the whole period. */
    UUID unit(UUID jenis, String kode, String berlaku, UUID induk) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, ?::daterange)",
            id, jenis, berlaku);
        nama(id, kode, "Unit " + kode, berlaku);
        if (induk != null) {
            induk(id, induk, berlaku);
        }
        return id;
    }

    void nama(UUID unit, String kode, String nama, String berlaku) {
        jdbc.update("""
            insert into unit_nama (id, unit_id, kode, nama, berlaku, perubahan_buka)
            values (?, ?, ?, ?, ?::daterange, ?)""", UUID.randomUUID(), unit, kode, nama, berlaku, perubahan);
    }

    void induk(UUID unit, UUID induk, String berlaku) {
        jdbc.update("""
            insert into unit_induk (id, unit_id, induk_id, berlaku, perubahan_buka)
            values (?, ?, ?, ?::daterange, ?)""", UUID.randomUUID(), unit, induk, berlaku, perubahan);
    }

    /** Runs the rules deferred to commit now, as the preview of a change set will. */
    void periksa() {
        jdbc.execute("set constraints all immediate");
    }

    /** Asserts that the action is refused by the database rule with the given name. */
    static void ditolakOleh(String aturan, Runnable aksi) {
        Throwable t = catchThrowable(aksi::run);
        assertThat(t).as("ditolak oleh %s", aturan).isNotNull();
        while (t != null && !(t instanceof PSQLException)) {
            t = t.getCause();
        }
        assertThat(t).as("penyebab PSQLException").isNotNull();
        assertThat(((PSQLException) t).getServerErrorMessage().getConstraint()).isEqualTo(aturan);
    }
}
