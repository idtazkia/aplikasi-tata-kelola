package id.ac.tazkia.tatakelola.akreditasi;

import id.ac.tazkia.tatakelola.akses.KueriAkses;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

/**
 * Packages of a round (AKR-30 to AKR-32): the accepted evidence as files under permanent
 * addresses, with an index. A document has no zone until a person gives it one (C8), and nothing
 * is exported while one is missing.
 */
@Service
public class LayananPaket {

    public record Zona(String rujukan, String zona, String alasan, String oleh, OffsetDateTime pada) {
    }

    public record BerkasPaket(String alamat, String zona, String sha256) {
    }

    public record BuktiPaket(String rujukan, String judul, String keadaan, List<String> berkas) {
    }

    public record ButirPaket(int nomor, String indikator, String lingkup, String buktiDiminta, String status, String absenAlasan,
                             List<BuktiPaket> bukti) {
    }

    public record KriteriaPaket(String kode, String nama, List<ButirPaket> butir) {
    }

    /** The content of {@code indeks.json}. */
    public record Indeks(String instrumen, String gelombang, String unit, int nomor, String dibuatPada, List<KriteriaPaket> kriteria,
                         List<BerkasPaket> berkas) {
    }

    public record Paket(UUID id, UUID pengajuanId, int nomor, String oleh, OffsetDateTime dibuatPada, String berkasSha256) {
    }

    public record Selisih(List<String> ditambah, List<String> dihapus, List<String> berubah) {
    }

    /** The name shown for whoever did something: the person, or the installation account. */
    private static final String PELAKU = " " + KueriAkses.namaPelaku("o", "a");

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final KueriAkreditasi kueri;
    private final PenyimpananBerkas penyimpanan;
    private final ObjectMapper json;

