package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Pola;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Questions about the organization on a date (ORG-06, ORG-16 to ORG-20a, ORG-12c, ORG-15).
 * Every answer is a range lookup {@code berlaku @> tanggal} across the period tables.
 */
@Service
@Transactional(readOnly = true)
public class KueriOrganisasi {

    public record Nama(String kode, String nama) {}

    /** One unit in the structure on a date; {@code indukId} null for the root. */
    public record UnitStruktur(UUID unitId, UUID indukId, String jenis, String kode, String nama) {}

    public record Pemegang(UUID orangId, String status, String namaLengkap, String sebutanJabatan) {}

    public record JabatanOrang(UUID jabatanId, String kode, String nama, String status) {}

    public record Jabatan(UUID jabatanId, String kode, String nama, UUID unitId) {}

    /** A fact in effect whose basis is not a decree (ORG-20a). */
    public record FaktaTanpaSk(String fakta, String keterangan, String jenisDasar, String keteranganDasar,
                               String rute, UUID perubahanId) {}

    public record Peringatan(String jenis, UUID jabatanId, UUID orangId, String pesan) {}

    /** One entry of a unit's history, with the change set that made it (ORG-06, ORG-26). */
    public record RiwayatUnit(String apa, String nilai, LocalDate mulai, String presisi, String perubahan,
                              String jenisDasar, String keteranganDasar) {}

    /** Proposed Plh: the position standing in and its holder (ORG-12b). */
    public record UsulanPlh(UUID jabatanId, UUID orangId) {}

    private final JdbcClient db;

    KueriOrganisasi(JdbcClient db) {
        this.db = db;
    }

    public List<UnitStruktur> struktur(LocalDate tanggal) {
        return db.sql("""
                select u.id, ui.induk_id, j.kode as jenis, un.kode, un.nama
                from unit u
                join jenis_unit j on j.id = u.jenis_unit_id
                join unit_nama un on un.unit_id = u.id and un.berlaku @> :t
                left join unit_induk ui on ui.unit_id = u.id and ui.berlaku @> :t
                where u.berlaku @> :t
                order by un.kode""")
            .param("t", tanggal)
            .query((rs, n) -> new UnitStruktur(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                rs.getString(3), rs.getString(4), rs.getString(5)))
            .list();
    }

    public Optional<Nama> namaUnitPada(UUID unit, LocalDate tanggal) {
        return db.sql("select kode, nama from nama_unit_pada(?, ?)").params(unit, tanggal)
            .query(Nama.class).optional();
    }

    public Optional<Nama> namaJabatanPada(UUID jabatan, LocalDate tanggal) {
        return db.sql("select kode, nama from nama_jabatan_pada(?, ?)").params(jabatan, tanggal)
            .query(Nama.class).optional();
    }

    /** Positions in effect on a date, with their unit then; the org chart adds {@link #atasanPada}. */
    public List<Jabatan> jabatan(LocalDate tanggal) {
        return db.sql("""
                select j.id as jabatan_id, jn.kode, jn.nama, ju.unit_id
                from jabatan j
                join jabatan_nama jn on jn.jabatan_id = j.id and jn.berlaku @> :t
                join jabatan_unit ju on ju.jabatan_id = j.id and ju.berlaku @> :t
                where j.berlaku @> :t
                order by jn.kode""")
            .param("t", tanggal).query(Jabatan.class).list();
    }

    public Optional<UUID> unitJabatanPada(UUID jabatan, LocalDate tanggal) {
        return db.sql("select unit_id from jabatan_unit where jabatan_id = ? and berlaku @> ?::date")
            .params(jabatan, tanggal).query(UUID.class).optional();
    }

    /** The head position of a unit on a date (ORG-07d); empty when none is recorded. */
    public Optional<UUID> kepalaUnit(UUID unit, LocalDate tanggal) {
        return db.sql("select jabatan_id from kepala_unit where unit_id = ? and berlaku @> ?::date")
            .params(unit, tanggal).query(UUID.class).optional();
    }

