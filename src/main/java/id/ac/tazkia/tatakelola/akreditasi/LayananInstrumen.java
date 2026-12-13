package id.ac.tazkia.tatakelola.akreditasi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.mutu.KueriMutu;
import id.ac.tazkia.tatakelola.mutu.PencariBukti;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Loads an accreditor's instrument from a YAML file (AKR-01 to AKR-03, C1). The whole file is
 * checked first and refused with every fault named; a loaded instrument does not change. The
 * statements that answer its items are the institution's own mapping and may change (AKR-04).
 */
@Service
public class LayananInstrumen {

    private static final Set<String> KUNCI = Set.of("pita", "terpenuhi", "rubrik");
    private static final Set<String> LINGKUP = Set.of("institusi", "prodi");
    private static final Set<String> JENIS_BUKTI = Set.of("aplikasi", "luar");

    private final JdbcClient db;
    private final HakAkses hak;
    private final TransactionTemplate transaksi;
    private final Jejak jejak;
    private final KueriMutu mutu;
    private final ObjectMapper json;
    private final Map<String, PencariBukti> pencari;

    LayananInstrumen(JdbcClient db, PlatformTransactionManager tm, Jejak jejak, KueriMutu mutu, ObjectMapper json,
                     List<PencariBukti> pencari, HakAkses hak) {
        this.hak = hak;
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jejak = jejak;
        this.mutu = mutu;
        this.json = json;
        this.pencari = pencari.stream().collect(Collectors.toMap(PencariBukti::kode, Function.identity()));
    }

    public UUID muat(byte[] yaml) {
        JsonNode akar;
        try {
            akar = YAMLMapper.builder().build().readTree(yaml);
        } catch (JacksonException e) {
            throw new PerubahanDitolak("instrumen_tidak_terbaca", "Berkas instrumen bukan YAML yang sah: " + e.getOriginalMessage());
        }
        return muat(akar);
    }

    public UUID muat(JsonNode akar) {
        return jalankan(() -> {
            wajibPengelola();
            Pemeriksa p = new Pemeriksa(akar);
            p.periksa();
            if (!p.galat.isEmpty()) {
                throw new PerubahanDitolak("instrumen_tidak_sah", "Instrumen ditolak: " + String.join("; ", p.galat) + ".");
            }
            return simpan(akar);
        });
    }

    /** Collects every fault of the file instead of stopping at the first. */
    private final class Pemeriksa {

        private final JsonNode akar;
        private final List<String> galat = new ArrayList<>();

        Pemeriksa(JsonNode akar) {
            this.akar = akar;
        }

        void periksa() {
            for (String m : List.of("kode", "versi", "lembaga", "nama", "jenjang", "skema", "sumber")) {
                teks(akar, m, "instrumen");
            }
            String lembaga = isi(akar, "lembaga");
            if (lembaga != null && !ada("select exists (select 1 from lembaga_akreditasi where kode = ?)", lembaga)) {
                galat.add("lembaga " + lembaga + " tidak ada di daftar lembaga akreditasi");
            }
            int maks = bulat(akar, "skor_maks", "instrumen");
            for (JsonNode x : daftar("peringkat")) {
                teks(x, "nama", "peringkat");
                angka(x, "batas", "peringkat");
                boleh(x, "termasuk", "peringkat");
            }
            Set<String> kriteria = new HashSet<>();
            for (JsonNode x : daftar("kriteria")) {
                teks(x, "nama", "kriteria");
                unik(kriteria, teks(x, "kode", "kriteria"), "kriteria");
            }
            Set<String> indikator = new HashSet<>();
            for (JsonNode x : daftar("indikator")) {
                indikator(x, maks, kriteria, indikator);
            }
            Set<String> nomor = new HashSet<>();
            Set<String> dipakai = new HashSet<>();
            for (JsonNode x : daftar("butir")) {
                butir(x, indikator, nomor, dipakai);
            }
            indikator.stream().filter(k -> !dipakai.contains(k)).sorted()
                .forEach(k -> galat.add("indikator " + k + " tidak memiliki butir bukti"));
        }

