package id.ac.tazkia.tatakelola.kewajiban;

import id.ac.tazkia.tatakelola.bersama.AkunSistem;
import id.ac.tazkia.tatakelola.bersama.FormatTanggal;
import id.ac.tazkia.tatakelola.bersama.HariKerja;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The daily job of obligations (OBL-20 to OBL-31; design sections 2, 4, 5). For every obligation it
 * works out the due dates of its schedule kind (A1), creates each occurrence once its lead time is
 * reached, with its owner resolved that day, and registers its planned activity (R2); recomputes
 * occurrences not yet due whose terms or calendar changed; and sends reminders and missed notices
 * once each. What it cannot compute (no calendar, no holidays, no owner) is an error, logged and
 * told once to whoever can repair it, never guessed.
 */
@Component
public class PemeriksaKewajiban {

    private static final Logger LOG = LoggerFactory.getLogger(PemeriksaKewajiban.class);

    /** Due dates are worked out this far ahead, so that occurrences already created follow changed terms. */
    private static final int CAKRAWALA_HARI = 400;

    record Versi(UUID id, String kode, String judul, String sumber, String jenisKegiatan, UUID unitId, UUID jenisUnitId,
                 int hariSebelum, int hariIngat, String tempat, String moda, String jadwal, String periode, Integer bulanKe,
                 Integer hariKe, String acuan, Integer geserHari, Integer bulanInterval, LocalDate tanggalPertama,
                 String kewajibanSebelum, Boolean hariKerja, LocalDate dijadwalkanSejak, LocalDate mulai, LocalDate sampai) {

        boolean berlaku(LocalDate d) {
            return !d.isBefore(mulai) && (sampai == null || d.isBefore(sampai)) && !d.isBefore(dijadwalkanSejak);
        }
    }

    /** A due date of a period, with the version whose terms set it. */
    record Calon(Versi v, String periode, LocalDate tanggal, UUID sebelumId, List<UUID> unit) {
    }

    private final JdbcClient db;
    private final Clock jam;
    private final LayananKegiatan kegiatan;
    private final Pemberitahuan pemberitahuan;
    private final AkunSistem akun;
    private final Jejak jejak;
    private final FormatTanggal tgl;

    private final HariKerja hariKerja;

    PemeriksaKewajiban(JdbcClient db, Clock jam, LayananKegiatan kegiatan, Pemberitahuan pemberitahuan, AkunSistem akun,
                       Jejak jejak, FormatTanggal tgl, HariKerja hariKerja) {
        this.hariKerja = hariKerja;
        this.db = db;
        this.jam = jam;
        this.kegiatan = kegiatan;
        this.pemberitahuan = pemberitahuan;
        this.akun = akun;
        this.jejak = jejak;
        this.tgl = tgl;
    }

    @Scheduled(cron = "${tatakelola.kewajiban.jadwal-periksa}")
    void terjadwal() {
        periksa();
    }

    public void periksa() {
        Pelaku.sebagai(akun.penjadwal(), () -> {
            LocalDate t = LocalDate.now(jam);
            List<Versi> semua = versi();
            for (List<Versi> versi : perKode(semua).values()) {
                for (Calon c : calon(versi, t)) {
                    for (UUID u : c.unit()) {
                        terapkan(c, u, t);
                    }
                }
            }
            periksaKalender(semua, t);
            ingatkan(t);
            return null;
        });
    }

    private List<Versi> versi() {
        return db.sql("""
                select id, kode, judul, sumber, jenis_kegiatan, unit_id, jenis_unit_id, hari_sebelum, hari_ingat, tempat, moda,
                       jadwal, periode, bulan_ke, hari_ke, acuan, geser_hari, bulan_interval, tanggal_pertama, kewajiban_sebelum,
                       hari_kerja, dijadwalkan_sejak, lower(berlaku) as mulai, upper(berlaku) as sampai
                from kewajiban order by kode, lower(berlaku)""").query(Versi.class).list();
    }

    private static Map<String, List<Versi>> perKode(List<Versi> semua) {
        Map<String, List<Versi>> hasil = new LinkedHashMap<>();
        for (Versi v : semua) {
            hasil.computeIfAbsent(v.kode(), k -> new ArrayList<>()).add(v);
        }
        return hasil;
    }

    // --- Planned dates (OBL-24): the same schedules, without creating anything

