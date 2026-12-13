package id.ac.tazkia.tatakelola.prodi;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Reads programs, their stage timeline, submissions, accreditation, and the report (PRG-50 to
 * PRG-52). Other modules read programs through this class.
 */
@Component
public class KueriProdi {

    /** A program on a date: its name then, stage, unit and head, accreditation in force and its end. */
    public record Ringkas(UUID id, String nama, String jenjang, String gelar, String tahap, UUID unitId, String kepala,
                          String lembaga, String peringkat, LocalDate akreditasiSampai) {
    }

    public record Tahap(String tahap, LocalDate mulai, String dokumen, UUID keputusanId, String catatan) {
    }

    public record Nama(String nama, String gelar, String rumpun, LocalDate mulai, LocalDate sampai, String keputusan) {
    }

    public record Pengajuan(UUID id, String portal, String idPortal, LocalDate diajukan) {
    }

    public record Revisi(UUID id, UUID pengajuanId, LocalDate diterima, String permintaan, LocalDate tenggat,
                         LocalDate dijawab, String jawaban) {
    }

    public record Akreditasi(UUID id, String lembaga, String nomor, String peringkat, LocalDate mulai, LocalDate sampai,
                             UUID keputusanId, UUID menggantikanId, boolean berlaku) {
    }

    public record Detail(Ringkas ringkas, String asal, String rencanaInduk, UUID kegiatanUsulanId, LocalDate diputuskan,
                         String dasarKeputusan, String kodePddikti, List<Tahap> tahap, List<Nama> nama,
                         List<Pengajuan> pengajuan, List<Revisi> revisi, List<Akreditasi> akreditasi,
                         List<String> penanggung, Optional<Penutupan> penutupan, Optional<Integer> sisa) {
    }

    public record Penutupan(LocalDate berhentiMenerima, String rencana, LocalDate perkiraanSelesai) {
    }

    public record Status(String rujukan, String judul, String keadaan) {
    }

    public record Laporan(List<Ringkas> akreditasiBerakhir, List<Revisi> revisiTerbuka, List<Ringkas> usulanTanpaKeputusan,
                          List<Ringkas> penutupan, List<Akreditasi> akreditasiInstitusiBerakhir) {
    }

    private final JdbcClient db;
    private final Clock jam;

    KueriProdi(JdbcClient db, Clock jam) {
        this.db = db;
        this.jam = jam;
    }

    private static final String RINGKAS = """
        select p.id, n.nama, p.jenjang, n.gelar, tahap_pada(p.id, :t) as tahap, p.unit_id,
               (select string_agg(o.nama, ', ') from pelaksana_jabatan(kepala_unit_pada(p.unit_id, :t), :t) x
                join orang o on o.id = x.orang_id) as kepala,
               (select l.nama from lembaga_akreditasi l where l.kode = a.lembaga) as lembaga, a.peringkat,
               upper(a.berlaku) - 1 as akreditasi_sampai
        from program_studi p
        join nama_program n on n.program_id = p.id and n.berlaku @> :t::date
        left join lateral akreditasi_pada(p.unit_id, :t) a on true
        where tahap_pada(p.id, :t) is not null
        """;

    /** Programs recorded by a date, every stage. */
    public List<Ringkas> daftar(LocalDate t) {
        return db.sql(RINGKAS + " order by n.nama").param("t", t).query(Ringkas.class).list();
    }

    /** The list page: every filter is optional. */
    public Halaman<Ringkas> cari(LocalDate t, String jenjang, String tahap, String teks, Integer hal) {
        Map<String, Object> p = new HashMap<>(Map.of("t", t));
        StringBuilder sql = new StringBuilder(RINGKAS);
        if (jenjang != null) {
            sql.append(" and p.jenjang = :jenjang");
            p.put("jenjang", jenjang);
        }
        if (tahap != null) {
            sql.append(" and tahap_pada(p.id, :t) = :tahap");
            p.put("tahap", tahap);
        }
        if (teks != null) {
            sql.append(" and position(lower(:teks) in lower(n.nama)) > 0");
            p.put("teks", teks);
        }
        return Halaman.ambil(db, sql + " order by n.nama, p.id", p, Ringkas.class, hal);
    }

    public Optional<Ringkas> ringkas(UUID id, LocalDate t) {
        return db.sql(RINGKAS + " and p.id = :id").param("t", t).param("id", id).query(Ringkas.class).optional();
    }