        private void indikator(JsonNode x, int maks, Set<String> kriteria, Set<String> dikenal) {
            String kode = teks(x, "kode", "indikator");
            String apa = "indikator " + kode;
            unik(dikenal, kode, "indikator");
            teks(x, "teks", apa);
            String k = teks(x, "kriteria", apa);
            if (k != null && !kriteria.contains(k)) {
                galat.add(apa + " menyebut kriteria " + k + " yang tidak ada");
            }
            if (x.hasNonNull("bobot") && (!x.get("bobot").isNumber() || x.get("bobot").decimalValue().signum() <= 0)) {
                galat.add("bobot " + apa + " harus angka positif");
            }
            String kunci = pilihan(x, "kunci", KUNCI, apa);
            if ("pita".equals(kunci)) {
                String figur = teks(x, "figur", apa);
                if (figur != null && !ada("select exists (select 1 from indikator where kode = ?)", figur)) {
                    galat.add(apa + " memakai indikator kinerja " + figur + " yang tidak ada");
                }
                pita(x, maks, apa);
            } else if (kunci != null && (x.hasNonNull("figur") || x.hasNonNull("pita"))) {
                galat.add(apa + " berkunci " + kunci + " tidak memakai figur atau pita");
            }
        }

        private void pita(JsonNode x, int maks, String apa) {
            JsonNode daftar = x.get("pita");
            if (daftar == null || !daftar.isArray() || daftar.isEmpty()) {
                galat.add("pita " + apa + " wajib berupa daftar yang tidak kosong");
                return;
            }
            int sebelum = galat.size();
            for (JsonNode b : daftar) {
                int skor = bulat(b, "skor", "pita " + apa);
                if (skor < 1 || skor > maks) {
                    galat.add("skor pita " + apa + " harus 1 sampai " + maks);
                }
                if (!b.hasNonNull("min") && !b.hasNonNull("maks")) {
                    galat.add("pita " + apa + " skor " + skor + " tidak memiliki batas");
                }
                for (String sisi : List.of("min", "maks")) {
                    if (b.hasNonNull(sisi)) {
                        angka(b, sisi, "pita " + apa);
                        boleh(b, sisi + "_termasuk", "pita " + apa);
                    }
                }
            }
            if (galat.size() == sebelum) {
                Pita.periksa(pitaDari(daftar)).ifPresent(g -> galat.add(apa + ": " + g));
            }
        }

        private void butir(JsonNode x, Set<String> indikator, Set<String> nomor, Set<String> dipakai) {
            int n = bulat(x, "nomor", "butir");
            String apa = "butir " + n;
            unik(nomor, String.valueOf(n), "butir");
            teks(x, "bukti", apa);
            pilihan(x, "lingkup", LINGKUP, apa);
            String k = teks(x, "indikator", apa);
            if (k != null) {
                dipakai.add(k);
                if (!indikator.contains(k)) {
                    galat.add(apa + " menyebut indikator " + k + " yang tidak ada");
                }
            }
            String jenis = pilihan(x, "jenis_bukti", JENIS_BUKTI, apa);
            if ("aplikasi".equals(jenis)) {
                String cari = teks(x, "pencari", apa);
                if (cari != null && !pencari.containsKey(cari)) {
                    galat.add(apa + " memakai pencarian " + cari + " yang tidak ada");
                } else if (cari != null) {
                    if (!x.hasNonNull("parameter") || !x.get("parameter").isObject()) {
                        galat.add("parameter " + apa + " wajib diisi");
                        return;
                    }
                    try {
                        pencari.get(cari).periksaParameter(x.get("parameter"));
                    } catch (PerubahanDitolak e) {
                        galat.add(apa + ": " + e.getMessage());
                    }
                }
            } else if (jenis != null && (x.hasNonNull("pencari") || x.hasNonNull("parameter"))) {
                galat.add(apa + " berbukti luar tidak memakai pencarian");
            }
        }

