package id.ac.tazkia.tatakelola.akreditasi;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.akses.KueriAkses;
import id.ac.tazkia.tatakelola.mutu.KueriMutu;
import id.ac.tazkia.tatakelola.mutu.PencariBukti;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/** Reads instruments, batches, rounds, and computes readiness and the estimated score (C5 to C7). */
@Component
public class KueriAkreditasi {

    public record Instrumen(UUID id, String kode, String versi, String lembaga, String lembagaNama, String nama, String jenjang,
                            String skema, int skorMaks, String sumber) {
    }

    public record Kriteria(String kode, String nama) {
    }

    public record Ambang(String peringkat, BigDecimal batasBawah, boolean termasuk) {

        public String batasTeks() {
            return Pita.angka(batasBawah);
        }
    }

    public record Indikator(UUID id, String kriteriaKode, String kode, String teks, String kunci, BigDecimal bobot, String indikatorKode,
                            List<Pita> pita, boolean institusi) {

        public String bobotTeks() {
            return bobot == null ? null : Pita.angka(bobot);
        }
    }

    public record Pernyataan(String rencanaKode, String pernyataanKode) {
    }

    public record Butir(UUID id, int nomor, String kriteriaKode, String indikatorKode, String subKriteria, String buktiDiminta,
                        String lingkup, String jenisBukti, String pencari, String parameter, List<Pernyataan> pernyataan) {
    }

    public record Gelombang(UUID id, String kode, UUID instrumenId, String instrumen, LocalDate tinjauanMulai, LocalDate tinjauanSampai) {
    }

    public record Pengajuan(UUID id, UUID gelombangId, String gelombang, UUID instrumenId, String instrumen, UUID unitId, String unit,
                            UUID akreditasiId, String keputusan) {

        public boolean diputuskan() {
            return akreditasiId != null;
        }
    }

    public record Tahap(String tahap, LocalDate tanggal, UUID kegiatanId, String kegiatan) {
    }

    public record TemuanAsesmen(UUID id, UUID pengajuanId, String tahap, String kriteriaKode, String uraian, UUID tindakLanjutId,
                                String tindakLanjut, String statusTindakLanjut, LocalDate tenggat) {
    }

    /** An item as it stands in a batch or round; {@code status} is computed (C5). */
    public record Isian(UUID id, Butir butir, UUID gelombangId, UUID pengajuanId, UUID unitId, String status,
                        List<KeadaanBukti.Keadaan> bukti, String absenAlasan, String catatanKembali, String putusanOleh,
                        OffsetDateTime putusanPada, String hash) {

        public boolean institusi() {
            return pengajuanId == null;
        }
    }

    /** An indicator's score: {@code skor} null when there is none, with the reason in {@code kurang}. */
    public record Skor(Indikator indikator, Integer skor, BigDecimal figur, String periode, String asal, String pita, String catatan,
                       String dinilaiOleh, String kurang) {

        public String figurTeks() {
            return figur == null ? null : Pita.angka(figur);
        }
    }

    /** The estimate: {@code total} null when an indicator has no weight or no score, each named in {@code kurang} (R5). */
    public record Perkiraan(List<Skor> skor, BigDecimal total, BigDecimal totalMaks, String peringkat, List<String> kurang) {

        public String totalTeks() {
            return Pita.angka(total) + " dari " + Pita.angka(totalMaks);
        }
    }

    /** The name shown for whoever did something: the person, or the installation account. */
    private static final String PELAKU = " " + KueriAkses.namaPelaku("o", "a");

    private final JdbcClient db;
    private final HakAkses hak;
    private final Clock jam;
    private final ObjectMapper json;
    private final KeadaanBukti keadaan;
    private final KueriStrategi strategi;
    private final KueriMutu mutu;
    private final Map<String, PencariBukti> pencari;

    KueriAkreditasi(JdbcClient db, Clock jam, ObjectMapper json, KeadaanBukti keadaan, KueriStrategi strategi, KueriMutu mutu,
                    List<PencariBukti> pencari, HakAkses hak) {
        this.hak = hak;
        this.db = db;
        this.jam = jam;
        this.json = json;
        this.keadaan = keadaan;
        this.strategi = strategi;
        this.mutu = mutu;
        this.pencari = pencari.stream().collect(Collectors.toMap(PencariBukti::kode, Function.identity()));
    }

