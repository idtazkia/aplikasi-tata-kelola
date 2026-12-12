package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Corrections and removals outside change sets (ORG-20, ORG-27, ORG-28; ADR-0005). A correction
 * fixes a value that was wrong from the start, on every date, and records the old value, the new
 * value and the reason. A removal deletes only what never took part in history; the database's
 * references refuse the rest.
 */
@Service
public class LayananKoreksi {

    /**
     * The columns a correction may change, per table. Periods and links are not here: a change in
     * time or structure is a change set, not a correction.
     */
    private static final Map<String, Set<String>> BOLEH_DIKOREKSI = Map.of(
        "orang", Set.of("nama", "email", "ponsel", "nip", "nidn"),
        "unit_nama", Set.of("kode", "nama"),
        "jabatan_nama", Set.of("kode", "nama"),
        "orang_gelar", Set.of("gelar_depan", "gelar_belakang"));

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final List<PengamatOrganisasi> pengamat;

    LayananKoreksi(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak,
                   List<PengamatOrganisasi> pengamat) {
        this.pengamat = pengamat;
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
    }

    /** Replaces one value of one row and records the correction. */
    public void koreksi(String tabel, UUID baris, String kolom, String nilaiBaru, String alasan) {
        Set<String> kolomSah = BOLEH_DIKOREKSI.get(tabel);
        if (kolomSah == null || !kolomSah.contains(kolom)) {
            throw new PerubahanDitolak("koreksi_kolom_tidak_sah", "kolom %s.%s tidak dapat dikoreksi".formatted(tabel, kolom));
        }
        jalankan(() -> {
            String lama = db.sql("select " + kolom + "::text from " + tabel + " where id = ?").param(baris)
                .query((rs, n) -> java.util.Optional.ofNullable(rs.getString(1))).optional()
                .orElseThrow(() -> new PerubahanDitolak("koreksi_baris_tidak_ada", "baris %s.%s tidak ada".formatted(tabel, baris)))
                .orElse(null);
            db.sql("""
                    insert into koreksi (id, tabel, baris_id, kolom, nilai_lama, nilai_baru, alasan, waktu)
                    values (?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(Uuid7.baru(), tabel, baris, kolom, lama, nilaiBaru, alasan, OffsetDateTime.now(jam)).update();
            db.sql("update " + tabel + " set " + Pelaku.UBAH + ", " + kolom + " = ? where id = ?").params(nilaiBaru, baris).update();
            jejak.catat("koreksi", Peran.ADMIN_ORGANISASI, tabel, baris,
                "Mengoreksi %s.%s dari %s menjadi \"%s\". Alasan: %s".formatted(tabel, kolom,
                    lama == null ? "kosong" : "\"" + lama + "\"", nilaiBaru, alasan));
            pengamat.forEach(x -> x.berubah(List.of("koreksi"), java.time.LocalDate.now(jam)));
        });
    }

    /** A person who never held a position (ORG-20). Anyone else is ended, not removed. */
    public void hapusOrang(UUID orang) {
        jalankan(() -> {
            String nama = db.sql("select nama from orang where id = ?").param(orang).query(String.class).single();
            db.sql("delete from orang_gelar where orang_id = ?").param(orang).update();
            db.sql("delete from orang where id = ?").param(orang).update();
            jejak.catat("hapus_orang", Peran.ADMIN_ORGANISASI, "orang", orang, "Menghapus " + nama + " sebagai salah input");
        });
    }

    /** A unit type no unit uses (ORG-28). */
    public void hapusJenisUnit(UUID jenis) {
        jalankan(() -> {
            String nama = db.sql("select nama from jenis_unit where id = ?").param(jenis).query(String.class).single();
            db.sql("delete from aturan_induk where jenis_unit_id = ? or jenis_induk_id = ?").params(jenis, jenis).update();
            db.sql("delete from jenis_unit where id = ?").param(jenis).update();
            jejak.catat("hapus_jenis_unit", Peran.ADMIN_ORGANISASI, "jenis_unit", jenis, "Menghapus jenis unit " + nama);
        });
    }

    /** Allows units of type {@code jenis} to sit under units of type {@code induk} (ORG-02). */
    public void izinkanInduk(UUID jenis, UUID induk) {
        jalankan(() -> db.sql("insert into aturan_induk (id, jenis_unit_id, jenis_induk_id) values (?, ?, ?)")
            .params(Uuid7.baru(), jenis, induk).update());
    }

    private void jalankan(Runnable kerja) {
        try {
            transaksi.executeWithoutResult(tx -> kerja.run());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
