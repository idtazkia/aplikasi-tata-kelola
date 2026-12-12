package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Imports an organization's history from a file (ORG-25h): unit types, then change sets in date
 * order, each enacted on its own on the import route. The first refused change set stops the
 * import; the ones before it stay. Format: the header of {@code sejarah-contoh.yaml} in the tests.
 *
 * <p>Units, positions and persons are named in the file by a ref; the importer gives each a new
 * identity and resolves the refs. An unknown ref or a missing required field stops the import.
 */
@Service
public class ImporSejarah {

    /** The change set that was refused, by its position in the file and its title. */
    public static class ImporBerhenti extends RuntimeException {

        private final int urutan;
        private final String judul;
        private final PerubahanDitolak sebab;

        ImporBerhenti(int urutan, String judul, PerubahanDitolak sebab) {
            super("perubahan ke-%d \"%s\" ditolak: %s (%s)".formatted(urutan, judul, sebab.getAturan(), sebab.getMessage()), sebab);
            this.urutan = urutan;
            this.judul = judul;
            this.sebab = sebab;
        }

        public int getUrutan() {
            return urutan;
        }

        public String getJudul() {
            return judul;
        }

        public PerubahanDitolak getSebab() {
            return sebab;
        }
    }

    /** Identities given to the file's refs, and the change sets enacted, in order. */
    public record Hasil(Map<String, UUID> ref, List<UUID> perubahan) {

        public UUID id(String ref) {
            UUID id = this.ref.get(ref);
            if (id == null) {
                throw new IllegalArgumentException("ref tidak ada: " + ref);
            }
            return id;
        }
    }

    private final JdbcClient db;
    private final LayananPerubahan layanan;
    private final YAMLMapper yaml = YAMLMapper.builder().build();

    private final Jejak jejak;

    ImporSejarah(JdbcClient db, LayananPerubahan layanan, Jejak jejak) {
        this.db = db;
        this.layanan = layanan;
        this.jejak = jejak;
    }

    public Hasil impor(InputStream berkas) {
        JsonNode akar = yaml.readTree(berkas);
        if (db.sql("select exists (select 1 from perubahan)").query(Boolean.class).single()) {
            throw new PerubahanDitolak("impor_hanya_ke_data_kosong",
                "impor sejarah hanya untuk aplikasi yang belum memiliki perubahan organisasi");
        }
        imporJenisUnit(wajib(akar, "jenis_unit"));
        Map<String, UUID> ref = new HashMap<>();
        List<UUID> diberlakukan = new ArrayList<>();
        int urutan = 0;
        for (JsonNode cs : wajib(akar, "perubahan")) {
            urutan++;
            JsonNode dasar = wajib(cs, "dasar");
            Perubahan p = new Perubahan(null, teks(cs, "judul"), tanggal(cs, "tanggal"), teks(cs, "presisi"),
                teks(dasar, "jenis"), teks(dasar, "keterangan"), teks(cs, "rute"));
            List<ItemPerubahan> item = new ArrayList<>();
            for (JsonNode i : wajib(cs, "item")) {
                item.add(item(i, ref));
            }
            try {
                diberlakukan.add(layanan.berlakukanLangsung(p, item));
            } catch (PerubahanDitolak e) {
                throw new ImporBerhenti(urutan, p.judul(), e);
            }
        }
        jejak.catat("impor", Peran.ADMIN_ORGANISASI, null, null,
            "Mengimpor sejarah organisasi: " + diberlakukan.size() + " perubahan");
        return new Hasil(Map.copyOf(ref), List.copyOf(diberlakukan));
    }