    // --- Instruments

    private static final String INSTRUMEN = """
            select i.id, i.kode, i.versi, i.lembaga, l.nama as lembaga_nama, i.nama, i.jenjang, i.skema, i.skor_maks, i.sumber
            from instrumen i join lembaga_akreditasi l on l.kode = i.lembaga""";

    public List<Instrumen> daftarInstrumen() {
        return db.sql(INSTRUMEN + " order by i.kode, i.versi").query(Instrumen.class).list();
    }

    public Instrumen instrumen(UUID id) {
        return db.sql(INSTRUMEN + " where i.id = ?").param(id).query(Instrumen.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("instrumen_tidak_ada", "Instrumen " + id + " tidak ada."));
    }

    public List<Kriteria> kriteria(UUID instrumen) {
        return db.sql("select kode, nama from kriteria_instrumen where instrumen_id = ? order by urutan").param(instrumen)
            .query(Kriteria.class).list();
    }

    public List<Ambang> ambang(UUID instrumen) {
        return db.sql("select peringkat, batas_bawah, termasuk from ambang_peringkat where instrumen_id = ? order by batas_bawah desc")
            .param(instrumen).query(Ambang.class).list();
    }

    public List<Indikator> indikator(UUID instrumen) {
        return db.sql("""
                select i.*, not exists (select 1 from butir_instrumen b where b.indikator_id = i.id and b.lingkup = 'prodi') as institusi
                from indikator_instrumen i where i.instrumen_id = ? order by i.urutan""").param(instrumen)
            .query((rs, n) -> new Indikator(rs.getObject("id", UUID.class), rs.getString("kriteria_kode"), rs.getString("kode"),
                rs.getString("teks"), rs.getString("kunci"), rs.getBigDecimal("bobot"), rs.getString("indikator_kode"),
                rs.getString("pita") == null ? List.of() : json.readValue(rs.getString("pita"), new TypeReference<List<Pita>>() { }),
                rs.getBoolean("institusi")))
            .list();
    }

    private static final String BUTIR = """
            select b.id, b.nomor, i.kriteria_kode, i.kode as indikator_kode, b.sub_kriteria, b.bukti_diminta, b.lingkup, b.jenis_bukti,
                   b.pencari, b.parameter::text as parameter,
                   array(select r.kode from butir_pernyataan x join rencana r on r.id = x.rencana_id where x.butir_id = b.id
                         order by r.kode, x.pernyataan_kode) as rencana,
                   array(select x.pernyataan_kode from butir_pernyataan x join rencana r on r.id = x.rencana_id where x.butir_id = b.id
                         order by r.kode, x.pernyataan_kode)::text[] as pernyataan
            from butir_instrumen b join indikator_instrumen i on i.id = b.indikator_id""";

    private static Butir butir(ResultSet rs, int n) throws SQLException {
        String[] rencana = (String[]) rs.getArray("rencana").getArray();
        String[] pernyataan = (String[]) rs.getArray("pernyataan").getArray();
        List<Pernyataan> p = new ArrayList<>();
        for (int i = 0; i < rencana.length; i++) {
            p.add(new Pernyataan(rencana[i], pernyataan[i]));
        }
        return new Butir(rs.getObject("id", UUID.class), rs.getInt("nomor"), rs.getString("kriteria_kode"), rs.getString("indikator_kode"),
            rs.getString("sub_kriteria"), rs.getString("bukti_diminta"), rs.getString("lingkup"), rs.getString("jenis_bukti"),
            rs.getString("pencari"), rs.getString("parameter"), p);
    }

    public List<Butir> butir(UUID instrumen) {
        return db.sql(BUTIR + " where b.instrumen_id = ? order by b.nomor").param(instrumen).query(KueriAkreditasi::butir).list();
    }

    // --- Batches and rounds

    private static final String GELOMBANG = """
            select g.id, g.kode, g.instrumen_id, i.nama || ' versi ' || i.versi as instrumen, lower(g.tinjauan) as tinjauan_mulai,
                   upper(g.tinjauan) - 1 as tinjauan_sampai
            from gelombang g join instrumen i on i.id = g.instrumen_id""";

