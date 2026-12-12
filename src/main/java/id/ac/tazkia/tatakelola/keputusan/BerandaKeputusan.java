package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Home page of the administrator: decrees the signer returned, decrees Tawqi did not get, and decrees near an end (HOM-11). */
@Component
class BerandaKeputusan implements SumberTugas {

    private final JdbcClient db;
    private final KueriKeputusan kueri;

    BerandaKeputusan(JdbcClient db, KueriKeputusan kueri) {
        this.db = db;
        this.kueri = kueri;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        if (!p.boleh(Peran.ADMIN_ORGANISASI)) {
            return List.of();
        }
        List<Tugas> hasil = new ArrayList<>(db.sql("""
                select id, tentang, alasan_kembali from keputusan where status = 'draf' and alasan_kembali is not null order by dibuat_pada""")
            .query((rs, i) -> new Tugas("Perbaiki keputusan: " + rs.getString("tentang"),
                "Ditolak penanda tangan: " + rs.getString("alasan_kembali"), null, "/keputusan/" + rs.getObject("id", UUID.class))).list());
        hasil.addAll(db.sql("""
                select k.id, k.nomor_teks from keputusan k
                where k.status = 'menunggu_tanda_tangan'
                  and (select x.status from pengajuan_tawqi x where x.keputusan_id = k.id order by x.putaran desc limit 1) = 'gagal_kirim'
                order by k.nomor_teks""")
            .query((rs, i) -> new Tugas("Kirim ulang " + rs.getString("nomor_teks"), "Tawqi belum menerimanya", null,
                "/keputusan/" + rs.getObject("id", UUID.class))).list());
        kueri.peringatan().stream().filter(x -> !x.tanggal().isAfter(batas)).forEach(x -> hasil.add(new Tugas(x.uraian(),
            x.nomor() + " tentang " + x.tentang(), x.tanggal(), "/keputusan/" + x.keputusanId())));
        return hasil;
    }
}