    /** Unit types and their allowed parents: reference data, not history. */
    void imporJenisUnit(JsonNode daftar) {
        try {
            simpanJenisUnit(daftar);
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }

    private void simpanJenisUnit(JsonNode daftar) {
        Map<String, UUID> jenis = new HashMap<>();
        for (JsonNode j : daftar) {
            UUID id = Uuid7.baru();
            db.sql("insert into jenis_unit (id, kode, nama) values (?, ?, ?)")
                .params(id, teks(j, "kode"), teks(j, "nama")).update();
            jenis.put(teks(j, "kode"), id);
        }
        for (JsonNode j : daftar) {
            for (JsonNode induk : wajib(j, "induk")) {
                UUID idInduk = jenis.get(induk.asString());
                if (idInduk == null) {
                    throw new IllegalArgumentException("jenis induk tidak ada: " + induk.asString());
                }
                db.sql("insert into aturan_induk (id, jenis_unit_id, jenis_induk_id) values (?, ?, ?)")
                    .params(Uuid7.baru(), jenis.get(teks(j, "kode")), idInduk).update();
            }
        }
    }

    private ItemPerubahan item(JsonNode i, Map<String, UUID> ref) {
        String jenis = teks(i, "jenis");
        return switch (jenis) {
            case "catat_orang" -> new ItemPerubahan.CatatOrang(refBaru(i, ref), teks(i, "jenis_orang"), teks(i, "nama"),
                teks(i, "email"), teks(i, "ponsel"), boleh(i, "nip"), boleh(i, "nidn"),
                boleh(i, "gelar_depan"), boleh(i, "gelar_belakang"));
            case "dirikan_unit" -> new ItemPerubahan.DirikanUnit(refBaru(i, ref), teks(i, "jenis_unit"), teks(i, "kode"),
                teks(i, "nama"), refBoleh(i, "induk", ref), daftarRef(i, "pendahulu", ref));
            case "ganti_nama_unit" -> new ItemPerubahan.GantiNamaUnit(refAda(i, "unit", ref), teks(i, "kode"), teks(i, "nama"));
            case "pindah_unit" -> new ItemPerubahan.PindahUnit(refAda(i, "unit", ref), refAda(i, "induk", ref));
            case "bubarkan_unit" -> new ItemPerubahan.BubarkanUnit(refAda(i, "unit", ref));
            case "dirikan_jabatan" -> new ItemPerubahan.DirikanJabatan(refBaru(i, ref), refAda(i, "unit", ref),
                teks(i, "kode"), teks(i, "nama"), refBoleh(i, "atasan", ref), boleh(i, "kode_tawqi"),
                i.has("periode_maks") ? i.get("periode_maks").asInt() : null);
            case "ganti_nama_jabatan" -> new ItemPerubahan.GantiNamaJabatan(refAda(i, "jabatan", ref), teks(i, "kode"), teks(i, "nama"));
            case "pindah_jabatan" -> new ItemPerubahan.PindahJabatan(refAda(i, "jabatan", ref), refAda(i, "unit", ref));
            case "ubah_garis_lapor" -> new ItemPerubahan.UbahGarisLapor(refAda(i, "jabatan", ref), refAda(i, "atasan", ref));
            case "hapus_jabatan" -> new ItemPerubahan.HapusJabatan(refAda(i, "jabatan", ref));
            case "tetapkan_kode_tawqi" -> new ItemPerubahan.TetapkanKodeTawqi(refAda(i, "jabatan", ref), teks(i, "kode"));
            case "tetapkan_urutan_plh" -> new ItemPerubahan.TetapkanUrutanPlh(refAda(i, "jabatan", ref),
                daftarRef(i, "pengganti", ref));
            case "angkat" -> new ItemPerubahan.Angkat(refAda(i, "jabatan", ref), refAda(i, "orang", ref),
                teks(i, "status"), i.has("sampai") ? tanggal(i, "sampai") : null);
            case "akhiri" -> new ItemPerubahan.Akhiri(refAda(i, "jabatan", ref), refAda(i, "orang", ref));
            case "catat_ketidakhadiran" -> new ItemPerubahan.CatatKetidakhadiran(refAda(i, "jabatan", ref),
                refAda(i, "orang", ref), tanggal(i, "sampai"));
            case "ubah_gelar" -> new ItemPerubahan.UbahGelar(refAda(i, "orang", ref), boleh(i, "gelar_depan"),
                boleh(i, "gelar_belakang"));
            case "tetapkan_rute" -> new ItemPerubahan.TetapkanRute(daftarTeks(i, "jenis_item"),
                refBoleh(i, "jabatan_sasaran", ref), refAda(i, "usul", ref), refBoleh(i, "pertimbangan", ref),
                refAda(i, "putusan", ref));
            case "tetapkan_kepala_unit" -> new ItemPerubahan.TetapkanKepalaUnit(refAda(i, "unit", ref),
                refAda(i, "jabatan", ref));
            case "akhiri_kepala_unit" -> new ItemPerubahan.AkhiriKepalaUnit(refAda(i, "unit", ref));
            case "bentuk_badan" -> new ItemPerubahan.BentukBadan(refBaru(i, ref), teks(i, "jenis_badan"), teks(i, "kode"),
                teks(i, "nama"), refAda(i, "unit", ref), wajib(i, "wajib_ketua").asBoolean(),
                wajib(i, "wajib_sekretaris").asBoolean(), i.has("min_anggota") ? i.get("min_anggota").asInt() : null,
                daftarRef(i, "larangan", ref));
            case "bubarkan_badan" -> new ItemPerubahan.BubarkanBadan(refAda(i, "badan", ref));
            case "tetapkan_anggota" -> new ItemPerubahan.TetapkanAnggota(refAda(i, "badan", ref), teks(i, "peran"),
                refBoleh(i, "jabatan", ref), refBoleh(i, "orang", ref));
            case "akhiri_anggota" -> new ItemPerubahan.AkhiriAnggota(refAda(i, "badan", ref), refBoleh(i, "jabatan", ref),
                refBoleh(i, "orang", ref));
            case "tugaskan_fungsi" -> new ItemPerubahan.TugaskanFungsi(teks(i, "fungsi"), refAda(i, "cakupan", ref),
                refBoleh(i, "unit", ref), refBoleh(i, "jabatan", ref), refBoleh(i, "badan", ref));
            case "akhiri_fungsi" -> new ItemPerubahan.AkhiriFungsi(teks(i, "fungsi"), refAda(i, "cakupan", ref));
            case "ubah_kebijakan_pelaksana" -> new ItemPerubahan.UbahKebijakanPelaksana(wajib(i, "batas_hari_plh").asInt());
            default -> throw new IllegalArgumentException("jenis item tidak dikenal: " + jenis);
        };
    }

    private static UUID refBaru(JsonNode i, Map<String, UUID> ref) {
        String nama = teks(i, "ref");
        if (ref.containsKey(nama)) {
            throw new IllegalArgumentException("ref ganda: " + nama);
        }
        UUID id = Uuid7.baru();
        ref.put(nama, id);
        return id;
    }

    private static UUID refAda(JsonNode i, String medan, Map<String, UUID> ref) {
        String nama = teks(i, medan);
        UUID id = ref.get(nama);
        if (id == null) {
            throw new IllegalArgumentException("ref tidak dikenal pada " + medan + ": " + nama);
        }
        return id;
    }

    private static UUID refBoleh(JsonNode i, String medan, Map<String, UUID> ref) {
        return i.has(medan) ? refAda(i, medan, ref) : null;
    }

    private static List<UUID> daftarRef(JsonNode i, String medan, Map<String, UUID> ref) {
        if (!i.has(medan)) {
            return List.of();
        }
        List<UUID> hasil = new ArrayList<>();
        for (JsonNode n : i.get(medan)) {
            UUID id = ref.get(n.asString());
            if (id == null) {
                throw new IllegalArgumentException("ref tidak dikenal pada " + medan + ": " + n.asString());
            }
            hasil.add(id);
        }
        return hasil;
    }

    private static List<String> daftarTeks(JsonNode i, String medan) {
        List<String> hasil = new ArrayList<>();
        for (JsonNode n : wajib(i, medan)) {
            hasil.add(n.asString());
        }
        return hasil;
    }

    private static JsonNode wajib(JsonNode n, String medan) {
        JsonNode v = n.get(medan);
        if (v == null || v.isNull()) {
            throw new IllegalArgumentException("medan wajib tidak ada: " + medan + " pada " + n);
        }
        return v;
    }

    private static String teks(JsonNode n, String medan) {
        return wajib(n, medan).asString();
    }

    private static String boleh(JsonNode n, String medan) {
        return n.has(medan) ? n.get(medan).asString() : null;
    }

    private static LocalDate tanggal(JsonNode n, String medan) {
        return LocalDate.parse(teks(n, medan));
    }
}