    public Optional<UUID> atasanPada(UUID jabatan, LocalDate tanggal) {
        return db.sql("select atasan_id from garis_lapor where jabatan_id = ? and berlaku @> ?::date")
            .params(jabatan, tanggal).query(UUID.class).optional();
    }

    /** Holders on a date as they are printed (ORG-16, ORG-12e, design D1). */
    public List<Pemegang> pemegangPada(UUID jabatan, LocalDate tanggal) {
        return db.sql("select orang_id, status, nama_lengkap, sebutan_jabatan from pemegang_jabatan_pada(?, ?)")
            .params(jabatan, tanggal).query(Pemegang.class).list();
    }

    public List<JabatanOrang> jabatanOrangPada(UUID orang, LocalDate tanggal) {
        return db.sql("""
                select p.jabatan_id, jn.kode, jn.nama, p.status
                from pemegang_jabatan p
                join jabatan_nama jn on jn.jabatan_id = p.jabatan_id and jn.berlaku @> :t
                where p.orang_id = :o and p.berlaku @> :t
                order by jn.kode""")
            .param("o", orang).param("t", tanggal).query(JabatanOrang.class).list();
    }

    /** The holder of a position over exactly the given period ({@code daterange} text), for refusals. */
    public Optional<Pemegang> pemegangDalamMasa(UUID jabatan, String masa) {
        return db.sql("""
                select p.orang_id, p.status,
                       concat_ws(', ', concat_ws(' ', g.gelar_depan, o.nama), nullif(g.gelar_belakang, '')) as nama_lengkap,
                       null as sebutan_jabatan
                from pemegang_jabatan p
                join orang o on o.id = p.orang_id
                left join orang_gelar g on g.orang_id = o.id and g.berlaku @> lower(p.berlaku)
                where p.jabatan_id = ? and p.berlaku = ?::daterange""")
            .params(jabatan, masa).query(Pemegang.class).optional();
    }

    /** Positions in effect without a definitive or Plt holder (ORG-18). */
    public List<Jabatan> jabatanKosong(LocalDate tanggal) {
        return jabatan(tanggal).stream()
            .filter(j -> db.sql("""
                    select count(*) from pemegang_jabatan
                    where jabatan_id = ? and status <> 'plh' and berlaku @> ?::date""")
                .params(j.jabatanId(), tanggal).query(Integer.class).single() == 0)
            .toList();
    }

    /**
     * Facts in effect on a date whose basis is other evidence or undocumented (ORG-20a): units,
     * positions, holdings, each described with the names valid on that date.
     */
    public List<FaktaTanpaSk> faktaTanpaSk(LocalDate tanggal, boolean hanyaImpor) {
        return db.sql(FAKTA_TANPA_SK + URUT_FAKTA).param("t", tanggal).param("impor", hanyaImpor)
            .query(FaktaTanpaSk.class).list();
    }

    /** The same, a page at a time; {@code fakta} is {@code unit}, {@code jabatan}, {@code pemegang}, or null for all. */
    public Halaman<FaktaTanpaSk> faktaTanpaSk(LocalDate tanggal, boolean hanyaImpor, String fakta, Integer hal) {
        Map<String, Object> p = new HashMap<>(Map.of("t", tanggal, "impor", hanyaImpor));
        String q = FAKTA_TANPA_SK;
        if (fakta != null && !fakta.isBlank()) {
            q += " and f.fakta = :fakta";
            p.put("fakta", fakta);
        }
        return Halaman.ambil(db, q + URUT_FAKTA, p, FaktaTanpaSk.class, hal);
    }

    private static final String URUT_FAKTA = " order by f.fakta, f.keterangan, f.perubahan_buka, f.id";

