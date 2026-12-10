package id.ac.tazkia.tatakelola.organisasi;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read queries for the organization structure, reporting lines, history, vacancies, facts without
 * a decree, and policy warnings as of any date (ORG-06, ORG-08a, ORG-12c, ORG-15 to ORG-20a).
 */
@Service
class StrukturService {

    private static final int BATAS_PLH_BAKU = 30;

    private final JdbcTemplate jdbc;

    StrukturService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Unit tree as of {@code tanggal}, with positions and their active holders loaded in two
     * batch queries (no N+1).
     */
    @Transactional(readOnly = true)
    List<SimpulUnit> pohonUnit(LocalDate tanggal) {
        List<BarisUnit> unitList = jdbc.query("""
            with recursive pohon as (
                select u.id, un.kode, un.nama, ju.nama as jenis, null::uuid as induk_id, 0 as kedalaman,
                       array[un.kode::text] as jalur
                from unit u
                join unit_nama un on un.unit_id = u.id and un.berlaku @> ?::date
                join jenis_unit ju on ju.id = u.jenis_unit_id
                where u.berlaku @> ?::date
                  and not exists (
                      select 1 from unit_induk ui where ui.unit_id = u.id and ui.berlaku @> ?::date
                  )
                union all
                select c.id, cn.kode, cn.nama, cju.nama as jenis, ui.induk_id, p.kedalaman + 1,
                       p.jalur || cn.kode::text
                from unit_induk ui
                join pohon p on p.id = ui.induk_id
                join unit c on c.id = ui.unit_id and c.berlaku @> ?::date
                join unit_nama cn on cn.unit_id = c.id and cn.berlaku @> ?::date
                join jenis_unit cju on cju.id = c.jenis_unit_id
                where ui.berlaku @> ?::date
            )
            select id, kode, nama, jenis, induk_id, kedalaman
            from pohon
            order by jalur
            """,
            (rs, rowNum) -> new BarisUnit(
                rs.getObject("id", UUID.class),
                rs.getString("kode"),
                rs.getString("nama"),
                rs.getString("jenis"),
                rs.getObject("induk_id", UUID.class),
                rs.getInt("kedalaman")
            ),
            tanggal, tanggal, tanggal, tanggal, tanggal, tanggal
        );

        Map<UUID, List<JabatanPadaTanggal>> jabatanPerUnit = jabatanPerUnitPada(tanggal);
        return unitList.stream()
            .map(u -> new SimpulUnit(
                u.id(), u.kode(), u.nama(), u.jenis(), u.indukId(), u.kedalaman(),
                jabatanPerUnit.getOrDefault(u.id(), List.of())
            ))
            .toList();
    }