    /** A date that will become an occurrence once its lead time is reached. */
    public record Rencana(String kode, String judul, UUID unitId, UUID jenisUnitId, String periode, LocalDate tanggal) {
    }

    /**
     * Due dates from today to {@code sampai} that have no occurrence yet. One that counts from a
     * completion not yet known counts from the planned date, so it moves when the real one differs.
     * Left out, because nothing states them: academic dates of a year without a calendar, and
     * working days in a year without holidays; the daily check tells whoever can enter those.
     */
    public List<Rencana> rencana(LocalDate sampai) {
        LocalDate t = LocalDate.now(jam);
        Map<String, List<Versi>> perKode = perKode(versi());
        Map<String, List<Rencana>> hasil = new LinkedHashMap<>();
        for (String kode : perKode.keySet()) {
            rencana(kode, perKode, t, sampai, hasil, new java.util.LinkedHashSet<>());
        }
        return hasil.values().stream().flatMap(List::stream).toList();
    }

    private record Tersimpan(UUID unitId, UUID jenisUnitId, String periode, LocalDate tanggal, boolean terbuka) {
    }

    private List<Rencana> rencana(String kode, Map<String, List<Versi>> perKode, LocalDate t, LocalDate sampai,
                                  Map<String, List<Rencana>> hasil, java.util.Set<String> jalur) {
        if (hasil.containsKey(kode)) {
            return hasil.get(kode);
        }
        if (!jalur.add(kode)) {
            throw new IllegalStateException("kewajiban saling menunggu: " + jalur);
        }
        List<Versi> versi = perKode.get(kode);
        List<Tersimpan> ada = tersimpan(kode, t);
        Map<String, Rencana> baru = new LinkedHashMap<>();
        List<Calon> calon = new ArrayList<>(versi.getLast().jadwal().equals("kalender") ? kalender(versi, sampai) : calon(versi, t));
        switch (versi.getLast().jadwal()) {
            case "interval" -> calon.addAll(intervalBerikut(versi, calon, ada, t, sampai));
            case "sesudah" -> {
                String sebelum = versi.getLast().kewajibanSebelum();
                List<Tersimpan> acuan = new ArrayList<>(tersimpan(sebelum, t).stream().filter(Tersimpan::terbuka).toList());
                rencana(sebelum, perKode, t, sampai, hasil, jalur).forEach(r ->
                    acuan.add(new Tersimpan(r.unitId(), r.jenisUnitId(), r.periode(), r.tanggal(), true)));
                for (Tersimpan a : acuan) {
                    LocalDate dasar = a.tanggal().isBefore(t) ? t : a.tanggal();
                    calonSesudah(versi, dasar, a.unitId(), a.jenisUnitId(), a.periode(), null, false).ifPresent(calon::add);
                }
            }
            default -> { }
        }
        for (Calon c : calon) {
            for (UUID u : c.unit()) {
                if (!c.tanggal().isBefore(t) && !c.tanggal().isAfter(sampai)
                        && ada.stream().noneMatch(x -> x.unitId().equals(u) && x.periode().equals(c.periode()))) {
                    baru.putIfAbsent(u + "|" + c.periode(),
                        new Rencana(kode, c.v().judul(), u, c.v().jenisUnitId(), c.periode(), c.tanggal()));
                }
            }
        }
        hasil.put(kode, List.copyOf(baru.values()));
        return hasil.get(kode);
    }

    private List<Tersimpan> tersimpan(String kode, LocalDate t) {
        return db.sql("""
                select j.unit_id, w.jenis_unit_id, j.periode, j.tanggal,
                       status_jatuh_tempo(j.id, ?) in ('menunggu', 'berjalan', 'terlewat') as terbuka
                from jatuh_tempo j join kewajiban w on w.id = j.kewajiban_id where j.kode = ? order by j.tanggal""")
            .params(t, kode).query(Tersimpan.class).list();
    }

