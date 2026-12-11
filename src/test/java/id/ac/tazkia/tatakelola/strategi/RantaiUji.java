package id.ac.tazkia.tatakelola.strategi;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Loads {@code strategi/rantai-contoh.yaml} through the service, each plan entered by its {@code oleh}
 * (Module 8 test scenarios, starting point). Keeps the ids of the drafts and statements by code.
 */
public final class RantaiUji {

    /** Draft version ids by plan code. */
    public final Map<String, UUID> versi = new LinkedHashMap<>();
    /** Plan ids by plan code. */
    public final Map<String, UUID> rencana = new LinkedHashMap<>();
    /** Statement ids by "PLAN/CODE". */
    public final Map<String, UUID> pernyataan = new LinkedHashMap<>();

    private final LayananStrategi layanan;
    private final KueriStrategi kueri;
    private final ImporSejarah.Hasil h;
    private final Function<String, UUID> akun;

    public RantaiUji(LayananStrategi layanan, KueriStrategi kueri, ImporSejarah.Hasil h, Function<String, UUID> akun) {
        this.layanan = layanan;
        this.kueri = kueri;
        this.h = h;
        this.akun = akun;
    }

    public UUID p(String rencanaKode, String kode) {
        UUID id = pernyataan.get(rencanaKode + "/" + kode);
        if (id == null) {
            throw new IllegalArgumentException("tidak ada pernyataan " + rencanaKode + "/" + kode);
        }
        return id;
    }

    public RantaiUji muat(String jalur, LocalDate mulaiIndikator) {
        JsonNode akar;
        try (InputStream in = RantaiUji.class.getResourceAsStream(jalur)) {
            if (in == null) {
                throw new IOException("Tidak ada " + jalur);
            }
            akar = YAMLMapper.builder().build().readTree(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Pelaku.tetapkan(akun.apply("budi"));
        for (JsonNode i : akar.path("indikator")) {
            layanan.tambahIndikator(indikator(i), mulaiIndikator);
        }
        for (JsonNode r : akar.path("rencana")) {
            Pelaku.tetapkan(akun.apply(r.path("oleh").asString()));
            String kode = r.path("kode").asString();
            UUID v = layanan.buatRencana(new LayananStrategi.IsianRencana(r.path("jenis").asString(), h.id(r.path("unit").asString()),
                kode, r.path("judul").asString(), angka(r, "mulai"), angka(r, "sampai"), false));
            versi.put(kode, v);
            rencana.put(kode, kueri.versi(v).rencanaId());
            int urutan = 1;
            for (JsonNode s : r.path("pernyataan")) {
                String jabatan = teks(s, "jabatan");
                UUID id = layanan.tambahPernyataan(v, new LayananStrategi.IsianPernyataan(s.path("jenis").asString(),
                    s.path("kode").asString(), s.path("teks").asString(), urutan++, jabatan == null ? null : h.id(jabatan),
                    tanggal(s, "mulai"), tanggal(s, "selesai")));
                pernyataan.put(kode + "/" + s.path("kode").asString(), id);
            }
            for (JsonNode s : r.path("pernyataan")) {
                for (JsonNode d : s.path("dari")) {
                    layanan.tautkan(p(kode, s.path("kode").asString()), d.path("rencana").asString(), d.path("kode").asString(),
                        d.path("kontribusi").asString());
                }
            }
            for (JsonNode x : r.path("indikator")) {
                layanan.kutipIndikator(v, p(kode, x.path("pernyataan").asString()), x.path("kode").asString(),
                    x.path("klasifikasi").asString());
            }
            for (JsonNode x : r.path("target")) {
                layanan.tetapkanTarget(v, new LayananStrategi.IsianTarget(x.path("indikator").asString(), h.id(x.path("unit").asString()),
                    x.path("periode").asString(), x.has("nilai") ? new BigDecimal(x.path("nilai").asString()) : null,
                    teks(x, "peringkat")));
            }
        }
        Pelaku.hapus();
        return this;
    }

    private LayananStrategi.IsianIndikator indikator(JsonNode i) {
        String jabatan = teks(i, "jabatan");
        return new LayananStrategi.IsianIndikator(teks(i, "kode"), teks(i, "nama"), teks(i, "definisi"), teks(i, "satuan"),
            teks(i, "skala"), teks(i, "arah"), teks(i, "metode"), teks(i, "pengukur"), teks(i, "parameter"), teks(i, "sumber_luar"),
            teks(i, "rujukan_luar"), teks(i, "jenis_periode"), jabatan == null ? null : h.id(jabatan), teks(i, "fungsi"),
            teks(i, "agregasi"), teks(i, "bobot_indikator"), false);
    }

    private static String teks(JsonNode n, String medan) {
        return n.has(medan) ? n.path(medan).asString() : null;
    }

    private static Integer angka(JsonNode n, String medan) {
        return n.has(medan) ? n.path(medan).asInt() : null;
    }

    private static LocalDate tanggal(JsonNode n, String medan) {
        return n.has(medan) ? LocalDate.parse(n.path(medan).asString()) : null;
    }
}
