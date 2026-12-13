package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Activity types and artefact kinds (ACT-10 to ACT-12; design section 1): closed lists with
 * history, kept by the organization data administrator. A code in use is closed with an end date,
 * never deleted or reused. The starting lists come from the installation as a YAML file.
 */
@Service
public class LayananJenisKegiatan {

    public record JenisArtefak(String kode, String nama, String berkas, String naskah, String jenisNaskah,
                               String subjenis, boolean internalBawaan, LocalDate mulai) {
    }

    public record ArtefakJenis(String jenisArtefak, boolean wajib) {
    }

    public record JenisKegiatan(String kode, String nama, int hariLengkap, boolean butuhTindakLanjut, LocalDate mulai,
                                List<ArtefakJenis> artefak) {
    }

    private final JdbcClient db;
    private final HakAkses hak;
    private final TransactionTemplate transaksi;
    private final Jejak jejak;
    private final KueriKegiatan kueri;

    LayananJenisKegiatan(JdbcClient db, PlatformTransactionManager tm, Jejak jejak, KueriKegiatan kueri, HakAkses hak) {
        this.hak = hak;
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jejak = jejak;
        this.kueri = kueri;
    }

    public void tambahJenisArtefak(JenisArtefak a) {
        jalankan(() -> {
            wajibAdmin();
            if (db.sql("select exists (select 1 from jenis_artefak where kode = ?)").param(a.kode())
                    .query(Boolean.class).single()) {
                throw new PerubahanDitolak("kode_pernah_dipakai", "Kode " + a.kode() + " sudah pernah dipakai dan tidak dipakai ulang.");
            }
            db.sql("""
                    insert into jenis_artefak (kode, nama, berkas, naskah, jenis_naskah, subjenis, internal_bawaan, berlaku)
                    values (?, ?, ?, ?, ?, ?, ?, daterange(?::date, null))""")
                .params(a.kode(), a.nama(), a.berkas(), a.naskah(), a.jenisNaskah(), a.subjenis(), a.internalBawaan(),
                    a.mulai()).update();
            jejak.catat("tambah_jenis_artefak", Peran.ADMIN_ORGANISASI, null, null, "Jenis artefak " + a.kode() + " " + a.nama());
            return null;
        });
    }

    public void tambahJenisKegiatan(JenisKegiatan j) {
        jalankan(() -> {
            wajibAdmin();
            if (db.sql("select exists (select 1 from jenis_kegiatan where kode = ?)").param(j.kode())
                    .query(Boolean.class).single()) {
                throw new PerubahanDitolak("kode_pernah_dipakai", "Kode " + j.kode() + " sudah pernah dipakai dan tidak dipakai ulang.");
            }
            db.sql("""
                    insert into jenis_kegiatan (kode, nama, hari_lengkap, butuh_tindak_lanjut, berlaku)
                    values (?, ?, ?, ?, daterange(?::date, null))""")
                .params(j.kode(), j.nama(), j.hariLengkap(), j.butuhTindakLanjut(), j.mulai()).update();
            for (ArtefakJenis a : j.artefak()) {
                bukaArtefak(j.kode(), a, j.mulai());
            }
            jejak.catat("tambah_jenis_kegiatan", Peran.ADMIN_ORGANISASI, null, null,
                "Jenis kegiatan " + j.kode() + " " + j.nama() + " dengan " + j.artefak().size() + " artefak");
            return null;
        });
    }

    /**
     * Changes a type's artefact list from a date (ACT-11): activities registered afterwards use the
     * new list; earlier ones keep their copy. {@code wajib} null removes the artefact from the list.
     */
    public void ubahArtefakJenis(String jenisKegiatan, String jenisArtefak, Boolean wajib, LocalDate mulai) {
        jalankan(() -> {
            wajibAdmin();
            db.sql("update artefak_jenis_kegiatan set " + Pelaku.UBAH + """
                    , berlaku = daterange(lower(berlaku), ?::date)
                    where jenis_kegiatan = ? and jenis_artefak = ? and berlaku @> ?::date""")
                .params(mulai, jenisKegiatan, jenisArtefak, mulai).update();
            if (wajib != null) {
                bukaArtefak(jenisKegiatan, new ArtefakJenis(jenisArtefak, wajib), mulai);
            }
            jejak.catat("ubah_artefak_jenis", Peran.ADMIN_ORGANISASI, null, null,
                "Artefak %s pada jenis kegiatan %s mulai %s: %s".formatted(jenisArtefak, jenisKegiatan, mulai,
                    wajib == null ? "dihapus" : wajib ? "wajib" : "pilihan"));
            return null;
        });
    }