    public List<Gelombang> daftarGelombang() {
        return db.sql(GELOMBANG + " order by upper(g.tinjauan) desc, g.kode").query(Gelombang.class).list();
    }

    public Gelombang gelombang(UUID id) {
        return db.sql(GELOMBANG + " where g.id = ?").param(id).query(Gelombang.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("gelombang_tidak_ada", "Gelombang " + id + " tidak ada."));
    }

    /** The period of each banded indicator's figure, by the instrument's indicator code. */
    public Map<String, String> periodeFigur(UUID gelombang) {
        Map<String, String> m = new LinkedHashMap<>();
        db.sql("""
                select i.kode, p.periode from periode_figur p join indikator_instrumen i on i.id = p.indikator_id
                where p.gelombang_id = ? order by i.urutan""").param(gelombang)
            .query((rs, n) -> m.put(rs.getString(1), rs.getString(2))).list();
        return m;
    }

    private static final String PENGAJUAN = """
            select p.id, p.gelombang_id, g.kode as gelombang, g.instrumen_id, i.nama || ' versi ' || i.versi as instrumen, p.unit_id,
                   (select nama from nama_unit_pada(p.unit_id, lower(g.tinjauan))) as unit, p.akreditasi_id,
                   (select a.nomor || ', ' || a.peringkat from akreditasi a where a.id = p.akreditasi_id) as keputusan
            from pengajuan p join gelombang g on g.id = p.gelombang_id join instrumen i on i.id = g.instrumen_id""";

    public List<Pengajuan> daftarPengajuan(UUID gelombang) {
        return db.sql(PENGAJUAN + " where p.gelombang_id = ? order by unit").param(gelombang).query(Pengajuan.class).list();
    }

