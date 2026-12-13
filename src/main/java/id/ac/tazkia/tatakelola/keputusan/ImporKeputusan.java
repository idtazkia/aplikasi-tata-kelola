package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * The archive of hand-signed decrees (DEC-41; design section 7): a zip of one YAML file and the
 * scans it names, imported in one transaction. Every field a decree uses is required unless
 * marked optional; there are no defaults. Format: {@code arsip-keputusan.yaml} in the tests.
 * Also the confirmation of links between Module 1 change sets and imported decrees.
 */
@Service
public class ImporKeputusan {

    public record Hasil(int keputusan, int relasi) {
        public String uraian() {
            return "%d keputusan arsip, %d relasi".formatted(keputusan, relasi);
        }
    }

    /** A change set citing an imported decree's number as text. */
    public record Calon(UUID perubahanId, String judul, String keteranganDasar, UUID keputusanId, String nomor,
                        String tentang) {
    }

    private static final byte[] TANDA_PDF = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    private static final List<String> BAGIAN = List.of("menimbang", "mengingat", "memperhatikan", "tembusan");

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Jejak jejak;
    private final PenyimpananBerkas berkas;
    private final LayananPerubahan perubahan;
    private final Clock jam;
    private final YAMLMapper yaml = YAMLMapper.builder().build();