    public Detail detail(UUID id) {
        LocalDate hariIni = LocalDate.now(jam);
        // A program whose first stage starts later (a permit or transfer taking effect) is shown as of that date.
        LocalDate awal = db.sql("select min(mulai) from tahap_program where program_id = ?").param(id)
            .query((rs, i) -> rs.getObject(1, LocalDate.class)).single();
        if (awal == null) {
            throw new IllegalArgumentException("program studi tidak ada: " + id);
        }
        LocalDate t = awal.isAfter(hariIni) ? awal : hariIni;
        Ringkas r = ringkas(id, t).orElseThrow(() -> new IllegalArgumentException("program studi tidak ada: " + id));
        var p = db.sql("""
                select asal, rencana_induk, kegiatan_usulan_id, diputuskan, dasar_keputusan, kode_pddikti
                from program_studi where id = ?""").param(id).query().singleRow();
        List<Tahap> tahap = db.sql("""
                select t.tahap, t.mulai,
                       coalesce(kp.nomor_teks || ' tentang ' || kp.tentang,
                                'Agenda ' || nm.urut || '/' || nm.tahun || ': ' || nm.pengirim || ', ' || nm.perihal,
                                'Pengajuan ' || upper(pp.portal) || ' ' || pp.id_portal) as dokumen,
                       t.keputusan_id, t.catatan
                from tahap_program t
                left join keputusan kp on kp.id = t.keputusan_id
                left join naskah_masuk nm on nm.id = t.naskah_masuk_id
                left join pengajuan_prodi pp on pp.id = t.pengajuan_id
                where t.program_id = ? order by t.mulai, t.dibuat_pada""").param(id).query(Tahap.class).list();
        List<Nama> nama = db.sql("""
                select n.nama, n.gelar, n.rumpun, lower(n.berlaku) as mulai, upper(n.berlaku) - 1 as sampai,
                       kp.nomor_teks as keputusan
                from nama_program n left join keputusan kp on kp.id = n.keputusan_id
                where n.program_id = ? order by lower(n.berlaku)""").param(id).query(Nama.class).list();
        List<Pengajuan> pengajuan = db.sql("""
                select id, portal, id_portal, diajukan from pengajuan_prodi where program_id = ? order by diajukan""")
            .param(id).query(Pengajuan.class).list();
        List<Revisi> revisi = db.sql("""
                select r.id, r.pengajuan_id, r.diterima, r.permintaan, r.tenggat, r.dijawab, r.jawaban
                from revisi_pengajuan r join pengajuan_prodi p on p.id = r.pengajuan_id
                where p.program_id = ? order by r.diterima""").param(id).query(Revisi.class).list();
        UUID unit = r.unitId();
        List<Akreditasi> akreditasi = unit == null ? List.of() : akreditasiUnit(unit, t);
        List<String> penanggung = db.sql("""
                select l.nama || ' sejak ' || to_char(lower(pa.berlaku), 'YYYY-MM-DD')
                from penanggung_akreditasi pa join lembaga_akreditasi l on l.kode = pa.lembaga
                where pa.program_id = ? order by lower(pa.berlaku)""").param(id).query(String.class).list();
        Optional<Penutupan> penutupan = db.sql("""
                select berhenti_menerima, rencana, perkiraan_selesai from penutupan_prodi where program_id = ?""")
            .param(id).query(Penutupan.class).optional();
        Optional<Integer> sisa = db.sql("select jumlah from sisa_mahasiswa where program_id = ? order by tanggal desc limit 1")
            .param(id).query(Integer.class).optional();
        return new Detail(r, (String) p.get("asal"), (String) p.get("rencana_induk"), (UUID) p.get("kegiatan_usulan_id"),
            p.get("diputuskan") == null ? null : ((java.sql.Date) p.get("diputuskan")).toLocalDate(),
            (String) p.get("dasar_keputusan"), (String) p.get("kode_pddikti"), tahap, nama, pengajuan, revisi, akreditasi,
            penanggung, penutupan, sisa);
    }

    /** A unit's accreditation decisions in order, marking the one in force on the date. */
    public List<Akreditasi> akreditasiUnit(UUID unit, LocalDate t) {
        return db.sql("""
                select a.id, l.nama as lembaga, a.nomor, a.peringkat, lower(a.berlaku) as mulai, upper(a.berlaku) - 1 as sampai,
                       a.keputusan_id, a.menggantikan_id,
                       coalesce(a.id = (select x.id from akreditasi_pada(a.unit_id, ?) x), false) as berlaku
                from akreditasi a join lembaga_akreditasi l on l.kode = a.lembaga
                where a.unit_id = ? order by lower(a.berlaku)""").params(t, unit).query(Akreditasi.class).list();
    }

    /** The accreditor responsible for a program on a date (PRG-33). */
    public Optional<String> penanggung(UUID program, LocalDate t) {
        return db.sql("select lembaga from penanggung_akreditasi where program_id = ? and berlaku @> ?::date")
            .params(program, t).query(String.class).optional();
    }

    public record Penanggung(String lembaga, LocalDate mulai, LocalDate sampai) {
    }

    /** Every accreditor that has been responsible for a program, latest first. */
    public List<Penanggung> daftarPenanggung(UUID program) {
        return db.sql("""
                select l.nama as lembaga, lower(pa.berlaku) as mulai, upper(pa.berlaku) - 1 as sampai
                from penanggung_akreditasi pa join lembaga_akreditasi l on l.kode = pa.lembaga
                where pa.program_id = ? order by lower(pa.berlaku) desc""").param(program).query(Penanggung.class).list();
    }