    LayananPaket(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, KueriAkreditasi kueri,
                 PenyimpananBerkas penyimpanan, ObjectMapper json) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.kueri = kueri;
        this.penyimpanan = penyimpanan;
        this.json = json;
    }

    // --- Zones (C8)

    /**
     * Gives a document its zone. {@code publik} needs the confirmation that the document holds no
     * personal data (UU 27/2022): the application cannot read it from a scan.
     */
    public void tetapkanZona(String rujukan, String zona, String alasan, boolean tanpaDataPribadi) {
        jalankan(() -> {
            wajibPengelola();
            if (!db.sql("select exists (select 1 from bukti_butir where rujukan = ?)").param(rujukan).query(Boolean.class).single()) {
                throw new PerubahanDitolak("zona_rujukan_tidak_ada", "Rujukan " + rujukan + " tidak dikutip butir mana pun.");
            }
            if ("publik".equals(zona) && !tanpaDataPribadi) {
                throw new PerubahanDitolak("zona_publik_dinyatakan",
                    "Zona publik memerlukan pernyataan bahwa dokumen tidak memuat ijazah, KTP, atau data pribadi lain.");
            }
            if ("terbatas".equals(zona) && (alasan == null || alasan.isBlank())) {
                throw new PerubahanDitolak("zona_terbatas_beralasan", "Alasan zona terbatas wajib diisi.");
            }
            String a = alasan == null || alasan.isBlank() ? null : alasan.strip();
            db.sql("""
                    insert into zona_rujukan (rujukan, zona, alasan, ditetapkan_oleh, ditetapkan_pada) values (?, ?, ?, ?, ?)
                    on conflict (rujukan) do update set zona = excluded.zona, alasan = excluded.alasan,
                        ditetapkan_oleh = excluded.ditetapkan_oleh, ditetapkan_pada = excluded.ditetapkan_pada, """ + Pelaku.UBAH)
                .params(rujukan, zona, a, Pelaku.wajib(), OffsetDateTime.now(jam)).update();
            jejak.catat("zona_bukti", "penjaminan_mutu", null, null, rujukan + " berzona " + zona
                + ("publik".equals(zona) ? "; dinyatakan tanpa data pribadi" : "") + (a == null ? "" : ": " + a));
            return null;
        });
    }

    public Map<String, Zona> zona(List<KueriAkreditasi.Isian> isian) {
        Map<String, Zona> m = new LinkedHashMap<>();
        String[] r = isian.stream().flatMap(i -> i.bukti().stream()).map(KeadaanBukti.Keadaan::rujukan).distinct().toArray(String[]::new);
        db.sql("""
                select z.rujukan, z.zona, z.alasan, """ + PELAKU + """
                    as oleh, z.ditetapkan_pada as pada
                from zona_rujukan z join akun a on a.id = z.ditetapkan_oleh left join orang o on o.id = a.orang_id
                where z.rujukan = any(?)""").param(r).query(Zona.class).list().forEach(z -> m.put(z.rujukan(), z));
        return m;
    }

    // --- Export

    public UUID ekspor(UUID pengajuan) {
        return jalankan(() -> {
            wajibPengelola();
            KueriAkreditasi.Pengajuan p = kueri.pengajuan(pengajuan);
            // Two exports of one round at once would take the same number.
            db.sql("select id from pengajuan where id = ? for update").param(pengajuan).query(UUID.class).single();
            int nomor = db.sql("select count(*) + 1 from paket where pengajuan_id = ?").param(pengajuan).query(Integer.class).single();
            OffsetDateTime pada = OffsetDateTime.now(jam);
            List<KueriAkreditasi.Isian> isian = kueri.kesiapan(pengajuan);
            Map<String, BerkasPaket> berkas = berkas(isian);
            Indeks indeks = indeks(p, nomor, pada, isian, berkas);
            String hash = penyimpanan.simpan(zip(indeks));
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into paket (id, pengajuan_id, nomor, dibuat_oleh, dibuat_pada, indeks, berkas_sha256)
                    values (?, ?, ?, ?, ?, ?::jsonb, ?)""")
                .params(id, pengajuan, nomor, Pelaku.wajib(), pada, json.writeValueAsString(indeks), hash).update();
            jejak.catat("ekspor_paket_akreditasi", "penjaminan_mutu", "paket", id,
                "Paket %d %s %s: %d berkas".formatted(nomor, p.gelombang(), p.unit(), berkas.size()));
            return id;
        });
    }

    /** The files of accepted items by address; a file cited from both zones stays restricted. */
    private Map<String, BerkasPaket> berkas(List<KueriAkreditasi.Isian> isian) {
        Map<String, Zona> zona = zona(isian);
        Set<String> tanpaZona = new LinkedHashSet<>();
        Map<String, BerkasPaket> hasil = new TreeMap<>();
        for (KueriAkreditasi.Isian i : isian) {
            if (!i.status().equals("diterima")) {
                continue;
            }
            for (KeadaanBukti.Keadaan k : i.bukti()) {
                if (k.berkas().isEmpty()) {
                    continue;
                }
                Zona z = zona.get(k.rujukan());
                if (z == null) {
                    tanpaZona.add(k.judul());
                    continue;
                }
                for (KeadaanBukti.Berkas f : k.berkas()) {
                    BerkasPaket ada = hasil.get(f.alamat());
                    String akhir = ada != null && ada.zona().equals("terbatas") ? "terbatas" : z.zona();
                    hasil.put(f.alamat(), new BerkasPaket(akhir + "/" + f.alamat(), akhir, f.sha256()));
                }
            }
        }
        if (!tanpaZona.isEmpty()) {
            throw new PerubahanDitolak("zona_belum_ditetapkan", "Zona belum ditetapkan untuk: " + String.join("; ", tanpaZona) + ".");
        }
        return hasil;
    }

    private Indeks indeks(KueriAkreditasi.Pengajuan p, int nomor, OffsetDateTime pada, List<KueriAkreditasi.Isian> isian,
                          Map<String, BerkasPaket> berkas) {
        List<KriteriaPaket> kriteria = new ArrayList<>();
        for (KueriAkreditasi.Kriteria k : kueri.kriteria(p.instrumenId())) {
            List<ButirPaket> butir = isian.stream().filter(i -> i.butir().kriteriaKode().equals(k.kode())).map(i -> {
                boolean diterima = i.status().equals("diterima");
                List<BuktiPaket> bukti = !diterima ? List.of() : i.bukti().stream()
                    .map(b -> new BuktiPaket(b.rujukan(), b.judul(), b.keadaan(),
                        b.berkas().stream().map(f -> berkas.get(f.alamat()).alamat()).toList())).toList();
                return new ButirPaket(i.butir().nomor(), i.butir().indikatorKode(), i.butir().lingkup(), i.butir().buktiDiminta(),
                    i.status(), i.absenAlasan(), bukti);
            }).toList();
            kriteria.add(new KriteriaPaket(k.kode(), k.nama(), butir));
        }
        return new Indeks(p.instrumen(), p.gelombang(), p.unit(), nomor, pada.toString(), kriteria, List.copyOf(berkas.values()));
    }

    private byte[] zip(Indeks indeks) {
        ByteArrayOutputStream keluaran = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(keluaran)) {
            z.putNextEntry(new ZipEntry("indeks.json"));
            z.write(json.writerWithDefaultPrettyPrinter().writeValueAsBytes(indeks));
            z.closeEntry();
            for (BerkasPaket b : indeks.berkas()) {
                z.putNextEntry(new ZipEntry(b.alamat()));
                z.write(penyimpanan.baca(b.sha256()));
                z.closeEntry();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Paket akreditasi tidak dapat ditulis", e);
        }
        return keluaran.toByteArray();
    }

    // --- Reading

    private static final String PAKET = """
            select p.id, p.pengajuan_id, p.nomor, """ + PELAKU + """
                    as oleh, p.dibuat_pada, p.berkas_sha256
            from paket p join akun a on a.id = p.dibuat_oleh left join orang o on o.id = a.orang_id""";

    public List<Paket> daftar(UUID pengajuan) {
        return db.sql(PAKET + " where p.pengajuan_id = ? order by p.nomor desc").param(pengajuan).query(Paket.class).list();
    }

    public Paket paket(UUID id) {
        return db.sql(PAKET + " where p.id = ?").param(id).query(Paket.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("paket_tidak_ada", "Paket " + id + " tidak ada."));
    }

    public Indeks indeks(UUID paket) {
        return json.readValue(db.sql("select indeks::text from paket where id = ?").param(paket(paket).id()).query(String.class).single(),
            Indeks.class);
    }

    /** The package's zip, for quality assurance and the administrator: it holds restricted documents. */
    public byte[] unduh(UUID paket) {
        wajibPengelola();
        return penyimpanan.baca(paket(paket).berkasSha256());
    }

    /** What changed since the round's previous package (AKR-32); the first has nothing to compare with. */
    public Selisih selisih(UUID paket) {
        Paket p = paket(paket);
        if (p.nomor() == 1) {
            throw new PerubahanDitolak("paket_pertama", "Paket pertama tidak memiliki pembanding.");
        }
        UUID lalu = db.sql("select id from paket where pengajuan_id = ? and nomor = ?").params(p.pengajuanId(), p.nomor() - 1)
            .query(UUID.class).single();
        Map<String, BerkasPaket> lama = alamat(indeks(lalu));
        Map<String, BerkasPaket> baru = alamat(indeks(paket));
        return new Selisih(baru.keySet().stream().filter(k -> !lama.containsKey(k)).toList(),
            lama.keySet().stream().filter(k -> !baru.containsKey(k)).toList(),
            baru.keySet().stream().filter(k -> lama.containsKey(k) && !lama.get(k).equals(baru.get(k))).toList());
    }

    /** Files by address without the zone folder, so that a change of zone reads as a change. */
    private static Map<String, BerkasPaket> alamat(Indeks i) {
        Map<String, BerkasPaket> m = new TreeMap<>();
        i.berkas().forEach(b -> m.put(b.alamat().substring(b.zona().length() + 1), b));
        return m;
    }

    private void wajibPengelola() {
        if (!kueri.pengelola(Pelaku.wajib())) {
            throw new PerubahanDitolak("bukan_pengelola_mutu", "Hanya pembawa fungsi penjaminan mutu atau administrator yang melakukan ini.");
        }
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
