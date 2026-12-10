package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Imports a register file in one transaction: code lists, issuers, managers, the read-back archive
 * (REG-50), and registers kept elsewhere (REG-51, REG-52). Every section is optional; every field a
 * section uses is required, without defaults. Format: {@code register-contoh.yaml} in the tests.
 */
@Service
public class ImporRegister {

    /** What was imported, per section. */
    public record Hasil(int kode, int penerbit, int pengelola, int arsip, int nomor) {
        public String uraian() {
            return "%d kode, %d penerbit, %d pengelola, %d nomor arsip, %d nomor register".formatted(
                kode, penerbit, pengelola, arsip, nomor);
        }
    }

    private static final Map<String, String> BAGIAN_KODE = Map.of(
        "jenis", "jenis_naskah", "klasifikasi", "klasifikasi", "subjenis", "subjenis_surat",
        "jenis_dokumen", "jenis_dokumen");

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Jejak jejak;
    private final LayananKode kode;
    private final LayananRegister register;
    private final YAMLMapper yaml = YAMLMapper.builder().build();

    ImporRegister(JdbcClient db, PlatformTransactionManager tm, Jejak jejak, LayananKode kode, LayananRegister register) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jejak = jejak;
        this.kode = kode;
        this.register = register;
    }

    public Hasil impor(InputStream berkas) {
        JsonNode akar = yaml.readTree(berkas);
        try {
            return transaksi.execute(tx -> {
                int nKode = 0;
                for (Map.Entry<String, String> b : BAGIAN_KODE.entrySet()) {
                    for (JsonNode k : daftar(akar, b.getKey())) {
                        kode.tambahKode(b.getValue(), teks(k, "kode"), teks(k, "nama"),
                            b.getKey().equals("jenis") ? wajib(k, "semua_penerbit").asBoolean() : null, tanggal(k, "mulai"));
                        nKode++;
                    }
                }
                int nPenerbit = 0;
                for (JsonNode p : daftar(akar, "penerbit")) {
                    kode.tambahPenerbit(teks(p, "kode"), teks(p, "jabatan"), tanggal(p, "mulai"));
                    nPenerbit++;
                }
                for (JsonNode i : daftar(akar, "izin")) {
                    for (JsonNode p : wajib(i, "penerbit")) {
                        kode.izinkan(teks(i, "jenis"), p.asString());
                    }
                }
                int nPengelola = 0;
                for (JsonNode p : daftar(akar, "pengelola")) {
                    kode.tetapkanPengelola(teks(p, "jenis"), opsional(p, "penerbit"), teks(p, "pengelola"),
                        tanggal(p, "mulai"), opsional(p, "keterangan"));
                    nPengelola++;
                }
                int nArsip = arsip(daftar(akar, "arsip"));
                int nNomor = 0;
                for (JsonNode r : daftar(akar, "register")) {
                    nNomor += registerLama(r);
                }
                Hasil h = new Hasil(nKode, nPenerbit, nPengelola, nArsip, nNomor);
                jejak.catat("impor_register", Peran.ADMIN_ORGANISASI, null, null, "Impor register: " + h.uraian());
                return h;
            });
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }

    /** Numbers as read, into an empty archive; entries sharing a number form one conflict group. */
    private int arsip(List<JsonNode> entri) {
        if (entri.isEmpty()) {
            return 0;
        }
        if (db.sql("select count(*) from nomor_arsip").query(Integer.class).single() > 0) {
            throw new PerubahanDitolak("arsip_sudah_diimpor", "Arsip nomor lama sudah diimpor.");
        }
        Map<String, Integer> jumlah = new HashMap<>();
        for (JsonNode e : entri) {
            String t = opsional(e, "teks");
            if (t != null) {
                jumlah.merge(t, 1, Integer::sum);
            }
        }
        Map<String, Integer> kelompok = new HashMap<>();
        for (JsonNode e : entri) {
            String t = opsional(e, "teks");
            Integer grup = t != null && jumlah.get(t) > 1 ? kelompok.computeIfAbsent(t, x -> kelompok.size() + 1) : null;
            String tgl = opsional(e, "tanggal");
            db.sql("""
                    insert into nomor_arsip (id, teks, tanggal, perihal, sumber, masalah, kelompok_konflik)
                    values (?, ?, ?, ?, ?, ?, ?)""")
                .params(Uuid7.baru(), t, tgl == null ? null : LocalDate.parse(tgl), teks(e, "perihal"),
                    opsional(e, "sumber"), opsional(e, "masalah"), grup)
                .update();
        }
        return entri.size();
    }

    /**
     * A register kept elsewhere: the old format of December 2026, or a hand-kept list before this
     * module went live. Its numbers continue the register without a gap, and ordinary numbers do not
     * go back in date; the application then continues after them.
     */
    private int registerLama(JsonNode r) {
        String jenis = teks(r, "jenis");
        String penerbit = teks(r, "penerbit");
        int tahun = wajib(r, "tahun").asInt();
        String format = opsional(r, "format");
        LayananRegister.Register reg = register.registerUntukImpor(jenis, penerbit, tahun,
            format == null ? register.formatBaku() : format);
        record Akhir(int urut, LocalDate tanggal) {}
        Akhir akhir = db.sql("""
                select urut, tanggal from nomor where register_id = ? and sisipan is null order by urut desc limit 1""")
            .param(reg.id()).query(Akhir.class).optional().orElse(new Akhir(0, null));
        int urut = akhir.urut();
        LocalDate tanggalAkhir = akhir.tanggal();
        List<JsonNode> nomor = daftar(r, "nomor");
        for (JsonNode n : nomor) {
            int u = wajib(n, "urut").asInt();
            String sisipan = opsional(n, "sisipan");
            LocalDate tgl = tanggal(n, "tanggal");
            String label = "%s-%s %d nomor %03d%s".formatted(jenis, penerbit, tahun, u, sisipan == null ? "" : sisipan);
            if (tgl.getYear() != tahun) {
                throw new PerubahanDitolak("impor_tahun_beda", label + ": tanggal " + tgl + " di luar tahun register.");
            }
            if (sisipan == null) {
                if (u != urut + 1) {
                    throw new PerubahanDitolak("impor_nomor_celah", label + ": nomor berikutnya seharusnya %03d.".formatted(urut + 1));
                }
                if (tanggalAkhir != null && tgl.isBefore(tanggalAkhir)) {
                    throw new PerubahanDitolak("tanggal_mundur", label + ": tanggal " + tgl + " lebih awal dari nomor sebelumnya (" + tanggalAkhir + ").");
                }
                urut = u;
                tanggalAkhir = tgl;
            } else if (u > urut) {
                throw new PerubahanDitolak("impor_sisipan_tanpa_dasar", label + ": nomor sisipan sesudah nomor yang belum ada.");
            }
            String status = teks(n, "status");
            if (!List.of("dicadangkan", "batal").contains(status)) {
                throw new PerubahanDitolak("impor_status_sah", label + ": status " + status
                    + " tidak sah; berkas ditandatangani dilampirkan sesudah impor.");
            }
            java.util.UUID id = register.sisipkanBaris(reg, u, sisipan, opsional(n, "klas"), opsional(n, "subjenis"), tgl,
                teks(n, "perihal"), register.penandatangan(penerbit, tgl).orElse(null), "dicadangkan",
                opsional(n, "rujukan"), null, "impor", sisipan == null ? null : opsional(n, "alasan_sisipan"));
            if (status.equals("batal")) {
                db.sql("update nomor set status = 'batal', alasan_batal = ? where id = ?")
                    .params(teks(n, "alasan_batal"), id).update();
            }
        }
        return nomor.size();
    }

    private static List<JsonNode> daftar(JsonNode akar, String nama) {
        JsonNode n = akar.get(nama);
        if (n == null) {
            return List.of();
        }
        if (!n.isArray()) {
            throw new IllegalArgumentException("Bagian " + nama + " harus berupa daftar");
        }
        List<JsonNode> hasil = new ArrayList<>();
        n.forEach(hasil::add);
        return hasil;
    }

    private static JsonNode wajib(JsonNode n, String nama) {
        JsonNode v = n.get(nama);
        if (v == null || v.isNull()) {
            throw new IllegalArgumentException("Isian " + nama + " wajib ada: " + n);
        }
        return v;
    }

    private static String teks(JsonNode n, String nama) {
        String v = wajib(n, nama).asString();
        if (v.isBlank()) {
            throw new IllegalArgumentException("Isian " + nama + " kosong: " + n);
        }
        return v;
    }

    private static String opsional(JsonNode n, String nama) {
        JsonNode v = n.get(nama);
        return v == null || v.isNull() || v.asString().isBlank() ? null : v.asString();
    }

    private static LocalDate tanggal(JsonNode n, String nama) {
        return LocalDate.parse(teks(n, nama));
    }
}