    /** Closes a code from a date; it stays for the records that use it (ACT-10). */
    public void tutup(String tabel, String kode, LocalDate mulai) {
        if (!List.of("jenis_artefak", "jenis_kegiatan").contains(tabel)) {
            throw new IllegalArgumentException("daftar tidak dikenal: " + tabel);
        }
        jalankan(() -> {
            wajibAdmin();
            int n = db.sql("update " + tabel + " set " + Pelaku.UBAH + ", berlaku = daterange(lower(berlaku), ?::date) where kode = ? and berlaku @> ?::date")
                .params(mulai, kode, mulai).update();
            if (n == 0) {
                throw new PerubahanDitolak("kode_tidak_berlaku", "Kode " + kode + " tidak berlaku pada " + mulai + ".");
            }
            jejak.catat("tutup_" + tabel, Peran.ADMIN_ORGANISASI, null, null, "Menutup " + kode + " mulai " + mulai);
            return null;
        });
    }

    /**
     * The starting lists from the installation (ACT-12): {@code jenis_artefak} and
     * {@code jenis_kegiatan}, each with {@code mulai}. One transaction for the whole file.
     */
    public int impor(byte[] yaml) {
        JsonNode akar = YAMLMapper.builder().build().readTree(yaml);
        return jalankan(() -> {
            int n = 0;
            for (JsonNode a : akar.path("jenis_artefak")) {
                tambahJenisArtefak(new JenisArtefak(teks(a, "kode"), teks(a, "nama"), teks(a, "berkas"),
                    boleh(a, "naskah"), boleh(a, "jenis_naskah"), boleh(a, "subjenis"),
                    wajib(a, "internal").asBoolean(), LocalDate.parse(teks(a, "mulai"))));
                n++;
            }
            for (JsonNode j : akar.path("jenis_kegiatan")) {
                List<ArtefakJenis> artefak = new java.util.ArrayList<>();
                for (JsonNode x : wajib(j, "artefak")) {
                    artefak.add(new ArtefakJenis(teks(x, "kode"), wajib(x, "wajib").asBoolean()));
                }
                tambahJenisKegiatan(new JenisKegiatan(teks(j, "kode"), teks(j, "nama"), wajib(j, "hari_lengkap").asInt(),
                    wajib(j, "butuh_tindak_lanjut").asBoolean(), LocalDate.parse(teks(j, "mulai")), artefak));
                n++;
            }
            return n;
        });
    }

    private void bukaArtefak(String jenisKegiatan, ArtefakJenis a, LocalDate mulai) {
        db.sql("""
                insert into artefak_jenis_kegiatan (id, jenis_kegiatan, jenis_artefak, wajib, berlaku)
                values (?, ?, ?, ?, daterange(?::date, null))""")
            .params(Uuid7.baru(), jenisKegiatan, a.jenisArtefak(), a.wajib(), mulai).update();
    }

    private void wajibAdmin() {
        if (!hak.boleh(Pelaku.wajib(), Izin.KELOLA_JENIS_KEGIATAN)) {
            throw new PerubahanDitolak("bukan_admin_organisasi", "Daftar jenis kegiatan dikelola administrator data organisasi.");
        }
    }

    private static JsonNode wajib(JsonNode n, String nama) {
        JsonNode v = n.get(nama);
        if (v == null || v.isNull()) {
            throw new PerubahanDitolak("impor_medan_wajib", "Medan " + nama + " wajib ada: " + n);
        }
        return v;
    }

    private static String teks(JsonNode n, String nama) {
        return wajib(n, nama).asString();
    }

    private static String boleh(JsonNode n, String nama) {
        JsonNode v = n.get(nama);
        return v == null || v.isNull() ? null : v.asString();
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