    /** Rounds of every batch, newest batch first; {@code keputusan}: {@code belum} or {@code sudah}. */
    public Halaman<Pengajuan> cariPengajuan(UUID gelombang, String keputusan, Integer hal) {
        StringBuilder sql = new StringBuilder(PENGAJUAN).append(" where true");
        Map<String, Object> q = new LinkedHashMap<>();
        if (gelombang != null) {
            sql.append(" and g.id = :gelombang");
            q.put("gelombang", gelombang);
        }
        if (keputusan != null) {
            sql.append(switch (keputusan) {
                case "belum" -> " and p.akreditasi_id is null";
                case "sudah" -> " and p.akreditasi_id is not null";
                default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "keputusan " + keputusan);
            });
        }
        return Halaman.ambil(db, sql + " order by upper(g.tinjauan) desc, g.kode, unit, p.id", q, Pengajuan.class, hal);
    }

    public Pengajuan pengajuan(UUID id) {
        return db.sql(PENGAJUAN + " where p.id = ?").param(id).query(Pengajuan.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("pengajuan_akreditasi_tidak_ada", "Pengajuan akreditasi " + id + " tidak ada."));
    }

    public List<Tahap> tahap(UUID pengajuan) {
        return db.sql("""
                select t.tahap, t.tanggal, t.kegiatan_id, k.judul as kegiatan
                from tahap_pengajuan t left join kegiatan k on k.id = t.kegiatan_id where t.pengajuan_id = ? order by t.tanggal, t.tahap""")
            .param(pengajuan).query(Tahap.class).list();
    }

    private static final String TEMUAN = """
            select x.id, x.pengajuan_id, x.tahap, x.kriteria_kode, x.uraian, x.tindak_lanjut_id, tl.uraian as tindak_lanjut,
                   tl.status as status_tindak_lanjut, tl.tenggat
            from temuan_asesmen x left join tindak_lanjut tl on tl.id = x.tindak_lanjut_id""";

    public List<TemuanAsesmen> temuan(UUID pengajuan) {
        return db.sql(TEMUAN + " where x.pengajuan_id = ? order by x.kriteria_kode, x.id").param(pengajuan)
            .query(TemuanAsesmen.class).list();
    }

    public TemuanAsesmen satuTemuan(UUID id) {
        return db.sql(TEMUAN + " where x.id = ?").param(id).query(TemuanAsesmen.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("temuan_asesmen_tidak_ada", "Temuan asesmen " + id + " tidak ada."));
    }

    // --- Choices for the pages

    /** A statement of any plan or standards book, for the mapping of an item. */
    public record PilihanPernyataan(String rencana, String kode, String teks) {
    }

    public List<PilihanPernyataan> pilihanPernyataan() {
        return db.sql("""
                select rencana, kode, teks from (
                    select distinct on (r.kode, p.kode) r.kode as rencana, p.kode, p.teks, p.urutan
                    from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id join rencana r on r.id = v.rencana_id
                    where v.status <> 'batal' order by r.kode, p.kode, v.nomor desc) x
                order by x.rencana, x.urutan, x.kode""").query(PilihanPernyataan.class).list();
    }

    /** A record to choose as evidence, by its reference. */
    public record PilihanBukti(String rujukan, String judul) {
    }

    public List<PilihanBukti> pilihanDokumen() {
        return db.sql("""
                select 'dokumen:' || d.id as rujukan, d.jenis || '-' || d.klas || '-' || lpad(d.nn::text, 2, '0') || ' ' || d.judul as judul
                from dokumen_terkendali d where exists (select 1 from revisi_dokumen r where r.dokumen_id = d.id) order by 2""")
            .query(PilihanBukti.class).list();
    }

    /** The indicator periods of a unit that have a target or a figure. */
    public List<PilihanBukti> pilihanIndikator(UUID unit) {
        return db.sql("""
                select 'indikator:' || x.kode || ':' || x.periode as rujukan,
                       x.periode || ' ' || (select i.nama from indikator i where i.kode = x.kode order by lower(i.berlaku) desc limit 1) as judul
                from (select indikator_kode as kode, periode from capaian_indikator where unit_id = :unit
                      union select indikator_kode, periode from target_indikator where unit_id = :unit) x
                order by x.periode desc, 2""").param("unit", unit).query(PilihanBukti.class).list();
    }

    // --- Readiness (C5)

    private record Baris(UUID id, UUID butirId, UUID gelombangId, UUID pengajuanId, UUID unitId, LocalDate sampai, String absenAlasan,
                         String putusan, String putusanOleh, OffsetDateTime putusanPada, String putusanHash, String catatanKembali) {
    }

    private static final String BARIS = """
            select s.id, s.butir_id, s.gelombang_id, s.pengajuan_id, p.unit_id, upper(g.tinjauan) - 1 as sampai, s.absen_alasan, s.putusan,
                   """ + PELAKU + """
                    as putusan_oleh, s.putusan_pada, s.putusan_hash, s.catatan_kembali
            from isian_butir s join gelombang g on g.id = s.gelombang_id left join pengajuan p on p.id = s.pengajuan_id
            left join akun a on a.id = s.putusan_oleh left join orang o on o.id = a.orang_id
            join butir_instrumen b on b.id = s.butir_id""";

    public Isian isian(UUID id) {
        Baris b = db.sql(BARIS + " where s.id = ?").param(id).query(Baris.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("isian_tidak_ada", "Butir akreditasi " + id + " tidak ada."));
        Butir butir = db.sql(BUTIR + " where b.id = ?").param(b.butirId()).query(KueriAkreditasi::butir).single();
        return isian(b, butir, new HashMap<>());
    }

    /** The items of a round: its program items and the institution-wide items of its batch (C4). */
    public List<Isian> kesiapan(UUID pengajuan) {
        Pengajuan p = pengajuan(pengajuan);
        return kesiapan(p.instrumenId(), db.sql(BARIS + " where s.gelombang_id = ? and (s.pengajuan_id is null or s.pengajuan_id = ?) order by b.nomor")
            .params(p.gelombangId(), pengajuan).query(Baris.class).list());
    }

    /** The institution-wide items of a batch. */
    public List<Isian> kesiapanInstitusi(UUID gelombang) {
        return kesiapan(gelombang(gelombang).instrumenId(),
            db.sql(BARIS + " where s.gelombang_id = ? and s.pengajuan_id is null order by b.nomor").param(gelombang).query(Baris.class).list());
    }

    private List<Isian> kesiapan(UUID instrumen, List<Baris> baris) {
        Map<UUID, Butir> butir = butir(instrumen).stream().collect(Collectors.toMap(Butir::id, Function.identity()));
        Map<String, KeadaanBukti.Keadaan> terbaca = new HashMap<>();
        return baris.stream().map(b -> isian(b, butir.get(b.butirId()), terbaca)).toList();
    }

    private Isian isian(Baris b, Butir butir, Map<String, KeadaanBukti.Keadaan> terbaca) {
        UUID unit = b.unitId() == null ? strategi.lembaga(LocalDate.now(jam)) : b.unitId();
        List<KeadaanBukti.Keadaan> bukti = db.sql("select rujukan from bukti_butir where isian_id = ? order by rujukan").param(b.id())
            .query(String.class).list().stream()
            .map(r -> terbaca.computeIfAbsent(r + "|" + unit, k -> keadaan.baca(r, unit, b.sampai()))).toList();
        String hash = hash(bukti);
        String status;
        if (bukti.isEmpty()) {
            status = b.absenAlasan() != null ? "absen" : "tanpa_bukti";
        } else if (bukti.stream().anyMatch(k -> !k.akhir())) {
            status = "belum_final";
        } else if (b.putusan() != null && hash.equals(b.putusanHash())) {
            status = b.putusan();
        } else {
            status = "ditinjau";
        }
        return new Isian(b.id(), butir, b.gelombangId(), b.pengajuanId(), unit, status, bukti, b.absenAlasan(), b.catatanKembali(),
            b.putusanOleh(), b.putusanPada(), hash);
    }

    /** What a decision on an item judged: each reference, its state, and the content of its files. */
    private static String hash(List<KeadaanBukti.Keadaan> bukti) {
        String teks = bukti.stream()
            .map(k -> k.rujukan() + "|" + k.keadaan() + "|" + k.berkas().stream().map(f -> f.alamat() + "=" + f.sha256()).sorted()
                .collect(Collectors.joining(",")))
            .sorted().collect(Collectors.joining("\n"));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(teks.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Records the item's search finds that are not yet cited; suggestions, not evidence (C3). */
    public List<KeadaanBukti.Keadaan> saran(Isian i) {
        if (i.butir().pencari() == null) {
            return List.of();
        }
        Gelombang g = gelombang(i.gelombangId());
        LocalDate hariIni = LocalDate.now(jam);
        LocalDate sampai = g.tinjauanSampai().isBefore(hariIni) ? g.tinjauanSampai() : hariIni;
        PencariBukti p = pencari.get(i.butir().pencari());
        if (p == null) {
            throw new IllegalStateException("pencarian tidak ada: " + i.butir().pencari());
        }
        List<String> dikutip = i.bukti().stream().map(KeadaanBukti.Keadaan::rujukan).toList();
        return p.cari(json.readTree(i.butir().parameter()), i.unitId(), g.tinjauanMulai(), sampai).stream()
            .filter(r -> !dikutip.contains(r)).map(r -> keadaan.baca(r, i.unitId(), g.tinjauanSampai())).toList();
    }

    List<KeadaanBukti.Keadaan> saranUntuk(UUID akun, Isian i) {
        return saran(i).stream().map(k -> keadaan.untuk(akun, k)).toList();
    }

    // --- The estimated score (C7)

    private record SkorTersimpan(UUID indikatorId, int skor, String catatan, String oleh) {
    }

    public Perkiraan perkiraan(UUID pengajuan) {
        Pengajuan p = pengajuan(pengajuan);
        int maks = instrumen(p.instrumenId()).skorMaks();
        Map<String, String> periode = periodeFigur(p.gelombangId());
        Map<UUID, SkorTersimpan> tersimpan = db.sql("""
                select s.indikator_id, s.skor, s.catatan, """ + PELAKU + """
                    as oleh
                from skor_indikator s join akun a on a.id = s.dinilai_oleh left join orang o on o.id = a.orang_id
                where s.gelombang_id = ? and (s.pengajuan_id is null or s.pengajuan_id = ?)""")
            .params(p.gelombangId(), pengajuan).query(SkorTersimpan.class).list().stream()
            .collect(Collectors.toMap(SkorTersimpan::indikatorId, Function.identity()));
        UUID lembaga = strategi.lembaga(LocalDate.now(jam));
        List<Skor> skor = new ArrayList<>();
        for (Indikator i : indikator(p.instrumenId())) {
            if (i.kunci().equals("pita")) {
                skor.add(skorPita(i, i.institusi() ? lembaga : p.unitId(), periode.get(i.kode())));
                continue;
            }
            SkorTersimpan s = tersimpan.get(i.id());
            skor.add(s == null ? new Skor(i, null, null, null, null, null, null, null, "belum dinilai")
                : new Skor(i, s.skor(), null, null, null, null, s.catatan(), s.oleh(), null));
        }
        List<String> kurang = new ArrayList<>();
        List<String> tanpaBobot = skor.stream().filter(s -> s.indikator().bobot() == null).map(s -> s.indikator().kode()).toList();
        if (!tanpaBobot.isEmpty()) {
            kurang.add("instrumen tidak menyatakan bobot untuk " + String.join(", ", tanpaBobot));
        }
        skor.stream().filter(s -> s.skor() == null).forEach(s -> kurang.add(s.indikator().kode() + ": " + s.kurang()));
        if (!kurang.isEmpty()) {
            return new Perkiraan(skor, null, null, null, kurang);
        }
        BigDecimal total = skor.stream().map(s -> s.indikator().bobot().multiply(BigDecimal.valueOf(s.skor())))
            .reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(maks), 2, RoundingMode.HALF_UP);
        BigDecimal totalMaks = skor.stream().map(s -> s.indikator().bobot()).reduce(BigDecimal.ZERO, BigDecimal::add);
        String peringkat = ambang(p.instrumenId()).stream()
            .filter(a -> a.termasuk() ? total.compareTo(a.batasBawah()) >= 0 : total.compareTo(a.batasBawah()) > 0)
            .map(Ambang::peringkat).findFirst().orElse(null);
        return new Perkiraan(skor, total, totalMaks, peringkat, List.of());
    }

    /** A missing figure and a figure outside every band have no score, each with its reason (AKR-14, R5). */
    private Skor skorPita(Indikator i, UUID unit, String periode) {
        KueriStrategi.Nilai n;
        try {
            n = strategi.nilai(i.indikatorKode(), unit, periode);
        } catch (PerubahanDitolak e) {
            return new Skor(i, null, null, periode, null, null, null, null, e.getMessage());
        }
        if (n.nilai() == null) {
            return new Skor(i, null, null, periode, null, null, null, null,
                "belum ada angka " + i.indikatorKode() + " untuk " + periode + (n.catatan() == null ? "" : " (" + n.catatan() + ")"));
        }
        return Pita.untuk(i.pita(), n.nilai())
            .map(b -> new Skor(i, b.skor(), n.nilai(), periode, n.asal(), b.teks(), null, null, null))
            .orElseGet(() -> new Skor(i, null, n.nilai(), periode, n.asal(), null, null, null,
                "angka " + Pita.angka(n.nilai()) + " di luar semua rentang skor"));
    }

    /** The item as the account may read it: a closed record it cites keeps kind and number, without a link (UI-32). */
    public Isian untuk(UUID akun, Isian i) {
        return new Isian(i.id(), i.butir(), i.gelombangId(), i.pengajuanId(), i.unitId(), i.status(),
            i.bukti().stream().map(b -> keadaan.untuk(akun, b)).toList(), i.absenAlasan(), i.catatanKembali(), i.putusanOleh(), i.putusanPada(),
            i.hash());
    }

    // --- Rights (design section 4)

    public boolean pengelola(UUID akun) {
        return hak.boleh(akun, Izin.KELOLA_AKREDITASI);
    }

    /** Whether the account cites evidence on the item (AKR-15). */
    public boolean bolehKutip(UUID akun, Isian i) {
        return pengelola(akun) || (!i.institusi() && mutu.kepala(akun, i.unitId()));
    }

    /** Whether the batch or round the item belongs to has been decided; its evidence then stands (C11). */
    public boolean tertutup(Isian i) {
        if (i.pengajuanId() != null) {
            return pengajuan(i.pengajuanId()).diputuskan();
        }
        List<Pengajuan> semua = daftarPengajuan(i.gelombangId());
        return !semua.isEmpty() && semua.stream().allMatch(Pengajuan::diputuskan);
    }
}