    /** The repetitions after the next one, or after the one still open. */
    private List<Calon> intervalBerikut(List<Versi> versi, List<Calon> berikut, List<Tersimpan> ada, LocalDate t, LocalDate sampai) {
        List<Calon> hasil = new ArrayList<>();
        Optional<Versi> kini = versiPada(versi, t);
        if (kini.isEmpty()) {
            return hasil;
        }
        for (UUID u : unit(kini.get(), t)) {
            Optional<LocalDate> mulai = berikut.stream().filter(c -> c.unit().contains(u)).map(Calon::tanggal).findFirst()
                .or(() -> ada.stream().filter(x -> x.unitId().equals(u)).map(Tersimpan::tanggal).reduce((a, b) -> b));
            LocalDate d = mulai.orElse(null);
            while (d != null && !d.isAfter(sampai)) {
                LocalDate dasar = d;
                Optional<Versi> v = versiPada(versi, dasar).filter(x -> x.jadwal().equals("interval"));
                d = v.map(x -> dasar.plusMonths(x.bulanInterval())).orElse(null);
                if (d != null) {
                    LocalDate jatuh = d;
                    versiPada(versi, jatuh).ifPresent(x -> hasil.add(new Calon(x, jatuh.toString(), jatuh, null, List.of(u))));
                }
            }
        }
        return hasil;
    }

    // --- Due dates per schedule kind (A1)

    private List<Calon> calon(List<Versi> versi, LocalDate t) {
        Versi akhir = versi.getLast();
        return switch (akhir.jadwal()) {
            case "kalender" -> kalender(versi, t.plusDays(CAKRAWALA_HARI));
            case "akademik" -> akademik(versi);
            case "interval" -> interval(versi, t);
            case "sesudah" -> sesudah(versi);
            default -> throw new IllegalStateException("jadwal tidak dikenal: " + akhir.jadwal());
        };
    }

    private List<Calon> kalender(List<Versi> versi, LocalDate batas) {
        Map<String, Calon> hasil = new LinkedHashMap<>();
        for (Versi v : versi) {
            if (!v.jadwal().equals("kalender")) {
                continue;
            }
            for (int y = v.dijadwalkanSejak().getYear(); y <= batas.getYear(); y++) {
                int jumlah = switch (v.periode()) {
                    case "tahun" -> 1;
                    case "semester" -> 2;
                    case "kuartal" -> 4;
                    case "bulan" -> 12;
                    default -> throw new IllegalStateException("periode tidak dikenal: " + v.periode());
                };
                for (int p = 1; p <= jumlah; p++) {
                    LocalDate d = switch (v.periode()) {
                        case "tahun" -> LocalDate.of(y, v.bulanKe(), v.hariKe());
                        case "semester" -> LocalDate.of(y, (p - 1) * 6 + v.bulanKe(), v.hariKe());
                        case "kuartal" -> LocalDate.of(y, (p - 1) * 3 + v.bulanKe(), v.hariKe());
                        default -> LocalDate.of(y, p, v.hariKe());
                    };
                    String periode = switch (v.periode()) {
                        case "tahun" -> String.valueOf(y);
                        case "semester" -> y + "-S" + p;
                        case "kuartal" -> y + "-Q" + p;
                        default -> "%d-%02d".formatted(y, p);
                    };
                    if (v.berlaku(d) && !d.isAfter(batas)) {
                        hasil.put(periode, new Calon(v, periode, d, null, unit(v, d)));
                    }
                }
            }
        }
        return List.copyOf(hasil.values());
    }

    private List<Calon> akademik(List<Versi> versi) {
        List<Calon> hasil = new ArrayList<>();
        for (String tahun : db.sql("select distinct tahun_akademik from kalender_akademik order by 1").query(String.class).list()) {
            for (String semester : List.of("ganjil", "genap")) {
                String periode = tahun + "-" + semester;
                Calon pilih = null;
                for (Versi v : versi) {
                    if (!v.jadwal().equals("akademik")) {
                        continue;
                    }
                    Optional<LocalDate> acuan = db.sql("select tanggal_akademik(?, ?, ?)").params(tahun, semester, v.acuan())
                        .query(LocalDate.class).optional();
                    if (acuan.isPresent() && acuan.get() != null) {
                        LocalDate d = acuan.get().plusDays(v.geserHari());
                        if (v.berlaku(d)) {
                            pilih = new Calon(v, periode, d, null, unit(v, d));
                        }
                    }
                }
                if (pilih != null) {
                    hasil.add(pilih);
                }
            }
        }
        return hasil;
    }