    private Map<UUID, List<JabatanPadaTanggal>> jabatanPerUnitPada(LocalDate tanggal) {
        List<BarisJabatan> rows = jdbc.query("""
            select j.id as jabatan_id,
                   ju.unit_id,
                   jn.kode,
                   jn.nama,
                   j.kode_tawqi,
                   p.id as pemegang_id,
                   p.status as pemegang_status,
                   pjp.nama_lengkap,
                   pjp.sebutan_jabatan
            from jabatan j
            join jabatan_nama jn on jn.jabatan_id = j.id and jn.berlaku @> ?::date
            join jabatan_unit ju on ju.jabatan_id = j.id and ju.berlaku @> ?::date
            left join pemegang_jabatan p on p.jabatan_id = j.id and p.berlaku @> ?::date
            left join lateral pemegang_jabatan_pada(j.id, ?::date) pjp on pjp.orang_id = p.orang_id
                 and pjp.status = p.status
            where j.berlaku @> ?::date
            order by jn.kode, p.status
            """,
            (rs, rowNum) -> new BarisJabatan(
                rs.getObject("jabatan_id", UUID.class),
                rs.getObject("unit_id", UUID.class),
                rs.getString("kode"),
                rs.getString("nama"),
                rs.getString("kode_tawqi"),
                rs.getObject("pemegang_id", UUID.class),
                rs.getString("pemegang_status"),
                rs.getString("nama_lengkap"),
                rs.getString("sebutan_jabatan")
            ),
            tanggal, tanggal, tanggal, tanggal, tanggal
        );

        Map<UUID, Map<UUID, JabatanPadaTanggal>> gabung = new LinkedHashMap<>();
        for (BarisJabatan r : rows) {
            Map<UUID, JabatanPadaTanggal> perJabatan =
                gabung.computeIfAbsent(r.unitId(), ignored -> new LinkedHashMap<>());
            JabatanPadaTanggal j = perJabatan.computeIfAbsent(r.jabatanId(), id -> new JabatanPadaTanggal(
                id, r.kode(), r.nama(), r.kodeTawqi(), new ArrayList<>()
            ));
            if (r.pemegangId() != null) {
                j.pemegang().add(new PemegangAktif(
                    r.pemegangId(), r.pemegangStatus(), r.namaLengkap(), r.sebutanJabatan()
                ));
            }
        }
        Map<UUID, List<JabatanPadaTanggal>> hasil = new LinkedHashMap<>();
        gabung.forEach((unitId, map) -> hasil.put(unitId, List.copyOf(map.values())));
        return hasil;
    }

    /** Reporting chart as of {@code tanggal} (ORG-08a). */
    @Transactional(readOnly = true)
    List<SimpulLapor> baganGarisLapor(LocalDate tanggal) {
        return jdbc.query("""
            with recursive bagan as (
                select j.id, jn.kode, jn.nama, un.nama as unit_nama, null::uuid as atasan_id, 0 as kedalaman,
                       array[jn.kode::text] as jalur
                from jabatan j
                join jabatan_nama jn on jn.jabatan_id = j.id and jn.berlaku @> ?::date
                join jabatan_unit ju on ju.jabatan_id = j.id and ju.berlaku @> ?::date
                join unit_nama un on un.unit_id = ju.unit_id and un.berlaku @> ?::date
                where j.berlaku @> ?::date
                  and not exists (
                      select 1 from garis_lapor gl where gl.jabatan_id = j.id and gl.berlaku @> ?::date
                  )
                union all
                select c.id, cn.kode, cn.nama, cun.nama as unit_nama, gl.atasan_id, b.kedalaman + 1,
                       b.jalur || cn.kode::text
                from garis_lapor gl
                join bagan b on b.id = gl.atasan_id
                join jabatan c on c.id = gl.jabatan_id and c.berlaku @> ?::date
                join jabatan_nama cn on cn.jabatan_id = c.id and cn.berlaku @> ?::date
                join jabatan_unit cju on cju.jabatan_id = c.id and cju.berlaku @> ?::date
                join unit_nama cun on cun.unit_id = cju.unit_id and cun.berlaku @> ?::date
                where gl.berlaku @> ?::date
            )
            select id, kode, nama, unit_nama, atasan_id, kedalaman
            from bagan
            order by jalur
            """,
            (rs, rowNum) -> new SimpulLapor(
                rs.getObject("id", UUID.class),
                rs.getString("kode"),
                rs.getString("nama"),
                rs.getString("unit_nama"),
                rs.getObject("atasan_id", UUID.class),
                rs.getInt("kedalaman")
            ),
            tanggal, tanggal, tanggal, tanggal, tanggal,
            tanggal, tanggal, tanggal, tanggal, tanggal
        );
    }

