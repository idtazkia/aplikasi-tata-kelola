package id.ac.tazkia.tatakelola.akreditasi;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberAcara;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Home page: evidence of open accreditation rounds, one line per round with the number of items
 * (HOM-10), and the stages of rounds (HOM-20).
 */
@Component
class BerandaAkreditasi implements SumberTugas, SumberAcara {

    private final JdbcClient db;
    private final KueriAkreditasi kueri;
    private final KueriStrategi strategi;

    BerandaAkreditasi(JdbcClient db, KueriAkreditasi kueri, KueriStrategi strategi) {
        this.db = db;
        this.kueri = kueri;
        this.strategi = strategi;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        List<Tugas> hasil = new ArrayList<>();
        boolean pengelola = kueri.pengelola(p.akunId());
        for (UUID id : db.sql("select id from pengajuan where akreditasi_id is null order by id").query(UUID.class).list()) {
            KueriAkreditasi.Pengajuan x = kueri.pengajuan(id);
            boolean kepala = strategi.kepala(p.akunId(), x.unitId());
            if (!pengelola && !kepala) {
                continue;
            }
            List<KueriAkreditasi.Isian> isian = kueri.kesiapan(id);
            String judul = "bukti akreditasi " + x.unit() + " " + x.gelombang();
            if (kepala) {
                tambah(hasil, "Perbaiki ", judul, isian.stream().filter(i -> !i.institusi() && i.status().equals("dikembalikan")).count(), id);
            }
            if (pengelola) {
                tambah(hasil, "Nilai ", judul, isian.stream().filter(i -> i.status().equals("ditinjau")).count(), id);
            }
        }
        return hasil;
    }

    private static void tambah(List<Tugas> hasil, String kerja, String judul, long butir, UUID pengajuan) {
        if (butir > 0) {
            hasil.add(new Tugas(SumberTugas.Jenis.mutu, kerja + judul, butir + " butir", null, "/akreditasi/pengajuan/" + pengajuan));
        }
    }

    /** A stage with an activity is shown by Module 5 as that activity. */
    @Override
    public List<Acara> acara(LocalDate dari, LocalDate sampai) {
        return db.sql("""
                select x.pengajuan_id, x.tahap, x.tanggal, p.unit_id, (select nama from nama_unit_pada(p.unit_id, x.tanggal)) as unit
                from tahap_pengajuan x join pengajuan p on p.id = x.pengajuan_id
                where x.tanggal between ? and ? and x.kegiatan_id is null order by x.tanggal""").params(dari, sampai)
            .query((rs, i) -> {
                LocalDate d = rs.getObject("tanggal", LocalDate.class);
                String tahap = rs.getString("tahap").replace('_', ' ');
                return new Acara(SumberAcara.Jenis.akreditasi, d, d, Character.toUpperCase(tahap.charAt(0)) + tahap.substring(1) + " akreditasi",
                    rs.getObject("unit_id", UUID.class), rs.getString("unit"), null, "/akreditasi/pengajuan/" + rs.getObject("pengajuan_id", UUID.class));
            }).list();
    }
}
