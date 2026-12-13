package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.akreditasi.KeadaanBukti;
import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Pola;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Reads of sheets of reference data and of the requests for them (design sections 1 and 2). */
@Service
public class KueriLembar {

    public record Topik(UUID id, UUID unitId, String unit, String nama) {
    }

    public record Baris(String label, String nilai, String satuan, String keterangan) {
    }

    /**
     * One version. {@code status}: see E2. {@code alasanKembali}: why the signer rejected the memo.
     * {@code sumberJudul}, {@code sumberTautan}: what the published values rest on.
     */
    public record Lembar(UUID id, UUID topikId, String topik, UUID unitId, String unit, Integer nomor, LocalDate perTanggal, UUID naskahId,
                         String status, String alasanKembali, String sumber, String sumberJudul, String sumberTautan,
                         OffsetDateTime terbitPada) {

        public boolean draf() {
            return status.equals("draf");
        }

        /** Published, whether or not its source still stands. */
        public boolean pernahTerbit() {
            return terbitPada != null;
        }
    }

    /** {@code status}: {@code belum_ada}, or the state of the version that answers the request (E7). */
    public record Permintaan(UUID id, String keperluan, String keperluanJudul, UUID topikId, String topik, UUID unitId, String unit,
                             LocalDate tenggat, UUID lembarId, String status, String alasanBatal) {

        public boolean terpenuhi() {
            return status.equals("terbit");
        }
    }

    private record Mentah(UUID id, UUID topikId, String topik, UUID unitId, String unit, Integer nomor, LocalDate perTanggal,
                          UUID naskahId, String naskahStatus, String alasanKembali, String sumber, OffsetDateTime terbitPada) {
    }

    private record PermintaanMentah(UUID id, String keperluan, UUID topikId, String topik, UUID unitId, String unit, LocalDate tenggat,
                                    UUID lembarId, String alasanBatal) {
    }

    private static final String LEMBAR = """
            select l.id, l.topik_id, p.nama as topik, p.unit_id, (select nama from nama_unit_pada(p.unit_id, l.per_tanggal)) as unit,
                   l.nomor, l.per_tanggal, l.naskah_id, n.status as naskah_status, n.alasan_kembali, l.sumber, l.terbit_pada
            from lembar l join topik_rujukan p on p.id = l.topik_id left join naskah_kegiatan n on n.id = l.naskah_id""";

    private static final String TERBIT = LEMBAR + "\n" + """
            where l.terbit_pada is not null and l.nomor = (select max(x.nomor) from lembar x where x.topik_id = l.topik_id)
               and (p.nama ilike :pola or (select nama from nama_unit_pada(p.unit_id, :t)) ilike :pola
                    or exists (select 1 from baris_lembar b where b.lembar_id = l.id and b.label ilike :pola))""";

    private static final String URUT_TERBIT = " order by unit, lower(p.nama), l.id";

    private static final String PERMINTAAN = """
            select r.id, r.keperluan, r.topik_id, p.nama as topik, p.unit_id, (select nama from nama_unit_pada(p.unit_id, :t)) as unit,
                   r.tenggat, r.lembar_id, r.alasan_batal
            from permintaan_data r join topik_rujukan p on p.id = r.topik_id""";

    private final JdbcClient db;
    private final Clock jam;
    private final KeadaanBukti keadaan;
    private final KueriKegiatan kegiatan;

