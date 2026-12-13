package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;

/** The first evidence searches (design B4). A new search is a release; its parameters are data. */
@Configuration
class PencariBawaan {

    /** Activities of the given types held by the unit or below it, started in the period, complete (ACT-30). */
    @Bean
    PencariBukti pencariKegiatanLengkap(JdbcClient db) {
        return new PencariBukti() {
            public String kode() {
                return "kegiatan_lengkap";
            }

            public void periksaParameter(JsonNode p) {
                daftar(p, "jenis");
            }

            public List<String> cari(JsonNode p, UUID unit, LocalDate mulai, LocalDate sampai) {
                return db.sql("""
                        select 'kegiatan:' || k.id from kegiatan k
                        where k.jenis = any(?) and k.mulai >= ? and k.mulai <= ? and k.dibatalkan_pada is null
                          and ? in (select unit_id from jalur_unit(k.unit_id, k.mulai))
                          and kelengkapan_kegiatan(k.id, ?) = 'lengkap'
                        order by k.mulai, k.id""")
                    .params(daftar(p, "jenis").toArray(String[]::new), mulai, sampai, unit, sampai)
                    .query(String.class).list();
            }
        };
    }

    /** Decrees in force at the end of the period whose subject contains the given text. */
    @Bean
    PencariBukti pencariKeputusanBerlaku(JdbcClient db) {
        return new PencariBukti() {
            public String kode() {
                return "keputusan_berlaku";
            }

            public void periksaParameter(JsonNode p) {
                teks(p, "tentang");
            }

            public List<String> cari(JsonNode p, UUID unit, LocalDate mulai, LocalDate sampai) {
                return db.sql("""
                        select 'keputusan:' || k.id from keputusan k
                        where k.id in (select keputusan_berlaku(?::date)) and k.tentang ilike '%' || ? || '%'
                        order by k.tanggal_berlaku, k.id""")
                    .params(sampai, teks(p, "tentang")).query(String.class).list();
            }
        };
    }

    /** A controlled document of a given code ({@code JENIS-KLAS-NN}) with a revision in force. */
    @Bean
    PencariBukti pencariDokumenRevisiTerkini(JdbcClient db) {
        return new PencariBukti() {
            public String kode() {
                return "dokumen_revisi_terkini";
            }

            public void periksaParameter(JsonNode p) {
                teks(p, "kode");
            }

            public List<String> cari(JsonNode p, UUID unit, LocalDate mulai, LocalDate sampai) {
                return db.sql("""
                        select 'dokumen:' || d.id from dokumen_terkendali d
                        where d.jenis || '-' || d.klas || '-' || lpad(d.nn::text, 2, '0') = ?
                          and exists (select 1 from revisi_dokumen r where r.dokumen_id = d.id)""")
                    .param(teks(p, "kode")).query(String.class).list();
            }
        };
    }

    /** Follow-ups of the unit's findings in earlier audits, closed. */
    @Bean
    PencariBukti pencariTindakLanjutAuditLalu(JdbcClient db) {
        return new PencariBukti() {
            public String kode() {
                return "tindak_lanjut_audit_lalu_selesai";
            }

            public void periksaParameter(JsonNode p) {
                if (p.size() != 0) {
                    throw new PerubahanDitolak("pencari_parameter_sah", "Pencarian ini tidak memiliki isian tambahan.");
                }
            }

            public List<String> cari(JsonNode p, UUID unit, LocalDate mulai, LocalDate sampai) {
                return db.sql("""
                        select 'tindak_lanjut:' || tl.id from temuan_audit t join auditi a on a.id = t.auditi_id
                        join tindak_lanjut tl on tl.id = t.tindak_lanjut_id
                        where a.unit_id = ? and a.selesai < ? and tl.status = 'selesai' order by t.kode""")
                    .params(unit, mulai).query(String.class).list();
            }
        };
    }

    private static List<String> daftar(JsonNode p, String nama) {
        JsonNode x = p.get(nama);
        if (x == null || !x.isArray() || x.isEmpty()) {
            throw new PerubahanDitolak("pencari_parameter_sah", "Isian " + nama + " pada pencarian wajib memuat minimal satu pilihan.");
        }
        List<String> hasil = new ArrayList<>();
        x.forEach(v -> hasil.add(v.asString()));
        return hasil;
    }

    private static String teks(JsonNode p, String nama) {
        JsonNode x = p.get(nama);
        if (x == null || !x.isString() || x.asString().isBlank()) {
            throw new PerubahanDitolak("pencari_parameter_sah", "Isian " + nama + " pada pencarian wajib diisi.");
        }
        return x.asString().strip();
    }
}
