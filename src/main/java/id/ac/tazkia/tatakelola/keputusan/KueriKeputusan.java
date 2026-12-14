package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.akses.KueriAkses;
import id.ac.tazkia.tatakelola.naskah.KlienTawqi;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Reading decrees (design sections 4 to 8). Every query for a person other than the
 * administrator filters through {@link #BOLEH_BACA}: until a decree goes to its signer, only those
 * who work on it read it (DEC-68).
 */
@Service
public class KueriKeputusan {

    public record Ringkasan(UUID id, String asal, String status, String nomor, String tentang, String penerbit,
                            LocalDate tanggalDitetapkan, LocalDate tanggalBerlaku, LocalDate berlakuSampai,
                            boolean berlaku) {
    }

    public record BagianTampil(String jenis, int urutan, String teks, UUID merujuk, String merujukNomor,
                               Boolean merujukBerlaku) {
    }

    public record DiktumTampil(int urutan, String label, String teks, List<Relasi> disentuh) {
    }

    /** {@code keputusanId}: the decree on the other side; {@code diktum} null for the whole decree. */
    public record Relasi(UUID id, UUID keputusanId, String nomor, String tentang, String jenis, Integer diktum,
                         String status) {
    }

    public record Lampiran(UUID id, int urutan, String judul, String berkasNama) {
    }

    public record PembacaTampil(UUID id, String jenis, String uraian, String alasan, String oleh, OffsetDateTime pada) {
    }

    public record Pengajuan(int putaran, String referensi, String kodeJabatan, String status, String kodeDokumen,
                            String galat, String alasan, OffsetDateTime dikirimPada, OffsetDateTime selesaiPada) {
    }

    public record DokumenTampil(UUID id, String uraian) {
    }

    /** A position that will review the draft (DEC-61). */
    public record Penelaah(UUID id, String peran, String jabatan) {
    }

    /** A step of a review round; {@code hasil} null while it waits. */
    public record Telaah(UUID id, int putaran, String peran, String jabatan, String hasil, String nama, String sebutan,
                         String catatan, String rujukan, OffsetDateTime waktu) {
    }

    /** A unit a person drafts for. */
    public record Unit(UUID id, String nama) {
    }

    public record Detail(LayananKeputusan.Baris k, String penerbit, boolean berlaku, List<BagianTampil> bagian,
                         List<DiktumTampil> diktum, List<Lampiran> lampiran, List<Relasi> keluar, List<Relasi> masuk,
                         List<PembacaTampil> pembaca, List<Pengajuan> pengajuan, List<DokumenTampil> dokumen,
                         String perubahanJudul, String perubahanStatus, String unitPenyusun, List<Penelaah> penelaah,
                         List<Telaah> telaah) {

        public List<BagianTampil> bagian(String jenis) {
            return bagian.stream().filter(b -> b.jenis().equals(jenis)).toList();
        }

        /** DEC-21: legal bases citing a decree here that is not in force today. */
        public List<BagianTampil> dasarTidakBerlaku() {
            return bagian.stream().filter(b -> b.merujuk() != null && !b.merujukBerlaku()).toList();
        }
    }

    /** DEC-23: a decree's end, or the planned end of a holding it made. */
    public record Peringatan(UUID objekId, UUID keputusanId, String nomor, String tentang, String uraian, LocalDate tanggal) {
    }

    /** DEC-32: a current fact whose decree is no longer in force. */
    public record DasarGugur(String jenis, UUID faktaId, String uraian, UUID keputusanId, String nomor, String sebab) {
    }

    /** DEC-33. */
    public record Penugasan(UUID keputusanId, String nomor, LocalDate tanggalDitetapkan, String jenis, String jabatan,
                            LocalDate mulai, LocalDate sampai) {
    }

    /** DEC-51; {@code kasus} in urutan of danger: beda, belum_diangkat, belum_aktivasi, kode_tidak_cocok. */
    public record Selisih(String kasus, String kode, String jabatan, String diSini, String diTawqi) {
    }

    private final JdbcClient db;
    private final Clock jam;
    private final KlienTawqi tawqi;
    private final PengaturanKeputusan.Umum umum;

    KueriKeputusan(JdbcClient db, Clock jam, KlienTawqi tawqi, PengaturanKeputusan.Umum umum) {
        this.db = db;
        this.jam = jam;
        this.tawqi = tawqi;
        this.umum = umum;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    private static boolean bacaSemua(Pengguna p) {
        return p.boleh(Izin.LIHAT_KEPUTUSAN_SEMUA);
    }

    private static boolean kelolaSemua(Pengguna p) {
        return p.boleh(Izin.KELOLA_KEPUTUSAN_SEMUA);
    }

    /** Whether the user may see the decree; a non-reader gets 404 (design section 6). */
    public boolean bolehBaca(Pengguna p, UUID id) {
        if (bacaSemua(p)) {
            return db.sql("select exists (select 1 from keputusan where id = ?)").param(id).query(Boolean.class).single();
        }
        if (p.orangId() == null) {
            return false;
        }
        return db.sql("select exists (select 1 from keputusan k where k.id = :id and " + BOLEH_BACA + ")")
            .param("id", id).param("orang", p.orangId()).param("t", hariIni()).query(Boolean.class).single();
    }

    /** Whether the user drafts this decree (DEC-60): the administrator, or a drafter of its unit. */
    public boolean bolehSusun(Pengguna p, UUID id) {
        if (kelolaSemua(p)) {
            return true;
        }
        return p.orangId() != null && db.sql("""
                select coalesce((select boleh_catat_kegiatan(unit_penyusun_id, ?, ?) from keputusan
                                 where id = ? and unit_penyusun_id is not null), false)""")
            .params(p.orangId(), hariIni(), id).query(Boolean.class).single();
    }

    /** Units the user drafts for today; every unit for the administrator. */
    public List<Unit> unitPenyusun(Pengguna p) {
        return db.sql("""
                select u.id, n.nama from unit u join unit_nama n on n.unit_id = u.id and n.berlaku @> :t::date
                where u.berlaku @> :t::date
                  and (cast(:admin as boolean) or boleh_catat_kegiatan(u.id, cast(:orang as uuid), :t::date))
                order by n.nama""")
            .param("t", hariIni()).param("admin", kelolaSemua(p)).param("orang", p.orangId()).query(Unit.class).list();
    }

    /**
     * Who reads decree {@code k} besides the administrator: its drafting unit and the persons who
     * reviewed it, always; its reviewers while it is under review; its readers once it is sent to its signer.
     */
    private static final String BOLEH_BACA = """
            ((k.status not in ('draf', 'ditelaah', 'disetujui') and boleh_baca_keputusan(k.id, :orang, :t::date))
             or (k.unit_penyusun_id is not null and boleh_catat_kegiatan(k.unit_penyusun_id, :orang, :t::date))
             or exists (select 1 from telaah_keputusan l where l.keputusan_id = k.id
                        and (l.orang_id = :orang
                             or (k.status in ('ditelaah', 'disetujui')
                                 and l.putaran = (select max(x.putaran) from telaah_keputusan x where x.keputusan_id = k.id)
                                 and exists (select 1 from pelaksana_jabatan(l.jabatan_id, :t) x where x.orang_id = :orang)))))""";

    private static final String KOLOM = """
            select k.id, k.asal, k.status, coalesce(k.nomor_teks, '') as nomor, k.tentang,
                   coalesce(k.penerbit_luar, (select n.nama from penerbit pn
                                               cross join lateral nama_jabatan_pada(pn.jabatan_id,
                                                   coalesce(k.tanggal_ditetapkan, :t::date)) n
                                               where pn.kode = k.penerbit)) as penerbit,
                   k.tanggal_ditetapkan, k.tanggal_berlaku, k.berlaku_sampai,
                   k.id in (select keputusan_berlaku(:t::date)) as berlaku
            from keputusan k
            """;

    private List<Ringkasan> terbaca(Pengguna p, String syarat, String urutan) {
        if (!bacaSemua(p) && p.orangId() == null) {
            return List.of();
        }
        JdbcClient.StatementSpec q = db.sql(KOLOM + "where " + syarat + (bacaSemua(p) ? "" : " and " + BOLEH_BACA) + urutan)
            .param("t", hariIni());
        return (bacaSemua(p) ? q : q.param("orang", p.orangId())).query(Ringkasan.class).list();
    }

    /** DEC-22: decrees the user may read; {@code teks} matches subject, number, or issuer. */
    public List<Ringkasan> daftar(Pengguna p, String teks, boolean hanyaBerlaku) {
        String pola = teks == null || teks.isBlank() ? null : teks.strip().toLowerCase();
        return terbaca(p, "true", " order by k.tanggal_ditetapkan desc nulls first, k.dibuat_pada desc").stream()
            // Drafts, reviews and decrees awaiting signature are not yet in force, but are still work in hand.
            .filter(r -> !hanyaBerlaku || r.berlaku() || LayananKeputusan.DISIAPKAN.contains(r.status())
                || r.status().equals("menunggu_tanda_tangan"))
            .filter(r -> pola == null || (r.tentang() + " " + r.nomor() + " " + r.penerbit()).toLowerCase().contains(pola))
            .toList();
    }

    /** The tabs of the decree list. */
    public static final String INSTITUSI = "institusi";
    public static final String LUAR = "luar";
    public static final String PROSES = "proses";

    private static final Map<String, String> SYARAT = Map.of(
        INSTITUSI, "k.status in ('ditetapkan', 'dicatat') and k.penerbit is not null",
        LUAR, "k.status in ('ditetapkan', 'dicatat') and k.penerbit_luar is not null",
        PROSES, "k.status not in ('ditetapkan', 'dicatat')");

    /** {@code penerbit}: a code of the register on one tab, the issuer's name on the other. */
    public record Saringan(String cari, String penerbit, Integer tahun, boolean berlaku) {
    }

    /** {@code keadaan}: what sets the decree apart from one in force as issued; null for that one. */
    public record Baris(UUID id, String status, String nomor, String tentang, String penerbit, String unit,
                        LocalDate tanggalDitetapkan, LocalDate tanggalBerlaku, LocalDate berlakuSampai, String keadaan) {
    }

    private static final String DAFTAR = """
            select k.id, k.status, coalesce(k.nomor_teks, '') as nomor, k.tentang, x.nama as penerbit,
                   (select nama from nama_unit_pada(k.unit_penyusun_id, :t::date)) as unit,
                   k.tanggal_ditetapkan, k.tanggal_berlaku, k.berlaku_sampai, k.dibuat_pada,
                   case when k.status not in ('ditetapkan', 'dicatat') then null
                        when k.tanggal_berlaku > :t::date then 'belum_berlaku'
                        when k.berlaku_sampai < :t::date then 'berakhir'
                        when k.id not in (select keputusan_berlaku(:t::date)) then 'dicabut'
                        when exists (select 1 from relasi_keputusan r where r.terhadap_id = k.id
                                     and r.keputusan_id in (select keputusan_berlaku(:t::date))) then 'diubah' end as keadaan
            from keputusan k
            cross join lateral (select coalesce(k.penerbit_luar,
                (select n.nama from penerbit pn
                 cross join lateral nama_jabatan_pada(pn.jabatan_id, coalesce(k.tanggal_ditetapkan, :t::date)) n
                 where pn.kode = k.penerbit)) as nama) x
            where %s""";

    /** One tab of the list, filtered; the newest first. */
    public Halaman<Baris> halaman(Pengguna p, String kelompok, Saringan s, Integer hal) {
        Map<String, Object> params = params(p);
        return Halaman.ambil(db, saring(p, kelompok, s, params)
            + " order by tanggal_ditetapkan desc nulls first, dibuat_pada desc, id", params, Baris.class, hal);
    }

    public long jumlah(Pengguna p, String kelompok) {
        return db.sql("select count(*) from keputusan k where " + syarat(p, kelompok)).params(params(p))
            .query(Long.class).single();
    }

    /** Issuers of the decrees on a tab that the person may read: codes, or names of outside issuers. */
    public List<String> penerbit(Pengguna p, String kelompok) {
        return db.sql("select distinct coalesce(k.penerbit_luar, k.penerbit) from keputusan k where " + syarat(p, kelompok)
            + " order by 1").params(params(p)).query(String.class).list();
    }

    public List<Integer> tahun(Pengguna p, String kelompok) {
        return db.sql("select distinct extract(year from k.tanggal_ditetapkan)::int from keputusan k where "
            + syarat(p, kelompok) + " order by 1 desc").params(params(p)).query(Integer.class).list();
    }

    private static String saring(Pengguna p, String kelompok, Saringan s, Map<String, Object> params) {
        StringBuilder sql = new StringBuilder("select * from (" + DAFTAR.formatted(syarat(p, kelompok)));
        if (s.penerbit() != null && !s.penerbit().isBlank()) {
            sql.append(" and coalesce(k.penerbit_luar, k.penerbit) = :penerbit");
            params.put("penerbit", s.penerbit());
        }
        if (s.tahun() != null) {
            sql.append(" and extract(year from k.tanggal_ditetapkan) = :tahun");
            params.put("tahun", s.tahun());
        }
        sql.append(") d where true");
        if (s.cari() != null && !s.cari().isBlank()) {
            sql.append(" and strpos(lower(concat_ws(' ', tentang, nomor, penerbit)), lower(:cari)) > 0");
            params.put("cari", s.cari().strip());
        }
        if (s.berlaku()) {
            sql.append(" and (keadaan is null or keadaan = 'diubah')");
        }
        return sql.toString();
    }

    private static String syarat(Pengguna p, String kelompok) {
        String s = SYARAT.get(kelompok);
        if (s == null) {
            throw new IllegalArgumentException("kelompok keputusan tidak dikenal: " + kelompok);
        }
        // Without a person there is nobody whose readership could be looked up.
        return bacaSemua(p) ? s : s + (p.orangId() == null ? " and false" : " and " + BOLEH_BACA);
    }

    private Map<String, Object> params(Pengguna p) {
        Map<String, Object> m = new HashMap<>();
        m.put("t", hariIni());
        if (p.orangId() != null) {
            m.put("orang", p.orangId());
        }
        return m;
    }

    /** What the administrator has to look at; {@code tanggal} null when the decree has ended already. */
    public record Tindak(UUID keputusanId, String nomor, String uraian, String sebab, LocalDate tanggal) {
    }

    /** DEC-23 and DEC-32 as one list: facts that lost their decree first, then ends by date. */
    public List<Tindak> perluTindakan() {
        List<Tindak> semua = new ArrayList<>(dasarGugur().stream()
            .map(g -> new Tindak(g.keputusanId(), g.nomor(), g.uraian(), "Keputusan dasarnya " + g.sebab(), null)).toList());
        semua.addAll(peringatan().stream()
            .map(x -> new Tindak(x.keputusanId(), x.nomor(), x.tentang(), x.uraian(), x.tanggal())).toList());
        return semua;
    }

    public Detail detail(UUID id) {
        LocalDate t = hariIni();
        LayananKeputusan.Baris k = db.sql(LayananKeputusan.KOLOM_BARIS).param(id).query(LayananKeputusan.Baris.class).single();
        Ringkasan r = db.sql(KOLOM + "where k.id = :id").param("t", t).param("id", id).query(Ringkasan.class).single();
        List<BagianTampil> bagian = db.sql("""
                select b.jenis, b.urutan, b.teks, b.merujuk_keputusan_id as merujuk, m.nomor_teks as merujuk_nomor,
                       case when m.id is null then null else m.id in (select keputusan_berlaku(?::date)) end as merujuk_berlaku
                from keputusan_bagian b left join keputusan m on m.id = b.merujuk_keputusan_id
                where b.keputusan_id = ? order by b.jenis, b.urutan""").params(t, id).query(BagianTampil.class).list();
        List<Relasi> masuk = db.sql("""
                select r.id, r.keputusan_id, k.nomor_teks as nomor, k.tentang, r.jenis, r.diktum, k.status
                from relasi_keputusan r join keputusan k on k.id = r.keputusan_id
                where r.terhadap_id = ? and k.status in ('ditetapkan', 'dicatat')
                order by k.tanggal_ditetapkan""").param(id).query(Relasi.class).list();
        List<Relasi> keluar = db.sql("""
                select r.id, r.terhadap_id as keputusan_id, k.nomor_teks as nomor, k.tentang, r.jenis, r.diktum, k.status
                from relasi_keputusan r join keputusan k on k.id = r.terhadap_id
                where r.keputusan_id = ? order by k.tanggal_ditetapkan""").param(id).query(Relasi.class).list();
        List<String> teksDiktum = db.sql("select teks from diktum where keputusan_id = ? order by urutan").param(id)
            .query(String.class).list();
        List<DiktumTampil> diktum = new ArrayList<>();
        for (int i = 0; i < teksDiktum.size(); i++) {
            int n = i + 1;
            diktum.add(new DiktumTampil(n, LayananKeputusan.LABEL.get(i), teksDiktum.get(i),
                masuk.stream().filter(x -> x.diktum() != null && x.diktum() == n).toList()));
        }
        List<Lampiran> lampiran = db.sql("""
                select id, urutan, judul, berkas_nama from lampiran_keputusan where keputusan_id = ? order by urutan""")
            .param(id).query(Lampiran.class).list();
        List<PembacaTampil> pembaca = db.sql("""
                select pk.id, pk.jenis,
                       case pk.jenis when 'semua_pegawai' then 'Semua pegawai'
                                     when 'jabatan' then (select nama from nama_jabatan_pada(pk.jabatan_id, ?::date))
                                     when 'unit' then (select nama from nama_unit_pada(pk.unit_id, ?::date))
                                     else (select nama from orang where id = pk.orang_id) end as uraian,
                       pk.alasan, %s as oleh, pk.dibuat_pada as pada
                from pembaca_keputusan pk join akun a on a.id = pk.dibuat_oleh left join orang o on o.id = a.orang_id
                where pk.keputusan_id = ? order by pk.dibuat_pada""".formatted(
                    KueriAkses.namaPelaku("o", "a")))
            .params(t, t, id).query(PembacaTampil.class).list();
        List<Pengajuan> pengajuan = db.sql("""
                select pt.putaran, pt.referensi,
                       (select string_agg(pp.kode_jabatan, ', ' order by pp.urutan) from penanda_pengajuan pp
                        where pp.pengajuan_id = pt.id) as kode_jabatan,
                       pt.status, pt.kode_dokumen, pt.galat, pt.alasan, pt.dikirim_pada, pt.selesai_pada
                from pengajuan_tawqi pt where pt.keputusan_id = ? order by pt.putaran""").param(id).query(Pengajuan.class).list();
        List<DokumenTampil> dokumen = db.sql("""
                select kd.id,
                       coalesce(d.jenis || '-' || d.klas || '-' || lpad(d.nn::text, 2, '0') || ' ' || d.judul || ' (revisi)',
                                kd.jenis_dokumen || '-' || kd.klas || ' ' || kd.judul || ' (baru)') as uraian
                from keputusan_dokumen kd left join dokumen_terkendali d on d.id = kd.dokumen_terkendali_id
                where kd.keputusan_id = ? order by kd.dibuat_pada""").param(id).query(DokumenTampil.class).list();
        String judul = null;
        String status = null;
        if (k.perubahanId() != null) {
            Map<String, Object> p = db.sql("select judul, status from perubahan where id = ?").param(k.perubahanId())
                .query().singleRow();
            judul = (String) p.get("judul");
            status = (String) p.get("status");
        }
        String unit = k.unitPenyusunId() == null ? null
            : db.sql("select nama from nama_unit_pada(?, ?)").params(k.unitPenyusunId(), t).query(String.class).single();
        List<Penelaah> penelaah = db.sql("""
                select id, peran, (select nama from nama_jabatan_pada(jabatan_id, ?)) as jabatan
                from penelaah_keputusan where keputusan_id = ? order by peran desc, dibuat_pada, id""")
            .params(t, id).query(Penelaah.class).list();
        List<Telaah> telaah = db.sql("""
                select id, putaran, peran, (select n.nama from nama_jabatan_pada(jabatan_id, dibuat_pada::date) n) as jabatan,
                       hasil, nama, sebutan, catatan, rujukan, waktu
                from telaah_keputusan where keputusan_id = ? order by putaran desc, peran desc, dibuat_pada, id""")
            .param(id).query(Telaah.class).list();
        return new Detail(k, r.penerbit(), r.berlaku(), bagian, diktum, lampiran, keluar, masuk, pembaca, pengajuan,
            dokumen, judul, status, unit, penelaah, telaah);
    }

    /** Drafts of this application the user may read, to attach a plan to. */
    public List<Ringkasan> draf(Pengguna p) {
        return terbaca(p, "k.status = 'draf' and k.asal = 'diterbitkan'", " order by k.dibuat_pada desc");
    }

    /** Archive decrees and those of outside issuers. */
    public List<Ringkasan> tercatat(Pengguna p) {
        return terbaca(p, "k.status = 'dicatat'", " order by k.tanggal_ditetapkan desc");
    }

    /** Decrees set or recorded that the user may read, for choosing what a draft amends, revokes, or cites. */
    public List<Ringkasan> pilihan(Pengguna p) {
        return terbaca(p, "k.status in ('ditetapkan', 'dicatat')", " order by k.tanggal_ditetapkan desc");
    }

    /** DEC-23: within {@code tatakelola.keputusan.peringatan-hari} of an end. */
    public List<Peringatan> peringatan() {
        LocalDate t = hariIni();
        LocalDate batas = t.plusDays(umum.peringatanHari());
        List<Peringatan> semua = new ArrayList<>(db.sql("""
                select k.id as objek_id, k.id as keputusan_id, k.nomor_teks as nomor, k.tentang, 'Berakhir' as uraian,
                       k.berlaku_sampai as tanggal
                from keputusan k
                where k.id in (select keputusan_berlaku(?::date)) and k.berlaku_sampai between ? and ?""")
            .params(t, t, batas).query(Peringatan.class).list());
        semua.addAll(db.sql("""
                select pj.id as objek_id, k.id as keputusan_id, k.nomor_teks as nomor, k.tentang,
                       'Masa jabatan ' || o.nama || ' sebagai ' || (select nama from nama_jabatan_pada(pj.jabatan_id, ?::date))
                           || ' berakhir' as uraian,
                       upper(pj.berlaku) - 1 as tanggal
                from pemegang_jabatan pj
                join perubahan p on p.id = pj.perubahan_buka
                join keputusan k on k.id = p.keputusan_id
                join orang o on o.id = pj.orang_id
                where pj.berlaku @> ?::date and not upper_inf(pj.berlaku) and upper(pj.berlaku) - 1 between ? and ?
                  and k.id in (select keputusan_berlaku(?::date))""")
            .params(t, t, t, batas, t).query(Peringatan.class).list());
        semua.sort(Comparator.comparing(Peringatan::tanggal));
        return semua;
    }

    /** DEC-32: nothing ends by itself; the administrator decides. */
    public List<DasarGugur> dasarGugur() {
        LocalDate t = hariIni();
        String sebab = """
                case when k.berlaku_sampai < ?::date then 'berakhir ' || to_char(k.berlaku_sampai, 'YYYY-MM-DD')
                     else 'dicabut' end""";
        String syarat = """
                k.status in ('ditetapkan', 'dicatat') and k.id not in (select keputusan_berlaku(?::date))""";
        List<DasarGugur> semua = new ArrayList<>(db.sql("""
                select 'pemegang_jabatan' as jenis, x.id as fakta_id,
                       o.nama || ' sebagai ' || (select nama from nama_jabatan_pada(x.jabatan_id, ?::date)) as uraian,
                       k.id as keputusan_id, k.nomor_teks as nomor, %s as sebab
                from pemegang_jabatan x join perubahan p on p.id = x.perubahan_buka join keputusan k on k.id = p.keputusan_id
                join orang o on o.id = x.orang_id
                where x.berlaku @> ?::date and %s""".formatted(sebab, syarat))
            .params(t, t, t, t).query(DasarGugur.class).list());
        semua.addAll(db.sql("""
                select 'jabatan' as jenis, x.id as fakta_id, (select nama from nama_jabatan_pada(x.jabatan_id, ?::date)) as uraian,
                       k.id as keputusan_id, k.nomor_teks as nomor, %s as sebab
                from jabatan_unit x join perubahan p on p.id = x.perubahan_buka join keputusan k on k.id = p.keputusan_id
                where x.berlaku @> ?::date and %s""".formatted(sebab, syarat))
            .params(t, t, t, t).query(DasarGugur.class).list());
        semua.addAll(db.sql("""
                select 'unit' as jenis, x.id as fakta_id, (select nama from nama_unit_pada(x.unit_id, ?::date)) as uraian,
                       k.id as keputusan_id, k.nomor_teks as nomor, %s as sebab
                from unit_induk x join perubahan p on p.id = x.perubahan_buka join keputusan k on k.id = p.keputusan_id
                where x.berlaku @> ?::date and %s""".formatted(sebab, syarat))
            .params(t, t, t, t).query(DasarGugur.class).list());
        return semua;
    }

    /** DEC-33: appointments and endings naming the person, from decrees the reader may read. */
    public List<Penugasan> penugasan(Pengguna pembaca, UUID orang) {
        LocalDate t = hariIni();
        return db.sql("""
                select k.id as keputusan_id, k.nomor_teks as nomor, k.tanggal_ditetapkan, i.jenis,
                       (select nama from nama_jabatan_pada((i.isi ->> 'jabatan')::uuid, p.tanggal_berlaku)) as jabatan,
                       p.tanggal_berlaku as mulai, (i.isi ->> 'sampai')::date as sampai
                from item_perubahan i join perubahan p on p.id = i.perubahan_id join keputusan k on k.id = p.keputusan_id
                where i.jenis in ('angkat', 'akhiri') and i.isi ->> 'orang' = ?
                  and k.status in ('ditetapkan', 'dicatat')
                  and (cast(? as boolean) or boleh_baca_keputusan(k.id, ?, ?::date))
                order by p.tanggal_berlaku""")
            .params(orang.toString(), bacaSemua(pembaca), pembaca.orangId(), t).query(Penugasan.class).list();
    }

    private record PosisiSini(String kode, String jabatan, String email, String nama, String emailPlh, String namaPlh) {
    }

    /**
     * DEC-51 (design section 8); the dangerous case first. Holders, whether absent or not, against
     * Tawqi's holder; a Plh against its acting holder. Calls Tawqi; its failure is the caller's to show.
     */
    public List<Selisih> rekonsiliasi() {
        LocalDate t = hariIni();
        List<PosisiSini> sini = db.sql("""
                select j.kode_tawqi as kode, (select nama from nama_jabatan_pada(j.id, :t)) as jabatan,
                       o.email, o.nama, op.email as email_plh, op.nama as nama_plh
                from jabatan j
                left join pemegang_jabatan p on p.jabatan_id = j.id and p.status <> 'plh' and p.berlaku @> :t
                left join orang o on o.id = p.orang_id
                left join pemegang_jabatan pp on pp.jabatan_id = j.id and pp.status = 'plh' and pp.berlaku @> :t
                left join orang op on op.id = pp.orang_id
                where j.kode_tawqi is not null and j.berlaku @> :t""")
            .param("t", t).query(PosisiSini.class).list();
        Map<String, PosisiSini> perKode = new HashMap<>();
        sini.forEach(s -> perKode.put(s.kode(), s));
        List<Selisih> hasil = new ArrayList<>();
        Map<String, KlienTawqi.Posisi> diTawqi = new HashMap<>();
        for (KlienTawqi.Posisi p : tawqi.posisi()) {
            diTawqi.put(p.code(), p);
            PosisiSini s = perKode.get(p.code());
            if (s == null) {
                hasil.add(new Selisih("kode_tidak_cocok", p.code(), p.title(), "tidak ada jabatan dengan kode ini",
                    p.holder() == null ? "tanpa pemegang" : p.holder().name()));
                continue;
            }
            bandingkan(hasil, s.kode(), s.jabatan(), s.email(), s.nama(), p.holder());
            bandingkan(hasil, s.kode(), "Plh. " + s.jabatan(), s.emailPlh(), s.namaPlh(), p.actingHolder());
        }
        for (PosisiSini s : sini) {
            if (!diTawqi.containsKey(s.kode())) {
                hasil.add(new Selisih("kode_tidak_cocok", s.kode(), s.jabatan(), s.nama() == null ? "tanpa pemegang" : s.nama(),
                    "kode tidak ada di Tawqi"));
            }
        }
        List<String> urutan = List.of("beda", "belum_diangkat", "belum_aktivasi", "kode_tidak_cocok");
        hasil.sort(Comparator.comparing((Selisih x) -> urutan.indexOf(x.kasus())).thenComparing(Selisih::kode));
        return hasil;
    }

    private static void bandingkan(List<Selisih> hasil, String kode, String jabatan, String email, String nama,
                                   KlienTawqi.Pemegang h) {
        if (h == null) {
            if (email != null) {
                hasil.add(new Selisih("belum_diangkat", kode, jabatan, nama, "tanpa pemegang"));
            }
        } else if (email == null || !email.equalsIgnoreCase(h.email())) {
            hasil.add(new Selisih("beda", kode, jabatan, email == null ? "tanpa pemegang" : nama, h.name()));
        } else if (!h.activated()) {
            hasil.add(new Selisih("belum_aktivasi", kode, jabatan, nama, h.name() + " (belum aktivasi)"));
        }
    }
}
