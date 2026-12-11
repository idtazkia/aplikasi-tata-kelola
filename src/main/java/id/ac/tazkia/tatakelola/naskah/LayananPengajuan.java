package id.ac.tazkia.tatakelola.naskah;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Submission rounds to Tawqi for every document this application signs (Module 4 design section 2,
 * Module 5 design A5): the signer check, the round with its signers and boxes, the call after the
 * owner's transaction commits, and Tawqi's outcome handed back to the owner.
 */
@Service
public class LayananPengajuan {

    private static final Logger LOG = LoggerFactory.getLogger(LayananPengajuan.class);

    /** A round. {@code pemilik}: {@code keputusan} or {@code naskah}; {@code pemilikId} that record's id. */
    public record Pengajuan(UUID id, String pemilik, UUID pemilikId, int putaran, String referensi, String status,
                            String dokumenTawqiId) {
    }

    /** One signer's round row: position code and box. */
    public record Penanda(int urutan, String kodeJabatan, KlienTawqi.Kotak kotak) {
    }

    /** The person who will sign for a position today, as printed (DEC-11, ACT-72). */
    public record Penandatangan(UUID jabatanId, UUID orangId, String sebutan, String namaLengkap, String kodeTawqi) {
    }

    /** The outcome of a send: sent, or the failure Tawqi or the network gave. */
    public record Kiriman(boolean terkirim, String galat) {
    }

    /** What the audit trail says a round belongs to. */
    public record Konteks(String objek, UUID objekId, String label, String kapasitas) {
    }

    private record Pelaksana(UUID orangId, String status, String sebutan, String namaLengkap) {
    }

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final KlienTawqi tawqi;
    private final PengaturanNaskah.Tawqi pengaturan;
    private final ObjectProvider<PemilikPengajuan> pemilik;

