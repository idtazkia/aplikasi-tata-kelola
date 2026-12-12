package id.ac.tazkia.tatakelola.organisasi;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * The organization's rules across rows (ADR-0003): what must hold between units, positions, their
 * holders and bodies on every date. Rules about one row, and rules that periods do not overlap, are
 * table constraints.
 *
 * <p>A change set breaks these rules halfway and restores them by its last item: a unit is
 * inserted before its name. So they are judged once, after the last item, over the whole
 * organization rather than over the rows touched: a change to one row can break a rule of another
 * (a shorter unit, its positions), and the tables are small.
 *
 * <p>Two change sets that are each valid can together break a rule. {@link #kunci} therefore lets
 * one change set at a time write; the second one judges what the first one committed.
 */
@Component
public class AturanOrganisasi {

    /** {@code pelanggaran} returns one line per violation: the message, with ids. */
    private record Aturan(String nama, String pelanggaran) {
    }

    private static final List<Aturan> ATURAN = List.of(
        // Units: names and parents lie within the unit and cover it.
        new Aturan("unit_nama_di_luar_unit", """
            select format('nama unit %s berlaku di luar masa unitnya', u.id)
            from unit_nama n join unit u on u.id = n.unit_id where not n.berlaku <@ u.berlaku"""),
        new Aturan("unit_nama_menutup_unit", """
            select format('unit %s tidak bernama pada sebagian masanya', u.id) from unit u
            where (select coalesce(range_agg(n.berlaku), '{}') from unit_nama n where n.unit_id = u.id)
                  <> multirange(u.berlaku)"""),
        new Aturan("unit_induk_di_luar_masa", """
            select format('induk unit %s berlaku di luar masa unit itu', u.id)
            from unit_induk i join unit u on u.id = i.unit_id where not i.berlaku <@ u.berlaku"""),
        // A unit of a root type (a type with no allowed parent) has no parent, and is alone on any date.
        new Aturan("unit_akar_berinduk", """
            select format('unit akar %s tidak boleh berinduk', u.id)
            from unit_induk i join unit u on u.id = i.unit_id
            where not exists (select 1 from aturan_induk a where a.jenis_unit_id = u.jenis_unit_id)"""),
        new Aturan("unit_induk_jenis", """
            select format('jenis %s tidak boleh berinduk ke jenis %s', ju.kode, jp.kode)
            from unit_induk i
            join unit u on u.id = i.unit_id join jenis_unit ju on ju.id = u.jenis_unit_id
            join unit p on p.id = i.induk_id join jenis_unit jp on jp.id = p.jenis_unit_id
            where not exists (select 1 from aturan_induk a
                              where a.jenis_unit_id = u.jenis_unit_id and a.jenis_induk_id = p.jenis_unit_id)"""),
        // masa is the part of the first link's period in which the whole chain holds.
        new Aturan("unit_induk_siklus", """
            with recursive leluhur(asal, masa, id) as (
                select unit_id, berlaku, induk_id from unit_induk
                union
                select l.asal, l.masa * i.berlaku, i.induk_id
                from leluhur l join unit_induk i on i.unit_id = l.id and i.berlaku && l.masa
                where l.id <> l.asal
            )
            select format('unit %s menjadi leluhurnya sendiri', asal) from leluhur where id = asal"""),
        new Aturan("unit_akar_tunggal", """
            select 'hanya satu unit akar boleh berlaku pada satu tanggal'
            from unit a join unit b on a.id < b.id and a.berlaku && b.berlaku
            where not exists (select 1 from aturan_induk x where x.jenis_unit_id = a.jenis_unit_id)
              and not exists (select 1 from aturan_induk x where x.jenis_unit_id = b.jenis_unit_id)"""),
        new Aturan("unit_induk_menutup_unit", """
            select format('unit %s tanpa induk pada sebagian masanya', u.id) from unit u
            where exists (select 1 from aturan_induk a where a.jenis_unit_id = u.jenis_unit_id)
              and (select coalesce(range_agg(i.berlaku), '{}') from unit_induk i where i.unit_id = u.id)
                  <> multirange(u.berlaku)"""),
        // A child cannot sit under a unit not yet established, nor stay after it is dissolved (ORG-06a).
        new Aturan("unit_anak_di_luar_masa", """
            select format('unit %s menjadi induk di luar masanya (belum berdiri atau sudah bubar)', p.id)
            from unit_induk i join unit p on p.id = i.induk_id where not i.berlaku <@ p.berlaku"""),

        // Positions: names and units lie within the position and cover it.
        new Aturan("jabatan_nama_di_luar_jabatan", """
            select format('nama jabatan %s berlaku di luar masa jabatannya', j.id)
            from jabatan_nama n join jabatan j on j.id = n.jabatan_id where not n.berlaku <@ j.berlaku"""),
        new Aturan("jabatan_nama_menutup_jabatan", """
            select format('jabatan %s tidak bernama pada sebagian masanya', j.id) from jabatan j
            where (select coalesce(range_agg(n.berlaku), '{}') from jabatan_nama n where n.jabatan_id = j.id)
                  <> multirange(j.berlaku)"""),
        new Aturan("jabatan_unit_di_luar_jabatan", """
            select format('unit jabatan %s berlaku di luar masa jabatannya', j.id)
            from jabatan_unit x join jabatan j on j.id = x.jabatan_id where not x.berlaku <@ j.berlaku"""),
        new Aturan("jabatan_unit_di_luar_unit", """
            select format('jabatan %s melekat pada unit di luar masa unit itu', x.jabatan_id)
            from jabatan_unit x join unit u on u.id = x.unit_id where not x.berlaku <@ u.berlaku"""),
        new Aturan("jabatan_unit_menutup_jabatan", """
            select format('jabatan %s tanpa unit pada sebagian masanya', j.id) from jabatan j
            where (select coalesce(range_agg(x.berlaku), '{}') from jabatan_unit x where x.jabatan_id = j.id)
                  <> multirange(j.berlaku)"""),
        new Aturan("garis_lapor_di_luar_masa", """
            select format('garis lapor jabatan %s di luar masa jabatan atau atasannya', g.jabatan_id)
            from garis_lapor g join jabatan j on j.id = g.jabatan_id join jabatan a on a.id = g.atasan_id
            where not (g.berlaku <@ j.berlaku and g.berlaku <@ a.berlaku)"""),
        new Aturan("garis_lapor_siklus", """
            with recursive atas(asal, masa, id) as (
                select jabatan_id, berlaku, atasan_id from garis_lapor
                union
                select a.asal, a.masa * g.berlaku, g.atasan_id
                from atas a join garis_lapor g on g.jabatan_id = a.id and g.berlaku && a.masa
                where a.id <> a.asal
            )
            select format('jabatan %s melapor kepada dirinya sendiri', asal) from atas where id = asal"""),

        // Holders (ORG-14); a signing position is held by employees (ORG-10b).
        new Aturan("pemegang_di_luar_jabatan", """
            select format('pemegang jabatan %s di luar masa jabatannya', j.id)
            from pemegang_jabatan p join jabatan j on j.id = p.jabatan_id where not p.berlaku <@ j.berlaku"""),
        new Aturan("pemegang_tawqi_bukan_pegawai", """
            select format('jabatan penanda tangan %s hanya untuk pegawai', j.id)
            from pemegang_jabatan p join jabatan j on j.id = p.jabatan_id join orang o on o.id = p.orang_id
            where j.kode_tawqi is not null and o.jenis <> 'pegawai'"""),
        new Aturan("ketidakhadiran_di_luar_pemegang", """
            select format('ketidakhadiran pemegang jabatan %s di luar masa jabatannya', p.jabatan_id)
            from ketidakhadiran k join pemegang_jabatan p on p.id = k.pemegang_jabatan_id
            where not k.berlaku <@ p.berlaku"""),
        // A Plh acts only while the holder is absent.
        new Aturan("plh_tanpa_ketidakhadiran", """
            select format('Plh jabatan %s berlaku di luar ketidakhadiran pemegangnya', h.jabatan_id)
            from pemegang_jabatan h
            where h.status = 'plh' and not h.berlaku <@ (
                select coalesce(range_agg(k.berlaku), '{}')
                from ketidakhadiran k join pemegang_jabatan p on p.id = k.pemegang_jabatan_id
                where p.jabatan_id = h.jabatan_id and p.status <> 'plh')"""),

        // Heads of units (TG-02): within the unit, through a position that belongs to it.
        new Aturan("kepala_unit_di_luar_masa", """
            select format('kepala unit %s berlaku di luar masa unitnya', u.id)
            from kepala_unit k join unit u on u.id = k.unit_id where not k.berlaku <@ u.berlaku"""),
        new Aturan("kepala_unit_jabatan_lain", """
            select format('jabatan %s bukan jabatan unit %s sepanjang masa kepemimpinannya', k.jabatan_id, k.unit_id)
            from kepala_unit k
            where not k.berlaku <@ (select coalesce(range_agg(x.berlaku), '{}') from jabatan_unit x
                                    where x.jabatan_id = k.jabatan_id and x.unit_id = k.unit_id)"""),

        // Bodies: who may chair them, and the seats they must have.
        new Aturan("anggota_di_luar_badan", """
            select format('keanggotaan %s berlaku di luar masa badan %s', a.id, b.nama)
            from anggota_badan a join badan b on b.id = a.badan_id where not a.berlaku <@ b.berlaku"""),
        new Aturan("badan_peran_terlarang", """
            select format('jabatan %s tidak boleh menjadi %s %s', l.jabatan_id, a.peran, b.nama)
            from anggota_badan a join badan b on b.id = a.badan_id join larangan_peran_badan l on l.badan_id = b.id
            where a.peran in ('ketua', 'sekretaris') and a.jabatan_id = l.jabatan_id
            union all
            select format('orang %s memegang jabatan yang tidak boleh menjadi %s %s', a.orang_id, a.peran, b.nama)
            from anggota_badan a join badan b on b.id = a.badan_id join larangan_peran_badan l on l.badan_id = b.id
            join pemegang_jabatan p on p.jabatan_id = l.jabatan_id and p.orang_id = a.orang_id and p.berlaku && a.berlaku
            where a.peran in ('ketua', 'sekretaris')"""),
        new Aturan("badan_ketua_wajib", """
            select format('%s harus memiliki ketua sepanjang masanya', b.nama) from badan b
            where b.wajib_ketua and not b.berlaku <@ (
                select coalesce(range_agg(a.berlaku), '{}') from anggota_badan a where a.badan_id = b.id and a.peran = 'ketua')"""),
        new Aturan("badan_sekretaris_wajib", """
            select format('%s harus memiliki sekretaris sepanjang masanya', b.nama) from badan b
            where b.wajib_sekretaris and not b.berlaku <@ (
                select coalesce(range_agg(a.berlaku), '{}') from anggota_badan a
                where a.badan_id = b.id and a.peran = 'sekretaris')"""),
        // The count changes only where a seat starts or ends: checking those dates covers the period.
        new Aturan("badan_anggota_minimum", """
            select format('%s beranggota %s pada %s; paling sedikit %s', nama, jumlah, tanggal, min_anggota)
            from (select b.nama, b.min_anggota, t.tanggal,
                         (select count(*) from anggota_badan a where a.badan_id = b.id and a.berlaku @> t.tanggal) as jumlah
                  from badan b
                  cross join lateral (
                      select lower(b.berlaku) as tanggal
                      union select lower(a.berlaku) from anggota_badan a where a.badan_id = b.id
                      union select upper(a.berlaku) from anggota_badan a where a.badan_id = b.id) t
                  where b.min_anggota is not null and b.berlaku @> t.tanggal) x
            where jumlah < min_anggota"""),

        // Functions: within the unit they cover, and within the unit, position or body that carries them.
        new Aturan("penugasan_di_luar_cakupan", """
            select format('penugasan %s berlaku di luar masa unit cakupannya', f.id)
            from penugasan_fungsi f join unit u on u.id = f.cakupan_unit_id where not f.berlaku <@ u.berlaku"""),
        new Aturan("penugasan_di_luar_pembawa", """
            select format('penugasan %s berlaku di luar masa pembawanya', f.id)
            from penugasan_fungsi f
            left join unit u on u.id = f.unit_id left join jabatan j on j.id = f.jabatan_id left join badan b on b.id = f.badan_id
            where not f.berlaku <@ coalesce(u.berlaku, j.berlaku, b.berlaku)"""));

    /** Any constant: the one advisory lock this application takes. */
    private static final long KUNCI_ORGANISASI = 20261212L;

    private final JdbcClient db;
    private final List<PemeriksaOrganisasi> modulLain;

    AturanOrganisasi(JdbcClient db, List<PemeriksaOrganisasi> modulLain) {
        this.db = db;
        this.modulLain = modulLain;
    }

    /** Waits for any other transaction writing the organization; held until this one ends. */
    public void kunci() {
        db.sql("select pg_advisory_xact_lock(?)").param(KUNCI_ORGANISASI).query((rs, n) -> n).single();
    }

    /** Refuses with the first rule violated, in the order above. */
    public void periksa() {
        for (Aturan a : ATURAN) {
            db.sql("select * from (" + a.pelanggaran() + ") p limit 1").query(String.class).optional().ifPresent(pesan -> {
                throw new PerubahanDitolak(a.nama(), pesan);
            });
        }
        modulLain.forEach(PemeriksaOrganisasi::periksa);
    }
}
