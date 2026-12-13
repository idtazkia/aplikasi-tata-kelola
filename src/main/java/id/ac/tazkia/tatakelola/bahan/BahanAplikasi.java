package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Published material for lecturers and students as other applications read it (RUJ-30 to RUJ-48; design section 5). */
@Service
public class BahanAplikasi {

    private static final ZoneId WIB = ZoneId.of("Asia/Jakarta");

    /** One material in the list: everything but its text. */
    public record Ringkas(UUID id, int versi, String status, String kelompok, UUID prodiId, String kodePddikti, String judul, String kegiatan,
                          LocalDate mulai, LocalDate selesai, OffsetDateTime diterbitkanPada) {
    }

    /** {@code blok}: {@code tipe} and its fields, as RUJ-46 to RUJ-48 describe them. */
    public record Bagian(String judul, List<Map<String, Object>> blok) {
    }

    /** {@code bagian} is null when the material was withdrawn (RUJ-44). */
    public record Rinci(UUID id, int versi, String status, String kelompok, UUID prodiId, String kodePddikti, String judul, String kegiatan,
                        LocalDate mulai, LocalDate selesai, OffsetDateTime diterbitkanPada, List<Bagian> bagian) {
    }

    private record Baris(UUID id, UUID versiId, int versi, boolean ditarik, String kelompok, UUID prodiId, String kodePddikti, String judul,
                         String kegiatan, LocalDate mulai, LocalDate selesai, OffsetDateTime terbitPada) {

        private String status() {
            return ditarik ? "ditarik" : "terbit";
        }

        private OffsetDateTime terbitWib() {
            return terbitPada.atZoneSameInstant(WIB).toOffsetDateTime();
        }
    }

    private static final String BAHAN = """
            select b.id, v.id as versi_id, v.nomor as versi, b.ditarik_pada is not null as ditarik, b.kelompok, b.program_id as prodi_id,
                   p.kode_pddikti, v.judul, v.kegiatan, v.mulai, v.selesai, v.terbit_pada
            from bahan b join program_studi p on p.id = b.program_id
            join versi_bahan v on v.bahan_id = b.id and v.nomor = (select max(x.nomor) from versi_bahan x where x.bahan_id = b.id)""";

    private final JdbcClient db;
    private final KueriBahan kueri;
    private final PengaturanBahan pengaturan;

    BahanAplikasi(JdbcClient db, KueriBahan kueri, PengaturanBahan pengaturan) {
        this.db = db;
        this.kueri = kueri;
        this.pengaturan = pengaturan;
    }

    /** Not withdrawn, last day on or after {@code tanggal}, what starts later included (RUJ-40). */
    public List<Ringkas> daftar(LocalDate tanggal) {
        return db.sql(BAHAN + " where b.ditarik_pada is null and v.selesai >= ? order by v.mulai, b.id").param(tanggal).query(Baris.class).list()
            .stream().map(b -> new Ringkas(b.id(), b.versi(), b.status(), b.kelompok(), b.prodiId(), b.kodePddikti(), b.judul(), b.kegiatan(),
                b.mulai(), b.selesai(), b.terbitWib())).toList();
    }

    /** Staff material and material never published answer as unknown. */
    public Rinci satu(UUID id) {
        Baris b = db.sql(BAHAN + " where b.id = ?").param(id).query(Baris.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("bahan_tidak_ada", "Bahan wawancara " + id + " tidak ada."));
        List<Bagian> bagian = b.ditarik() ? null : kueri.isi(b.versiId()).bagian().stream()
            .map(g -> new Bagian(g.judul(), g.blok().stream().map(this::blok).toList())).toList();
        return new Rinci(b.id(), b.versi(), b.status(), b.kelompok(), b.prodiId(), b.kodePddikti(), b.judul(), b.kegiatan(), b.mulai(),
            b.selesai(), b.terbitWib(), bagian);
    }

    private Map<String, Object> blok(IsiBahan.Blok blok) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tipe", blok.jenis());
        switch (blok) {
            case IsiBahan.Paragraf x -> {
                m.put("teks", x.teks());
                asal(m, x.perTanggal(), x.sumber());
            }
            case IsiBahan.Daftar x -> {
                m.put("penomoran", x.penomoran());
                m.put("butir", x.butir());
            }
            case IsiBahan.Tabel x -> {
                // Columns as in the document API: equal shares, text to the left.
                m.put("kolom", x.kolom().stream().map(k -> Map.of("judul", k, "lebar", 100 / x.kolom().size(), "rata", "kiri")).toList());
                m.put("baris", x.baris());
                asal(m, x.perTanggal(), x.sumber());
            }
            case IsiBahan.Fakta x -> {
                m.put("label", x.label());
                m.put("nilai", x.nilai());
                m.put("satuan", x.satuan());
                asal(m, x.perTanggal(), x.sumber());
            }
        }
        return m;
    }

    private void asal(Map<String, Object> m, LocalDate perTanggal, IsiBahan.Sumber s) {
        m.put("perTanggal", perTanggal);
        if (s == null) {
            m.put("sumber", null);
            return;
        }
        Map<String, Object> sumber = new LinkedHashMap<>();
        sumber.put("judul", s.judul());
        sumber.put("nomor", s.nomor());
        sumber.put("tautan", s.rujukan() == null ? null : tautan(s.rujukan()));
        m.put("sumber", sumber);
    }

    /**
     * The address on the accreditation site: only for a record whose zone is public now and that the
     * latest package of some round exported in the public zone (E14). Null otherwise.
     */
    private String tautan(String rujukan) {
        return db.sql("""
                select f #>> '{}' from paket p
                cross join lateral jsonb_path_query(p.indeks, '$.kriteria[*].butir[*].bukti[*] ? (@.rujukan == $r).berkas[*]',
                                                    jsonb_build_object('r', :r::text)) f
                where p.nomor = (select max(x.nomor) from paket x where x.pengajuan_id = p.pengajuan_id)
                  and exists (select 1 from zona_rujukan z where z.rujukan = :r and z.zona = 'publik')
                  and f #>> '{}' like 'publik/%'
                order by p.dibuat_pada desc, 1 limit 1""").param("r", rujukan).query(String.class).optional()
            .map(f -> pengaturan.situsBukti() + "/" + f).orElse(null);
    }
}