        private List<JsonNode> daftar(String nama) {
            JsonNode x = akar.get(nama);
            if (x == null || !x.isArray() || x.isEmpty()) {
                galat.add(nama + " wajib berupa daftar yang tidak kosong");
                return List.of();
            }
            List<JsonNode> hasil = new ArrayList<>();
            x.forEach(hasil::add);
            return hasil;
        }

        private String teks(JsonNode n, String nama, String apa) {
            String s = isi(n, nama);
            if (s == null) {
                galat.add(nama + " " + apa + " wajib diisi");
            }
            return s;
        }

        private String pilihan(JsonNode n, String nama, Set<String> sah, String apa) {
            String s = teks(n, nama, apa);
            if (s != null && !sah.contains(s)) {
                galat.add(nama + " " + apa + " tidak dikenal: " + s);
                return null;
            }
            return s;
        }

        private int bulat(JsonNode n, String nama, String apa) {
            JsonNode v = n.get(nama);
            if (v == null || !v.isIntegralNumber()) {
                galat.add(nama + " " + apa + " wajib berupa bilangan bulat");
                return 0;
            }
            return v.asInt();
        }

        private void angka(JsonNode n, String nama, String apa) {
            if (n.get(nama) == null || !n.get(nama).isNumber()) {
                galat.add(nama + " " + apa + " wajib berupa angka");
            }
        }

        private void boleh(JsonNode n, String nama, String apa) {
            if (n.get(nama) == null || !n.get(nama).isBoolean()) {
                galat.add(nama + " " + apa + " wajib true atau false");
            }
        }

        private void unik(Set<String> dikenal, String kode, String apa) {
            if (kode != null && !dikenal.add(kode)) {
                galat.add(apa + " " + kode + " tercantum lebih dari sekali");
            }
        }
    }

    private UUID simpan(JsonNode a) {
        UUID id = Uuid7.baru();
        db.sql("""
                insert into instrumen (id, kode, versi, lembaga, nama, jenjang, skema, skor_maks, sumber)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)""")
            .params(id, isi(a, "kode"), isi(a, "versi"), isi(a, "lembaga"), isi(a, "nama"), isi(a, "jenjang"), isi(a, "skema"),
                a.get("skor_maks").asInt(), isi(a, "sumber")).update();
        for (JsonNode x : a.get("peringkat")) {
            db.sql("insert into ambang_peringkat (instrumen_id, peringkat, batas_bawah, termasuk) values (?, ?, ?, ?)")
                .params(id, isi(x, "nama"), x.get("batas").decimalValue(), x.get("termasuk").asBoolean()).update();
        }
        int urutan = 0;
        for (JsonNode x : a.get("kriteria")) {
            db.sql("insert into kriteria_instrumen (instrumen_id, kode, nama, urutan) values (?, ?, ?, ?)")
                .params(id, isi(x, "kode"), isi(x, "nama"), ++urutan).update();
        }
        Map<String, UUID> indikator = new HashMap<>();
        urutan = 0;
        for (JsonNode x : a.get("indikator")) {
            UUID i = Uuid7.baru();
            indikator.put(isi(x, "kode"), i);
            BigDecimal bobot = x.hasNonNull("bobot") ? x.get("bobot").decimalValue() : null;
            String pita = x.hasNonNull("pita") ? json.writeValueAsString(pitaDari(x.get("pita"))) : null;
            db.sql("""
                    insert into indikator_instrumen (id, instrumen_id, kriteria_kode, kode, teks, urutan, kunci, bobot, indikator_kode, pita)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb)""")
                .params(i, id, isi(x, "kriteria"), isi(x, "kode"), isi(x, "teks"), ++urutan, isi(x, "kunci"), bobot, isi(x, "figur"), pita)
                .update();
        }
        for (JsonNode x : a.get("butir")) {
            String parameter = x.hasNonNull("parameter") ? json.writeValueAsString(x.get("parameter")) : null;
            db.sql("""
                    insert into butir_instrumen (id, instrumen_id, nomor, indikator_id, sub_kriteria, bukti_diminta, lingkup, jenis_bukti,
                                                 pencari, parameter)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb)""")
                .params(Uuid7.baru(), id, x.get("nomor").asInt(), indikator.get(isi(x, "indikator")), isi(x, "sub_kriteria"),
                    isi(x, "bukti"), isi(x, "lingkup"), isi(x, "jenis_bukti"), isi(x, "pencari"), parameter).update();
        }
        jejak.catat("muat_instrumen", "penjaminan_mutu", "instrumen", id, "Memuat instrumen %s versi %s: %d indikator, %d butir"
            .formatted(isi(a, "kode"), isi(a, "versi"), a.get("indikator").size(), a.get("butir").size()));
        return id;
    }

