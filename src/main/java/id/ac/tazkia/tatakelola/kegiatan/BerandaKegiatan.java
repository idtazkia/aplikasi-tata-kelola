package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberAcara;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Home page: evidence still missing on a person's activities, follow-ups of the positions they
 * exercise, and the dates of activities (HOM-10, HOM-20).
 */
@Component
class BerandaKegiatan implements SumberTugas, SumberAcara {

    private final JdbcClient db;

    BerandaKegiatan(JdbcClient db) {
        this.db = db;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        if (p.orangId() == null) {
            return List.of();
        }
        List<Tugas> hasil = new ArrayList<>(db.sql("""
                select k.id, k.judul, (select nama from nama_unit_pada(k.unit_id, k.mulai)) as unit, k.selesai + jk.hari_lengkap as tenggat
                from kegiatan k join jenis_kegiatan jk on jk.kode = k.jenis
                where k.penanggung_jawab = :orang and k.asal = 'dicatat' and k.selesai < :t and k.dibatalkan_pada is null
                  and kelengkapan_kegiatan(k.id, :t) in ('belum_lengkap', 'terlambat')""")
            .param("orang", p.orangId()).param("t", t)
            .query((rs, i) -> new Tugas(SumberTugas.Jenis.kegiatan, "Lengkapi bukti: " + rs.getString("judul"), rs.getString("unit"),
                rs.getObject("tenggat", LocalDate.class), "/kegiatan/" + rs.getObject("id", UUID.class))).list());
        hasil.addAll(db.sql("""
                select tl.id, tl.uraian, tl.tenggat, k.judul from tindak_lanjut tl join kegiatan k on k.id = tl.kegiatan_id
                where tl.status = 'terbuka' and tl.tenggat <= :batas
                  and :orang in (select orang_id from pelaksana_jabatan(tl.jabatan_id, :t))""")
            .param("orang", p.orangId()).param("t", t).param("batas", batas)
            .query((rs, i) -> new Tugas(SumberTugas.Jenis.tindak_lanjut, "Tindak lanjut: " + rs.getString("uraian"), "Dari " + rs.getString("judul"),
                rs.getObject("tenggat", LocalDate.class), "/tindak-lanjut/" + rs.getObject("id", UUID.class))).list());
        return hasil;
    }

    @Override
    public List<Acara> acara(LocalDate dari, LocalDate sampai) {
        return db.sql("""
                select k.id, k.judul, k.mulai, k.selesai, k.unit_id, (select nama from nama_unit_pada(k.unit_id, k.mulai)) as unit
                from kegiatan k
                where k.mulai <= :sampai and k.selesai >= :dari and k.dibatalkan_pada is null
                order by k.mulai, k.judul""").param("dari", dari).param("sampai", sampai)
            .query((rs, i) -> new Acara(SumberAcara.Jenis.kegiatan, rs.getObject("mulai", LocalDate.class), rs.getObject("selesai", LocalDate.class),
                rs.getString("judul"), rs.getObject("unit_id", UUID.class), rs.getString("unit"), null,
                "/kegiatan/" + rs.getObject("id", UUID.class))).list();
    }
}
