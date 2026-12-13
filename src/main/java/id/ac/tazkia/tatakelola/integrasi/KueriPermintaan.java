package id.ac.tazkia.tatakelola.integrasi;

import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Reads requested documents for their sender (INT-33), for the pages, and for the events. */
@Service
public class KueriPermintaan {

    public record Penandatangan(String nama, String sebutan) {
    }

    /** Tawqi's code and public page of a signed document (INT-53). */
    public record Verifikasi(String kode, String url) {
    }

    /** A request as its sender reads it, in the endpoints and in the body of an event. */
    public record Naskah(UUID id, String referensi, String jenis, String subjenis, String penerbit, String klas,
                         String bentuk, String perihal, String status, String tertundaKarena, String alasan,
                         String nomor, LocalDate tanggal, Penandatangan penandatangan, Verifikasi verifikasi,
                         boolean berkas, UUID menggantikan,
                         OffsetDateTime dibuatPada, OffsetDateTime berubahPada) {
    }

    /** {@code berikut}: the cursor of the next page; null on the last. */
    public record Halaman(List<Naskah> naskah, String berikut) {
    }

    /** A request on the administrator's list. */
    public record Ringkas(UUID id, String aplikasi, String referensi, String jenis, String perihal, String status,
                          String nomor, String tertundaKarena, OffsetDateTime dibuatPada) {
    }

    public record Peristiwa(UUID id, String aplikasi, String peristiwa, UUID permintaanId, String status, int percobaan,
                            OffsetDateTime dibuatPada, OffsetDateTime kirimPada, OffsetDateTime terkirimPada, String galat) {
    }

    private final JdbcClient db;
    private final Clock jam;

    KueriPermintaan(JdbcClient db, Clock jam) {
        this.db = db;
        this.jam = jam;
    }

    private static final String NASKAH = """
        select id, referensi, jenis, subjenis, penerbit, klas, bentuk, perihal, status, tertunda_karena, alasan,
               nomor_teks, tanggal, penandatangan_nama, penandatangan_sebutan, berkas_sha256 is not null as berkas,
               v.kode_dokumen, v.url_verifikasi, menggantikan_id, dibuat_pada, berubah_pada
        from permintaan_naskah p left join lateral (
            select r.kode_dokumen, r.url_verifikasi from pengajuan_tawqi r
            where r.status = 'ditandatangani' and (r.permintaan_id = p.id or r.keputusan_id = p.keputusan_id)) v on true""";

    private static Naskah naskah(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        String ttd = rs.getString("penandatangan_nama");
        String kode = rs.getString("kode_dokumen");
        return new Naskah(rs.getObject("id", UUID.class), rs.getString("referensi"), rs.getString("jenis"),
            rs.getString("subjenis"), rs.getString("penerbit"), rs.getString("klas"), rs.getString("bentuk"),
            rs.getString("perihal"), rs.getString("status"), rs.getString("tertunda_karena"), rs.getString("alasan"),
            rs.getString("nomor_teks"), rs.getObject("tanggal", LocalDate.class),
            ttd == null ? null : new Penandatangan(ttd, rs.getString("penandatangan_sebutan")),
            kode == null ? null : new Verifikasi(kode, rs.getString("url_verifikasi")), rs.getBoolean("berkas"),
            rs.getObject("menggantikan_id", UUID.class), rs.getObject("dibuat_pada", OffsetDateTime.class),
            rs.getObject("berubah_pada", OffsetDateTime.class));
    }

    Naskah naskah(UUID id) {
        return db.sql(NASKAH + " where id = ?").param(id).query(KueriPermintaan::naskah).optional()
            .orElseThrow(() -> tidakAda(id));
    }

    /** One request of the application; another application's answers as if it did not exist. */
    Naskah milik(UUID aplikasi, UUID id) {
        return db.sql(NASKAH + " where id = ? and aplikasi_id = ?").params(id, aplikasi).query(KueriPermintaan::naskah)
            .optional().orElseThrow(() -> tidakAda(id));
    }

    static PerubahanDitolak tidakAda(UUID id) {
        return new PerubahanDitolak("permintaan_tidak_ada", "Permintaan " + id + " tidak ada.");
    }