    private static final String FAKTA_TANPA_SK = """
                with fakta as (
                    select 'unit' as fakta, un.nama as keterangan, un.perubahan_buka, un.id
                    from unit_nama un where un.berlaku @> :t
                    union all
                    select 'jabatan', jn.nama, jn.perubahan_buka, jn.id
                    from jabatan_nama jn where jn.berlaku @> :t
                    union all
                    select 'pemegang', o.nama || ' sebagai ' || jn.nama || ' (' || p.status || ')', p.perubahan_buka, p.id
                    from pemegang_jabatan p
                    join orang o on o.id = p.orang_id
                    join jabatan_nama jn on jn.jabatan_id = p.jabatan_id and jn.berlaku @> :t
                    where p.berlaku @> :t
                )
                select f.fakta, f.keterangan, c.jenis_dasar, c.keterangan_dasar, c.rute, c.id as perubahan_id
                from fakta f join perubahan c on c.id = f.perubahan_buka
                where c.jenis_dasar <> 'sk' and (not :impor or c.rute = 'impor')""";

    /**
     * Policy warnings on a date (ORG-12c, ORG-15): a Plh holding longer than the acting policy in
     * force when it began, and a definitive holding that makes more consecutive terms than the
     * position allows. Warnings are reported, never refused (review R9).
     */
    public List<Peringatan> peringatan(LocalDate tanggal) {
        List<Peringatan> plh = db.sql("""
                select p.jabatan_id, p.orang_id,
                       format('Plh %s hari, melebihi batas %s hari', upper(p.berlaku) - lower(p.berlaku), k.batas_hari_plh)
                from pemegang_jabatan p
                join kebijakan_pelaksana k on k.berlaku @> lower(p.berlaku)
                where p.status = 'plh' and p.berlaku @> :t
                  and upper(p.berlaku) - lower(p.berlaku) > k.batas_hari_plh""")
            .param("t", tanggal)
            .query((rs, n) -> new Peringatan("plh_melebihi_batas", rs.getObject(1, UUID.class),
                rs.getObject(2, UUID.class), rs.getString(3)))
            .list();
        List<Peringatan> periode = db.sql("""
                with recursive rantai(id, jabatan_id, orang_id, berlaku, ke) as (
                    select p.id, p.jabatan_id, p.orang_id, p.berlaku, 1
                    from pemegang_jabatan p
                    where p.status = 'definitif'
                      and not exists (select 1 from pemegang_jabatan s
                                      where s.jabatan_id = p.jabatan_id and s.orang_id = p.orang_id
                                        and s.status = 'definitif' and upper(s.berlaku) = lower(p.berlaku))
                    union all
                    select p.id, p.jabatan_id, p.orang_id, p.berlaku, r.ke + 1
                    from rantai r join pemegang_jabatan p
                      on p.jabatan_id = r.jabatan_id and p.orang_id = r.orang_id and p.status = 'definitif'
                     and lower(p.berlaku) = upper(r.berlaku)
                )
                select r.jabatan_id, r.orang_id, format('periode berturut-turut ke-%s, batas %s', r.ke, j.periode_maks)
                from rantai r join jabatan j on j.id = r.jabatan_id
                where r.berlaku @> :t and j.periode_maks is not null and r.ke > j.periode_maks""")
            .param("t", tanggal)
            .query((rs, n) -> new Peringatan("periode_melebihi_batas", rs.getObject(1, UUID.class),
                rs.getObject(2, UUID.class), rs.getString(3)))
            .list();
        return java.util.stream.Stream.concat(plh.stream(), periode.stream()).toList();
    }