    private List<Calon> interval(List<Versi> versi, LocalDate t) {
        List<Calon> hasil = new ArrayList<>();
        Versi kini = versiPada(versi, t).orElse(null);
        if (kini == null) {
            return hasil;
        }
        for (UUID u : unit(kini, t)) {
            Optional<Map<String, Object>> akhir = db.sql("""
                    select id, tanggal, ditutup_tanggal, status_jatuh_tempo(id, ?) as status,
                           (select tanggal_lengkap_kegiatan(j.kegiatan_id, ?) where j.kegiatan_id is not null) as lengkap
                    from jatuh_tempo j where kode = ? and unit_id = ? order by tanggal desc limit 1""")
                .params(t, t, kini.kode(), u).query().listOfRows().stream().findFirst();
            LocalDate d;
            if (akhir.isEmpty()) {
                Optional<Versi> pertama = versi.stream()
                    .filter(v -> v.jadwal().equals("interval") && v.berlaku(v.tanggalPertama())).findFirst();
                if (pertama.isEmpty()) {
                    continue;
                }
                d = pertama.get().tanggalPertama();
            } else {
                Map<String, Object> a = akhir.get();
                String s = (String) a.get("status");
                LocalDate dasar = switch (s) {
                    case "terpenuhi", "terlambat" -> ((java.sql.Date) a.get("lengkap")).toLocalDate();
                    case "ditutup" -> ((java.sql.Date) a.get("ditutup_tanggal")).toLocalDate();
                    default -> null;
                };
                if (dasar == null) {
                    continue;
                }
                Optional<Versi> v = versiPada(versi, dasar);
                if (v.isEmpty() || !v.get().jadwal().equals("interval")) {
                    continue;
                }
                d = dasar.plusMonths(v.get().bulanInterval());
            }
            LocalDate jatuh = d;
            versiPada(versi, jatuh).filter(v -> v.jadwal().equals("interval"))
                .ifPresent(v -> hasil.add(new Calon(v, jatuh.toString(), jatuh, null, List.of(u))));
        }
        return hasil;
    }

    private List<Calon> sesudah(List<Versi> versi) {
        List<Calon> hasil = new ArrayList<>();
        LocalDate t = LocalDate.now(jam);
        String sebelum = versi.getLast().kewajibanSebelum();
        List<Map<String, Object>> dipenuhi = db.sql("""
                select j.id, j.unit_id, j.periode, w.jenis_unit_id, tanggal_lengkap_kegiatan(j.kegiatan_id, ?) as lengkap
                from jatuh_tempo j join kewajiban w on w.id = j.kewajiban_id
                where j.kode = ? and status_jatuh_tempo(j.id, ?) in ('terpenuhi', 'terlambat') order by j.tanggal""")
            .params(t, sebelum, t).query().listOfRows();
        for (Map<String, Object> e : dipenuhi) {
            calonSesudah(versi, ((java.sql.Date) e.get("lengkap")).toLocalDate(), (UUID) e.get("unit_id"), (UUID) e.get("jenis_unit_id"),
                (String) e.get("periode"), (UUID) e.get("id"), true).ifPresent(hasil::add);
        }
        return hasil;
    }

    /** The due date that follows from a date of the obligation before it; {@code lapor}: tell when holidays are missing. */
    private Optional<Calon> calonSesudah(List<Versi> versi, LocalDate dari, UUID unitSebelum, UUID jenisSebelum, String periode,
                                         UUID sebelumId, boolean lapor) {
        Optional<Versi> berlaku = versiPada(versi, dari).filter(x -> x.jadwal().equals("sesudah"));
        if (berlaku.isEmpty()) {
            return Optional.empty();
        }
        Versi acuan = berlaku.get();
        Optional<LocalDate> d = !Boolean.TRUE.equals(acuan.hariKerja()) ? Optional.of(dari.plusDays(acuan.geserHari()))
            : lapor ? tambahHariKerja(dari, acuan.geserHari()) : Optional.ofNullable(hariKerja.tambah(dari, acuan.geserHari()).tanggal());
        return d.flatMap(x -> versiPada(versi, x)).filter(x -> x.jadwal().equals("sesudah")).map(v ->
            new Calon(v, periode, d.get(), sebelumId, v.jenisUnitId() != null && v.jenisUnitId().equals(jenisSebelum)
                ? List.of(unitSebelum) : unit(v, d.get())));
    }

    private static Optional<Versi> versiPada(List<Versi> versi, LocalDate d) {
        return versi.stream().filter(v -> v.berlaku(d)).reduce((a, b) -> b);
    }