    KueriLembar(JdbcClient db, Clock jam, KeadaanBukti keadaan, KueriKegiatan kegiatan) {
        this.db = db;
        this.jam = jam;
        this.keadaan = keadaan;
        this.kegiatan = kegiatan;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Topics

    public Topik topik(UUID id) {
        return db.sql("select id, unit_id, (select nama from nama_unit_pada(unit_id, ?)) as unit, nama from topik_rujukan where id = ?")
            .params(hariIni(), id).query(Topik.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("topik_tidak_ada", "Topik data rujukan " + id + " tidak ada."));
    }

    /** Names in use in any unit, offered when data is asked for, so that the same thing keeps one name. */
    public List<String> namaTopik() {
        return db.sql("select distinct nama from topik_rujukan order by nama").query(String.class).list();
    }

    /** The topics of a unit, with the latest version of each; null where none was ever started. */
    public Map<Topik, Lembar> topikUnit(UUID unit) {
        Map<Topik, Lembar> hasil = new LinkedHashMap<>();
        for (UUID id : db.sql("select id from topik_rujukan where unit_id = ? order by lower(nama)").param(unit).query(UUID.class).list()) {
            hasil.put(topik(id), versi(id).stream().findFirst().orElse(null));
        }
        return hasil;
    }

    // --- Sheets

    /** Every version of a topic, the draft first, then the latest published. */
    public List<Lembar> versi(UUID topik) {
        return db.sql(LEMBAR + " where l.topik_id = ? order by l.nomor desc nulls first").param(topik).query(Mentah.class).list().stream()
            .map(this::jadi).toList();
    }

    public Lembar lembar(UUID id) {
        return db.sql(LEMBAR + " where l.id = ?").param(id).query(Mentah.class).optional().map(this::jadi)
            .orElseThrow(() -> new PerubahanDitolak("lembar_tidak_ada", "Lembar data rujukan " + id + " tidak ada."));
    }

    public List<Baris> baris(UUID lembar) {
        return db.sql("select label, nilai, satuan, keterangan from baris_lembar where lembar_id = ? order by urutan").param(lembar)
            .query(Baris.class).list();
    }

    /** The latest published version of every topic; {@code teks} in the topic, the unit, or a line. */
    public List<Lembar> terbit(String teks) {
        String pola = Pola.memuat(teks == null ? "" : teks);
        return db.sql(TERBIT + URUT_TERBIT).param("pola", pola).param("t", hariIni()).query(Mentah.class).list().stream()
            .map(this::jadi).toList();
    }

    /** As {@link #terbit(String)}, one page of it, of one unit when {@code unit} is given. */
    public Halaman<Lembar> halamanTerbit(String teks, UUID unit, Integer hal) {
        Map<String, Object> q = new HashMap<>(Map.of("pola", Pola.memuat(teks == null ? "" : teks), "t", hariIni()));
        String batas = "";
        if (unit != null) {
            batas = " and p.unit_id = :unit";
            q.put("unit", unit);
        }
        Halaman<Mentah> m = Halaman.ambil(db, TERBIT + batas + URUT_TERBIT, q, Mentah.class, hal);
        return new Halaman<>(m.isi().stream().map(this::jadi).toList(), m.nomor(), m.jumlah());
    }

    /** Units with published data, for the filter. */
    public List<KueriKegiatan.PilihanId> unitTerbit() {
        return db.sql("""
                select id, (select nama from nama_unit_pada(id, :t)) as nama from unit
                where id in (select p.unit_id from topik_rujukan p join lembar l on l.topik_id = p.id where l.terbit_pada is not null)
                order by nama""").param("t", hariIni()).query(KueriKegiatan.PilihanId.class).list();
    }

    /** A document published data may rest on; {@code jenis} is the kind of record. */
    public record Sumber(String jenis, String rujukan, String nama) {
    }

    /**
     * What {@link LayananLembar#terbitkan} accepts from the account for a unit: decrees in force, controlled
     * documents issued, and the unit's own signed documents and final evidence.
     */
    public List<Sumber> sumber(UUID unit, UUID akun) {
        return db.sql("""
                select jenis, jenis || ':' || id as rujukan, nama from (
                    select 'keputusan' as jenis, id, nomor_teks || ' tentang ' || tentang as nama, tanggal_ditetapkan as urut from keputusan
                    where id in (select keputusan_berlaku(:t)) and nomor_teks is not null
                    union all
                    select 'naskah', n.id, n.nomor_teks || ', ' || k.judul, n.tanggal
                    from naskah_kegiatan n join kegiatan k on k.id = n.kegiatan_id where k.unit_id = :u and n.status = 'ditandatangani'
                    union all
                    select 'bukti', b.id, to_char(k.mulai, 'DD-MM-YYYY') || ', ' || k.judul || ', ' || lower(j.nama), k.mulai
                    from bukti b join kegiatan k on k.id = b.kegiatan_id join jenis_artefak j on j.kode = b.jenis_artefak
                    where k.unit_id = :u and k.dibatalkan_pada is null and status_bukti(b.id, :t) = 'final'
                    union all
                    select 'dokumen', d.id, d.jenis || '-' || d.klas || '-' || lpad(d.nn::text, 2, '0') || ' ' || d.judul, null
                    from dokumen_terkendali d where exists (select 1 from revisi_dokumen r join nomor n on n.id = r.nomor_id
                                                            where r.dokumen_id = d.id and n.status = 'ditetapkan')) x
                order by jenis, urut desc, nama""").param("t", hariIni()).param("u", unit).query(Sumber.class).list().stream()
            .filter(x -> keadaan.bolehBaca(x.rujukan(), akun)).toList();
    }

    /** Activities of the memo's type held by the unit, latest first: the memo can be drafted in one of them. */
    public List<KueriKegiatan.PilihanId> kegiatanMemo(UUID unit, String jenis) {
        return db.sql("""
                select id, judul || ' (' || to_char(mulai, 'DD-MM-YYYY') || ')' as nama from kegiatan
                where unit_id = ? and jenis = ? and dibatalkan_pada is null order by mulai desc, id desc limit 20""")
            .params(unit, jenis).query(KueriKegiatan.PilihanId.class).list();
    }

    /** The version published before this one, for the values shown beside the empty fields (RUJ-05). */
    public Optional<Lembar> sebelumnya(Lembar l) {
        return versi(l.topikId()).stream().filter(x -> x.nomor() != null && (l.nomor() == null || x.nomor() < l.nomor())).findFirst();
    }

    private Lembar jadi(Mentah m) {
        String status;
        String judul = null;
        String tautan = null;
        if (m.terbitPada() != null) {
            KeadaanBukti.Keadaan x = keadaan.baca("lembar:" + m.id(), m.unitId(), hariIni());
            status = x.keadaan();
            KueriKegiatan.Status s = kegiatan.status(m.sumber());
            judul = s.judul();
            tautan = Rujukan.halaman(m.sumber());
        } else {
            status = "menunggu_tanda_tangan".equals(m.naskahStatus()) ? "menunggu_tanda_tangan" : "draf";
        }
        return new Lembar(m.id(), m.topikId(), m.topik(), m.unitId(), m.unit(), m.nomor(), m.perTanggal(), m.naskahId(), status,
            status.equals("draf") ? m.alasanKembali() : null, m.sumber(), judul, tautan, m.terbitPada());
    }

    // --- Requests

    /** Requests not cancelled for one topic. */
    public List<Permintaan> permintaanTopik(UUID topik) {
        return db.sql(PERMINTAAN + " where r.topik_id = :p and r.dibatalkan_pada is null order by r.tenggat").param("t", hariIni())
            .param("p", topik).query(PermintaanMentah.class).list().stream().map(this::jadi).toList();
    }

    /** Requests no published version answers yet, of every unit. */
    public List<Permintaan> permintaanTerbuka() {
        return db.sql(PERMINTAAN + " where r.dibatalkan_pada is null order by r.tenggat, lower(p.nama)").param("t", hariIni())
            .query(PermintaanMentah.class).list().stream().map(this::jadi).filter(r -> !r.terpenuhi()).toList();
    }

    public Permintaan permintaan(UUID id) {
        return db.sql(PERMINTAAN + " where r.id = :id").param("t", hariIni()).param("id", id).query(PermintaanMentah.class).optional()
            .map(this::jadi)
            .orElseThrow(() -> new PerubahanDitolak("permintaan_data_tidak_ada", "Permintaan data " + id + " tidak ada."));
    }

    /** The requests of one occasion, cancelled ones last. */
    public List<Permintaan> permintaanKeperluan(String keperluan) {
        return db.sql(PERMINTAAN + " where r.keperluan = :k order by r.dibatalkan_pada nulls first, unit, lower(p.nama)")
            .param("t", hariIni()).param("k", keperluan).query(PermintaanMentah.class).list().stream().map(this::jadi).toList();
    }

    /** The occasions that used a version (RUJ-04). */
    public List<Permintaan> pemakai(UUID lembar) {
        return db.sql(PERMINTAAN + " where r.lembar_id = :l and r.dibatalkan_pada is null order by r.tenggat").param("t", hariIni())
            .param("l", lembar).query(PermintaanMentah.class).list().stream().map(this::jadi).toList();
    }

    private Permintaan jadi(PermintaanMentah m) {
        return new Permintaan(m.id(), m.keperluan(), kegiatan.status(m.keperluan()).judul(), m.topikId(), m.topik(), m.unitId(), m.unit(),
            m.tenggat(), m.lembarId(), m.lembarId() == null ? "belum_ada" : lembar(m.lembarId()).status(), m.alasanBatal());
    }
}
