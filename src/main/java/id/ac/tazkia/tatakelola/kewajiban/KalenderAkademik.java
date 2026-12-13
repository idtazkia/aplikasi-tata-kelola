package id.ac.tazkia.tatakelola.kewajiban;

import id.ac.tazkia.tatakelola.bersama.FormatTanggal;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.IsiNaskah;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * The academic calendar as an internal document (OBL-11; R1, A2): drafted in the activity of the
 * obligation to prepare it by whoever carries the function {@code kalender_akademik}, signed in
 * Tawqi; its signature puts its dates in force for the schedules from that day.
 *
 * <p>Fields of the draft: {@code tahun_akademik} ("2027/2028") and {@code semester}, a list of the
 * two semesters, each {@code semester} (ganjil, genap) with the ISO dates {@code mulai_semester},
 * {@code mulai_kuliah}, {@code uts}, {@code uas}, {@code akhir_semester}.
 */
@Component
class KalenderAkademik implements IsiNaskah {

    static final List<String> ACUAN = List.of("mulai_semester", "mulai_kuliah", "uts", "uas", "akhir_semester");

    private final JdbcClient db;
    private final Clock jam;
    private final Jejak jejak;
    private final FormatTanggal tgl;

    KalenderAkademik(JdbcClient db, Clock jam, Jejak jejak, FormatTanggal tgl) {
        this.db = db;
        this.jam = jam;
        this.jejak = jejak;
        this.tgl = tgl;
    }

    @Override
    public String naskah() {
        return "kalender_akademik";
    }

    @Override
    public void periksa(UUID kegiatanId, Map<String, Object> isi) {
        LocalDate t = LocalDate.now(jam);
        UUID unit = db.sql("select unit_id from kegiatan where id = ?").param(kegiatanId).query(UUID.class).single();
        boolean pembawa = db.sql("""
                select exists (select 1 from akun a join pembawa_fungsi('kalender_akademik', ?, ?) f on f.orang_id = a.orang_id
                               where a.id = ?)""").params(unit, t, Pelaku.wajib()).query(Boolean.class).single();
        if (!pembawa) {
            throw new PerubahanDitolak("bukan_pembawa_kalender",
                "Kalender akademik disusun oleh pembawa fungsi penyusunan kalender akademik.");
        }
        periksaTanggal(String.valueOf(isi.get("tahun_akademik")), semester(isi));
    }

    /** The draft holds every date itself, so nothing can have changed. */
    @Override
    public void periksaAjukan(UUID naskahId, UUID kegiatanId, Map<String, Object> isi, List<UUID> penanda) {
    }

    @Override
    public Map<String, Object> tampilan(Map<String, Object> isi) {
        Map<String, Object> hasil = new LinkedHashMap<>(isi);
        List<Map<String, Object>> daftar = new ArrayList<>();
        for (LayananKewajiban.Semester s : semester(isi)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("nama", s.semester().equals("ganjil") ? "Ganjil" : "Genap");
            m.put("mulai_semester", tgl.hari(s.mulaiSemester()));
            m.put("mulai_kuliah", tgl.hari(s.mulaiKuliah()));
            m.put("uts", tgl.hari(s.uts()));
            m.put("uas", tgl.hari(s.uas()));
            m.put("akhir_semester", tgl.hari(s.akhirSemester()));
            daftar.add(m);
        }
        hasil.put("semester", daftar);
        return hasil;
    }

    @Override
    public void ditandatangani(UUID naskahId, UUID kegiatanId, Map<String, Object> isi) {
        String tahun = String.valueOf(isi.get("tahun_akademik"));
        UUID id = simpan(db, tahun, semester(isi), kegiatanId, naskahId, LocalDate.now(jam));
        jejak.catat("kalender_berlaku", "tawqi", "kalender_akademik", id,
            "Kalender akademik " + tahun + " berlaku sejak ditandatangani");
    }