    /** The units an obligation applies to on a date (OBL-02). */
    private List<UUID> unit(Versi v, LocalDate d) {
        if (v.unitId() != null) {
            return db.sql("select id from unit where id = ? and berlaku @> ?::date").params(v.unitId(), d).query(UUID.class).list();
        }
        return db.sql("select id from unit where jenis_unit_id = ? and berlaku @> ?::date order by id").params(v.jenisUnitId(), d)
            .query(UUID.class).list();
    }

    /** N working days after a date (OBL-12); empty when a year's holidays are not entered (TK-16). */
    private Optional<LocalDate> tambahHariKerja(LocalDate dari, int n) {
        HariKerja.Hasil h = hariKerja.tambah(dari, n);
        if (h.tahunTanpaLibur() != null) {
            masalah("libur:" + h.tahunTanpaLibur(), "Hari libur tahun %d belum ditetapkan; tenggat dalam hari kerja tidak dapat dihitung."
                .formatted(h.tahunTanpaLibur()), admin());
            return Optional.empty();
        }
        return Optional.of(h.tanggal());
    }

    // --- Occurrences and their planned activities (A3, OBL-23)

    private void terapkan(Calon c, UUID unit, LocalDate t) {
        Optional<Map<String, Object>> ada = db.sql("""
                select id, tanggal, kewajiban_id, kegiatan_id, asal, ditutup_tanggal from jatuh_tempo
                where kode = ? and unit_id = ? and periode = ?""").params(c.v().kode(), unit, c.periode()).query().listOfRows().stream().findFirst();
        if (ada.isPresent()) {
            Map<String, Object> j = ada.get();
            UUID id = (UUID) j.get("id");
            LocalDate lama = ((java.sql.Date) j.get("tanggal")).toLocalDate();
            UUID kegiatanId = (UUID) j.get("kegiatan_id");
            if (j.get("asal").equals("jadwal") && j.get("ditutup_tanggal") == null && lama.isAfter(t) && !dimulai(kegiatanId)
                    && (!lama.equals(c.tanggal()) || !c.v().id().equals(j.get("kewajiban_id")))) {
                db.sql("update jatuh_tempo set " + Pelaku.UBAH + ", tanggal = ?, kewajiban_id = ? where id = ?").params(c.tanggal(), c.v().id(), id).update();
                if (kegiatanId != null) {
                    kegiatan.jadwalUlangSistem(kegiatanId, c.tanggal());
                }
                jejak.catat("hitung_ulang_jatuh_tempo", "sistem", "jatuh_tempo", id,
                    "Jatuh tempo %s %s berpindah dari %s ke %s".formatted(c.v().kode(), c.periode(), lama, c.tanggal()));
            }
            if (kegiatanId == null && j.get("ditutup_tanggal") == null && j.get("asal").equals("jadwal")
                    && !c.tanggal().isBefore(t) && !c.tanggal().minusDays(c.v().hariSebelum()).isAfter(t)) {
                daftarkan(id, c, unit, t);
            }
            return;
        }
        if (c.tanggal().minusDays(c.v().hariSebelum()).isAfter(t)) {
            return;
        }
        List<UUID> pemilik = pemilik(c.v().id(), unit, t);
        if (pemilik.isEmpty()) {
            masalah("pemilik:%s:%s:%s".formatted(c.v().kode(), unit, c.periode()),
                "Kewajiban %s %s untuk %s tidak memiliki pemilik pada %s; jatuh tempo belum dibuat. Lengkapi pejabatnya."
                    .formatted(c.v().judul(), c.periode(), namaUnit(unit, t), tgl.hari(t)), admin());
            return;
        }
        UUID id = Uuid7.baru();
        db.sql("""
                insert into jatuh_tempo (id, kewajiban_id, kode, unit_id, periode, tanggal, sebelum_id, asal)
                values (?, ?, ?, ?, ?, ?, ?, 'jadwal')""")
            .params(id, c.v().id(), c.v().kode(), unit, c.periode(), c.tanggal(), c.sebelumId()).update();
        jejak.catat("buat_jatuh_tempo", "sistem", "jatuh_tempo", id,
            "Jatuh tempo %s %s untuk %s pada %s".formatted(c.v().kode(), c.periode(), namaUnit(unit, t), c.tanggal()));
        if (!c.tanggal().isBefore(t)) {
            daftarkan(id, c, unit, t);
        }
    }