    ImporKeputusan(JdbcClient db, PlatformTransactionManager tm, Jejak jejak, PenyimpananBerkas berkas,
                   LayananPerubahan perubahan, Clock jam) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jejak = jejak;
        this.berkas = berkas;
        this.perubahan = perubahan;
        this.jam = jam;
    }

    public Hasil impor(InputStream zip) {
        Map<String, byte[]> isi = bukaZip(zip);
        List<String> yamlBerkas = isi.keySet().stream().filter(n -> n.endsWith(".yaml") || n.endsWith(".yml")).toList();
        if (yamlBerkas.size() != 1) {
            throw new PerubahanDitolak("arsip_satu_yaml", "Arsip harus memuat tepat satu berkas YAML, ada " + yamlBerkas.size() + ".");
        }
        JsonNode akar = yaml.readTree(isi.get(yamlBerkas.getFirst()));
        JsonNode daftar = wajib(akar, "keputusan");
        for (JsonNode k : daftar) {
            String pindaian = teks(k, "pindaian");
            byte[] b = isi.get(pindaian);
            if (b == null) {
                throw new PerubahanDitolak("arsip_pindaian_tidak_ada", "Pindaian " + pindaian + " tidak ada dalam arsip.");
            }
            if (b.length < TANDA_PDF.length || !Arrays.equals(Arrays.copyOf(b, TANDA_PDF.length), TANDA_PDF)) {
                throw new PerubahanDitolak("berkas_bukan_pdf", "Berkas " + pindaian + " bukan PDF.");
            }
        }
        try {
            return transaksi.execute(tx -> {
                Map<String, UUID> perNomor = new LinkedHashMap<>();
                for (JsonNode k : daftar) {
                    perNomor.put(teks(k, "nomor"), sisipkan(k, isi.get(teks(k, "pindaian"))));
                }
                int nRelasi = 0;
                for (JsonNode k : daftar) {
                    UUID id = perNomor.get(teks(k, "nomor"));
                    for (String jenis : List.of("mengubah", "mencabut")) {
                        for (JsonNode r : opsionalDaftar(k, jenis)) {
                            UUID terhadap = cariNomor(teks(r, "nomor"), perNomor);
                            Integer diktum = r.has("diktum") ? r.get("diktum").asInt() : null;
                            db.sql("insert into relasi_keputusan (id, keputusan_id, terhadap_id, jenis, diktum) values (?, ?, ?, ?, ?)")
                                .params(Uuid7.baru(), id, terhadap, jenis, diktum).update();
                            nRelasi++;
                        }
                    }
                }
                db.sql("update keputusan set " + Pelaku.UBAH + ", status = 'dicatat' where id = any(?)")
                    .param(perNomor.values().toArray(UUID[]::new)).update();
                Hasil h = new Hasil(perNomor.size(), nRelasi);
                jejak.catat("impor_keputusan", Peran.ADMIN_ORGANISASI, null, null, "Impor arsip keputusan: " + h.uraian());
                return h;
            });
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }

    private UUID sisipkan(JsonNode k, byte[] pindaian) {
        String nomor = teks(k, "nomor");
        LocalDate tanggal = tanggal(k, "tanggal");
        UUID arsip = nomorArsip(nomor, tanggal);
        UUID id = Uuid7.baru();
        db.sql("""
                insert into keputusan (id, asal, status, penerbit, tentang, tempat, tanggal_berlaku,
                    berlaku_sejak_ditetapkan, berlaku_sampai, nomor_arsip_id, nomor_teks, tanggal_ditetapkan, berkas_sha256, berkas_nama, tanda_tangan_tangan)
                values (?, 'arsip', 'draf', ?, ?, ?, ?, false, ?, ?, ?, ?, ?, ?, true)""")
            .params(id, teks(k, "penerbit"), teks(k, "tentang"), opsional(k, "tempat"), tanggal(k, "tanggal_berlaku"),
                k.has("berlaku_sampai") ? tanggal(k, "berlaku_sampai") : null, arsip, nomor, tanggal,
                berkas.simpan(pindaian), teks(k, "pindaian"))
            .update();
        for (String jenis : BAGIAN) {
            int urutan = 0;
            for (JsonNode b : opsionalDaftar(k, jenis)) {
                db.sql("insert into keputusan_bagian (id, keputusan_id, jenis, urutan, teks) values (?, ?, ?, ?, ?)")
                    .params(Uuid7.baru(), id, jenis, ++urutan, b.asString()).update();
            }
        }
        int urutan = 0;
        for (JsonNode d : opsionalDaftar(k, "diktum")) {
            db.sql("insert into diktum (id, keputusan_id, urutan, teks) values (?, ?, ?, ?)")
                .params(Uuid7.baru(), id, ++urutan, d.asString()).update();
        }
        JsonNode pembaca = wajib(k, "pembaca");
        if (pembaca.isEmpty()) {
            throw new PerubahanDitolak("pembaca_wajib", "Keputusan " + nomor + " tanpa pembaca.");
        }
        for (JsonNode p : pembaca) {
            String jenis = teks(p, "jenis");
            UUID sasaran = switch (jenis) {
                case "semua_pegawai" -> null;
                case "jabatan" -> satu("select jabatan_id from jabatan_nama where kode = ? and berlaku @> ?::date",
                    teks(p, "kode"), "jabatan");
                case "unit" -> satu("select unit_id from unit_nama where kode = ? and berlaku @> ?::date",
                    teks(p, "kode"), "unit");
                case "orang" -> db.sql("select id from orang where email = ?").param(teks(p, "email")).query(UUID.class)
                    .optional().orElseThrow(() -> new PerubahanDitolak("arsip_rujukan_tidak_ada",
                        "Orang " + p.get("email").asString() + " tidak ada."));
                default -> throw new PerubahanDitolak("pembaca_jenis_sah", "Jenis pembaca tidak dikenal: " + jenis);
            };
            db.sql("""
                    insert into pembaca_keputusan (id, keputusan_id, jenis, jabatan_id, unit_id, orang_id)
                    values (?, ?, ?, ?, ?, ?)""")
                .params(Uuid7.baru(), id, jenis, jenis.equals("jabatan") ? sasaran : null,
                    jenis.equals("unit") ? sasaran : null, jenis.equals("orang") ? sasaran : null).update();
        }
        return id;
    }

    private UUID satu(String sql, String kode, String apa) {
        return db.sql(sql).params(kode, LocalDate.now(jam)).query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("arsip_rujukan_tidak_ada", "Kode " + apa + " " + kode + " tidak berlaku."));
    }

    /** REG-50: the read-back number; a number shared by two decrees is told apart by its date. */
    private UUID nomorArsip(String nomor, LocalDate tanggal) {
        List<UUID> cocok = db.sql("select id from nomor_arsip where teks = ? order by tanggal").param(nomor)
            .query(UUID.class).list();
        if (cocok.size() > 1) {
            cocok = db.sql("select id from nomor_arsip where teks = ? and tanggal = ?").params(nomor, tanggal)
                .query(UUID.class).list();
        }
        if (cocok.size() != 1) {
            throw new PerubahanDitolak("arsip_nomor_tidak_cocok",
                "Nomor %s bertanggal %s tidak ada, atau tidak tunggal, di arsip register.".formatted(nomor, tanggal));
        }
        return cocok.getFirst();
    }

    private UUID cariNomor(String nomor, Map<String, UUID> perNomor) {
        UUID id = perNomor.get(nomor);
        if (id != null) {
            return id;
        }
        List<UUID> ada = db.sql("select id from keputusan where nomor_teks = ? and status in ('ditetapkan', 'dicatat')")
            .param(nomor).query(UUID.class).list();
        if (ada.size() != 1) {
            throw new PerubahanDitolak("arsip_rujukan_tidak_ada", "Keputusan " + nomor + " tidak ada atau tidak tunggal.");
        }
        return ada.getFirst();
    }

    // --- Links to Module 1 (design section 7)

    public List<Calon> calon() {
        return db.sql("""
                select p.id as perubahan_id, p.judul, p.keterangan_dasar, k.id as keputusan_id, k.nomor_teks as nomor, k.tentang
                from perubahan p join keputusan k
                  on k.asal = 'arsip' and position(k.nomor_teks in p.keterangan_dasar) > 0
                where p.keputusan_id is null and p.status = 'diberlakukan'
                  and not exists (select 1 from perubahan x where x.keputusan_id = k.id)
                  and not exists (select 1 from tautan_ditolak t where t.perubahan_id = p.id and t.keputusan_id = k.id)
                order by k.nomor_teks, p.judul""").query(Calon.class).list();
    }

    public void konfirmasi(UUID perubahanId, UUID keputusanId) {
        jalankan(() -> {
            Calon c = calonUntuk(perubahanId, keputusanId);
            perubahan.tautkanDasar(perubahanId, keputusanId);
            jejak.catat("tautkan_dasar", Peran.ADMIN_ORGANISASI, "perubahan", perubahanId,
                "Dasar " + c.judul() + " ditautkan ke keputusan " + c.nomor());
        });
    }

    public void tolak(UUID perubahanId, UUID keputusanId) {
        jalankan(() -> {
            Calon c = calonUntuk(perubahanId, keputusanId);
            db.sql("insert into tautan_ditolak (perubahan_id, keputusan_id) values (?, ?)")
                .params(perubahanId, keputusanId).update();
            jejak.catat("tolak_tautan", Peran.ADMIN_ORGANISASI, "perubahan", perubahanId,
                "Dasar " + c.judul() + " bukan keputusan " + c.nomor());
        });
    }

    private Calon calonUntuk(UUID perubahanId, UUID keputusanId) {
        return calon().stream().filter(c -> c.perubahanId().equals(perubahanId) && c.keputusanId().equals(keputusanId))
            .findFirst().orElseThrow(() -> new PerubahanDitolak("tautan_bukan_calon", "Pasangan ini bukan calon tautan."));
    }

    private void jalankan(Runnable kerja) {
        try {
            transaksi.executeWithoutResult(tx -> kerja.run());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }

    // --- Reading

    private static Map<String, byte[]> bukaZip(InputStream in) {
        Map<String, byte[]> isi = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                if (!e.isDirectory()) {
                    String nama = e.getName().substring(e.getName().lastIndexOf('/') + 1);
                    if (isi.put(nama, zip.readAllBytes()) != null) {
                        throw new PerubahanDitolak("arsip_nama_ganda", "Nama berkas " + nama + " muncul dua kali dalam arsip.");
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (isi.isEmpty()) {
            throw new PerubahanDitolak("arsip_bukan_zip", "Berkas bukan arsip zip, atau kosong.");
        }
        return isi;
    }

    private static JsonNode wajib(JsonNode n, String kolom) {
        JsonNode v = n.get(kolom);
        if (v == null || v.isNull()) {
            throw new PerubahanDitolak("arsip_kolom_wajib", "Kolom " + kolom + " wajib diisi.");
        }
        return v;
    }

    private static String teks(JsonNode n, String kolom) {
        String v = wajib(n, kolom).asString();
        if (v.isBlank()) {
            throw new PerubahanDitolak("arsip_kolom_wajib", "Kolom " + kolom + " wajib diisi.");
        }
        return v.strip();
    }

    private static String opsional(JsonNode n, String kolom) {
        return n.has(kolom) ? teks(n, kolom) : null;
    }

    private static List<JsonNode> opsionalDaftar(JsonNode n, String kolom) {
        List<JsonNode> hasil = new ArrayList<>();
        if (n.has(kolom)) {
            n.get(kolom).forEach(hasil::add);
        }
        return hasil;
    }

    private static LocalDate tanggal(JsonNode n, String kolom) {
        try {
            return LocalDate.parse(teks(n, kolom));
        } catch (DateTimeParseException e) {
            throw new PerubahanDitolak("arsip_tanggal_sah", "Kolom " + kolom + " bukan tanggal: " + n.get(kolom).asString());
        }
    }
}