    /** Vacant positions on {@code tanggal}: no definitive or Plt holder (ORG-18). */
    @Transactional(readOnly = true)
    List<JabatanKosong> jabatanKosong(LocalDate tanggal) {
        return jdbc.query("""
            select j.id, jn.kode, jn.nama, un.nama as unit_nama
            from jabatan j
            join jabatan_nama jn on jn.jabatan_id = j.id and jn.berlaku @> ?::date
            join jabatan_unit ju on ju.jabatan_id = j.id and ju.berlaku @> ?::date
            join unit_nama un on un.unit_id = ju.unit_id and un.berlaku @> ?::date
            where j.berlaku @> ?::date
              and not exists (
                  select 1 from pemegang_jabatan p
                  where p.jabatan_id = j.id
                    and p.berlaku @> ?::date
                    and p.status in ('definitif', 'plt')
              )
            order by un.kode, jn.kode
            """,
            (rs, rowNum) -> new JabatanKosong(
                rs.getObject("id", UUID.class),
                rs.getString("kode"),
                rs.getString("nama"),
                rs.getString("unit_nama")
            ),
            tanggal, tanggal, tanggal, tanggal, tanggal
        );
    }

    /**
     * Facts in effect on {@code tanggal} whose opening change set has basis {@code bukti_lain} or
     * {@code tidak_terdokumentasi} (ORG-20a), optionally filtered to {@code impor} (ORG-25h).
     */
    @Transactional(readOnly = true)
    List<FaktaTanpaSk> faktaTanpaSk(LocalDate tanggal, boolean hanyaImpor) {
        String filterImpor = hanyaImpor ? " and p.rute = 'impor' " : "";
        return jdbc.query("""
            select 'Unit' as kategori, un.kode, un.nama, p.jenis_dasar, p.keterangan_dasar, p.rute,
                   p.tanggal_berlaku, p.id as perubahan_id
            from unit_nama un
            join perubahan p on p.id = un.perubahan_buka
            where un.berlaku @> ?::date
              and p.jenis_dasar in ('bukti_lain', 'tidak_terdokumentasi')
            """ + filterImpor + """
            union all
            select 'Jabatan' as kategori, jn.kode, jn.nama, p.jenis_dasar, p.keterangan_dasar, p.rute,
                   p.tanggal_berlaku, p.id as perubahan_id
            from jabatan_nama jn
            join perubahan p on p.id = jn.perubahan_buka
            where jn.berlaku @> ?::date
              and p.jenis_dasar in ('bukti_lain', 'tidak_terdokumentasi')
            """ + filterImpor + """
            union all
            select 'Pemegang' as kategori, jn.kode, o.nama || ' (' || pj.status || ')', p.jenis_dasar,
                   p.keterangan_dasar, p.rute, p.tanggal_berlaku, p.id as perubahan_id
            from pemegang_jabatan pj
            join orang o on o.id = pj.orang_id
            join jabatan_nama jn on jn.jabatan_id = pj.jabatan_id and jn.berlaku @> ?::date
            join perubahan p on p.id = pj.perubahan_buka
            where pj.berlaku @> ?::date
              and p.jenis_dasar in ('bukti_lain', 'tidak_terdokumentasi')
            """ + filterImpor + """
            order by tanggal_berlaku desc, kategori, kode
            """,
            (rs, rowNum) -> new FaktaTanpaSk(
                rs.getString("kategori"),
                rs.getString("kode"),
                rs.getString("nama"),
                rs.getString("jenis_dasar"),
                rs.getString("keterangan_dasar"),
                rs.getString("rute"),
                rs.getDate("tanggal_berlaku").toLocalDate(),
                rs.getObject("perubahan_id", UUID.class)
            ),
            tanggal, tanggal, tanggal, tanggal
        );
    }