    /** The planned activity of an occurrence, held by its unit, the owner in charge (OBL-23). */
    private void daftarkan(UUID jatuhTempo, Calon c, UUID unit, LocalDate t) {
        List<UUID> pemilik = pemilik(c.v().id(), unit, t);
        if (pemilik.isEmpty()) {
            masalah("pemilik:%s:%s:%s".formatted(c.v().kode(), unit, c.periode()),
                "Kewajiban %s %s untuk %s tidak memiliki pemilik pada %s; kegiatannya belum didaftarkan."
                    .formatted(c.v().judul(), c.periode(), namaUnit(unit, t), tgl.hari(t)), admin());
            return;
        }
        UUID kegiatanId = kegiatan.daftarkanSistem(new LayananKegiatan.Daftar(unit, c.v().jenisKegiatan(),
            c.v().judul() + " " + c.periode(), c.tanggal(), c.tanggal(), c.v().tempat(), c.v().moda(),
            "Memenuhi kewajiban %s (%s), jatuh tempo %s.".formatted(c.v().judul(), c.v().sumber(), tgl.hari(c.tanggal())),
            pemilik.getFirst(), pemilik.subList(1, pemilik.size()), List.of(), null, "dicatat", false));
        db.sql("update jatuh_tempo set " + Pelaku.UBAH + ", kegiatan_id = ? where id = ?").params(kegiatanId, jatuhTempo).update();
    }

    private boolean dimulai(UUID kegiatanId) {
        return kegiatanId != null && db.sql("""
                select exists (select 1 from bukti where kegiatan_id = ?) or exists (select 1 from naskah_kegiatan where kegiatan_id = ?)""")
            .params(kegiatanId, kegiatanId).query(Boolean.class).single();
    }

    /** Owners on a date, heads of units first (design section 4). */
    private List<UUID> pemilik(UUID kewajiban, UUID unit, LocalDate t) {
        return db.sql("""
                select p.orang_id from pemilik_kewajiban(?, ?, ?) p join orang o on o.id = p.orang_id
                order by p.kepala desc, o.nama""").params(kewajiban, unit, t).query(UUID.class).list();
    }

    // --- The academic calendar in time (TK-15)

    private void periksaKalender(List<Versi> semua, LocalDate t) {
        List<Versi> akademik = semua.stream().filter(v -> v.jadwal().equals("akademik") && v.berlaku(t)).toList();
        if (akademik.isEmpty()) {
            return;
        }
        Set<UUID> penerima = new LinkedHashSet<>(admin());
        penerima.addAll(db.sql("""
                select f.orang_id from unit u join jenis_unit j on j.id = u.jenis_unit_id
                cross join lateral pembawa_fungsi('kalender_akademik', u.id, ?) f
                where j.kode = 'institusi' and u.berlaku @> ?::date""").params(t, t).query(UUID.class).list());
        Optional<String> akhir = db.sql("select max(tahun_akademik) from kalender_akademik").query(String.class).optional();
        if (akhir.isEmpty() || akhir.get() == null) {
            masalah("kalender:belum-ada", "Belum ada kalender akademik; jatuh tempo menurut kalender akademik tidak dapat dihitung.",
                List.copyOf(penerima));
            return;
        }
        String tahun = akhir.get();
        LocalDate selesai = db.sql("select tanggal_akademik(?, 'genap', 'akhir_semester')").param(tahun).query(LocalDate.class).single();
        int muka = akademik.stream().mapToInt(Versi::hariSebelum).max().orElseThrow();
        if (!t.isBefore(selesai.minusDays(muka))) {
            int y = Integer.parseInt(tahun.substring(5));
            String berikut = y + "/" + (y + 1);
            masalah("kalender:" + berikut, ("Kalender akademik %s belum ditandatangani; jatuh tempo semester-semesternya belum "
                + "dapat dihitung.").formatted(berikut), List.copyOf(penerima));
        }
    }

    // --- Reminders and escalation (OBL-30, OBL-31)

