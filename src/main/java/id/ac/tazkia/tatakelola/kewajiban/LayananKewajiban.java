package id.ac.tazkia.tatakelola.kewajiban;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Obligations and their occurrences (OBL-01 to OBL-51; design sections 1 to 7). The list is kept
 * by the administrator of organization data and whoever carries quality assurance for the
 * institution (R4). A refusal is a {@link PerubahanDitolak} with its rule; every field is
 * required where its schedule kind needs it, with no default (R2).
 */
@Service
public class LayananKewajiban {

    /**
     * An obligation's terms. Owner: {@code pemilik} jabatan (with {@code jabatanId}), fungsi (with
     * {@code fungsi}), or kepala_unit. Scope: {@code unitId} or {@code jenisUnitId}. Schedule by
     * {@code jadwal}: kalender (periode, bulanKe unless monthly, hariKe), akademik (acuan, geserHari),
     * interval (bulanInterval, tanggalPertama), sesudah (kewajibanSebelum, geserHari, hariKerja).
     */
    public record Isian(String kode, String judul, String sumber, String jenisKegiatan, String pemilik, UUID jabatanId,
                        String fungsi, UUID unitId, UUID jenisUnitId, Integer hariSebelum, Integer hariIngat,
                        String tempat, String moda, String jadwal, String periode, Integer bulanKe, Integer hariKe,
                        String acuan, Integer geserHari, Integer bulanInterval, LocalDate tanggalPertama,
                        String kewajibanSebelum, Boolean hariKerja, LocalDate dijadwalkanSejak) {
    }

    public record Libur(LocalDate tanggal, String keterangan) {
    }

    /** One semester of an academic calendar. */
    public record Semester(String semester, LocalDate mulaiSemester, LocalDate mulaiKuliah, LocalDate uts, LocalDate uas,
                           LocalDate akhirSemester) {
    }

    private final JdbcClient db;
    private final HakAkses hak;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final KueriKegiatan kueriKegiatan;
    private final KueriKewajiban kueri;

