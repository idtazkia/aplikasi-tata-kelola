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

    private final AturanOrganisasi aturan;

    DataOrganisasi(JdbcTemplate jdbc, AturanOrganisasi aturan) {
        this.jdbc = jdbc;
        this.aturan = aturan;
        this.perubahan = perubahan("Data uji", LocalDate.of(2020, 1, 1));
    }

    UUID perubahan(String judul, LocalDate tanggal) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into perubahan (id, judul, tanggal_berlaku, presisi_tanggal, jenis_dasar,
                                   keterangan_dasar, rute, status, waktu_diberlakukan, putaran)
            values (?, ?, ?, 'hari', 'sk', 'SK uji', 'persetujuan', 'diberlakukan', now(), 0)""", id, judul, tanggal);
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

    /** A position with one name and one unit for its whole period. */
    UUID jabatan(UUID unit, String kode, String nama, String berlaku, String kodeTawqi) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into jabatan (id, berlaku, kode_tawqi) values (?, ?::daterange, ?)", id, berlaku, kodeTawqi);
        jdbc.update("""
            insert into jabatan_nama (id, jabatan_id, kode, nama, berlaku, perubahan_buka)
            values (?, ?, ?, ?, ?::daterange, ?)""", UUID.randomUUID(), id, kode, nama, berlaku, perubahan);
        jdbc.update("""
            insert into jabatan_unit (id, jabatan_id, unit_id, berlaku, perubahan_buka)
            values (?, ?, ?, ?::daterange, ?)""", UUID.randomUUID(), id, unit, berlaku, perubahan);
        return id;
    }

    void garisLapor(UUID jabatan, UUID atasan, String berlaku) {
        jdbc.update("""
            insert into garis_lapor (id, jabatan_id, atasan_id, berlaku, perubahan_buka)
            values (?, ?, ?, ?::daterange, ?)""", UUID.randomUUID(), jabatan, atasan, berlaku, perubahan);
    }

    /** An employee with an invented name, email and NIP. */
    UUID pegawai(String nama) {
        UUID id = UUID.randomUUID();
        String slug = nama.toLowerCase().replace(' ', '.');
        jdbc.update("""
            insert into orang (id, jenis, nama, email, ponsel, nip)
            values (?, 'pegawai', ?, ?, '000-0000-0000', ?)""", id, nama, slug + "@contoh.invalid", "NIP-" + slug);
        return id;
    }

    UUID eksternal(String nama) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into orang (id, jenis, nama, email, ponsel)
            values (?, 'eksternal', ?, ?, '000-0000-0000')""", id, nama, nama.toLowerCase().replace(' ', '.') + "@contoh.invalid");
        return id;
    }

    UUID pegang(UUID jabatan, UUID orang, String status, String berlaku) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into pemegang_jabatan (id, jabatan_id, orang_id, status, berlaku, perubahan_buka)
            values (?, ?, ?, ?, ?::daterange, ?)""", id, jabatan, orang, status, berlaku, perubahan);
        return id;
    }

    void tidakHadir(UUID pemegang, String berlaku) {
        jdbc.update("""
            insert into ketidakhadiran (id, pemegang_jabatan_id, berlaku, perubahan_buka)
            values (?, ?, ?::daterange, ?)""", UUID.randomUUID(), pemegang, berlaku, perubahan);
    }

    /** Judges the organization as the end of a change set does. */
    void periksa() {
        aturan.periksa();
    }

    /** Asserts that the action is refused by the rule with the given name, a constraint or a Java rule. */
    static void ditolakOleh(String aturan, Runnable aksi) {
        Throwable t = catchThrowable(aksi::run);
        assertThat(t).as("ditolak oleh %s", aturan).isNotNull();
        if (t instanceof PerubahanDitolak p) {
            assertThat(p.getAturan()).isEqualTo(aturan);
            return;
        }
        while (t != null && !(t instanceof PSQLException)) {
            t = t.getCause();
        }
        assertThat(t).as("penyebab PSQLException").isNotNull();
        assertThat(((PSQLException) t).getServerErrorMessage().getConstraint()).isEqualTo(aturan);
    }
}
