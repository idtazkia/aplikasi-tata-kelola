package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.SumberMasalah;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/** Old numbers used twice, signed copies the archive lacks, numbers reserved too long (REG-50, REG-22). */
@Component
class MasalahRegister implements SumberMasalah {

    private final JdbcClient db;
    private final PengaturanRegister pengaturan;

    MasalahRegister(JdbcClient db, PengaturanRegister pengaturan) {
        this.db = db;
        this.pengaturan = pengaturan;
    }

    @Override
    public List<Masalah> masalah(LocalDate t) {
        List<Masalah> hasil = new ArrayList<>(db.sql("""
                select teks, count(*) as banyak, string_agg(perihal, '; ' order by tanggal, perihal) as perihal
                from nomor_arsip where kelompok_konflik is not null group by kelompok_konflik, teks order by teks""")
            .query((rs, i) -> new Masalah(Jenis.nomor_ganda, "nomor_ganda:" + rs.getString("teks"), rs.getString("teks"),
                "Digunakan " + rs.getInt("banyak") + " naskah: " + rs.getString("perihal") + ".", null, arsip(rs.getString("teks")))).list());
        // A decree imported into the archive under this number is the copy that was missing.
        hasil.addAll(db.sql("""
                select a.id, coalesce(a.teks, 'Nomor tidak terbaca') as nomor, a.teks, a.perihal, a.masalah from nomor_arsip a
                where a.masalah is not null and not exists (select 1 from keputusan k where k.nomor_arsip_id = a.id)
                order by a.tanggal, a.teks""")
            .query((rs, i) -> new Masalah(Jenis.salinan_tidak_ada, "salinan_tidak_ada:" + rs.getString("id"), rs.getString("nomor"),
                rs.getString("perihal") + ". " + rs.getString("masalah") + ".", null,
                arsip(rs.getString("teks") == null ? rs.getString("perihal") : rs.getString("teks")))).list());
        hasil.addAll(db.sql("""
                select id, teks, perihal, tanggal from nomor where status = 'dicadangkan' and tanggal < ? order by tanggal, id""")
            .param(t.minusDays(pengaturan.batasCadanganHari()))
            .query((rs, i) -> new Masalah(Jenis.nomor_tanpa_file, "nomor_tanpa_file:" + rs.getString("id"), rs.getString("teks"),
                rs.getString("perihal"), null, "/register/nomor/" + rs.getString("id"))).list());
        return hasil;
    }

    private static String arsip(String teks) {
        return UriComponentsBuilder.fromPath("/register").queryParam("kelompok", "arsip").queryParam("teks", "{teks}")
            .encode().buildAndExpand(teks).toUriString();
    }
}