    LayananPengajuan(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, KlienTawqi tawqi,
                     PengaturanNaskah.Tawqi pengaturan, ObjectProvider<PemilikPengajuan> pemilik) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.tawqi = tawqi;
        this.pengaturan = pengaturan;
        this.pemilik = pemilik;
    }

    // --- The signer (DEC-11, DEC-12, ACT-72)

    /**
     * Whether the person exercising {@code jabatan} on {@code t} may sign, here and in Tawqi. A Plh
     * signs only when {@code plhBoleh}; otherwise the refusal uses {@code aturanPlh} and names the
     * absent holder.
     */
    public Penandatangan periksaPenanda(UUID jabatan, LocalDate t, boolean plhBoleh, String aturanPlh, String apaPlh) {
        String kode = db.sql("select kode_tawqi from jabatan where id = ?").param(jabatan)
            .query((rs, i) -> rs.getString(1)).list().getFirst();
        String namaJabatan = db.sql("select nama from nama_jabatan_pada(?, ?)").params(jabatan, t)
            .query(String.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("jabatan_tidak_berlaku", "Jabatan " + jabatan + " tidak berlaku pada " + t));
        if (kode == null) {
            throw new PerubahanDitolak("penerbit_tanpa_kode_tawqi",
                "Jabatan " + namaJabatan + " belum memiliki kode Tawqi; naskahnya tidak dapat ditandatangani.");
        }
        List<Pelaksana> semua = db.sql("""
                select x.orang_id, x.status, x.sebutan_jabatan as sebutan,
                       concat_ws(', ', concat_ws(' ', g.gelar_depan, o.nama), nullif(g.gelar_belakang, '')) as nama_lengkap
                from pelaksana_jabatan(?, ?) x
                join orang o on o.id = x.orang_id
                left join orang_gelar g on g.orang_id = o.id and g.berlaku @> ?::date""")
            .params(jabatan, t, t).query(Pelaksana.class).list();
        if (semua.isEmpty()) {
            throw new PerubahanDitolak("penerbit_tanpa_pelaksana", "Tidak ada yang menjalankan jabatan " + namaJabatan + " hari ini.");
        }
        Pelaksana x = semua.getFirst();
        if (x.status().equals("plh") && !plhBoleh) {
            String absen = db.sql("""
                    select string_agg(o.nama || ' (tidak hadir sampai ' || upper(k.berlaku) - 1 || ')', ', ')
                    from pemegang_jabatan p join orang o on o.id = p.orang_id
                    join ketidakhadiran k on k.pemegang_jabatan_id = p.id and k.berlaku @> ?::date
                    where p.jabatan_id = ? and p.status <> 'plh' and p.berlaku @> ?::date""")
                .params(t, jabatan, t).query(String.class).single();
            throw new PerubahanDitolak(aturanPlh,
                "%s menjalankan jabatan %s sebagai Plh; Plh tidak menandatangani %s. Tunggu %s."
                    .formatted(x.namaLengkap(), namaJabatan, apaPlh, absen));
        }
        KlienTawqi.Posisi posisi;
        try {
            posisi = tawqi.posisi(kode).orElseThrow(() -> new PerubahanDitolak("tawqi_tanpa_pemegang",
                "Tawqi tidak mencatat pemegang jabatan " + kode + " hari ini."));
        } catch (KlienTawqi.TawqiGagal e) {
            throw new PerubahanDitolak("tawqi_gagal", "Tawqi tidak dapat diperiksa: " + e.getMessage());
        }
        String email = db.sql("select email from orang where id = ?").param(x.orangId()).query(String.class).single();
        if (!email.equalsIgnoreCase(posisi.holder().email())) {
            throw new PerubahanDitolak("tawqi_pemegang_beda",
                "Tawqi mencatat %s sebagai pemegang %s, di sini %s.".formatted(posisi.holder().name(), kode, x.namaLengkap()));
        }
        if (!posisi.holder().activated()) {
            throw new PerubahanDitolak("tawqi_belum_aktivasi",
                x.namaLengkap() + " belum mengaktifkan tanda tangan di Tawqi.");
        }
        return new Penandatangan(jabatan, x.orangId(), x.sebutan(), x.namaLengkap(), kode);
    }

    // --- Rounds

    /**
     * A new round for a record, inside the owner's transaction. Signers and boxes pair by order;
     * a new round has a new external reference (Tawqi developer guide).
     */
    public UUID siapkan(String jenisPemilik, UUID pemilikId, List<Penandatangan> penanda, List<KlienTawqi.Kotak> kotak) {
        if (penanda.size() != kotak.size()) {
            throw new IllegalStateException("naskah memuat %d kotak tanda tangan untuk %d penanda tangan"
                .formatted(kotak.size(), penanda.size()));
        }
        String kolom = kolomPemilik(jenisPemilik);
        int putaran = db.sql("select coalesce(max(putaran), 0) + 1 from pengajuan_tawqi where " + kolom + " = ?")
            .param(pemilikId).query(Integer.class).single();
        UUID p = Uuid7.baru();
        db.sql("insert into pengajuan_tawqi (id, " + kolom + ", putaran, referensi, status) values (?, ?, ?, ?, 'disiapkan')")
            .params(p, pemilikId, putaran, "tatakelola:" + jenisPemilik + ":" + pemilikId + ":" + putaran).update();
        for (int i = 0; i < penanda.size(); i++) {
            KlienTawqi.Kotak k = kotak.get(i);
            db.sql("""
                    insert into penanda_pengajuan (pengajuan_id, urutan, kode_jabatan, kotak_halaman, kotak_x, kotak_y,
                        kotak_lebar, kotak_tinggi)
                    values (?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(p, i + 1, penanda.get(i).kodeTawqi(), k.page(), k.x(), k.y(), k.width(), k.height()).update();
        }
        return p;
    }

    /**
     * Sends a prepared or failed round (DEC-15). Called after the owner's transaction commits; the
     * same external reference makes a repeat safe.
     */
    public Kiriman kirim(UUID pengajuanId, byte[] pdf, String judul, LocalDate tanggal, String jenisDokumen, Konteks k) {
        Pengajuan p = pengajuan(pengajuanId);
        if (!p.status().equals("disiapkan") && !p.status().equals("gagal_kirim")) {
            throw new PerubahanDitolak("pengajuan_sudah_dikirim", "Pengajuan ini sudah dikirim.");
        }
        List<KlienTawqi.PenandaKirim> penanda = penanda(pengajuanId).stream()
            .map(x -> new KlienTawqi.PenandaKirim(x.kodeJabatan(), x.kotak())).toList();
        try {
            KlienTawqi.Dokumen d = tawqi.ajukan(pdf, p.referensi(), judul, tanggal, jenisDokumen, penanda);
            jalankan(() -> {
                db.sql("""
                        update pengajuan_tawqi set status = 'menunggu', dokumen_tawqi_id = ?, kode_dokumen = ?, galat = null,
                            dikirim_pada = ? where id = ?""")
                    .params(d.id(), d.documentCode(), OffsetDateTime.now(jam), p.id()).update();
                jejak.catat("kirim_tawqi", k.kapasitas(), k.objek(), k.objekId(),
                    "Mengirim " + k.label() + " ke Tawqi (" + d.documentCode() + ")");
                return null;
            });
            return new Kiriman(true, null);
        } catch (KlienTawqi.TawqiGagal e) {
            LOG.error("Pengiriman {} ke Tawqi gagal: {}", k.label(), e.getMessage());
            jalankan(() -> {
                db.sql("update pengajuan_tawqi set status = 'gagal_kirim', galat = ? where id = ?")
                    .params(e.getMessage(), p.id()).update();
                jejak.catat("kirim_tawqi_gagal", k.kapasitas(), k.objek(), k.objekId(),
                    "Pengiriman " + k.label() + " ke Tawqi gagal: " + e.getMessage());
                return null;
            });
            return new Kiriman(false, e.getMessage());
        }
    }

    /** The latest round of a record that failed to send. */
    public Optional<UUID> gagalTerakhir(String jenisPemilik, UUID pemilikId) {
        return db.sql("select id from pengajuan_tawqi where " + kolomPemilik(jenisPemilik) + " = ? and status = 'gagal_kirim'"
                + " order by putaran desc limit 1").param(pemilikId).query(UUID.class).optional();
    }

    /** Closes a round, inside the owner's transaction: {@code status} ditandatangani, ditolak, berakhir, ditarik. */
    public void selesai(UUID pengajuanId, String status, String kodeDokumen, String alasan) {
        db.sql("""
                update pengajuan_tawqi set status = ?, kode_dokumen = coalesce(?, kode_dokumen), alasan = ?, selesai_pada = ?
                where id = ?""").params(status, kodeDokumen, alasan, OffsetDateTime.now(jam), pengajuanId).update();
    }

    /** The Tawqi document of a record's waiting round, if any. */
    public Optional<String> dokumenMenunggu(String jenisPemilik, UUID pemilikId) {
        return db.sql("select dokumen_tawqi_id from pengajuan_tawqi where " + kolomPemilik(jenisPemilik)
                + " = ? and status = 'menunggu'").param(pemilikId).query(String.class).optional();
    }

    /** The Tawqi document of a record's signed round, if any. */
    public Optional<String> dokumenTertanda(String jenisPemilik, UUID pemilikId) {
        return db.sql("select dokumen_tawqi_id from pengajuan_tawqi where " + kolomPemilik(jenisPemilik)
                + " = ? and status = 'ditandatangani'").param(pemilikId).query(String.class).optional();
    }

    public List<Penanda> penanda(UUID pengajuanId) {
        return db.sql("""
                select urutan, kode_jabatan, kotak_halaman, kotak_x, kotak_y, kotak_lebar, kotak_tinggi
                from penanda_pengajuan where pengajuan_id = ? order by urutan""").param(pengajuanId)
            .query((rs, i) -> new Penanda(rs.getInt(1), rs.getString(2), new KlienTawqi.Kotak(rs.getInt(3),
                rs.getDouble(4), rs.getDouble(5), rs.getDouble(6), rs.getDouble(7)))).list();
    }

    // --- Outcome (DEC-14)

    /**
     * Acts on Tawqi's status of a submitted document, from the webhook or the poll. The status is
     * read from Tawqi, never taken from the webhook's body. {@code sumber}: the delivery ID, or the
     * poll, for the audit trail.
     */
    public void tangani(String dokumenTawqiId, String sumber) {
        Optional<Pengajuan> ada = db.sql(SELECT + " where dokumen_tawqi_id = ?").param(dokumenTawqiId)
            .query(Pengajuan.class).optional();
        if (ada.isEmpty() || !ada.get().status().equals("menunggu")) {
            return;
        }
        Pengajuan p = ada.get();
        PemilikPengajuan owner = pemilik.stream().filter(o -> o.pemilik().equals(p.pemilik())).findFirst()
            .orElseThrow(() -> new IllegalStateException("tidak ada pemilik pengajuan " + p.pemilik()));
        KlienTawqi.Dokumen d = tawqi.dokumen(dokumenTawqiId);
        switch (d.status()) {
            case "SIGNED" -> owner.ditandatangani(p, d, tawqi.unduh(dokumenTawqiId), sumber);
            case "REJECTED" -> {
                KlienTawqi.Penanda s = d.signers().stream().filter(x -> "REJECTED".equals(x.status())).findFirst()
                    .orElse(d.signers().getFirst());
                String jenis = s.rejectionKind();
                String alasan = s.rejectionReason() == null || s.rejectionReason().isBlank() ? jenis : s.rejectionReason();
                if ("HOLDER_ENDED".equals(jenis) || "TERM_ENDED".equals(jenis)) {
                    owner.berakhir(p, d, alasan, sumber);
                } else {
                    owner.ditolak(p, d, alasan, sumber);
                }
            }
            default -> {
                // PENDING: nothing yet. REVOKED: this application asked for it.
            }
        }
    }

    /** Rounds waiting longer than the configured time, checked with Tawqi (DEC-14). */
    public void periksaTertunda() {
        OffsetDateTime batas = OffsetDateTime.now(jam).minus(pengaturan.periksaSetelah());
        for (String id : db.sql("select dokumen_tawqi_id from pengajuan_tawqi where status = 'menunggu' and dikirim_pada < ?")
                .param(batas).query(String.class).list()) {
            try {
                tangani(id, "pemeriksaan berkala");
            } catch (RuntimeException e) {
                LOG.error("Pemeriksaan dokumen Tawqi {} gagal: {}", id, e.getMessage(), e);
            }
        }
    }

    private static final String SELECT = """
        select id, case when keputusan_id is not null then 'keputusan' else 'naskah' end as pemilik,
               coalesce(keputusan_id, naskah_id) as pemilik_id, putaran, referensi, status, dokumen_tawqi_id
        from pengajuan_tawqi""";

    public Pengajuan pengajuan(UUID id) {
        return db.sql(SELECT + " where id = ?").param(id).query(Pengajuan.class).single();
    }

    private static String kolomPemilik(String jenis) {
        return switch (jenis) {
            case "keputusan" -> "keputusan_id";
            case "naskah" -> "naskah_id";
            default -> throw new IllegalArgumentException("pemilik pengajuan tidak dikenal: " + jenis);
        };
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }

    /** Signer boxes of a rendered document, checked against the signers. */
    public static List<KlienTawqi.Kotak> kotak(PenyusunNaskah.Hasil h, int penanda) {
        if (h.kotak().size() != penanda) {
            throw new IllegalStateException("naskah memuat %d kotak tanda tangan untuk %d penanda tangan"
                .formatted(h.kotak().size(), penanda));
        }
        return new ArrayList<>(h.kotak());
    }
}