    /** Names the statement of a plan that answers an item (AKR-04), by code so that a revision keeps it. */
    public void jawabDenganPernyataan(UUID butir, String rencanaKode, String pernyataanKode) {
        jalankan(() -> {
            wajibPengelola();
            UUID rencana = rencanaBerkode(rencanaKode, pernyataanKode);
            db.sql("insert into butir_pernyataan (butir_id, rencana_id, pernyataan_kode) values (?, ?, ?)")
                .params(butir, rencana, pernyataanKode.strip()).update();
            jejak.catat("petakan_butir_akreditasi", "penjaminan_mutu", "butir_instrumen", butir,
                "Butir dijawab pernyataan " + rencanaKode + " " + pernyataanKode);
            return null;
        });
    }

    public void lepasPernyataan(UUID butir, String rencanaKode, String pernyataanKode) {
        jalankan(() -> {
            wajibPengelola();
            int n = db.sql("""
                    delete from butir_pernyataan where butir_id = ? and pernyataan_kode = ?
                      and rencana_id = (select id from rencana where kode = ?)""")
                .params(butir, pernyataanKode, rencanaKode).update();
            if (n == 0) {
                throw new PerubahanDitolak("butir_pernyataan_tidak_ada", "Butir ini tidak dipetakan ke " + pernyataanKode + ".");
            }
            jejak.catat("lepas_butir_akreditasi", "penjaminan_mutu", "butir_instrumen", butir,
                "Pemetaan ke pernyataan " + rencanaKode + " " + pernyataanKode + " dilepas");
            return null;
        });
    }

    private UUID rencanaBerkode(String rencana, String pernyataan) {
        return db.sql("""
                select r.id from rencana r where r.kode = ? and exists (
                    select 1 from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id
                    where v.rencana_id = r.id and p.kode = ? and v.status <> 'batal')""")
            .params(rencana, pernyataan == null ? null : pernyataan.strip()).query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("pernyataan_rencana_tidak_ada",
                "Rencana " + rencana + " tidak memiliki pernyataan " + pernyataan + "."));
    }

    private static List<Pita> pitaDari(JsonNode daftar) {
        List<Pita> hasil = new ArrayList<>();
        for (JsonNode b : daftar) {
            boolean min = b.hasNonNull("min");
            boolean maks = b.hasNonNull("maks");
            hasil.add(new Pita(b.get("skor").asInt(), min ? b.get("min").decimalValue() : null, min ? b.get("min_termasuk").asBoolean() : null,
                maks ? b.get("maks").decimalValue() : null, maks ? b.get("maks_termasuk").asBoolean() : null));
        }
        return Pita.urut(hasil);
    }

    /** The text of a field, or null when it is absent or blank. */
    private static String isi(JsonNode n, String nama) {
        JsonNode v = n.get(nama);
        return v == null || v.isNull() || v.asString().isBlank() ? null : v.asString().strip();
    }

    private boolean ada(String sql, String kode) {
        return db.sql(sql).param(kode).query(Boolean.class).single();
    }

    private void wajibPengelola() {
        if (!hak.boleh(Pelaku.wajib(), Izin.KELOLA_AKREDITASI)) {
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