    private void ingatkan(LocalDate t) {
        List<Map<String, Object>> terbuka = db.sql("""
                select j.id, j.kewajiban_id, j.unit_id, j.periode, j.tanggal, w.judul, w.hari_ingat, status_jatuh_tempo(j.id, ?) as status
                from jatuh_tempo j join kewajiban w on w.id = j.kewajiban_id
                where j.asal = 'jadwal' and j.ditutup_tanggal is null
                  and status_jatuh_tempo(j.id, ?) in ('menunggu', 'berjalan', 'terlewat')""").params(t, t).query().listOfRows();
        for (Map<String, Object> j : terbuka) {
            UUID id = (UUID) j.get("id");
            UUID unit = (UUID) j.get("unit_id");
            LocalDate tanggal = ((java.sql.Date) j.get("tanggal")).toLocalDate();
            String uraian = "%s %s (%s)".formatted(j.get("judul"), j.get("periode"), namaUnit(unit, tanggal));
            String jenis;
            String teks;
            if (j.get("status").equals("terlewat")) {
                jenis = "terlewat";
                teks = "Kewajiban %s terlewat: jatuh tempo %s tanpa kegiatan yang lengkap.".formatted(uraian, tgl.hari(tanggal));
            } else if (t.equals(tanggal)) {
                jenis = "hari_ini";
                teks = "Kewajiban %s jatuh tempo hari ini.".formatted(uraian);
            } else if (!t.isBefore(tanggal.minusDays((Integer) j.get("hari_ingat")))) {
                jenis = "ingat";
                teks = "Kewajiban %s jatuh tempo %s.".formatted(uraian, tgl.hari(tanggal));
            } else {
                continue;
            }
            if (db.sql("select exists (select 1 from pemberitahuan_jatuh_tempo where jatuh_tempo_id = ? and jenis = ?)")
                    .params(id, jenis).query(Boolean.class).single()) {
                continue;
            }
            Set<UUID> penerima = new LinkedHashSet<>(pemilik((UUID) j.get("kewajiban_id"), unit, t));
            if (penerima.isEmpty()) {
                masalah("pemilik:" + id, "Kewajiban %s tidak memiliki pemilik pada %s; pengingatnya tidak terkirim."
                    .formatted(uraian, tgl.hari(t)), admin());
                continue;
            }
            if (jenis.equals("terlewat")) {
                List<UUID> kepala = db.sql("select orang_id from pelaksana_jabatan(kepala_unit_pada(?, ?), ?)")
                    .params(unit, t, t).query(UUID.class).list();
                if (kepala.isEmpty()) {
                    masalah("kepala:" + unit + ":" + id, "Unit %s tidak memiliki kepala yang tercatat; pemberitahuan kewajiban %s "
                        .formatted(namaUnit(unit, t), uraian) + "yang terlewat tidak sampai kepadanya.", admin());
                }
                penerima.addAll(kepala);
                List<UUID> mutu = db.sql("select orang_id from pembawa_fungsi('penjaminan_mutu', ?, ?)").params(unit, t)
                    .query(UUID.class).list();
                if (mutu.isEmpty()) {
                    masalah("mutu:" + unit + ":" + id, "Tidak ada pembawa fungsi penjaminan mutu untuk %s; pemberitahuan kewajiban %s "
                        .formatted(namaUnit(unit, t), uraian) + "yang terlewat tidak sampai kepadanya.", admin());
                }
                penerima.addAll(mutu);
            }
            for (UUID o : penerima) {
                pemberitahuan.kirimRujukan(o, teks, "kewajiban:" + id);
            }
            db.sql("insert into pemberitahuan_jatuh_tempo (jatuh_tempo_id, jenis, dikirim_tanggal) values (?, ?, ?)")
                .params(id, jenis, t).update();
            jejak.catat("pemberitahuan_jatuh_tempo", "sistem", "jatuh_tempo", id,
                "Pemberitahuan %s kepada %d orang".formatted(jenis, penerima.size()));
        }
    }

    // --- Helpers

    /** Logs a problem and tells it once (the key names it). */
    private void masalah(String kunci, String pesan, List<UUID> penerima) {
        int baru = db.sql("insert into masalah_kewajiban (kunci, dikirim_tanggal) values (?, ?) on conflict (kunci) do nothing")
            .params(kunci, LocalDate.now(jam)).update();
        if (baru == 0) {
            return;
        }
        LOG.error(pesan);
        for (UUID o : penerima) {
            pemberitahuan.kirimRujukan(o, pesan, null);
        }
    }

    private List<UUID> admin() {
        return db.sql("select orang_id from peran_orang where peran = 'admin_organisasi' and dicabut_pada is null order by orang_id")
            .query(UUID.class).list();
    }

    private String namaUnit(UUID unit, LocalDate t) {
        return db.sql("select nama from unit_nama where unit_id = ? order by (berlaku @> ?::date) desc, lower(berlaku) desc limit 1")
            .params(unit, t).query(String.class).single();
    }
}
