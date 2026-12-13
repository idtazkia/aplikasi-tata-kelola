package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Writes change set items into the fact tables, on the change set's effective date. Runs inside
 * the caller's transaction; the caller then has {@link AturanOrganisasi} judge the result.
 *
 * <p>Every attribute with history follows one pattern ({@link #ganti}): the row valid on the
 * date is closed on that date, and a new row is opened from that date up to where the old one
 * would have ended. Nothing is overwritten.
 */
@Component
class PenerapanItem {

    private final JdbcClient db;

    private final PenjagaKodeTawqi penjagaKode;
    private final PenjagaPembubaran penjagaPembubaran;

    PenerapanItem(JdbcClient db, PenjagaKodeTawqi penjagaKode, PenjagaPembubaran penjagaPembubaran) {
        this.db = db;
        this.penjagaKode = penjagaKode;
        this.penjagaPembubaran = penjagaPembubaran;
    }

    void terapkan(Perubahan p, List<ItemPerubahan> item) {
        for (ItemPerubahan i : item) {
            terapkan(p.id(), p.tanggalBerlaku(), i);
        }
    }

    private void terapkan(UUID cs, LocalDate d, ItemPerubahan item) {
        switch (item) {
            case ItemPerubahan.CatatOrang i -> {
                db.sql("insert into orang (id, jenis, nama, email, ponsel, nip, nidn) values (?, ?, ?, ?, ?, ?, ?)")
                    .params(i.id(), i.jenisOrang(), i.nama(), i.email(), i.ponsel(), i.nip(), i.nidn()).update();
                buka("orang_gelar", "orang_id", i.id(), d, null, cs,
                    kolom("gelar_depan", i.gelarDepan(), "gelar_belakang", i.gelarBelakang()));
            }
            case ItemPerubahan.DirikanUnit i -> {
                UUID jenis = db.sql("select id from jenis_unit where kode = ?").param(i.jenisUnit())
                    .query(UUID.class).optional()
                    .orElseThrow(() -> new PerubahanDitolak("jenis_unit_tidak_ada", "jenis unit tidak ada: " + i.jenisUnit()));
                db.sql("insert into unit (id, jenis_unit_id, berlaku) values (?, ?, daterange(?::date, null))")
                    .params(i.id(), jenis, d).update();
                buka("unit_nama", "unit_id", i.id(), d, null, cs, kolom("kode", i.kode(), "nama", i.nama()));
                if (i.induk() != null) {
                    buka("unit_induk", "unit_id", i.id(), d, null, cs, kolom("induk_id", i.induk()));
                }
                if (i.pendahulu() != null) {
                    for (UUID pendahulu : i.pendahulu()) {
                        db.sql("insert into unit_pendahulu (id, unit_id, pendahulu_id, perubahan_buka) values (?, ?, ?, ?)")
                            .params(Uuid7.baru(), i.id(), pendahulu, cs).update();
                    }
                }
            }
            case ItemPerubahan.GantiNamaUnit i ->
                ganti("unit_nama", "unit_id", i.unit(), d, cs, kolom("kode", i.kode(), "nama", i.nama()));
            case ItemPerubahan.PindahUnit i ->
                ganti("unit_induk", "unit_id", i.unit(), d, cs, kolom("induk_id", i.induk()));
            case ItemPerubahan.BubarkanUnit i -> {
                penjagaPembubaran.periksa(i.unit());
                akhiriMasa("unit", "id", i.unit(), d);
                tutup("kepala_unit", "unit_id", i.unit(), d, cs);
                tutup("unit_nama", "unit_id", i.unit(), d, cs);
                tutup("unit_induk", "unit_id", i.unit(), d, cs);
            }
            case ItemPerubahan.DirikanJabatan i -> {
                db.sql("insert into jabatan (id, berlaku, kode_tawqi, periode_maks) values (?, daterange(?::date, null), ?, ?)")
                    .params(i.id(), d, i.kodeTawqi(), i.periodeMaks()).update();
                buka("jabatan_nama", "jabatan_id", i.id(), d, null, cs, kolom("kode", i.kode(), "nama", i.nama()));
                buka("jabatan_unit", "jabatan_id", i.id(), d, null, cs, kolom("unit_id", i.unit()));
                if (i.atasan() != null) {
                    buka("garis_lapor", "jabatan_id", i.id(), d, null, cs, kolom("atasan_id", i.atasan()));
                }
            }
            case ItemPerubahan.GantiNamaJabatan i ->
                ganti("jabatan_nama", "jabatan_id", i.jabatan(), d, cs, kolom("kode", i.kode(), "nama", i.nama()));
            case ItemPerubahan.PindahJabatan i ->
                ganti("jabatan_unit", "jabatan_id", i.jabatan(), d, cs, kolom("unit_id", i.unit()));
            case ItemPerubahan.UbahGarisLapor i ->
                ganti("garis_lapor", "jabatan_id", i.jabatan(), d, cs, kolom("atasan_id", i.atasan()));
            case ItemPerubahan.HapusJabatan i -> {
                akhiriMasa("jabatan", "id", i.jabatan(), d);
                for (String tabel : List.of("jabatan_nama", "jabatan_unit", "garis_lapor", "urutan_plh", "kepala_unit")) {
                    tutup(tabel, "jabatan_id", i.jabatan(), d, cs);
                }
            }
            case ItemPerubahan.TetapkanKodeTawqi i -> {
                db.sql("select kode_tawqi from jabatan where id = ? for update").param(i.jabatan())
                    .query((rs, n) -> java.util.Optional.ofNullable(rs.getString(1))).single().ifPresent(lama -> {
                        if (!lama.equals(i.kode()) && penjagaKode.terpakai(i.jabatan(), lama)) {
                            throw new PerubahanDitolak("kode_tawqi_terpakai", "kode Tawqi " + lama + " sudah digunakan di Tawqi");
                        }
                    });
                db.sql("update jabatan set " + Pelaku.UBAH + ", kode_tawqi = ? where id = ?").params(i.kode(), i.jabatan()).update();
            }
            case ItemPerubahan.TetapkanUrutanPlh i -> {
                tutup("urutan_plh", "jabatan_id", i.jabatan(), d, cs);
                for (int n = 0; n < i.pengganti().size(); n++) {
                    buka("urutan_plh", "jabatan_id", i.jabatan(), d, null, cs,
                        kolom("urutan", n + 1, "pengganti_id", i.pengganti().get(n)));
                }
            }
            case ItemPerubahan.Angkat i ->
                db.sql("""
                    insert into pemegang_jabatan (id, jabatan_id, orang_id, status, berlaku, perubahan_buka)
                    values (?, ?, ?, ?, daterange(?::date, ?::date), ?)""")
                    .params(Uuid7.baru(), i.jabatan(), i.orang(), i.status(), d, hariSesudah(i.sampai()), cs).update();
            case ItemPerubahan.Akhiri i -> {
                UUID pemegang = pemegangPada(i.jabatan(), i.orang(), d);
                db.sql("update pemegang_jabatan set " + Pelaku.UBAH + """
                    , berlaku = daterange(lower(berlaku), ?::date), perubahan_tutup = ?
                    where id = ?""").params(d, cs, pemegang).update();
            }
            case ItemPerubahan.CatatKetidakhadiran i ->
                db.sql("""
                    insert into ketidakhadiran (id, pemegang_jabatan_id, berlaku, perubahan_buka)
                    values (?, ?, daterange(?::date, ?::date), ?)""")
                    .params(Uuid7.baru(), pemegangPada(i.jabatan(), i.orang(), d), d, hariSesudah(i.sampai()), cs).update();
            // Opens a period, never replaces: a unit with a head gets another only after AkhiriKepalaUnit (TG-02).
            case ItemPerubahan.TetapkanKepalaUnit i ->
                buka("kepala_unit", "unit_id", i.unit(), d, null, cs, kolom("jabatan_id", i.jabatan()));
            case ItemPerubahan.AkhiriKepalaUnit i -> tutup("kepala_unit", "unit_id", i.unit(), d, cs);
            case ItemPerubahan.BentukBadan i -> {
                db.sql("""
                    insert into badan (id, jenis, kode, nama, unit_id, berlaku, wajib_ketua, wajib_sekretaris, min_anggota,
                                       perubahan_buka)
                    values (?, ?, ?, ?, ?, daterange(?::date, null), ?, ?, ?, ?)""")
                    .params(i.id(), i.jenisBadan(), i.kode(), i.nama(), i.unit(), d, Boolean.TRUE.equals(i.wajibKetua()),
                        Boolean.TRUE.equals(i.wajibSekretaris()), i.minAnggota(), cs).update();
                for (UUID j : i.larangan() == null ? List.<UUID>of() : i.larangan()) {
                    db.sql("insert into larangan_peran_badan (badan_id, jabatan_id) values (?, ?)").params(i.id(), j).update();
                }
            }
            case ItemPerubahan.BubarkanBadan i -> {
                tutup("anggota_badan", "badan_id", i.badan(), d, cs);
                tutup("penugasan_fungsi", "badan_id", i.badan(), d, cs);
                db.sql("update badan set " + Pelaku.UBAH + ", berlaku = daterange(lower(berlaku), ?::date), perubahan_tutup = ? where id = ?")
                    .params(d, cs, i.badan()).update();
            }
            case ItemPerubahan.TetapkanAnggota i -> {
                if ((i.jabatan() == null) == (i.orang() == null)) {
                    throw new PerubahanDitolak("anggota_satu_cara", "Anggota duduk karena jabatan atau secara pribadi, salah satu.");
                }
                buka("anggota_badan", "badan_id", i.badan(), d, null, cs,
                    kolom("peran", i.peran(), "jabatan_id", i.jabatan(), "orang_id", i.orang()));
            }
            case ItemPerubahan.AkhiriAnggota i -> {
                String kolomAnggota = i.jabatan() != null ? "jabatan_id" : "orang_id";
                UUID anggota = i.jabatan() != null ? i.jabatan() : i.orang();
                int n = db.sql("update anggota_badan set " + Pelaku.UBAH + ", berlaku = daterange(lower(berlaku), ?::date), perubahan_tutup = ?"
                        + " where badan_id = ? and " + kolomAnggota + " = ? and berlaku @> ?::date")
                    .params(d, cs, i.badan(), anggota, d).update();
                if (n == 0) {
                    throw new PerubahanDitolak("anggota_tidak_ada", "%s bukan anggota badan %s pada %s".formatted(anggota, i.badan(), d));
                }
            }
            case ItemPerubahan.TugaskanFungsi i -> {
                if (java.util.stream.Stream.of(i.unit(), i.jabatan(), i.badan()).filter(java.util.Objects::nonNull).count() != 1) {
                    throw new PerubahanDitolak("penugasan_satu_pembawa", "Fungsi ditugaskan kepada satu unit, jabatan, atau badan.");
                }
                db.sql("""
                    insert into penugasan_fungsi (id, fungsi, cakupan_unit_id, unit_id, jabatan_id, badan_id, berlaku,
                                                  perubahan_buka)
                    values (?, ?, ?, ?, ?, ?, daterange(?::date, null), ?)""")
                    .params(Uuid7.baru(), i.fungsi(), i.cakupan(), i.unit(), i.jabatan(), i.badan(), d, cs).update();
            }
            case ItemPerubahan.AkhiriFungsi i -> {
                int n = db.sql("update penugasan_fungsi set " + Pelaku.UBAH + """
                        , berlaku = daterange(lower(berlaku), ?::date), perubahan_tutup = ?
                        where fungsi = ? and cakupan_unit_id = ? and berlaku @> ?::date""")
                    .params(d, cs, i.fungsi(), i.cakupan(), d).update();
                if (n == 0) {
                    throw new PerubahanDitolak("penugasan_tidak_ada", "Fungsi %s tidak ditugaskan untuk cakupan %s pada %s"
                        .formatted(i.fungsi(), i.cakupan(), d));
                }
            }
            case ItemPerubahan.UbahGelar i ->
                ganti("orang_gelar", "orang_id", i.orang(), d, cs,
                    kolom("gelar_depan", i.gelarDepan(), "gelar_belakang", i.gelarBelakang()));
            case ItemPerubahan.TetapkanRute i -> {
                for (String jenis : i.jenisItem()) {
                    if (!FormulirItem.SEMUA.containsKey(jenis)) {
                        throw new PerubahanDitolak("rute_jenis_item_tidak_dikenal", "jenis butir tidak dikenal: " + jenis);
                    }
                    db.sql("""
                        delete from rute_persetujuan
                        where jenis_item = ? and jabatan_sasaran is not distinct from ? and lower(berlaku) = ?::date""")
                        .params(jenis, i.jabatanSasaran(), d).update();
                    db.sql("update rute_persetujuan set " + Pelaku.UBAH + """
                        , berlaku = daterange(lower(berlaku), ?::date), perubahan_tutup = ?
                        where jenis_item = ? and jabatan_sasaran is not distinct from ? and berlaku @> ?::date""")
                        .params(d, cs, jenis, i.jabatanSasaran(), d).update();
                    db.sql("""
                        insert into rute_persetujuan
                            (id, jenis_item, jabatan_sasaran, usul, pertimbangan, putusan, berlaku, perubahan_buka)
                        values (?, ?, ?, ?, ?, ?, daterange(?::date, null), ?)""")
                        .params(Uuid7.baru(), jenis, i.jabatanSasaran(), i.usul(), i.pertimbangan(), i.putusan(), d, cs)
                        .update();
                }
            }
            case ItemPerubahan.BerlakukanStandar i -> {
                // Changes no organization fact (Module 9 B2); the version comes into force through the decree's signature.
                boolean draf = db.sql("""
                    select exists (select 1 from versi_rencana v join rencana r on r.id = v.rencana_id
                                   where v.id = ? and r.jenis = 'standar' and v.status in ('draf', 'diajukan', 'berlaku'))""")
                    .param(i.versi()).query(Boolean.class).single();
                if (!draf) {
                    throw new PerubahanDitolak("berlakukan_standar_versi", "Versi " + i.versi() + " bukan draf buku standar mutu.");
                }
            }
            case ItemPerubahan.UbahKebijakanPelaksana i -> {
                db.sql("update kebijakan_pelaksana set " + Pelaku.UBAH + """
                    , berlaku = daterange(lower(berlaku), ?::date), perubahan_tutup = ?
                    where berlaku @> ?::date and lower(berlaku) < ?::date""").params(d, cs, d, d).update();
                db.sql("""
                    insert into kebijakan_pelaksana (id, batas_hari_plh, berlaku, perubahan_buka)
                    values (?, ?, daterange(?::date, null), ?)""").params(Uuid7.baru(), i.batasHariPlh(), d, cs).update();
            }
        }
    }

    /** The definitive or Plt holding of a person on a position on a date. */
    private UUID pemegangPada(UUID jabatan, UUID orang, LocalDate d) {
        return db.sql("""
                select id from pemegang_jabatan
                where jabatan_id = ? and orang_id = ? and status <> 'plh' and berlaku @> ?::date""")
            .params(jabatan, orang, d).query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("item_tanpa_pemegang",
                "orang %s tidak memegang jabatan %s pada %s".formatted(orang, jabatan, d)));
    }

    /**
     * Replaces an attribute from date {@code d}: the row valid on {@code d} is closed on {@code d}
     * and a new row with the new values runs from {@code d} to where the old one would have ended.
     * A row that starts on {@code d} itself is replaced instead, since it was opened by the same
     * date's change. With no row valid on {@code d}, the new row starts at {@code d} with no end.
     */
    private void ganti(String tabel, String pemilik, UUID id, LocalDate d, UUID cs, Map<String, Object> nilai) {
        Optional<Map<String, Object>> lama = db.sql(
                "select id, lower(berlaku) as mulai, upper(berlaku) as akhir from " + tabel
                    + " where " + pemilik + " = ? and berlaku @> ?::date")
            .params(id, d).query().listOfRows().stream().findFirst();
        if (lama.isEmpty()) {
            buka(tabel, pemilik, id, d, null, cs, nilai);
            return;
        }
        Object akhir = lama.get().get("akhir");
        if (d.equals(((java.sql.Date) lama.get().get("mulai")).toLocalDate())) {
            db.sql("delete from " + tabel + " where id = ?").param(lama.get().get("id")).update();
        } else {
            db.sql("update " + tabel + " set " + Pelaku.UBAH + ", berlaku = daterange(lower(berlaku), ?::date), perubahan_tutup = ? where id = ?")
                .params(d, cs, lama.get().get("id")).update();
        }
        buka(tabel, pemilik, id, d, akhir == null ? null : ((java.sql.Date) akhir).toLocalDate(), cs, nilai);
    }

    private void buka(String tabel, String pemilik, UUID id, LocalDate mulai, LocalDate akhir, UUID cs,
                      Map<String, Object> nilai) {
        List<String> kolom = new ArrayList<>(List.of("id", pemilik, "berlaku", "perubahan_buka"));
        kolom.addAll(nilai.keySet());
        String tanda = kolom.stream().map(k -> k.equals("berlaku") ? "daterange(?::date, ?::date)" : "?")
            .collect(Collectors.joining(", "));
        List<Object> param = new ArrayList<>(List.of(Uuid7.baru(), id));
        param.add(mulai);
        param.add(akhir);
        param.add(cs);
        param.addAll(nilai.values());
        db.sql("insert into " + tabel + " (" + String.join(", ", kolom) + ") values (" + tanda + ")")
            .params(param).update();
    }

    /**
     * Closes every row of the owner that is still valid on {@code d}. A row opened on {@code d}
     * itself never took effect and is removed, since a period cannot be empty.
     */
    private void tutup(String tabel, String pemilik, UUID id, LocalDate d, UUID cs) {
        db.sql("delete from " + tabel + " where " + pemilik + " = ? and lower(berlaku) = ?::date").params(id, d).update();
        db.sql("update " + tabel + " set " + Pelaku.UBAH + ", berlaku = daterange(lower(berlaku), ?::date), perubahan_tutup = ?"
                + " where " + pemilik + " = ? and berlaku @> ?::date")
            .params(d, cs, id, d).update();
    }

    private void akhiriMasa(String tabel, String kunci, UUID id, LocalDate d) {
        db.sql("update " + tabel + " set " + Pelaku.UBAH + ", berlaku = daterange(lower(berlaku), ?::date) where " + kunci + " = ?")
            .params(d, id).update();
    }

    private static LocalDate hariSesudah(LocalDate sampai) {
        return sampai == null ? null : sampai.plusDays(1);
    }

    private static Map<String, Object> kolom(Object... pasangan) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int n = 0; n < pasangan.length; n += 2) {
            m.put((String) pasangan[n], pasangan[n + 1]);
        }
        return m;
    }
}
