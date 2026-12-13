package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.SumberPeran;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Roles that follow from a position exercised on the date, Plt and Plh included, or from a function
 * carried for the institution (Module 13 design section 1). A Wakil Ketua is known by the reporting
 * line: a position of the institution's own unit that reports to its head.
 */
@Component
class PeranOrganisasi implements SumberPeran {

    private final JdbcClient db;

    PeranOrganisasi(JdbcClient db) {
        this.db = db;
    }

    @Override
    public Set<Peran> peran(UUID orang, LocalDate t) {
        return db.sql("""
                with jabatan_saya as (select jabatan_id from jabatan_berwenang(:orang, :t)),
                     lembaga as (select u.id from unit u join jenis_unit j on j.id = u.jenis_unit_id
                                 where j.kode = 'institusi' and u.berlaku @> :t::date),
                     ketua as (select k.jabatan_id from kepala_unit k join lembaga l on l.id = k.unit_id where k.berlaku @> :t::date)
                select 'pejabat' from jabatan_saya
                union select 'perekam' from jabatan_saya
                union select 'kepala_unit' from jabatan_saya s join kepala_unit k using (jabatan_id) where k.berlaku @> :t::date
                union select 'ketua' from jabatan_saya s join ketua using (jabatan_id)
                union select 'wakil_ketua' from jabatan_saya s
                      join jabatan_unit ju on ju.jabatan_id = s.jabatan_id and ju.berlaku @> :t::date
                      join lembaga l on l.id = ju.unit_id
                      join garis_lapor g on g.jabatan_id = s.jabatan_id and g.berlaku @> :t::date
                      join ketua on ketua.jabatan_id = g.atasan_id
                union select f.kode from (values ('penjaminan_mutu'), ('perencanaan')) f(kode) cross join lembaga l
                      where :orang in (select orang_id from pembawa_fungsi(f.kode, l.id, :t))""")
            .param("orang", orang).param("t", t)
            .query(String.class).list().stream().map(Peran::dari).collect(Collectors.toSet());
    }
}