    /** Both semesters, each date in order; the odd semester ends before the even one starts (TK-24). */
    static void periksaTanggal(String tahun, List<LayananKewajiban.Semester> semester) {
        if (tahun == null || !tahun.matches("[0-9]{4}/[0-9]{4}")
                || Integer.parseInt(tahun.substring(5)) != Integer.parseInt(tahun.substring(0, 4)) + 1) {
            throw new PerubahanDitolak("kalender_tahun_sah", "Tahun akademik ditulis seperti 2027/2028.");
        }
        if (semester.size() != 2 || !semester.get(0).semester().equals("ganjil") || !semester.get(1).semester().equals("genap")) {
            throw new PerubahanDitolak("kalender_dua_semester", "Kalender memuat semester ganjil lalu genap.");
        }
        for (LayananKewajiban.Semester s : semester) {
            List<LocalDate> d = java.util.Arrays.asList(s.mulaiSemester(), s.mulaiKuliah(), s.uts(), s.uas(), s.akhirSemester());
            if (d.stream().anyMatch(java.util.Objects::isNull)) {
                throw new PerubahanDitolak("kalender_tanggal_wajib", "Semua tanggal semester " + s.semester() + " wajib diisi.");
            }
            if (s.mulaiKuliah().isBefore(s.mulaiSemester())) {
                throw new PerubahanDitolak("kalender_kuliah_sebelum_semester",
                    "Perkuliahan semester " + s.semester() + " dimulai sebelum semesternya dimulai.");
            }
            if (!s.uts().isAfter(s.mulaiKuliah()) || !s.uas().isAfter(s.uts())) {
                throw new PerubahanDitolak("kalender_ujian_urut",
                    "Semester " + s.semester() + ": ujian tengah semester sesudah perkuliahan dimulai dan sebelum ujian akhir.");
            }
            if (s.akhirSemester().isBefore(s.uas())) {
                throw new PerubahanDitolak("kalender_akhir_sebelum_uas",
                    "Semester " + s.semester() + " berakhir sebelum ujian akhir semester.");
            }
        }
        if (!semester.get(1).mulaiSemester().isAfter(semester.get(0).akhirSemester())) {
            throw new PerubahanDitolak("kalender_semester_tumpang", "Semester genap dimulai sesudah semester ganjil berakhir.");
        }
    }

    static UUID simpan(JdbcClient db, String tahun, List<LayananKewajiban.Semester> semester, UUID kegiatanId, UUID naskahId,
                       LocalDate sejak) {
        UUID id = Uuid7.baru();
        db.sql("insert into kalender_akademik (id, tahun_akademik, kegiatan_id, naskah_id, berlaku_sejak) values (?, ?, ?, ?, ?)")
            .params(id, tahun, kegiatanId, naskahId, sejak).update();
        for (LayananKewajiban.Semester s : semester) {
            List<LocalDate> d = List.of(s.mulaiSemester(), s.mulaiKuliah(), s.uts(), s.uas(), s.akhirSemester());
            for (int i = 0; i < ACUAN.size(); i++) {
                db.sql("insert into tanggal_kalender (kalender_id, semester, acuan, tanggal) values (?, ?, ?, ?)")
                    .params(id, s.semester(), ACUAN.get(i), d.get(i)).update();
            }
        }
        return id;
    }

    @SuppressWarnings("unchecked")
    private static List<LayananKewajiban.Semester> semester(Map<String, Object> isi) {
        if (!(isi.get("semester") instanceof List<?> daftar)) {
            throw new PerubahanDitolak("kalender_dua_semester", "Kalender memuat semester ganjil lalu genap.");
        }
        List<LayananKewajiban.Semester> hasil = new ArrayList<>();
        for (Object o : daftar) {
            Map<String, Object> m = (Map<String, Object>) o;
            hasil.add(new LayananKewajiban.Semester(String.valueOf(m.get("semester")), tanggal(m, "mulai_semester"),
                tanggal(m, "mulai_kuliah"), tanggal(m, "uts"), tanggal(m, "uas"), tanggal(m, "akhir_semester")));
        }
        return hasil;
    }

    private static LocalDate tanggal(Map<String, Object> m, String nama) {
        Object v = m.get(nama);
        if (v == null || v.toString().isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(v.toString());
        } catch (DateTimeParseException e) {
            throw new PerubahanDitolak("kalender_tanggal_sah", "Tanggal " + nama + " tidak sah: " + v);
        }
    }
}