    LayananKewajiban(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, KueriKegiatan kueriKegiatan,
                     KueriKewajiban kueri, HakAkses hak) {
        this.hak = hak;
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.kueriKegiatan = kueriKegiatan;
        this.kueri = kueri;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Obligations (OBL-01 to OBL-04)

    /** A new obligation in force from {@code mulai}. */
    public UUID tambah(Isian i, LocalDate mulai) {
        return jalankan(() -> {
            String kapasitas = wajibPengelola();
            wajib(mulai, "kewajiban_mulai_wajib", "Tanggal mulai berlaku kewajiban wajib diisi.");
            if (db.sql("select exists (select 1 from kewajiban where kode = ?)").param(i.kode()).query(Boolean.class).single()) {
                throw new PerubahanDitolak("kewajiban_kode_ada", "Kode kewajiban " + i.kode() + " sudah digunakan.");
            }
            periksa(i);
            UUID id = sisip(i, mulai, null);
            jejak.catat("tambah_kewajiban", kapasitas, "kewajiban", id, "Menambah kewajiban " + i.kode() + " " + i.judul());
            return id;
        });
    }

    /**
     * New terms from {@code mulai} (OBL-03): the version in force closes on that date and the new one
     * opens with the same code. Occurrences not yet started are recomputed by the daily job.
     */
    public UUID ubah(String kode, LocalDate mulai, Isian i) {
        return jalankan(() -> {
            String kapasitas = wajibPengelola();
            wajib(mulai, "kewajiban_mulai_wajib", "Tanggal mulai berlaku perubahan wajib diisi.");
            if (!kode.equals(i.kode())) {
                throw new PerubahanDitolak("kewajiban_kode_tetap", "Kode kewajiban tidak berubah antarversi.");
            }
            Map<String, Object> v = db.sql("""
                    select id, lower(berlaku) as mulai, upper(berlaku) as sampai from kewajiban
                    where kode = ? and berlaku @> ?::date""").params(kode, mulai).query().listOfRows().stream().findFirst()
                .orElseThrow(() -> new PerubahanDitolak("kewajiban_tidak_berlaku",
                    "Kewajiban " + kode + " tidak berlaku pada " + mulai + "."));
            if (!((java.sql.Date) v.get("mulai")).toLocalDate().isBefore(mulai)) {
                throw new PerubahanDitolak("kewajiban_ubah_sesudah_mulai",
                    "Pilih tanggal sesudah versi yang berlaku sekarang dimulai.");
            }
            periksa(i);
            db.sql("update kewajiban set " + Pelaku.UBAH + ", berlaku = daterange(lower(berlaku), ?::date) where id = ?")
                .params(mulai, v.get("id")).update();
            java.sql.Date sampai = (java.sql.Date) v.get("sampai");
            UUID id = sisip(i, mulai, sampai == null ? null : sampai.toLocalDate());
            jejak.catat("ubah_kewajiban", kapasitas, "kewajiban", id, "Mengubah kewajiban " + kode + " mulai " + mulai);
            return id;
        });
    }

    /**
     * Closes an obligation from {@code tanggal} (OBL-22): no occurrence is due from then on;
     * occurrences due later that have not started are closed with the same reason.
     */
    public void tutup(String kode, LocalDate tanggal, String alasan) {
        jalankan(() -> {
            String kapasitas = wajibPengelola();
            wajib(tanggal, "kewajiban_tutup_tanggal", "Tanggal penutupan wajib diisi.");
            wajib(alasan, "kewajiban_tutup_beralasan", "Alasan penutupan wajib diisi.");
            UUID id = db.sql("select id from kewajiban where kode = ? and berlaku @> ?::date").params(kode, tanggal)
                .query(UUID.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("kewajiban_tidak_berlaku",
                    "Kewajiban " + kode + " tidak berlaku pada " + tanggal + "."));
            if (db.sql("select exists (select 1 from kewajiban where kode = ? and lower(berlaku) > ?::date)").params(kode, tanggal)
                    .query(Boolean.class).single()) {
                throw new PerubahanDitolak("kewajiban_versi_sesudah",
                    "Kewajiban " + kode + " sudah memiliki versi sesudah " + tanggal + ". Pilih tanggal dalam masa versi terakhir.");
            }
            db.sql("update kewajiban set " + Pelaku.UBAH + ", berlaku = daterange(lower(berlaku), ?::date), alasan_tutup = ? where id = ?")
                .params(tanggal, alasan.strip(), id).update();
            for (UUID jt : db.sql("""
                    select j.id from jatuh_tempo j where j.kode = ? and j.tanggal >= ? and j.ditutup_tanggal is null
                      and not exists (select 1 from bukti b where b.kegiatan_id = j.kegiatan_id)""")
                    .params(kode, tanggal).query(UUID.class).list()) {
                tutupBaris(jt, "Kewajiban ditutup: " + alasan.strip());
            }
            jejak.catat("tutup_kewajiban", kapasitas, "kewajiban", id, "Menutup kewajiban " + kode + " mulai " + tanggal);
            return null;
        });
    }

    // --- Holidays and the academic calendar (OBL-11, OBL-12)

    /** The holidays of a year, entered whole; entering a year again replaces its list. */
    public void tetapkanLibur(int tahun, String dasar, List<Libur> libur) {
        jalankan(() -> {
            wajibAdmin();
            wajib(dasar, "libur_dasar_wajib", "Dasar penetapan hari libur wajib diisi.");
            for (Libur l : libur) {
                if (l.tanggal() == null || l.tanggal().getYear() != tahun) {
                    throw new PerubahanDitolak("libur_tahun_lain", "Hari libur " + l.tanggal() + " bukan tahun " + tahun + ".");
                }
                wajib(l.keterangan(), "hari_libur_keterangan_isi", "Keterangan hari libur wajib diisi.");
            }
            db.sql("delete from hari_libur where tahun = ?").param(tahun).update();
            db.sql("""
                    insert into tahun_libur (tahun, dasar) values (?, ?)
                    on conflict (tahun) do update set dasar = excluded.dasar, """ + Pelaku.UBAH).params(tahun, dasar.strip()).update();
            for (Libur l : libur) {
                db.sql("insert into hari_libur (tanggal, keterangan) values (?, ?)").params(l.tanggal(), l.keterangan().strip())
                    .update();
            }
            jejak.catat("tetapkan_libur", "admin_organisasi", "tahun_libur", null,
                "Menetapkan %d hari libur tahun %d".formatted(libur.size(), tahun));
            return null;
        });
    }

    /**
     * An academic calendar signed before the application, from the archive (OBL-51): its dates, the
     * activity that holds its scan, and the date it was signed.
     */
    public UUID catatKalenderArsip(String tahunAkademik, List<Semester> semester, UUID kegiatanId, LocalDate ditandatangani) {
        return jalankan(() -> {
            wajibAdmin();
            KalenderAkademik.periksaTanggal(tahunAkademik, semester);
            wajib(ditandatangani, "kalender_tanggal_tanda_tangan", "Tanggal kalender ditandatangani wajib diisi.");
            UUID id = KalenderAkademik.simpan(db, tahunAkademik, semester, kegiatanId, null, ditandatangani);
            jejak.catat("kalender_arsip", "admin_organisasi", "kalender_akademik", id,
                "Mencatat kalender akademik " + tahunAkademik + " dari arsip");
            return id;
        });
    }

    // --- Occurrences (OBL-21, OBL-22, OBL-51)

    /** Closes an occurrence that no longer applies, with its reason (OBL-22). */
    public void tutupJatuhTempo(UUID id, String alasan) {
        jalankan(() -> {
            String kapasitas = wajibPengelola();
            wajib(alasan, "jatuh_tempo_tutup_beralasan", "Alasan penutupan wajib diisi.");
            KueriKewajiban.JatuhTempo j = kueri.jatuhTempo(id);
            if (j.ditutupTanggal() != null) {
                throw new PerubahanDitolak("jatuh_tempo_sudah_ditutup", "Jatuh tempo ini sudah ditutup.");
            }
            tutupBaris(id, alasan.strip());
            jejak.catat("tutup_jatuh_tempo", kapasitas, "jatuh_tempo", id, "Menutup " + j.judul() + " " + j.periode());
            return null;
        });
    }

    /**
     * Links an existing activity to an occurrence (OBL-21), by a recorder of the activity: its type
     * and unit are the occurrence's; an occurrence already fulfilled by a live activity is refused.
     */
    public void tautkan(UUID jatuhTempo, UUID kegiatan) {
        jalankan(() -> {
            KueriKewajiban.JatuhTempo j = kueri.jatuhTempo(jatuhTempo);
            if (!kueriKegiatan.bolehCatatKegiatan(kegiatan, Pelaku.wajib(), hariIni())) {
                throw new PerubahanDitolak("bukan_perekam_unit", "Tidak berhak mencatat kegiatan itu.");
            }
            cocok(j, kegiatan);
            if (j.kegiatanId() != null && !j.kegiatanId().equals(kegiatan) && db.sql(
                    "select dibatalkan_pada is null from kegiatan where id = ?").param(j.kegiatanId()).query(Boolean.class).single()) {
                throw new PerubahanDitolak("jatuh_tempo_sudah_bertaut",
                    "Jatuh tempo ini sudah ditautkan dengan kegiatan lain. Batalkan kegiatan itu lebih dahulu.");
            }
            db.sql("update jatuh_tempo set " + Pelaku.UBAH + ", kegiatan_id = ? where id = ?").params(kegiatan, jatuhTempo).update();
            jejak.catat("tautkan_jatuh_tempo", "perekam", "jatuh_tempo", jatuhTempo, "Menautkan kegiatan " + kegiatan);
            return null;
        });
    }

    /**
     * A past occurrence from the archive (OBL-51), fulfilled by its archived activity: the obligation
     * must be in force on its due date.
     */
    public UUID catatArsip(String kode, UUID unitId, String periode, LocalDate tanggal, UUID kegiatan) {
        return jalankan(() -> {
            wajibAdmin();
            wajib(periode, "jatuh_tempo_periode_wajib", "Periode jatuh tempo wajib diisi.");
            wajib(tanggal, "jatuh_tempo_tanggal_wajib", "Tanggal jatuh tempo wajib diisi.");
            UUID versi = db.sql("select id from kewajiban where kode = ? and berlaku @> ?::date").params(kode, tanggal)
                .query(UUID.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("kewajiban_tidak_berlaku",
                    "Kewajiban " + kode + " tidak berlaku pada " + tanggal + "."));
            String jenis = db.sql("select jenis_kegiatan from kewajiban where id = ?").param(versi).query(String.class).single();
            Map<String, Object> k = db.sql("select jenis, unit_id from kegiatan where id = ?").param(kegiatan).query()
                .listOfRows().stream().findFirst().orElseThrow(() -> new PerubahanDitolak("kegiatan_tidak_ada", "Kegiatan " + kegiatan + " tidak ada."));
            if (!jenis.equals(k.get("jenis")) || !unitId.equals(k.get("unit_id"))) {
                throw new PerubahanDitolak("jatuh_tempo_kegiatan_tidak_cocok",
                    "Kegiatan harus berjenis " + jenis + " dan diselenggarakan unit jatuh tempo itu.");
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into jatuh_tempo (id, kewajiban_id, kode, unit_id, periode, tanggal, kegiatan_id, asal)
                    values (?, ?, ?, ?, ?, ?, ?, 'arsip')""").params(id, versi, kode, unitId, periode.strip(), tanggal, kegiatan)
                .update();
            jejak.catat("jatuh_tempo_arsip", "admin_organisasi", "jatuh_tempo", id,
                "Mencatat jatuh tempo arsip " + kode + " " + periode);
            return id;
        });
    }

    // --- Import (OBL-50)

    /** The starting list from the installation's file: holidays, then obligations in order. */
    public int impor(byte[] yaml) {
        JsonNode akar = YAMLMapper.builder().build().readTree(yaml);
        int n = 0;
        for (JsonNode y : akar.path("tahun_libur")) {
            List<Libur> libur = new ArrayList<>();
            for (JsonNode h : medan(y, "hari")) {
                libur.add(new Libur(LocalDate.parse(teks(h, "tanggal")), teks(h, "keterangan")));
            }
            tetapkanLibur(medan(y, "tahun").asInt(), teks(y, "dasar"), libur);
            n++;
        }
        for (JsonNode w : akar.path("kewajiban")) {
            LocalDate mulai = LocalDate.parse(teks(w, "mulai"));
            JsonNode pemilik = medan(w, "pemilik");
            JsonNode cakupan = medan(w, "cakupan");
            JsonNode jadwal = medan(w, "jadwal");
            String jenisPemilik = teks(pemilik, "jenis");
            UUID jabatan = jenisPemilik.equals("jabatan") ? jabatan(teks(pemilik, "jabatan"), mulai) : null;
            UUID unit = cakupan.has("unit") ? unit(teks(cakupan, "unit"), mulai) : null;
            UUID jenisUnit = cakupan.has("jenis_unit") ? jenisUnit(teks(cakupan, "jenis_unit")) : null;
            tambah(new Isian(teks(w, "kode"), teks(w, "judul"), teks(w, "sumber"), teks(w, "jenis_kegiatan"), jenisPemilik,
                jabatan, jenisPemilik.equals("fungsi") ? teks(pemilik, "fungsi") : null, unit, jenisUnit,
                angka(w, "hari_sebelum"), angka(w, "hari_ingat"), teks(w, "tempat"), teks(w, "moda"), teks(jadwal, "jenis"),
                boleh(jadwal, "periode"), angka(jadwal, "bulan"), angka(jadwal, "hari"), boleh(jadwal, "acuan"),
                angka(jadwal, "geser_hari"), angka(jadwal, "bulan_interval"),
                jadwal.has("tanggal_pertama") ? LocalDate.parse(teks(jadwal, "tanggal_pertama")) : null,
                boleh(jadwal, "sesudah"), jadwal.has("hari_kerja") ? jadwal.get("hari_kerja").asBoolean() : null,
                LocalDate.parse(teks(w, "dijadwalkan_sejak"))), mulai);
            n++;
        }
        return n;
    }

    // --- Helpers

    private UUID sisip(Isian i, LocalDate mulai, LocalDate sampai) {
        UUID id = Uuid7.baru();
        db.sql("""
                insert into kewajiban (id, kode, judul, sumber, jenis_kegiatan, pemilik, jabatan_id, fungsi, unit_id, jenis_unit_id,
                    hari_sebelum, hari_ingat, tempat, moda, jadwal, periode, bulan_ke, hari_ke, acuan, geser_hari, bulan_interval,
                    tanggal_pertama, kewajiban_sebelum, hari_kerja, dijadwalkan_sejak, berlaku)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, daterange(?::date, ?::date))""")
            .params(id, i.kode(), i.judul().strip(), i.sumber().strip(), i.jenisKegiatan(), i.pemilik(), i.jabatanId(),
                i.fungsi(), i.unitId(), i.jenisUnitId(), i.hariSebelum(), i.hariIngat(), i.tempat().strip(), i.moda(), i.jadwal(),
                i.periode(), i.bulanKe(), i.hariKe(), i.acuan(), i.geserHari(), i.bulanInterval(), i.tanggalPertama(),
                i.kewajibanSebelum(), i.hariKerja(), i.dijadwalkanSejak(), mulai, sampai)
            .update();
        return id;
    }

    private void periksa(Isian i) {
        wajib(i.kode(), "kewajiban_kode_wajib", "Kode kewajiban wajib diisi.");
        wajib(i.judul(), "kewajiban_judul_isi", "Judul kewajiban wajib diisi.");
        wajib(i.sumber(), "kewajiban_sumber_isi", "Sumber kewajiban (dokumen dan butirnya) wajib diisi.");
        wajib(i.tempat(), "kewajiban_tempat_isi", "Tempat kegiatan yang didaftarkan wajib diisi.");
        wajib(i.hariSebelum(), "kewajiban_hari_sebelum_wajib",
            "Berapa hari sebelum jatuh tempo kegiatannya didaftarkan wajib diisi.");
        wajib(i.hariIngat(), "kewajiban_hari_ingat_wajib", "Berapa hari sebelum jatuh tempo pemilik diingatkan wajib diisi.");
        wajib(i.dijadwalkanSejak(), "kewajiban_dijadwalkan_sejak_wajib", "Tanggal mulai dijadwalkan wajib diisi.");
        wajib(i.jadwal(), "kewajiban_jadwal_sah", "Jenis jadwal wajib dipilih.");
        if (!db.sql("select exists (select 1 from jenis_kegiatan where kode = ?)").param(i.jenisKegiatan())
                .query(Boolean.class).single()) {
            throw new PerubahanDitolak("kewajiban_jenis_kegiatan_tidak_ada",
                "Jenis kegiatan " + i.jenisKegiatan() + " tidak ada.");
        }
        int pemilik = (i.jabatanId() == null ? 0 : 1) + (i.fungsi() == null ? 0 : 1);
        if ("kepala_unit".equals(i.pemilik()) ? pemilik != 0 : pemilik != 1) {
            throw new PerubahanDitolak("kewajiban_pemilik_satu",
                "Pemilik kewajiban satu saja: jabatan, fungsi, atau kepala unit.");
        }
        if (i.jadwal().equals("sesudah")) {
            if (!db.sql("select exists (select 1 from kewajiban where kode = ?)").param(i.kewajibanSebelum())
                    .query(Boolean.class).single()) {
                throw new PerubahanDitolak("kewajiban_sebelum_tidak_ada",
                    "Kewajiban sebelumnya " + i.kewajibanSebelum() + " tidak ada.");
            }
            Set<String> dilalui = new HashSet<>();
            String x = i.kewajibanSebelum();
            while (x != null) {
                if (x.equals(i.kode()) || !dilalui.add(x)) {
                    throw new PerubahanDitolak("kewajiban_berputar",
                        "Kewajiban " + i.kode() + " tidak dapat menunggu kewajiban yang menunggunya.");
                }
                x = db.sql("select kewajiban_sebelum from kewajiban where kode = ? order by lower(berlaku) desc limit 1")
                    .param(x).query(String.class).optional().orElse(null);
            }
        }
    }

    private void cocok(KueriKewajiban.JatuhTempo j, UUID kegiatan) {
        Map<String, Object> k = db.sql("select jenis, unit_id from kegiatan where id = ?").param(kegiatan).query()
            .listOfRows().stream().findFirst().orElseThrow(() -> new PerubahanDitolak("kegiatan_tidak_ada", "Kegiatan " + kegiatan + " tidak ada."));
        if (!j.jenisKegiatan().equals(k.get("jenis")) || !j.unitId().equals(k.get("unit_id"))) {
            throw new PerubahanDitolak("jatuh_tempo_kegiatan_tidak_cocok",
                "Kegiatan harus berjenis " + kueriKegiatan.jenisKegiatan(j.jenisKegiatan()).orElseThrow().nama() + " dan diselenggarakan " + j.unit() + ".");
        }
    }

    private void tutupBaris(UUID id, String alasan) {
        db.sql("update jatuh_tempo set " + Pelaku.UBAH + ", ditutup_tanggal = ?, alasan_tutup = ? where id = ?").params(hariIni(), alasan, id).update();
    }

    /** The administrator, or whoever carries quality assurance for the institution today (R4). */
    private String wajibPengelola() {
        return hak.kapasitas(Pelaku.wajib(), Izin.KELOLA_KEWAJIBAN).map(Peran::kode)
            .orElseThrow(() -> new PerubahanDitolak("bukan_pengelola_kewajiban",
                "Kewajiban dikelola administrator data organisasi atau pembawa fungsi penjaminan mutu."));
    }

    private void wajibAdmin() {
        if (!hak.boleh(Pelaku.wajib(), Izin.KELOLA_HARI_LIBUR)) {
            throw new PerubahanDitolak("bukan_admin_organisasi", "Hanya administrator data organisasi yang mencatat ini.");
        }
    }

    private UUID jabatan(String kode, LocalDate t) {
        return db.sql("select jabatan_id from jabatan_nama where kode = ? and berlaku @> ?::date").params(kode, t)
            .query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("impor_jabatan_tidak_ada", "Jabatan " + kode + " tidak ada pada " + t + "."));
    }

    private UUID unit(String kode, LocalDate t) {
        return db.sql("select unit_id from unit_nama where kode = ? and berlaku @> ?::date").params(kode, t)
            .query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("impor_unit_tidak_ada", "Unit " + kode + " tidak ada pada " + t + "."));
    }

    private UUID jenisUnit(String kode) {
        return db.sql("select id from jenis_unit where kode = ?").param(kode).query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("impor_jenis_unit_tidak_ada", "Jenis unit " + kode + " tidak ada."));
    }

    private static JsonNode medan(JsonNode n, String nama) {
        if (!n.hasNonNull(nama)) {
            throw new PerubahanDitolak("impor_medan_wajib", "Kolom " + nama + " wajib ada: " + n);
        }
        return n.get(nama);
    }

    private static String teks(JsonNode n, String nama) {
        return medan(n, nama).asString();
    }

    private static String boleh(JsonNode n, String nama) {
        return n.hasNonNull(nama) ? n.get(nama).asString() : null;
    }

    private static Integer angka(JsonNode n, String nama) {
        return n.hasNonNull(nama) ? n.get(nama).asInt() : null;
    }

    private static void wajib(Object v, String aturan, String pesan) {
        if (v == null || (v instanceof String s && s.isBlank())) {
            throw new PerubahanDitolak(aturan, pesan);
        }
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
