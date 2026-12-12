package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.strategi.PeriodeIndikator;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * The cycle report of an academic year (QC-70): per PPEPP stage, the records that show it ran; a
 * stage with none is listed as missing. The year's dates come from the academic calendar (Module 7).
 */
@Component
public class KueriSiklus {

    public record Standar(String kode, int nomor, LocalDate berlakuMulai, String keputusan) {
    }

    public record Monev(UUID kegiatanId, String judul, String periode, String kelengkapan) {
    }

    public record Audit(UUID id, String kode, int auditi, int temuan, int ditutup) {
    }

    public record Survei(UUID kegiatanId, String judul, String kelompok, int populasi, int responden, java.math.BigDecimal tingkat,
                         java.math.BigDecimal minimum) {

        public boolean kurang() {
            return minimum != null && tingkat.compareTo(minimum) < 0;
        }
    }

    public record Rtm(UUID kegiatanId, String judul, LocalDate mulai, int putusan, int terbuka) {
    }

    public record Revisi(String kode, int nomor, String status, int berubah, int tanpaAlasan) {
    }

    public record Benchmarking(UUID kegiatanId, String judul, LocalDate mulai, int tindakLanjut) {
    }

    public record Siklus(String tahunAkademik, LocalDate mulai, LocalDate akhir, List<Standar> standar, List<Monev> monev,
                         List<Audit> audit, List<Survei> survei, List<Rtm> rtm, List<Revisi> revisi, List<Benchmarking> benchmarking,
                         List<String> tahapKosong) {
    }

    private final JdbcClient db;
    private final PengaturanMutu pengaturan;

    KueriSiklus(JdbcClient db, PengaturanMutu pengaturan) {
        this.db = db;
        this.pengaturan = pengaturan;
    }

    public Siklus siklus(String tahunAkademik) {
        PeriodeIndikator p = PeriodeIndikator.dari(db, "tahun_akademik", tahunAkademik);
        LocalDate a = p.mulai();
        LocalDate b = p.akhir();
        List<Standar> standar = db.sql("""
                select r.kode, v.nomor, lower(v.berlaku) as berlaku_mulai,
                       (select coalesce(k.nomor_teks, 'Draf') || ' tentang ' || k.tentang from keputusan k where k.id = v.keputusan_id) as keputusan
                from versi_rencana v join rencana r on r.id = v.rencana_id
                where r.jenis = 'standar' and v.berlaku && daterange(?::date, ?::date, '[]') order by r.kode, v.nomor""")
            .params(a, b).query(Standar.class).list();
        List<Monev> monev = db.sql("""
                select m.kegiatan_id, k.judul, m.periode, kelengkapan_kegiatan(k.id, current_date) as kelengkapan
                from monev m join kegiatan k on k.id = m.kegiatan_id
                where k.dibatalkan_pada is null and k.mulai between ? and ? order by k.mulai""")
            .params(a, b).query(Monev.class).list();
        List<Audit> audit = db.sql("""
                select a.id, a.kode, (select count(*) from auditi x where x.audit_id = a.id)::int as auditi,
                       (select count(*) from temuan_audit t join auditi x on x.id = t.auditi_id
                        where x.audit_id = a.id and t.kategori <> 'praktik_baik')::int as temuan,
                       (select count(*) from temuan_audit t join auditi x on x.id = t.auditi_id join tindak_lanjut tl on tl.id = t.tindak_lanjut_id
                        where x.audit_id = a.id and t.kategori <> 'praktik_baik' and tl.status = 'selesai')::int as ditutup
                from audit_mutu a where a.tahun_akademik = ? and a.status = 'disetujui' order by a.kode""")
            .param(tahunAkademik).query(Audit.class).list();
        List<Survei> survei = db.sql("""
                select s.kegiatan_id, k.judul, s.kelompok, s.populasi, s.responden, round(100.0 * s.responden / s.populasi, 2) as tingkat,
                       (select tingkat_minimum from kebijakan_survei q where q.kelompok = s.kelompok and q.berlaku @> k.mulai) as minimum
                from survei s join kegiatan k on k.id = s.kegiatan_id
                where k.dibatalkan_pada is null and k.mulai between ? and ? order by k.mulai, s.kelompok""")
            .params(a, b).query(Survei.class).list();
        List<Rtm> rtm = db.sql("""
                select r.kegiatan_id, k.judul, k.mulai,
                       (select count(*) from tindak_lanjut tl where tl.kegiatan_id = k.id)::int as putusan,
                       (select count(*) from tindak_lanjut tl where tl.kegiatan_id = k.id and tl.status <> 'selesai')::int as terbuka
                from rtm r join kegiatan k on k.id = r.kegiatan_id
                where k.dibatalkan_pada is null and k.mulai between ? and ? order by k.mulai""")
            .params(a, b).query(Rtm.class).list();
        List<Revisi> revisi = db.sql("""
                select r.kode, v.nomor, v.status,
                       (select count(*) from pernyataan p where p.versi_rencana_id = v.id and not exists (
                            select 1 from pernyataan q where q.versi_rencana_id = sebelum.id and q.kode = p.kode and q.teks = p.teks))::int as berubah,
                       (select count(*) from pernyataan p where p.versi_rencana_id = v.id and not exists (
                            select 1 from pernyataan q where q.versi_rencana_id = sebelum.id and q.kode = p.kode and q.teks = p.teks)
                          and not exists (select 1 from alasan_revisi x where x.pernyataan_id = p.id))::int as tanpa_alasan
                from versi_rencana v join rencana r on r.id = v.rencana_id
                join versi_rencana sebelum on sebelum.rencana_id = v.rencana_id and sebelum.nomor = v.nomor - 1
                where r.jenis = 'standar' and v.status <> 'batal'
                  and (v.status in ('draf', 'diajukan') or lower(v.berlaku) between ? and ?)
                order by r.kode, v.nomor""")
            .params(a, b).query(Revisi.class).list();
        List<Benchmarking> benchmarking = db.sql("""
                select k.id as kegiatan_id, k.judul, k.mulai, (select count(*) from tindak_lanjut tl where tl.kegiatan_id = k.id)::int as tindak_lanjut
                from kegiatan k where k.jenis = ? and k.dibatalkan_pada is null and k.mulai between ? and ? order by k.mulai""")
            .params(pengaturan.jenisKegiatan().benchmarking(), a, b).query(Benchmarking.class).list();
        List<String> kosong = new ArrayList<>();
        if (standar.isEmpty()) {
            kosong.add("penetapan");
        }
        if (monev.isEmpty()) {
            kosong.add("pelaksanaan");
        }
        if (audit.isEmpty() && survei.isEmpty()) {
            kosong.add("evaluasi");
        }
        if (rtm.isEmpty()) {
            kosong.add("pengendalian");
        }
        if (revisi.isEmpty() && benchmarking.isEmpty()) {
            kosong.add("peningkatan");
        }
        return new Siklus(tahunAkademik, a, b, standar, monev, audit, survei, rtm, revisi, benchmarking, kosong);
    }
}