    /**
     * The Plh to propose for an absence from {@code mulai} to {@code sampai} (ORG-12b): the first
     * position in the order in force whose holder is not absent during that time.
     */
    public Optional<UsulanPlh> usulanPlh(UUID jabatan, LocalDate mulai, LocalDate sampai) {
        return db.sql("""
                select u.pengganti_id, p.orang_id
                from urutan_plh u
                join pemegang_jabatan p on p.jabatan_id = u.pengganti_id and p.status <> 'plh'
                     and p.berlaku @> daterange(:m, :s, '[]')
                where u.jabatan_id = :j and u.berlaku @> :m
                  and not exists (select 1 from ketidakhadiran k
                                  where k.pemegang_jabatan_id = p.id and k.berlaku && daterange(:m, :s, '[]'))
                order by u.urutan
                limit 1""")
            .param("j", jabatan).param("m", mulai).param("s", sampai)
            .query((rs, n) -> new UsulanPlh(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class)))
            .optional();
    }

    public record Orang(UUID id, String jenis, String nama, String email, String ponsel, String nip, String nidn) {}

    /** The name a unit, position or person had on a date: for messages that would otherwise show an id. */
    // --- Bodies and functions (ORG-09a to ORG-09e)

    public record Badan(UUID id, String jenis, String kode, String nama, UUID unitId, String unit, LocalDate mulai,
                        LocalDate sampai) {
    }

    /** A seat on a date: the person sitting, their role, and the position they sit by (null in person). */
    public record Anggota(UUID orangId, String nama, String peran, UUID jabatanId, String jabatan) {
    }

    public record Penugasan(String fungsi, String namaFungsi, UUID cakupanId, String cakupan, String jenisPembawa,
                            UUID pembawaId, String pembawa, LocalDate mulai) {
    }

    /** Bodies existing on a date. */
    public List<Badan> badan(LocalDate t) {
        return db.sql("""
                select b.id, b.jenis, b.kode, b.nama, b.unit_id, un.nama as unit, lower(b.berlaku) as mulai,
                       upper(b.berlaku) - 1 as sampai
                from badan b join unit_nama un on un.unit_id = b.unit_id and un.berlaku @> ?::date
                where b.berlaku @> ?::date order by b.nama""").params(t, t).query(Badan.class).list();
    }

    /** The members of a body on a date, ketua and sekretaris first (ORG-09b). */
    public List<Anggota> anggota(UUID badan, LocalDate t) {
        return db.sql("""
                select a.orang_id, o.nama, a.peran, a.jabatan_id, jn.nama as jabatan
                from anggota_badan_pada(?, ?) a join orang o on o.id = a.orang_id
                left join jabatan_nama jn on jn.jabatan_id = a.jabatan_id and jn.berlaku @> ?::date
                order by case a.peran when 'ketua' then 0 when 'sekretaris' then 1 else 2 end, o.nama""")
            .params(badan, t, t).query(Anggota.class).list();
    }

    /** Function assignments in force on a date (ORG-09d). */
    public List<Penugasan> penugasan(LocalDate t) {
        return db.sql("""
                select p.fungsi, f.nama as nama_fungsi, p.cakupan_unit_id as cakupan_id, cu.nama as cakupan,
                       case when p.unit_id is not null then 'unit' when p.jabatan_id is not null then 'jabatan' else 'badan' end
                           as jenis_pembawa,
                       coalesce(p.unit_id, p.jabatan_id, p.badan_id) as pembawa_id,
                       coalesce(un.nama, jn.nama, b.nama) as pembawa, lower(p.berlaku) as mulai
                from penugasan_fungsi p join fungsi f on f.kode = p.fungsi
                join unit_nama cu on cu.unit_id = p.cakupan_unit_id and cu.berlaku @> :t
                left join unit_nama un on un.unit_id = p.unit_id and un.berlaku @> :t
                left join jabatan_nama jn on jn.jabatan_id = p.jabatan_id and jn.berlaku @> :t
                left join badan b on b.id = p.badan_id
                where p.berlaku @> :t order by f.nama, cu.nama""").param("t", t).query(Penugasan.class).list();
    }

    public List<String> fungsi() {
        return db.sql("select kode from fungsi order by kode").query(String.class).list();
    }

    public Optional<String> namaPada(UUID id, LocalDate tanggal) {
        return db.sql("""
                select nama from unit_nama where unit_id = :id and berlaku @> :t
                union all
                select nama from jabatan_nama where jabatan_id = :id and berlaku @> :t
                union all
                select nama from badan where id = :id and berlaku @> :t
                union all
                select nama from orang where id = :id""")
            .param("id", id).param("t", tanggal).query(String.class).optional();
    }

    public List<Orang> orang() {
        return db.sql("select id, jenis, nama, email, ponsel, nip, nidn from orang order by nama")
            .query(Orang.class).list();
    }

    /** People by part of their name or email and by kind, a page at a time; a null filter is not applied. */
    public Halaman<Orang> cariOrang(String teks, String jenis, Integer hal) {
        Map<String, Object> p = new HashMap<>();
        StringBuilder q = new StringBuilder("select id, jenis, nama, email, ponsel, nip, nidn from orang where true");
        if (teks != null && !teks.isBlank()) {
            q.append(" and nama || ' ' || email ilike :teks");
            p.put("teks", Pola.memuat(teks));
        }
        if (jenis != null && !jenis.isBlank()) {
            q.append(" and jenis = :jenis");
            p.put("jenis", jenis);
        }
        return Halaman.ambil(db, q.append(" order by nama, id").toString(), p, Orang.class, hal);
    }

    public Optional<Orang> orang(UUID id) {
        return db.sql("select id, jenis, nama, email, ponsel, nip, nidn from orang where id = ?")
            .param(id).query(Orang.class).optional();
    }

    /** The row holding a unit's name on a date: the row a correction changes (ORG-27). */
    public Optional<UUID> barisNamaUnit(UUID unit, LocalDate tanggal) {
        return db.sql("select id from unit_nama where unit_id = ? and berlaku @> ?::date")
            .params(unit, tanggal).query(UUID.class).optional();
    }

    /** Positions held by a person over time, with the change set behind each holding. */
    public record RiwayatPemegang(UUID jabatanId, String jabatan, String status, LocalDate mulai, LocalDate sampai,
                                  String presisi, String jenisDasar) {}

    public List<RiwayatPemegang> riwayatOrang(UUID orang) {
        return db.sql("""
                select p.jabatan_id, coalesce(jn.nama, '?') as jabatan, p.status,
                       lower(p.berlaku) as mulai, upper(p.berlaku) - 1 as sampai, c.presisi_tanggal as presisi, c.jenis_dasar
                from pemegang_jabatan p
                join perubahan c on c.id = p.perubahan_buka
                left join jabatan_nama jn on jn.jabatan_id = p.jabatan_id and jn.berlaku @> lower(p.berlaku)
                where p.orang_id = ?
                order by lower(p.berlaku)""")
            .param(orang).query(RiwayatPemegang.class).list();
    }

    /** Units this unit continues (ORG-06b). */
    public List<UUID> pendahulu(UUID unit) {
        return db.sql("select pendahulu_id from unit_pendahulu where unit_id = ?").param(unit).query(UUID.class).list();
    }

    /** Units that continue this unit (ORG-06b). */
    public List<UUID> penerus(UUID unit) {
        return db.sql("select unit_id from unit_pendahulu where pendahulu_id = ?").param(unit).query(UUID.class).list();
    }

    /** Names and parents of a unit over time, each with the change set and basis behind it. */
    public List<RiwayatUnit> riwayatUnit(UUID unit) {
        return db.sql("""
                select 'nama' as apa, un.nama as nilai, lower(un.berlaku) as mulai, c.presisi_tanggal as presisi,
                       c.judul as perubahan, c.jenis_dasar, c.keterangan_dasar
                from unit_nama un join perubahan c on c.id = un.perubahan_buka where un.unit_id = :u
                union all
                select 'induk', n.nama, lower(ui.berlaku), c.presisi_tanggal, c.judul, c.jenis_dasar, c.keterangan_dasar
                from unit_induk ui
                join perubahan c on c.id = ui.perubahan_buka
                join unit_nama n on n.unit_id = ui.induk_id and n.berlaku @> lower(ui.berlaku)
                where ui.unit_id = :u
                order by 3, 1""")
            .param("u", unit).query(RiwayatUnit.class).list();
    }
}