    public record RevisiProgram(UUID programId, String program, String permintaan, LocalDate tenggat) {
    }

    /** The unanswered revision requests of the report, with the program each belongs to. */
    public List<RevisiProgram> revisiProgram(LocalDate sampai) {
        return db.sql("""
                select p.program_id, n.nama as program, r.permintaan, r.tenggat
                from revisi_pengajuan r join pengajuan_prodi p on p.id = r.pengajuan_id
                join nama_program n on n.program_id = p.program_id and n.berlaku @> p.diajukan
                where r.dijawab is null and r.diterima <= ? order by r.tenggat, r.id""")
            .param(sampai).query(RevisiProgram.class).list();
    }

    public List<KueriPilihan> lembaga() {
        return db.sql("select kode, nama from lembaga_akreditasi order by nama").query(KueriPilihan.class).list();
    }

    public record KueriPilihan(String kode, String nama) {
    }

    /** The report (PRG-51) for a range. */
    public Laporan laporan(LocalDate dari, LocalDate sampai) {
        LocalDate t = LocalDate.now(jam);
        List<Ringkas> semua = daftar(t);
        List<Ringkas> berakhir = semua.stream().filter(r -> r.akreditasiSampai() != null
            && !r.akreditasiSampai().isBefore(dari) && !r.akreditasiSampai().isAfter(sampai)).toList();
        List<Revisi> revisi = db.sql("""
                select r.id, r.pengajuan_id, r.diterima, r.permintaan, r.tenggat, r.dijawab, r.jawaban
                from revisi_pengajuan r where r.dijawab is null and r.diterima <= ? order by r.tenggat""")
            .param(sampai).query(Revisi.class).list();
        List<Ringkas> usulan = semua.stream().filter(r -> r.tahap().equals("usulan")).toList();
        List<Ringkas> tutup = semua.stream().filter(r -> r.tahap().equals("penutupan")).toList();
        List<Akreditasi> institusi = db.sql("""
                select a.id, l.nama as lembaga, a.nomor, a.peringkat, lower(a.berlaku) as mulai, upper(a.berlaku) - 1 as sampai,
                       a.keputusan_id, a.menggantikan_id, true as berlaku
                from unit u join jenis_unit j on j.id = u.jenis_unit_id and j.kode = 'institusi'
                cross join lateral akreditasi_pada(u.id, ?) a join lembaga_akreditasi l on l.kode = a.lembaga
                where u.berlaku @> ?::date and upper(a.berlaku) - 1 between ? and ?""")
            .params(t, t, dari, sampai).query(Akreditasi.class).list();
        return new Laporan(berakhir, revisi, usulan, tutup, institusi);
    }

    /** The state of {@code prodi:<id>} (Module 5 A7). */
    public Status status(UUID id) {
        LocalDate t = LocalDate.now(jam);
        Ringkas r = ringkas(id, t).orElseThrow(() -> new IllegalArgumentException("rujukan tidak ada: prodi:" + id));
        return new Status("prodi:" + id, r.nama(), r.tahap());
    }

    /** The institution unit on a date, for its accreditation page. */
    public UUID institusi(LocalDate t) {
        return db.sql("""
                select u.id from unit u join jenis_unit j on j.id = u.jenis_unit_id
                where j.kode = 'institusi' and u.berlaku @> ?::date""").param(t).query(UUID.class).single();
    }

    public record Pengingat(UUID akreditasiId, UUID unitId, String unit, String nomor, LocalDate sampai) {
    }

    /** Decisions in force on a date, every unit: the daily check's input. */
    public List<Pengingat> berlaku(LocalDate t) {
        return db.sql("""
                select a.id as akreditasi_id, u.id as unit_id, un.nama as unit, a.nomor, upper(a.berlaku) - 1 as sampai
                from unit u join unit_nama un on un.unit_id = u.id and un.berlaku @> :t
                cross join lateral akreditasi_pada(u.id, :t) a
                where u.berlaku @> :t""").param("t", t).query(Pengingat.class).list();
    }

    /** Units whose latest decision ended before the date with nothing newer: the expiry notice. */
    public List<Pengingat> kedaluwarsa(LocalDate t) {
        return db.sql("""
                select a.id as akreditasi_id, a.unit_id, un.nama as unit, a.nomor, upper(a.berlaku) - 1 as sampai
                from akreditasi a join unit u on u.id = a.unit_id and u.berlaku @> :t
                join unit_nama un on un.unit_id = u.id and un.berlaku @> :t
                where upper(a.berlaku) <= :t
                  and not exists (select 1 from akreditasi g where g.menggantikan_id = a.id)
                  and not exists (select 1 from akreditasi_pada(a.unit_id, :t))""").param("t", t).query(Pengingat.class).list();
    }
}
