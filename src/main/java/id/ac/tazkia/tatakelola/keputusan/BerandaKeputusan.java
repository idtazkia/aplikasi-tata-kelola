package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Home page (HOM-11): for reviewers, the decrees waiting for them; for a drafting unit, its decrees that
 * came back; for the administrator, decrees to send to the signer, returned drafts of no unit, decrees
 * Tawqi did not get, and decrees near an end.
 */
@Component
class BerandaKeputusan implements SumberTugas {

    private final JdbcClient db;
    private final KueriKeputusan kueri;
    private final LayananTelaah telaah;

    BerandaKeputusan(JdbcClient db, KueriKeputusan kueri, LayananTelaah telaah) {
        this.db = db;
        this.kueri = kueri;
        this.telaah = telaah;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        boolean admin = p.boleh(Izin.KELOLA_KEPUTUSAN_SEMUA);
        List<Tugas> hasil = new ArrayList<>(telaah.tugas(p).stream()
            .map(x -> new Tugas(SumberTugas.Jenis.persetujuan, (x.peran().equals("telaah") ? "Telaah keputusan: " : "Catat pertimbangan keputusan: ") + x.tentang(),
                "Sebagai " + x.sebagai(), null, "/keputusan/" + x.keputusanId())).toList());
        // A unit's draft goes back to whoever sent it and to the unit's head, not to everyone who may draft.
        hasil.addAll(db.sql("""
                select id, tentang, alasan_kembali, dikembalikan_oleh from keputusan
                where status = 'draf' and alasan_kembali is not null
                  and case when unit_penyusun_id is null then :admin
                           else telaah_diajukan_oleh = :akun
                                or :orang in (select orang_id from pelaksana_jabatan(kepala_unit_pada(unit_penyusun_id, :t), :t)) end
                order by dibuat_pada""").param("admin", admin).param("akun", p.akunId()).param("orang", p.orangId(), java.sql.Types.OTHER)
            .param("t", t)
            .query((rs, i) -> new Tugas(SumberTugas.Jenis.naskah, "Perbaiki keputusan: " + rs.getString("tentang"),
                "Dikembalikan " + rs.getString("dikembalikan_oleh") + ": " + rs.getString("alasan_kembali"), null,
                "/keputusan/" + rs.getObject("id", UUID.class))).list());
        if (!admin) {
            return hasil;
        }
        hasil.addAll(db.sql("select id, tentang from keputusan where status = 'disetujui' order by dibuat_pada")
            .query((rs, i) -> new Tugas(SumberTugas.Jenis.naskah, "Tetapkan keputusan: " + rs.getString("tentang"), "Telaahnya selesai", null,
                "/keputusan/" + rs.getObject("id", UUID.class))).list());
        hasil.addAll(db.sql("""
                select k.id, k.nomor_teks from keputusan k
                where k.status = 'menunggu_tanda_tangan'
                  and (select x.status from pengajuan_tawqi x where x.keputusan_id = k.id order by x.putaran desc limit 1) = 'gagal_kirim'
                order by k.nomor_teks""")
            .query((rs, i) -> new Tugas(SumberTugas.Jenis.naskah, "Kirim ulang " + rs.getString("nomor_teks"), "Tawqi belum menerimanya", null,
                "/keputusan/" + rs.getObject("id", UUID.class))).list());
        kueri.peringatan().stream().filter(x -> !x.tanggal().isAfter(batas)).forEach(x -> hasil.add(new Tugas(SumberTugas.Jenis.naskah, x.uraian(),
            x.nomor() + " tentang " + x.tentang(), x.tanggal(), "/keputusan/" + x.keputusanId())));
        return hasil;
    }
}