    /** The application's requests changed since a moment, oldest first (INT-13, INT-33). */
    Halaman berubah(UUID aplikasi, OffsetDateTime sejak, int batas, String kursor) {
        if (batas < 1 || batas > 200) {
            throw new PerubahanDitolak("batas_tidak_sah", "batas harus 1 hingga 200.");
        }
        OffsetDateTime dari = sejak;
        UUID sesudah = new UUID(0, 0);
        if (kursor != null) {
            try {
                String[] b = new String(Base64.getUrlDecoder().decode(kursor), java.nio.charset.StandardCharsets.UTF_8).split("\\|", 2);
                dari = OffsetDateTime.parse(b[0]);
                sesudah = UUID.fromString(b[1]);
            } catch (RuntimeException e) {
                throw new PerubahanDitolak("kursor_tidak_sah", "kursor harus nilai berikut dari halaman sebelumnya.");
            }
        }
        List<Naskah> hasil = new ArrayList<>(db.sql(NASKAH + " " + """
                where aplikasi_id = ? and (berubah_pada, id) > (?, ?) and berubah_pada >= ?
                order by berubah_pada, id limit ?""")
            .params(aplikasi, dari, sesudah, sejak, batas + 1).query(KueriPermintaan::naskah).list());
        if (hasil.size() <= batas) {
            return new Halaman(hasil, null);
        }
        hasil.removeLast();
        Naskah akhir = hasil.getLast();
        return new Halaman(hasil, Base64.getUrlEncoder().withoutPadding()
            .encodeToString((akhir.berubahPada() + "|" + akhir.id()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    // --- Pages

    private static final String RINGKAS = """
        select p.id, a.nama as aplikasi, p.referensi, p.jenis, p.perihal, p.status, p.nomor_teks as nomor,
               p.tertunda_karena, p.dibuat_pada
        from permintaan_naskah p join aplikasi a on a.id = p.aplikasi_id""";

    /** Requests that need someone here: a decree to check, or a document that cannot be issued yet. */
    public List<Ringkas> perluTindakan() {
        return db.sql(RINGKAS + " where p.status = 'diperiksa' or p.tertunda_karena is not null order by p.dibuat_pada")
            .query(Ringkas.class).list();
    }

    /** Requests by application and status, latest first. */
    public id.ac.tazkia.tatakelola.bersama.Halaman<Ringkas> cari(UUID aplikasi, String status, Integer hal) {
        StringBuilder sql = new StringBuilder(RINGKAS).append(" where true");
        Map<String, Object> p = new HashMap<>();
        if (aplikasi != null) {
            sql.append(" and p.aplikasi_id = :aplikasi");
            p.put("aplikasi", aplikasi);
        }
        if (status != null && !status.isBlank()) {
            sql.append(" and p.status = :status");
            p.put("status", status);
        }
        return id.ac.tazkia.tatakelola.bersama.Halaman.ambil(db, sql.append(" order by p.dibuat_pada desc, p.id desc").toString(), p,
            Ringkas.class, hal);
    }

    /** Counted beside the menu entry: what needs the administrator, and events that failed. */
    public int jumlahPerluTindakan() {
        return db.sql("""
                select (select count(*) from permintaan_naskah where status = 'diperiksa' or tertunda_karena is not null)
                     + (select count(*) from peristiwa_aplikasi where status = 'gagal')""").query(Integer.class).single();
    }

    private static final String PERISTIWA = """
        select e.id, a.nama as aplikasi, e.peristiwa, e.permintaan_id, e.status, e.percobaan, e.dibuat_pada, e.kirim_pada,
               e.terkirim_pada, e.galat
        from peristiwa_aplikasi e join aplikasi a on a.id = e.aplikasi_id""";

    public List<Peristiwa> peristiwaGagal() {
        return db.sql(PERISTIWA + " where e.status = 'gagal' order by e.dibuat_pada").query(Peristiwa.class).list();
    }

    public List<Peristiwa> peristiwa(UUID permintaan) {
        return db.sql(PERISTIWA + " where e.permintaan_id = ? order by e.dibuat_pada, e.id").param(permintaan)
            .query(Peristiwa.class).list();
    }

    // --- Codes (INT-43)

    public record Kode(String kode, String nama) {
    }

    public record DaftarKode(List<Kode> jenis, List<Kode> penerbit, List<Kode> klasifikasi, List<Kode> subjenis,
                             List<LayananAplikasi.Izin> izin) {
    }

    private List<Kode> kode(String tabel) {
        return db.sql("select kode, nama from " + tabel + " where berlaku @> ?::date order by kode")
            .param(LocalDate.now(jam)).query(Kode.class).list();
    }

    DaftarKode daftarKode(List<LayananAplikasi.Izin> izin) {
        LocalDate t = LocalDate.now(jam);
        List<Kode> penerbit = db.sql("""
                select p.kode, n.nama from penerbit p cross join lateral nama_jabatan_pada(p.jabatan_id, ?) n
                where p.berlaku @> ?::date order by p.kode""").params(t, t).query(Kode.class).list();
        return new DaftarKode(kode("jenis_naskah"), penerbit, kode("klasifikasi"), kode("subjenis_surat"), izin);
    }

    // --- Positions (INT-41)

    /** {@code status}: definitif, plt, plh, as recorded; no identity number, address or phone. */
    public record Pelaksana(String nama, String email, String status, String sebutan) {
    }

    public record Jabatan(UUID id, String kode, String nama, UUID unitId, List<Pelaksana> pelaksana) {
    }

    List<Pelaksana> pelaksana(UUID jabatan, LocalDate t) {
        return db.sql("""
                select concat_ws(', ', concat_ws(' ', g.gelar_depan, o.nama), nullif(g.gelar_belakang, '')) as nama,
                       o.email, x.status, x.sebutan_jabatan as sebutan
                from pelaksana_jabatan(?, ?) x join orang o on o.id = x.orang_id
                left join orang_gelar g on g.orang_id = o.id and g.berlaku @> ?::date""")
            .params(jabatan, t, t).query(Pelaksana.class).list();
    }

    // --- Study programs (INT-42)

    public record Prodi(UUID id, String kodePddikti, String nama, String jenjang, String gelar, String tahap, UUID unitId,
                        String lembagaAkreditasi, String peringkat, LocalDate akreditasiSampai) {
    }

    String kodePddikti(UUID prodi) {
        return db.sql("select kode_pddikti from program_studi where id = ?").param(prodi)
            .query((rs, i) -> Optional.ofNullable(rs.getString(1))).single().orElse(null);
    }
}