    /** Policy warnings as of {@code tanggal}: Plh > max days (ORG-12c) and > 2 terms (ORG-15). */
    @Transactional(readOnly = true)
    List<PeringatanKebijakan> peringatanPada(LocalDate tanggal) {
        int batasPlh = jdbc.query("""
            select batas_hari_plh from kebijakan_pelaksana where berlaku @> ?::date limit 1
            """,
            rs -> rs.next() ? rs.getInt("batas_hari_plh") : BATAS_PLH_BAKU,
            tanggal
        );

        List<PeringatanKebijakan> hasil = new ArrayList<>();
        hasil.addAll(jdbc.query("""
            select jn.kode, jn.nama, o.nama as nama_orang,
                   (coalesce(upper(pj.berlaku), ?::date + 1) - lower(pj.berlaku)) as hari
            from pemegang_jabatan pj
            join orang o on o.id = pj.orang_id
            join jabatan_nama jn on jn.jabatan_id = pj.jabatan_id and jn.berlaku @> ?::date
            where pj.berlaku @> ?::date
              and pj.status = 'plh'
              and (coalesce(upper(pj.berlaku), ?::date + 1) - lower(pj.berlaku)) > ?
            order by jn.kode
            """,
            (rs, rowNum) -> new PeringatanKebijakan(
                "Plh melebihi batas (" + batasPlh + " hari)",
                rs.getString("kode") + " — " + rs.getString("nama"),
                rs.getString("nama_orang") + " (" + rs.getInt("hari") + " hari)"
            ),
            tanggal, tanggal, tanggal, tanggal, batasPlh
        ));

        hasil.addAll(jdbc.query("""
            with riwayat as (
                select pj.jabatan_id, pj.orang_id, count(*) as jumlah_periode
                from pemegang_jabatan pj
                where pj.status = 'definitif'
                  and lower(pj.berlaku) <= ?::date
                group by pj.jabatan_id, pj.orang_id
                having count(*) > 2
            )
            select jn.kode, jn.nama, o.nama as nama_orang, r.jumlah_periode
            from riwayat r
            join orang o on o.id = r.orang_id
            join jabatan_nama jn on jn.jabatan_id = r.jabatan_id and jn.berlaku @> ?::date
            where exists (
                select 1 from pemegang_jabatan aktif
                where aktif.jabatan_id = r.jabatan_id
                  and aktif.orang_id = r.orang_id
                  and aktif.status = 'definitif'
                  and aktif.berlaku @> ?::date
            )
            order by jn.kode
            """,
            (rs, rowNum) -> new PeringatanKebijakan(
                "Melebihi dua periode berturut-turut (ORG-15)",
                rs.getString("kode") + " — " + rs.getString("nama"),
                rs.getString("nama_orang") + " (" + rs.getInt("jumlah_periode") + " periode)"
            ),
            tanggal, tanggal, tanggal
        ));
        return hasil;
    }

    /** History timeline of a single unit (ORG-06, ORG-26). */
    @Transactional(readOnly = true)
    List<JejakRiwayat> riwayatUnit(UUID unitId) {
        return jdbc.query("""
            select 'Nama' as aspek, un.kode || ' — ' || un.nama as nilai,
                   lower(un.berlaku) as mulai,
                   case when upper_inf(un.berlaku) then null else (upper(un.berlaku) - 1) end as selesai,
                   p.id as perubahan_id, p.judul, p.jenis_dasar, p.keterangan_dasar
            from unit_nama un
            join perubahan p on p.id = un.perubahan_buka
            where un.unit_id = ?
            union all
            select 'Induk' as aspek, coalesce(induk_nama.nama, '-') as nilai,
                   lower(ui.berlaku) as mulai,
                   case when upper_inf(ui.berlaku) then null else (upper(ui.berlaku) - 1) end as selesai,
                   p.id as perubahan_id, p.judul, p.jenis_dasar, p.keterangan_dasar
            from unit_induk ui
            join perubahan p on p.id = ui.perubahan_buka
            left join unit_nama induk_nama on induk_nama.unit_id = ui.induk_id
                and induk_nama.berlaku @> lower(ui.berlaku)
            where ui.unit_id = ?
            order by mulai desc, aspek
            """,
            (rs, rowNum) -> new JejakRiwayat(
                rs.getString("aspek"),
                rs.getString("nilai"),
                rs.getDate("mulai").toLocalDate(),
                rs.getDate("selesai") == null ? null : rs.getDate("selesai").toLocalDate(),
                rs.getObject("perubahan_id", UUID.class),
                rs.getString("judul"),
                rs.getString("jenis_dasar"),
                rs.getString("keterangan_dasar")
            ),
            unitId, unitId
        );
    }

