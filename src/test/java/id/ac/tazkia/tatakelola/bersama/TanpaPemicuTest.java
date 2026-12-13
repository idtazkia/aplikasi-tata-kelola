package id.ac.tazkia.tatakelola.bersama;

import static org.assertj.core.api.Assertions.assertThat;

import id.ac.tazkia.tatakelola.TestcontainersConfig;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * What the code must do because the database has no triggers (ADR-0003): every update names its
 * author, and no statement changes or removes a row that is written once. Read from the source, so
 * a new statement is covered the moment it is written.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
class TanpaPemicuTest {

    private static final Path SUMBER = Path.of("src/main/java");

    /** {@code update <table>} with an optional alias, or {@code update " + <variable> + "}. */
    private static final Pattern UPDATE =
        Pattern.compile("\\bupdate ([a-z_]+|\" \\+ \\w+ \\+ \")(?: [a-z]+)?\\s+set\\b(?=(.{0,600}))", Pattern.DOTALL);
    private static final Pattern UPSERT =
        Pattern.compile("insert into ([a-z_]+)(?:(?!insert into).)*?do update\\s+set\\b(?=(.{0,600}))", Pattern.DOTALL);

    /** Append-only: the audit trail, a loaded instrument, the stages of a study program. */
    private static final Set<String> TIDAK_DIUBAH = Set.of("jejak", "tahap_program", "instrumen", "kriteria_instrumen",
        "ambang_peringkat", "indikator_instrumen", "butir_instrumen");
    /** Changed only by the steps of their service, never removed. */
    private static final Set<String> TIDAK_DIHAPUS = Set.of("jejak", "tahap_program", "instrumen", "kriteria_instrumen",
        "ambang_peringkat", "indikator_instrumen", "butir_instrumen", "nomor", "keputusan", "bukti");

    /** Tables without author columns, and why. */
    private static final Set<String> TANPA_PENULIS = Set.of(
        // Access: the account itself, and rows that name who granted or blocked.
        "akun", "peran_orang", "blokir_masuk", "jejak",
        // Fixed lists, written by migrations only.
        "fungsi", "jenis_pernyataan", "aturan_turunan", "skala", "nilai_skala", "flyway_schema_history",
        // A row of its body, written with it and never changed.
        "larangan_peran_badan",
        // One row per reminder sent by the daily job.
        "pengingat_akreditasi",
        // Changed on one page, which writes role, permission and both values to the audit trail (UI-08).
        "peran_izin");

    @Autowired
    JdbcClient db;

    private record Berkas(String nama, String isi) {
    }

    private static List<Berkas> sumber() {
        try (Stream<Path> s = Files.walk(SUMBER)) {
            return s.filter(p -> p.toString().endsWith(".java")).map(p -> {
                try {
                    return new Berkas(SUMBER.relativize(p).toString(), Files.readString(p));
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void basisDataTanpaPemicuDanView() {
        assertThat(db.sql("select tgname from pg_trigger where not tgisinternal").query(String.class).list()).isEmpty();
        assertThat(db.sql("select viewname from pg_views where schemaname = 'public'").query(String.class).list()).isEmpty();
        assertThat(db.sql("""
                select p.proname from pg_proc p join pg_language l on l.oid = p.prolang
                where p.pronamespace = 'public'::regnamespace and l.lanname = 'plpgsql'""").query(String.class).list()).isEmpty();
    }

    @Test
    void setiapTabelMencatatPenulisnya() {
        assertThat(db.sql("""
                select t.table_name from information_schema.tables t
                where t.table_schema = 'public' and t.table_type = 'BASE TABLE'
                  and not exists (select 1 from information_schema.columns c
                                  where c.table_schema = 'public' and c.table_name = t.table_name
                                    and c.column_name = 'dibuat_oleh' and c.column_default like '%tatakelola.akun%')""")
            .query(String.class).list()).containsExactlyInAnyOrderElementsOf(TANPA_PENULIS);
    }

    @Test
    void setiapPembaruanMenyebutPenulisnya() {
        Set<String> berpenulis = Set.copyOf(db.sql("""
                select table_name from information_schema.columns
                where table_schema = 'public' and column_name = 'diubah_oleh'""").query(String.class).list());
        List<String> tanpa = new ArrayList<>();
        int jumlah = 0;
        for (Berkas b : sumber()) {
            for (Pattern p : List.of(UPDATE, UPSERT)) {
                Matcher m = p.matcher(b.isi());
                while (m.find()) {
                    // A table named by a variable is one of the tables with history: all have authors.
                    if (!m.group(1).startsWith("\"") && !berpenulis.contains(m.group(1))) {
                        continue;
                    }
                    jumlah++;
                    int akhir = m.group(2).indexOf(".update()");
                    String pernyataan = akhir < 0 ? m.group(2) : m.group(2).substring(0, akhir);
                    if (!pernyataan.contains("Pelaku.UBAH") && !pernyataan.contains("diubah_oleh = ?")) {
                        tanpa.add(b.nama() + ": " + m.group().lines().findFirst().orElseThrow());
                    }
                }
            }
        }
        assertThat(tanpa).isEmpty();
        // Guards the patterns above: a search that finds nothing would pass.
        assertThat(jumlah).as("pernyataan yang ditemukan").isGreaterThan(120);
    }

    @Test
    void barisSekaliTulisTidakDiubahAtauDihapus() {
        List<String> melanggar = new ArrayList<>();
        for (Berkas b : sumber()) {
            Matcher u = Pattern.compile("\\bupdate ([a-z_]+)\\s+set\\b").matcher(b.isi());
            while (u.find()) {
                if (TIDAK_DIUBAH.contains(u.group(1))) {
                    melanggar.add(b.nama() + ": " + u.group());
                }
            }
            Matcher d = Pattern.compile("\\bdelete from ([a-z_]+)").matcher(b.isi());
            while (d.find()) {
                if (TIDAK_DIHAPUS.contains(d.group(1))) {
                    melanggar.add(b.nama() + ": " + d.group());
                }
            }
        }
        assertThat(melanggar).isEmpty();
    }
}
