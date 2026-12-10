package id.ac.tazkia.tatakelola.organisasi;

import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

/**
 * Drafts, previews (ORG-23, ORG-24), and enacts (ORG-25, ORG-25g, ORG-25h) change sets.
 * Preview applies every item inside a transaction, runs {@code set constraints all immediate} so
 * PostgreSQL's deferred invariants judge the draft, queries before/after state, and rolls back.
 * Enactment runs the exact same steps and commits.
 */
@Service
class PerubahanService {

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final ObjectMapper json;
    private final StrukturService struktur;

    PerubahanService(JdbcTemplate jdbc, TransactionTemplate tx, ObjectMapper json,
                     StrukturService struktur) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.json = json;
        this.struktur = struktur;
    }

    @Transactional(readOnly = true)
    List<RingkasanPerubahan> semua() {
        return jdbc.query("""
            select p.id, p.judul, p.tanggal_berlaku, p.presisi_tanggal, p.jenis_dasar,
                   p.keterangan_dasar, p.rute, p.status,
                   (select count(*) from item_perubahan ip where ip.perubahan_id = p.id) as jumlah_item
            from perubahan p
            order by p.tanggal_berlaku desc, p.id desc
            """,
            (rs, rowNum) -> new RingkasanPerubahan(
                rs.getObject("id", UUID.class),
                rs.getString("judul"),
                rs.getDate("tanggal_berlaku").toLocalDate(),
                rs.getString("presisi_tanggal"),
                rs.getString("jenis_dasar"),
                rs.getString("keterangan_dasar"),
                rs.getString("rute"),
                rs.getString("status"),
                rs.getInt("jumlah_item")
            )
        );
    }

    @Transactional(readOnly = true)
    HeaderPerubahan cari(UUID id) {
        return jdbc.query("""
            select id, judul, tanggal_berlaku, presisi_tanggal, jenis_dasar, keterangan_dasar, rute, status
            from perubahan
            where id = ?
            """,
            rs -> {
                if (!rs.next()) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "perubahan " + id + " tidak ada");
                }
                return new HeaderPerubahan(
                    rs.getObject("id", UUID.class),
                    rs.getString("judul"),
                    rs.getDate("tanggal_berlaku").toLocalDate(),
                    rs.getString("presisi_tanggal"),
                    rs.getString("jenis_dasar"),
                    rs.getString("keterangan_dasar"),
                    rs.getString("rute"),
                    rs.getString("status")
                );
            },
            id
        );
    }

    @Transactional(readOnly = true)
    List<BarisItem> itemDari(UUID perubahanId) {
        return jdbc.query("""
            select id, urutan, jenis, isi::text as isi_teks
            from item_perubahan
            where perubahan_id = ?
            order by urutan
            """,
            (rs, rowNum) -> new BarisItem(
                rs.getObject("id", UUID.class),
                rs.getInt("urutan"),
                rs.getString("jenis"),
                bacaItem(rs.getString("jenis"), rs.getString("isi_teks"))
            ),
            perubahanId
        );
    }

    @Transactional
    UUID buatDraf(PerubahanForm form) {
        UUID id = UuidV7.buat();
        jdbc.update("""
            insert into perubahan (id, judul, tanggal_berlaku, presisi_tanggal, jenis_dasar,
                                   keterangan_dasar, rute, status)
            values (?, ?, ?, ?, ?, ?, ?, 'draf')
            """,
            id, form.judul().trim(), Date.valueOf(form.tanggalBerlaku()),
            form.presisiTanggal(), form.jenisDasar(), form.keteranganDasar().trim(), form.rute()
        );
        return id;
    }

    @Transactional
    void tambahItem(UUID perubahanId, ItemPerubahan item) {
        HeaderPerubahan header = cari(perubahanId);
        pastikanDraf(header);
        Integer maks = jdbc.queryForObject(
            "select coalesce(max(urutan), 0) from item_perubahan where perubahan_id = ?",
            Integer.class, perubahanId
        );
        int urutan = (maks == null ? 0 : maks) + 1;
        jdbc.update("""
            insert into item_perubahan (id, perubahan_id, urutan, jenis, isi)
            values (?, ?, ?, ?, ?::jsonb)
            """,
            UuidV7.buat(), perubahanId, urutan, item.jenis(), json.writeValueAsString(item)
        );
    }

    @Transactional
    void hapusItem(UUID perubahanId, UUID itemId) {
        HeaderPerubahan header = cari(perubahanId);
        pastikanDraf(header);
        jdbc.update("delete from item_perubahan where id = ? and perubahan_id = ?", itemId, perubahanId);
    }

    /**
     * Simulates enactment inside a rolled-back transaction (ORG-23, ORG-24).
     */
    Pratinjau pratinjau(UUID perubahanId) {
        return tx.execute(status -> {
            boolean dalamTransaksiLuar = !status.isNewTransaction();
            if (dalamTransaksiLuar) {
                jdbc.execute("savepoint pratinjau_sp");
            } else {
                status.setRollbackOnly();
            }
            try {
                HeaderPerubahan header = cari(perubahanId);
                List<BarisItem> items = itemDari(perubahanId);
                LocalDate tanggal = header.tanggalBerlaku();
                List<StrukturService.SimpulUnit> sebelum = struktur.pohonUnit(tanggal.minusDays(1));
                if (items.isEmpty()) {
                    return new Pratinjau(false, "Belum ada item perubahan.", sebelum, List.of(), List.of());
                }
                try {
                    periksaAturanRute(header, items);
                    jdbc.execute("set constraints all deferred");
                    terapkanSemua(header, items);
                    jdbc.execute("set constraints all immediate");
                    List<StrukturService.SimpulUnit> sesudah = struktur.pohonUnit(tanggal);
                    List<StrukturService.PeringatanKebijakan> peringatan = struktur.peringatanPada(tanggal);
                    return new Pratinjau(true, null, sebelum, sesudah, peringatan);
                } catch (AturanPerubahanException e) {
                    return new Pratinjau(false, e.getMessage(), sebelum, List.of(), List.of());
                } catch (DataAccessException e) {
                    return new Pratinjau(false, pesanDatabase(e), sebelum, List.of(), List.of());
                }
            } finally {
                if (dalamTransaksiLuar) {
                    jdbc.execute("rollback to savepoint pratinjau_sp");
                    jdbc.execute("release savepoint pratinjau_sp");
                }
            }
        });
    }

    /**
     * Enacts a draft change set atomically (ORG-25, ORG-25g, ORG-25h).
     */
    @Transactional
    void berlakukan(UUID perubahanId) {
        HeaderPerubahan header = cari(perubahanId);
        pastikanDraf(header);
        List<BarisItem> items = itemDari(perubahanId);
        if (items.isEmpty()) {
            throw new AturanPerubahanException("Perubahan tanpa item tidak dapat diberlakukan.");
        }
        if ("persetujuan".equals(header.rute())) {
            throw new AturanPerubahanException(
                "Rute persetujuan menunggu modul Akses; gunakan rute catat_saja (Yayasan) atau impor."
            );
        }
        periksaAturanRute(header, items);
        try {
            jdbc.execute("set constraints all deferred");
            terapkanSemua(header, items);
            jdbc.execute("set constraints all immediate");
            jdbc.update("update perubahan set status = 'diberlakukan' where id = ?", perubahanId);
        } catch (DataAccessException e) {
            throw new AturanPerubahanException(pesanDatabase(e));
        }
    }

    private void periksaAturanRute(HeaderPerubahan header, List<BarisItem> items) {
        if (!"catat_saja".equals(header.rute())) {
            return;
        }
        for (BarisItem baris : items) {
            switch (baris.item()) {
                case ItemPerubahan.DirikanUnit du -> {
                    if (!jenisAkar(du.jenisUnitId())) {
                        throw new AturanPerubahanException(
                            "Rute catat_saja hanya berlaku untuk unit dan jabatan akar (Yayasan)."
                        );
                    }
                }
                case ItemPerubahan.UbahNamaUnit u -> pastikanUnitAkar(u.unitId());
                case ItemPerubahan.PindahUnit u -> pastikanUnitAkar(u.unitId());
                case ItemPerubahan.BubarkanUnit u -> pastikanUnitAkar(u.unitId());
                case ItemPerubahan.DirikanJabatan dj -> pastikanUnitAkar(dj.unitId());
                case ItemPerubahan.UbahNamaJabatan j -> pastikanJabatanDiUnitAkar(j.jabatanId(), header.tanggalBerlaku());
                case ItemPerubahan.PindahJabatan j -> {
                    pastikanJabatanDiUnitAkar(j.jabatanId(), header.tanggalBerlaku());
                    pastikanUnitAkar(j.unitIdBaru());
                }
                case ItemPerubahan.UbahGarisLapor j -> pastikanJabatanDiUnitAkar(j.jabatanId(), header.tanggalBerlaku());
                case ItemPerubahan.HapusJabatan j -> pastikanJabatanDiUnitAkar(j.jabatanId(), header.tanggalBerlaku());
                case ItemPerubahan.AngkatPemegang p -> pastikanJabatanDiUnitAkar(p.jabatanId(), header.tanggalBerlaku());
                case ItemPerubahan.BerhentikanPemegang p -> {
                    UUID jabatanId = jdbc.queryForObject(
                        "select jabatan_id from pemegang_jabatan where id = ?", UUID.class, p.pemegangId()
                    );
                    pastikanJabatanDiUnitAkar(jabatanId, header.tanggalBerlaku());
                }
                case ItemPerubahan.CatatKetidakhadiran k -> {
                    UUID jabatanId = jdbc.queryForObject(
                        "select pj.jabatan_id from pemegang_jabatan pj where pj.id = ?",
                        UUID.class, k.pemegangId()
                    );
                    pastikanJabatanDiUnitAkar(jabatanId, header.tanggalBerlaku());
                }
                case ItemPerubahan.UbahGelarOrang ignored -> {
                    // Titles belong to a person regardless of unit.
                }
            }
        }
    }

    private boolean jenisAkar(UUID jenisUnitId) {
        Boolean akar = jdbc.queryForObject("select jenis_akar(?)", Boolean.class, jenisUnitId);
        return Boolean.TRUE.equals(akar);
    }

    private void pastikanUnitAkar(UUID unitId) {
        Boolean akar = jdbc.queryForObject(
            "select jenis_akar(jenis_unit_id) from unit where id = ?", Boolean.class, unitId
        );
        if (!Boolean.TRUE.equals(akar)) {
            throw new AturanPerubahanException(
                "Rute catat_saja hanya berlaku untuk unit dan jabatan akar (Yayasan)."
            );
        }
    }

    private void pastikanJabatanDiUnitAkar(UUID jabatanId, LocalDate tanggal) {
        Boolean akar = jdbc.query("""
            select jenis_akar(u.jenis_unit_id) as akar
            from jabatan_unit ju
            join unit u on u.id = ju.unit_id
            where ju.jabatan_id = ? and ju.berlaku @> ?::date
            """,
            rs -> rs.next() ? rs.getBoolean("akar") : Boolean.FALSE,
            jabatanId, Date.valueOf(tanggal)
        );
        if (!Boolean.TRUE.equals(akar)) {
            throw new AturanPerubahanException(
                "Rute catat_saja hanya berlaku untuk unit dan jabatan akar (Yayasan)."
            );
        }
    }

    private void terapkanSemua(HeaderPerubahan header, List<BarisItem> items) {
        UUID pid = header.id();
        Date tgl = Date.valueOf(header.tanggalBerlaku());
        for (BarisItem baris : items) {
            switch (baris.item()) {
                case ItemPerubahan.DirikanUnit du -> {
                    jdbc.update("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, daterange(?, null, '[)'))",
                        du.unitId(), du.jenisUnitId(), tgl);
                    jdbc.update("""
                        insert into unit_nama (id, unit_id, kode, nama, berlaku, perubahan_buka)
                        values (?, ?, ?, ?, daterange(?, null, '[)'), ?)""",
                        UuidV7.buat(), du.unitId(), du.kode(), du.nama(), tgl, pid);
                    if (du.indukId() != null) {
                        jdbc.update("""
                            insert into unit_induk (id, unit_id, induk_id, berlaku, perubahan_buka)
                            values (?, ?, ?, daterange(?, null, '[)'), ?)""",
                            UuidV7.buat(), du.unitId(), du.indukId(), tgl, pid);
                    }
                    if (du.pendahuluIds() != null) {
                        for (UUID pendahuluId : du.pendahuluIds()) {
                            jdbc.update("""
                                insert into unit_pendahulu (id, unit_id, pendahulu_id, perubahan_buka)
                                values (?, ?, ?, ?)""",
                                UuidV7.buat(), du.unitId(), pendahuluId, pid);
                        }
                    }
                }
                case ItemPerubahan.UbahNamaUnit u -> {
                    tutupPeriode("unit_nama", "unit_id", u.unitId(), tgl, pid, true);
                    jdbc.update("""
                        insert into unit_nama (id, unit_id, kode, nama, berlaku, perubahan_buka)
                        values (?, ?, ?, ?, daterange(?, null, '[)'), ?)""",
                        UuidV7.buat(), u.unitId(), u.kode(), u.nama(), tgl, pid);
                }
                case ItemPerubahan.PindahUnit u -> {
                    tutupPeriode("unit_induk", "unit_id", u.unitId(), tgl, pid, true);
                    jdbc.update("""
                        insert into unit_induk (id, unit_id, induk_id, berlaku, perubahan_buka)
                        values (?, ?, ?, daterange(?, null, '[)'), ?)""",
                        UuidV7.buat(), u.unitId(), u.indukBaruId(), tgl, pid);
                }
                case ItemPerubahan.BubarkanUnit u -> {
                    tutupEntitas("unit", u.unitId(), tgl);
                    tutupPeriode("unit_nama", "unit_id", u.unitId(), tgl, pid, true);
                    tutupPeriode("unit_induk", "unit_id", u.unitId(), tgl, pid, false);
                }
                case ItemPerubahan.DirikanJabatan dj -> {
                    String tawqi = dj.kodeTawqi() == null || dj.kodeTawqi().isBlank() ? null : dj.kodeTawqi().trim();
                    jdbc.update("insert into jabatan (id, berlaku, kode_tawqi) values (?, daterange(?, null, '[)'), ?)",
                        dj.jabatanId(), tgl, tawqi);
                    jdbc.update("""
                        insert into jabatan_nama (id, jabatan_id, kode, nama, berlaku, perubahan_buka)
                        values (?, ?, ?, ?, daterange(?, null, '[)'), ?)""",
                        UuidV7.buat(), dj.jabatanId(), dj.kode(), dj.nama(), tgl, pid);
                    jdbc.update("""
                        insert into jabatan_unit (id, jabatan_id, unit_id, berlaku, perubahan_buka)
                        values (?, ?, ?, daterange(?, null, '[)'), ?)""",
                        UuidV7.buat(), dj.jabatanId(), dj.unitId(), tgl, pid);
                    if (dj.atasanId() != null) {
                        jdbc.update("""
                            insert into garis_lapor (id, jabatan_id, atasan_id, berlaku, perubahan_buka)
                            values (?, ?, ?, daterange(?, null, '[)'), ?)""",
                            UuidV7.buat(), dj.jabatanId(), dj.atasanId(), tgl, pid);
                    }
                }
                case ItemPerubahan.UbahNamaJabatan j -> {
                    tutupPeriode("jabatan_nama", "jabatan_id", j.jabatanId(), tgl, pid, true);
                    jdbc.update("""
                        insert into jabatan_nama (id, jabatan_id, kode, nama, berlaku, perubahan_buka)
                        values (?, ?, ?, ?, daterange(?, null, '[)'), ?)""",
                        UuidV7.buat(), j.jabatanId(), j.kode(), j.nama(), tgl, pid);
                }
                case ItemPerubahan.PindahJabatan j -> {
                    tutupPeriode("jabatan_unit", "jabatan_id", j.jabatanId(), tgl, pid, true);
                    jdbc.update("""
                        insert into jabatan_unit (id, jabatan_id, unit_id, berlaku, perubahan_buka)
                        values (?, ?, ?, daterange(?, null, '[)'), ?)""",
                        UuidV7.buat(), j.jabatanId(), j.unitIdBaru(), tgl, pid);
                }
                case ItemPerubahan.UbahGarisLapor j -> {
                    tutupPeriode("garis_lapor", "jabatan_id", j.jabatanId(), tgl, pid, false);
                    if (j.atasanBaruId() != null) {
                        jdbc.update("""
                            insert into garis_lapor (id, jabatan_id, atasan_id, berlaku, perubahan_buka)
                            values (?, ?, ?, daterange(?, null, '[)'), ?)""",
                            UuidV7.buat(), j.jabatanId(), j.atasanBaruId(), tgl, pid);
                    }
                }
                case ItemPerubahan.HapusJabatan j -> {
                    tutupEntitas("jabatan", j.jabatanId(), tgl);
                    tutupPeriode("jabatan_nama", "jabatan_id", j.jabatanId(), tgl, pid, true);
                    tutupPeriode("jabatan_unit", "jabatan_id", j.jabatanId(), tgl, pid, true);
                    tutupPeriode("garis_lapor", "jabatan_id", j.jabatanId(), tgl, pid, false);
                }
                case ItemPerubahan.AngkatPemegang p -> {
                    Date akhirEksklusif = p.tanggalSelesai() == null
                        ? null
                        : Date.valueOf(p.tanggalSelesai().plusDays(1));
                    jdbc.update("""
                        insert into pemegang_jabatan (id, jabatan_id, orang_id, status, berlaku, perubahan_buka)
                        values (?, ?, ?, ?, daterange(?, ?, '[)'), ?)""",
                        p.pemegangId(), p.jabatanId(), p.orangId(), p.status(), tgl, akhirEksklusif, pid);
                }
                case ItemPerubahan.BerhentikanPemegang p ->
                    tutupPeriode("pemegang_jabatan", "id", p.pemegangId(), tgl, pid, true);
                case ItemPerubahan.CatatKetidakhadiran k -> {
                    Date akhirEksklusif = k.tanggalSelesai() == null
                        ? null
                        : Date.valueOf(k.tanggalSelesai().plusDays(1));
                    jdbc.update("""
                        insert into ketidakhadiran (id, pemegang_jabatan_id, berlaku, perubahan_buka)
                        values (?, ?, daterange(?, ?, '[)'), ?)""",
                        k.ketidakhadiranId(), k.pemegangId(), tgl, akhirEksklusif, pid);
                }
                case ItemPerubahan.UbahGelarOrang g -> {
                    tutupPeriode("orang_gelar", "orang_id", g.orangId(), tgl, pid, false);
                    String depan = g.gelarDepan() == null || g.gelarDepan().isBlank() ? null : g.gelarDepan().trim();
                    String belakang = g.gelarBelakang() == null || g.gelarBelakang().isBlank() ? null : g.gelarBelakang().trim();
                    jdbc.update("""
                        insert into orang_gelar (id, orang_id, gelar_depan, gelar_belakang, berlaku, perubahan_buka)
                        values (?, ?, ?, ?, daterange(?, null, '[)'), ?)""",
                        UuidV7.buat(), g.orangId(), depan, belakang, tgl, pid);
                }
            }
        }
    }

    private void tutupEntitas(String tabel, UUID id, Date tgl) {
        int jumlah = jdbc.update(
            "update " + tabel + " set berlaku = daterange(lower(berlaku), ?, '[)') where id = ? and berlaku @> ?::date",
            tgl, id, tgl
        );
        if (jumlah == 0) {
            throw new AturanPerubahanException("Tidak ada baris aktif pada " + tabel + " untuk tanggal berlaku tersebut.");
        }
    }

    private void tutupPeriode(String tabel, String kolomPemilik, UUID pemilikId, Date tgl, UUID pid, boolean wajibAda) {
        int jumlah = jdbc.update(
            "update " + tabel + " set berlaku = daterange(lower(berlaku), ?, '[)'), perubahan_tutup = ? "
                + "where " + kolomPemilik + " = ? and berlaku @> ?::date",
            tgl, pid, pemilikId, tgl
        );
        if (wajibAda && jumlah == 0) {
            throw new AturanPerubahanException("Tidak ada baris aktif pada " + tabel + " untuk tanggal berlaku tersebut.");
        }
    }

    private ItemPerubahan bacaItem(String jenis, String isiJson) {
        Class<? extends ItemPerubahan> tipe = switch (jenis) {
            case "dirikan_unit" -> ItemPerubahan.DirikanUnit.class;
            case "ubah_nama_unit" -> ItemPerubahan.UbahNamaUnit.class;
            case "pindah_unit" -> ItemPerubahan.PindahUnit.class;
            case "bubarkan_unit" -> ItemPerubahan.BubarkanUnit.class;
            case "dirikan_jabatan" -> ItemPerubahan.DirikanJabatan.class;
            case "ubah_nama_jabatan" -> ItemPerubahan.UbahNamaJabatan.class;
            case "pindah_jabatan" -> ItemPerubahan.PindahJabatan.class;
            case "ubah_garis_lapor" -> ItemPerubahan.UbahGarisLapor.class;
            case "hapus_jabatan" -> ItemPerubahan.HapusJabatan.class;
            case "angkat_pemegang" -> ItemPerubahan.AngkatPemegang.class;
            case "berhentikan_pemegang" -> ItemPerubahan.BerhentikanPemegang.class;
            case "catat_ketidakhadiran" -> ItemPerubahan.CatatKetidakhadiran.class;
            case "ubah_gelar_orang" -> ItemPerubahan.UbahGelarOrang.class;
            default -> throw new IllegalStateException("Jenis item tidak dikenal: " + jenis);
        };
        return json.readValue(isiJson, tipe);
    }

    private static void pastikanDraf(HeaderPerubahan header) {
        if (!"draf".equals(header.status())) {
            throw new AturanPerubahanException("Perubahan yang sudah diberlakukan tidak dapat diubah.");
        }
    }

    private static String pesanDatabase(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SQLException sqlEx && sqlEx.getMessage() != null) {
                String msg = sqlEx.getMessage().replaceFirst("^ERROR:\\s*", "");
                int newline = msg.indexOf('\n');
                return newline > 0 ? msg.substring(0, newline) : msg;
            }
        }
        return "Perubahan ditolak oleh aturan basis data.";
    }

    record RingkasanPerubahan(
        UUID id, String judul, LocalDate tanggalBerlaku, String presisiTanggal,
        String jenisDasar, String keteranganDasar, String rute, String status, int jumlahItem
    ) {
    }

    record HeaderPerubahan(
        UUID id, String judul, LocalDate tanggalBerlaku, String presisiTanggal,
        String jenisDasar, String keteranganDasar, String rute, String status
    ) {
    }

    record BarisItem(UUID id, int urutan, String jenis, ItemPerubahan item) {
    }

    record Pratinjau(
        boolean sah,
        String pesanPenolakan,
        List<StrukturService.SimpulUnit> sebelum,
        List<StrukturService.SimpulUnit> sesudah,
        List<StrukturService.PeringatanKebijakan> peringatan
    ) {
    }

    static final class AturanPerubahanException extends RuntimeException {
        AturanPerubahanException(String message) {
            super(message);
        }
    }
}
