package id.ac.tazkia.tatakelola.strategi;

import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;

/**
 * The first measures (design A3): complete activities of given types, obligations met on time, a
 * program's accreditation rank, decrees in force on a subject. A unit's activities and occurrences
 * include those of its descendants on the period's end.
 */
@Configuration
class PengukurBawaan {

    private static final String SUBPOHON = """
            (select u.id from unit u where u.berlaku @> :akhir
             and exists (select 1 from jalur_unit(u.id, :akhir) j where j.unit_id = :unit))""";

    @Bean
    Pengukur kegiatanLengkap(JdbcClient db) {
        return new Pengukur() {
            public String kode() {
                return "kegiatan_lengkap";
            }

            public void periksaParameter(JsonNode p) {
                daftarTeks(p, "jenis");
            }

            public boolean berlakuUntuk(UUID unit, LocalDate t) {
                return true;
            }

            public Hasil hitung(JsonNode p, UUID unit, LocalDate mulai, LocalDate akhir, LocalDate hariIni) {
                List<UUID> id = db.sql("""
                        select k.id from kegiatan k
                        where k.jenis = any(:jenis) and k.dibatalkan_pada is null and k.mulai between :mulai and :akhir
                          and k.unit_id in %s and kelengkapan_kegiatan(k.id, :hariIni) = 'lengkap'
                        order by k.mulai, k.id""".formatted(SUBPOHON))
                    .param("jenis", daftarTeks(p, "jenis").toArray(String[]::new)).param("mulai", mulai).param("akhir", akhir)
                    .param("unit", unit).param("hariIni", hariIni).query(UUID.class).list();
                return new Hasil(BigDecimal.valueOf(id.size()), null, id.stream().map(x -> "kegiatan:" + x).toList(), null);
            }
        };
    }

    @Bean
    Pengukur kewajibanTepatWaktu(JdbcClient db) {
        return new Pengukur() {
            public String kode() {
                return "kewajiban_tepat_waktu";
            }

            public void periksaParameter(JsonNode p) {
                daftarTeks(p, "kode");
            }

            public boolean berlakuUntuk(UUID unit, LocalDate t) {
                return true;
            }

            public Hasil hitung(JsonNode p, UUID unit, LocalDate mulai, LocalDate akhir, LocalDate hariIni) {
                LocalDate sampai = akhir.isAfter(hariIni) ? hariIni : akhir;
                List<Object[]> baris = db.sql("""
                        select j.id, status_jatuh_tempo(j.id, :hariIni) from jatuh_tempo j
                        where j.kode = any(:kode) and j.tanggal between :mulai and :sampai and j.ditutup_tanggal is null
                          and j.unit_id in %s order by j.tanggal, j.id""".formatted(SUBPOHON))
                    .param("kode", daftarTeks(p, "kode").toArray(String[]::new)).param("mulai", mulai).param("sampai", sampai)
                    .param("akhir", akhir).param("unit", unit).param("hariIni", hariIni)
                    .query((rs, i) -> new Object[] {rs.getObject(1, UUID.class), rs.getString(2)}).list();
                if (baris.isEmpty()) {
                    return new Hasil(null, null, List.of(), "Tidak ada jatuh tempo pada periode ini.");
                }
                List<String> tepat = new ArrayList<>();
                for (Object[] b : baris) {
                    if ("terpenuhi".equals(b[1])) {
                        tepat.add("kewajiban:" + b[0]);
                    }
                }
                BigDecimal persen = BigDecimal.valueOf(tepat.size() * 100L)
                    .divide(BigDecimal.valueOf(baris.size()), 2, RoundingMode.HALF_UP);
                return new Hasil(persen, null, tepat, null);
            }
        };
    }

    @Bean
    Pengukur akreditasiProdi(JdbcClient db) {
        return new Pengukur() {
            public String kode() {
                return "akreditasi_prodi";
            }

            public void periksaParameter(JsonNode p) {
                if (p != null && !p.isEmpty()) {
                    throw new PerubahanDitolak("pengukur_parameter_sah", "Pengukur akreditasi_prodi tidak memakai parameter.");
                }
            }

            public boolean berlakuUntuk(UUID unit, LocalDate t) {
                return db.sql("""
                        select exists (select 1 from unit u join jenis_unit ju on ju.id = u.jenis_unit_id
                                       where u.id = ? and ju.kode = 'prodi')""").param(unit).query(Boolean.class).single();
            }

            public Hasil hitung(JsonNode p, UUID unit, LocalDate mulai, LocalDate akhir, LocalDate hariIni) {
                return db.sql("""
                        select a.id, a.peringkat, n.peringkat as nilai from akreditasi_pada(?, ?) a
                        left join nilai_skala n on n.skala_kode = 'akreditasi' and n.nama = a.peringkat""")
                    .params(unit, akhir)
                    .query((rs, i) -> {
                        Integer n = (Integer) rs.getObject("nilai");
                        return n == null
                            ? new Hasil(null, null, List.of(), "Peringkat " + rs.getString("peringkat") + " tidak ada pada skala akreditasi.")
                            : new Hasil(null, n, List.of(), null);
                    })
                    .optional().orElse(new Hasil(null, null, List.of(), "Tidak ada akreditasi pada akhir periode."));
            }
        };
    }

    @Bean
    Pengukur keputusanBerlaku(JdbcClient db) {
        return new Pengukur() {
            public String kode() {
                return "keputusan_berlaku";
            }

            public void periksaParameter(JsonNode p) {
                teks(p, "tentang");
            }

            public boolean berlakuUntuk(UUID unit, LocalDate t) {
                return true;
            }

            public Hasil hitung(JsonNode p, UUID unit, LocalDate mulai, LocalDate akhir, LocalDate hariIni) {
                List<UUID> id = db.sql("""
                        select k.id from keputusan k where k.id in (select keputusan_berlaku(?)) and k.tentang ilike ?
                        order by k.tanggal_berlaku, k.id""")
                    .params(akhir, "%" + teks(p, "tentang") + "%").query(UUID.class).list();
                return new Hasil(BigDecimal.valueOf(id.size()), null, id.stream().map(x -> "keputusan:" + x).toList(), null);
            }
        };
    }

    static List<String> daftarTeks(JsonNode p, String medan) {
        if (p == null || !p.hasNonNull(medan) || !p.get(medan).isArray() || p.get(medan).isEmpty()) {
            throw new PerubahanDitolak("pengukur_parameter_sah", "Parameter " + medan + " wajib berupa daftar yang tidak kosong.");
        }
        List<String> hasil = new ArrayList<>();
        p.get(medan).forEach(x -> hasil.add(x.asString()));
        return hasil;
    }

    static String teks(JsonNode p, String medan) {
        if (p == null || !p.hasNonNull(medan) || p.get(medan).asString().isBlank()) {
            throw new PerubahanDitolak("pengukur_parameter_sah", "Parameter " + medan + " wajib diisi.");
        }
        return p.get(medan).asString().strip();
    }
}