    /** Active units on {@code tanggal} for dropdown selectors. */
    @Transactional(readOnly = true)
    List<Pilihan> daftarUnitAktif(LocalDate tanggal) {
        return jdbc.query("""
            select u.id, un.kode, un.nama
            from unit u
            join unit_nama un on un.unit_id = u.id and un.berlaku @> ?::date
            where u.berlaku @> ?::date
            order by un.kode
            """,
            (rs, rowNum) -> new Pilihan(rs.getObject("id", UUID.class), rs.getString("kode"), rs.getString("nama")),
            tanggal, tanggal
        );
    }

    /** Active positions on {@code tanggal} for dropdown selectors. */
    @Transactional(readOnly = true)
    List<Pilihan> daftarJabatanAktif(LocalDate tanggal) {
        return jdbc.query("""
            select j.id, jn.kode, jn.nama
            from jabatan j
            join jabatan_nama jn on jn.jabatan_id = j.id and jn.berlaku @> ?::date
            where j.berlaku @> ?::date
            order by jn.kode
            """,
            (rs, rowNum) -> new Pilihan(rs.getObject("id", UUID.class), rs.getString("kode"), rs.getString("nama")),
            tanggal, tanggal
        );
    }

    /** Active holdings on {@code tanggal} for dropdown selectors. */
    @Transactional(readOnly = true)
    List<PilihanPemegang> daftarPemegangAktif(LocalDate tanggal) {
        return jdbc.query("""
            select pj.id, jn.kode as kode_jabatan, jn.nama as nama_jabatan, o.nama as nama_orang, pj.status
            from pemegang_jabatan pj
            join jabatan_nama jn on jn.jabatan_id = pj.jabatan_id and jn.berlaku @> ?::date
            join orang o on o.id = pj.orang_id
            where pj.berlaku @> ?::date
            order by jn.kode, pj.status
            """,
            (rs, rowNum) -> new PilihanPemegang(
                rs.getObject("id", UUID.class),
                rs.getString("kode_jabatan") + " — " + rs.getString("nama_orang") + " (" + rs.getString("status") + ")"
            ),
            tanggal, tanggal
        );
    }

    private record BarisUnit(UUID id, String kode, String nama, String jenis, UUID indukId, int kedalaman) {
    }

    private record BarisJabatan(
        UUID jabatanId, UUID unitId, String kode, String nama, String kodeTawqi,
        UUID pemegangId, String pemegangStatus, String namaLengkap, String sebutanJabatan
    ) {
    }

    record SimpulUnit(
        UUID id, String kode, String nama, String jenis, UUID indukId, int kedalaman,
        List<JabatanPadaTanggal> jabatan
    ) {
    }

    record JabatanPadaTanggal(UUID id, String kode, String nama, String kodeTawqi, List<PemegangAktif> pemegang) {
    }

    record PemegangAktif(UUID id, String status, String namaLengkap, String sebutanJabatan) {
    }

    record SimpulLapor(UUID id, String kode, String nama, String unitNama, UUID atasanId, int kedalaman) {
    }

    record JabatanKosong(UUID id, String kode, String nama, String unitNama) {
    }

    record FaktaTanpaSk(
        String kategori, String kode, String nama, String jenisDasar, String keteranganDasar,
        String rute, LocalDate tanggalBerlaku, UUID perubahanId
    ) {
    }

    record PeringatanKebijakan(String aturan, String objek, String keterangan) {
    }

    record JejakRiwayat(
        String aspek, String nilai, LocalDate mulai, LocalDate selesai,
        UUID perubahanId, String judulPerubahan, String jenisDasar, String keteranganDasar
    ) {
    }

    record Pilihan(UUID id, String kode, String nama) {
    }

    record PilihanPemegang(UUID id, String label) {
    }
}
