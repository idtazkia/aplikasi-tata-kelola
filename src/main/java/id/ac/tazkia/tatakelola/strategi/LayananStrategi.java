package id.ac.tazkia.tatakelola.strategi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Plans, links, indicators, targets, realization, suspected findings, and adoption (STR-01 to
 * STR-61; design sections 1 to 8). A draft version is edited freely by its plan's maintainers; a
 * version in force changes only by re-confirming a stale link. A refusal is a {@link PerubahanDitolak}
 * with its rule; there are no defaults.
 */
@Service
public class LayananStrategi {

    /** A plan: {@code mulai} and {@code sampai} are the first and last year (none for a VMTS). */
    public record IsianRencana(String jenis, UUID unitId, String kode, String judul, Integer mulai, Integer sampai, Boolean arsip) {
    }

    /** A statement: a plan line needs its person in charge and dates; a RIP phase its dates. */
    public record IsianPernyataan(String jenis, String kode, String teks, Integer urutan, UUID jabatanId, LocalDate mulai,
                                  LocalDate selesai) {
    }

    /** An indicator (STR-20). {@code parameter} is JSON for a computed one. */
    public record IsianIndikator(String kode, String nama, String definisi, String satuan, String skalaKode, String arah,
                                 String metode, String pengukur, String parameter, String sumberLuar, String rujukanLuar,
                                 String jenisPeriode, UUID jabatanId, String fungsi, String agregasi, String bobotIndikator,
                                 boolean arsip) {
    }

    /** A target: {@code nilai} for a number, {@code peringkat} (the scale's name) for a rank. */
    public record IsianTarget(String indikatorKode, UUID unitId, String periode, BigDecimal nilai, String peringkat) {
    }

    /** A reported realization (STR-21): evidence as references, or a file held outside. */
    public record IsianCapaian(String indikatorKode, UUID unitId, String periode, BigDecimal nilai, String peringkat,
                               List<String> bukti, String berkasNama, byte[] berkas, boolean baseline) {
    }

    private final JdbcClient db;
    private final HakAkses hak;
    private final TransactionTemplate transaksi;
    private final TransactionTemplate transaksiTerpisah;
    private final Clock jam;
    private final Jejak jejak;
    private final KueriStrategi kueri;
    private final KueriKegiatan kegiatan;
    private final Pemberitahuan pemberitahuan;
    private final PenyimpananBerkas berkas;
    private final ObjectMapper json;
    private final PengaturanStrategi pengaturan;

    LayananStrategi(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, KueriStrategi kueri,
                    KueriKegiatan kegiatan, Pemberitahuan pemberitahuan, PenyimpananBerkas berkas, ObjectMapper json,
                    PengaturanStrategi pengaturan, HakAkses hak) {
        this.hak = hak;
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.transaksiTerpisah = new TransactionTemplate(tm);
        this.transaksiTerpisah.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.jam = jam;
        this.jejak = jejak;
        this.kueri = kueri;
        this.kegiatan = kegiatan;
        this.pemberitahuan = pemberitahuan;
        this.berkas = berkas;
        this.json = json;
        this.pengaturan = pengaturan;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Plans and versions (STR-01 to STR-05, STR-14; A1)

    /** A new plan with its first version, a draft. */
    public UUID buatRencana(IsianRencana i) {
        return jalankan(() -> {
            wajib(i.jenis(), "rencana_jenis_wajib", "Jenis rencana wajib diisi.");
            wajib(i.unitId(), "rencana_unit_wajib", "Unit rencana wajib diisi.");
            wajib(i.kode(), "rencana_kode_wajib", "Kode rencana wajib diisi.");
            wajib(i.judul(), "rencana_judul_wajib", "Judul rencana wajib diisi.");
            wajib(i.arsip(), "rencana_arsip_wajib", "Nyatakan apakah rencana dicatat dari arsip.");
            boolean lembaga = i.unitId().equals(kueri.lembaga(hariIni()));
            UUID akun = Pelaku.wajib();
            boolean standar = i.jenis().equals("standar");
            if (standar && !lembaga) {
                throw new PerubahanDitolak("standar_lembaga", "Buku standar mutu adalah milik institusi.");
            }
            if (standar ? !kueri.pengelolaStandar(akun) : lembaga ? !kueri.pengelolaLembaga(akun) : !kueri.bolehSusunUnit(akun, i.unitId())) {
                throw bukanPengelola();
            }
            if (standar && (i.mulai() != null || i.sampai() != null)) {
                throw new PerubahanDitolak("standar_tanpa_periode", "Buku standar mutu tidak memiliki periode; versinya berlaku sejak ditetapkan.");
            }
            if (!i.jenis().equals("vmts") && !standar && (i.mulai() == null || i.sampai() == null || i.sampai() < i.mulai())) {
                throw new PerubahanDitolak("rencana_tahun_wajib", "Tahun awal dan akhir rencana wajib diisi, berurutan.");
            }
            if (i.jenis().equals("renop") && !i.mulai().equals(i.sampai())) {
                throw new PerubahanDitolak("rencana_renop_setahun", "Rencana operasional mencakup satu tahun.");
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into rencana (id, jenis, unit_id, kode, judul, periode)
                    values (?, ?, ?, ?, ?, case when ?::int is null then null else daterange(make_date(?, 1, 1), make_date(? + 1, 1, 1)) end)""")
                .params(id, i.jenis(), i.unitId(), i.kode().strip(), i.judul().strip(), i.mulai(), i.mulai(), i.sampai()).update();
            UUID versi = sisipVersi(id, 1, i.arsip());
            jejak.catat("buat_rencana", kapasitas(id), "rencana", id, "Membuat rencana " + i.kode() + " " + i.judul());
            return versi;
        });
    }

    /** A new draft copying the latest version (in force first): statements, links, cited indicators, targets. */
    public UUID revisi(UUID rencana) {
        return jalankan(() -> {
            wajibPengelola(rencana);
            UUID asal = db.sql("""
                    select id from versi_rencana where rencana_id = ? and status <> 'batal'
                    order by (berlaku @> ?::date) desc nulls last, nomor desc limit 1""").params(rencana, hariIni())
                .query(UUID.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("rencana_tanpa_versi", "Rencana belum memiliki versi untuk direvisi."));
            if (db.sql("select exists (select 1 from versi_rencana where rencana_id = ? and status in ('draf', 'diajukan'))")
                    .param(rencana).query(Boolean.class).single()) {
                throw new PerubahanDitolak("versi_draf_tunggal", "Rencana ini sudah memiliki draf.");
            }
            int nomor = db.sql("select max(nomor) + 1 from versi_rencana where rencana_id = ?").param(rencana).query(Integer.class).single();
            UUID baru = sisipVersi(rencana, nomor, false);
            Map<UUID, UUID> peta = new HashMap<>();
            for (KueriStrategi.Pernyataan p : kueri.pernyataan(asal)) {
                UUID id = Uuid7.baru();
                peta.put(p.id(), id);
                db.sql("""
                        insert into pernyataan (id, versi_rencana_id, jenis, kode, teks, urutan, jabatan_id, mulai, selesai,
                                                induk_kode, kelompok, abcd)
                        select ?, ?, jenis, kode, teks, urutan, jabatan_id, mulai, selesai, induk_kode, kelompok, abcd
                        from pernyataan where id = ?""")
                    .params(id, baru, p.id()).update();
                db.sql("""
                        insert into rujukan_standar (id, pernyataan_id, jenis, rujukan)
                        select gen_random_uuid(), ?, jenis, rujukan from rujukan_standar where pernyataan_id = ?""")
                    .params(id, p.id()).update();
            }
            for (KueriStrategi.Turunan t : kueri.turunan(asal)) {
                sisipkanTurunan(peta.get(t.pernyataanId()), t.atasRencanaId(), t.atasKode(),
                    t.dalamRencana() ? baru : t.versiDikonfirmasiId(), t.kontribusi(), null);
            }
            for (KueriStrategi.IndikatorRencana x : kueri.indikatorRencana(asal)) {
                db.sql("insert into indikator_rencana (versi_rencana_id, pernyataan_id, indikator_kode, klasifikasi) values (?, ?, ?, ?)")
                    .params(baru, peta.get(x.pernyataanId()), x.indikatorKode(), x.klasifikasi()).update();
            }
            db.sql("""
                    insert into target_indikator (id, versi_rencana_id, indikator_kode, unit_id, periode, nilai, nilai_peringkat)
                    select gen_random_uuid(), ?, indikator_kode, unit_id, periode, nilai, nilai_peringkat
                    from target_indikator where versi_rencana_id = ?""").params(baru, asal).update();
            jejak.catat("revisi_rencana", kapasitas(rencana), "versi_rencana", baru, "Membuka versi " + nomor);
            return baru;
        });
    }

    /** A draft never adopted ends as cancelled, kept and readable (ADR-0005 rule 5). */
    public void batal(UUID versi) {
        jalankan(() -> {
            KueriStrategi.Versi v = wajibDraf(versi);
            db.sql("update versi_rencana set " + Pelaku.UBAH + ", status = 'batal', keputusan_id = null where id = ?").param(versi).update();
            jejak.catat("batal_versi", kapasitas(v.rencanaId()), "versi_rencana", versi, "Membatalkan draf " + v.rencanaKode());
            return null;
        });
    }

    private UUID sisipVersi(UUID rencana, int nomor, boolean arsip) {
        UUID id = Uuid7.baru();
        db.sql("insert into versi_rencana (id, rencana_id, nomor, status, arsip) values (?, ?, ?, 'draf', ?)")
            .params(id, rencana, nomor, arsip).update();
        return id;
    }

    // --- Statements and links (STR-10 to STR-12)

    public UUID tambahPernyataan(UUID versi, IsianPernyataan i) {
        return jalankan(() -> {
            wajibDraf(versi);
            periksaPernyataan(versi, i);
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into pernyataan (id, versi_rencana_id, jenis, kode, teks, urutan, jabatan_id, mulai, selesai)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, versi, i.jenis(), i.kode().strip(), i.teks().strip(), i.urutan(), i.jabatanId(), i.mulai(), i.selesai())
                .update();
            return id;
        });
    }

    public void ubahPernyataan(UUID id, IsianPernyataan i) {
        jalankan(() -> {
            KueriStrategi.Pernyataan p = kueri.satuPernyataan(id);
            wajibDraf(p.versiId());
            periksaPernyataan(p.versiId(), i);
            if (!p.jenis().equals(i.jenis())) {
                throw new PerubahanDitolak("pernyataan_jenis_tetap", "Jenis pernyataan tidak diubah; hapus lalu tambahkan.");
            }
            db.sql("update pernyataan set " + Pelaku.UBAH + ", kode = ?, teks = ?, urutan = ?, jabatan_id = ?, mulai = ?, selesai = ? where id = ?")
                .params(i.kode().strip(), i.teks().strip(), i.urutan(), i.jabatanId(), i.mulai(), i.selesai(), id).update();
            return null;
        });
    }

    /** Removes a statement of a draft, with its links and cited indicators: it was never in force. */
    public void hapusPernyataan(UUID id) {
        jalankan(() -> {
            KueriStrategi.Pernyataan p = kueri.satuPernyataan(id);
            wajibDraf(p.versiId());
            db.sql("delete from turunan where pernyataan_id = ?").param(id).update();
            db.sql("delete from indikator_rencana where pernyataan_id = ?").param(id).update();
            db.sql("delete from pernyataan where id = ?").param(id).update();
            return null;
        });
    }

    private void periksaPernyataan(UUID versi, IsianPernyataan i) {
        wajib(i.jenis(), "pernyataan_jenis_wajib", "Jenis pernyataan wajib diisi.");
        wajib(i.kode(), "pernyataan_kode_wajib", "Kode pernyataan wajib diisi.");
        wajib(i.teks(), "pernyataan_teks_wajib", "Teks pernyataan wajib diisi.");
        wajib(i.urutan(), "pernyataan_urutan_wajib", "Urutan pernyataan wajib diisi.");
        String jenisRencana = kueri.versi(versi).jenis();
        if (!db.sql("select exists (select 1 from jenis_pernyataan where jenis = ? and jenis_rencana = ?)")
                .params(i.jenis(), jenisRencana).query(Boolean.class).single()) {
            throw new PerubahanDitolak("pernyataan_jenis_rencana", "Pernyataan " + i.jenis() + " tidak termasuk rencana " + jenisRencana + ".");
        }
    }

    /** Links a statement of a draft to a higher one, named by plan and code (STR-10). */
    public UUID tautkan(UUID pernyataan, String atasRencanaKode, String atasKode, String kontribusi) {
        return jalankan(() -> {
            KueriStrategi.Pernyataan p = kueri.satuPernyataan(pernyataan);
            KueriStrategi.Versi v = wajibDraf(p.versiId());
            wajib(atasRencanaKode, "turunan_rencana_wajib", "Rencana pernyataan di atasnya wajib diisi.");
            wajib(atasKode, "turunan_kode_wajib", "Kode pernyataan di atasnya wajib diisi.");
            wajib(kontribusi, "turunan_kontribusi_isi", "Pernyataan kontribusi wajib diisi.");
            KueriStrategi.Rencana atas = kueri.rencanaKode(atasRencanaKode)
                .orElseThrow(() -> new PerubahanDitolak("turunan_rencana_tidak_ada", "Rencana " + atasRencanaKode + " tidak ada."));
            UUID acuan = atas.id().equals(v.rencanaId()) ? v.id() : kueri.versiAcuan(atas.id())
                .orElseThrow(() -> new PerubahanDitolak("turunan_rencana_tanpa_versi",
                    "Rencana " + atasRencanaKode + " tidak memiliki versi berlaku atau draf."));
            return sisipkanTurunan(pernyataan, atas.id(), atasKode.strip(), acuan, kontribusi.strip(), null);
        });
    }

    /**
     * Writes a link. The first tier of STR-13: the statement above exists in the version referred
     * to, and {@code aturan_turunan} allows a statement of this kind to come from one of that kind,
     * in the same plan, in a plan of a unit above, or in the parent unit's plan of the same period.
     * {@code menggantikan}: the stale link this one re-confirms, or null.
     */
    private UUID sisipkanTurunan(UUID pernyataan, UUID atasRencana, String atasKode, UUID versiAtas, String kontribusi,
                                 UUID menggantikan) {
        String jenisAtas = db.sql("select jenis from pernyataan where versi_rencana_id = ? and kode = ?")
            .params(versiAtas, atasKode).query(String.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("turunan_atas_tidak_ada",
                "Pernyataan " + atasKode + " tidak ada pada versi yang dirujuk."));
        record Bawah(String jenis, boolean sah) {
        }
        Bawah b = db.sql("""
                select p.jenis, exists (
                    select 1 from aturan_turunan t
                    where t.jenis_bawah = p.jenis and t.jenis_atas = :jenisAtas
                      and (t.tingkat = 'rencana' and a.id = r.id and v.id = :versiAtas
                        or t.tingkat = 'naik' and a.id <> r.id
                           and a.unit_id in (select unit_id from jalur_unit(r.unit_id, x.tanggal))
                        or t.tingkat = 'induk'
                           and a.unit_id = (select induk_id from unit_induk where unit_id = r.unit_id and berlaku @> x.tanggal)
                           and (a.periode is null or r.periode is null or a.periode = r.periode))) as sah
                from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id join rencana r on r.id = v.rencana_id
                join rencana a on a.id = :atas
                cross join lateral (select coalesce(lower(r.periode), current_date) as tanggal) x
                where p.id = :pernyataan""")
            .param("jenisAtas", jenisAtas).param("versiAtas", versiAtas).param("atas", atasRencana)
            .param("pernyataan", pernyataan).query(Bawah.class).single();
        if (!b.sah()) {
            throw new PerubahanDitolak("turunan_tingkat_sah",
                "Pernyataan %s tidak dapat diturunkan dari %s pada rencana itu.".formatted(b.jenis(), jenisAtas));
        }
        UUID id = Uuid7.baru();
        db.sql("""
                insert into turunan (id, pernyataan_id, atas_rencana_id, atas_kode, versi_dikonfirmasi_id, kontribusi,
                                     dikonfirmasi_oleh, dikonfirmasi_pada, menggantikan_id)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)""")
            .params(id, pernyataan, atasRencana, atasKode, versiAtas, kontribusi,
                menggantikan == null ? null : orang(), menggantikan == null ? null : hariIni(), menggantikan)
            .update();
        return id;
    }

    public void lepasTautan(UUID turunan) {
        jalankan(() -> {
            KueriStrategi.Turunan t = kueri.satuTurunan(turunan);
            wajibDraf(kueri.satuPernyataan(t.pernyataanId()).versiId());
            db.sql("delete from turunan where id = ?").param(turunan).update();
            return null;
        });
    }

    /**
     * Re-confirms a stale link against the higher plan's version in force (STR-12): a new link with
     * {@code menggantikan_id}; the old one is kept. The one change allowed to a version in force.
     */
    public UUID konfirmasiUlang(UUID turunan) {
        return jalankan(() -> {
            KueriStrategi.Turunan t = kueri.satuTurunan(turunan);
            KueriStrategi.Pernyataan p = kueri.satuPernyataan(t.pernyataanId());
            KueriStrategi.Versi v = kueri.versi(p.versiId());
            wajibPengelola(v.rencanaId());
            if (!t.basi()) {
                throw new PerubahanDitolak("turunan_tidak_basi", "Turunan ini tidak perlu dikonfirmasi ulang.");
            }
            UUID berlaku = kueri.versiBerlaku(t.atasRencanaId(), hariIni()).orElseThrow();
            if (!db.sql("select exists (select 1 from pernyataan where versi_rencana_id = ? and kode = ?)")
                    .params(berlaku, t.atasKode()).query(Boolean.class).single()) {
                throw new PerubahanDitolak("turunan_atas_hilang",
                    t.atasKode() + " tidak ada lagi pada versi yang berlaku; turunkan dari pernyataan lain pada versi baru rencana ini.");
            }
            UUID id = sisipkanTurunan(t.pernyataanId(), t.atasRencanaId(), t.atasKode(), berlaku, t.kontribusi(), turunan);
            jejak.catat("konfirmasi_turunan", kapasitas(v.rencanaId()), "turunan", id,
                "Mengonfirmasi ulang " + p.kode() + " terhadap " + t.atasRencanaKode() + " " + t.atasKode());
            return id;
        });
    }

    // --- Indicators, targets (STR-20 to STR-25)

    public UUID tambahIndikator(IsianIndikator i, LocalDate mulai) {
        return jalankan(() -> {
            wajibPengelolaLembaga();
            wajib(mulai, "indikator_mulai_wajib", "Tanggal mulai berlaku indikator wajib diisi.");
            if (db.sql("select exists (select 1 from indikator where kode = ?)").param(i.kode()).query(Boolean.class).single()) {
                throw new PerubahanDitolak("indikator_kode_ada", "Kode indikator " + i.kode() + " sudah dipakai.");
            }
            periksaIndikator(i);
            UUID id = sisipIndikator(i, mulai);
            jejak.catat("tambah_indikator", "perencanaan", "indikator", id, "Menambah indikator " + i.kode() + " " + i.nama());
            return id;
        });
    }

    /** A changed definition from a date (ADR-0005): the version in force closes, a new one opens with the same code. */
    public UUID ubahIndikator(String kode, LocalDate mulai, IsianIndikator i) {
        return jalankan(() -> {
            wajibPengelolaLembaga();
            wajib(mulai, "indikator_mulai_wajib", "Tanggal mulai berlaku perubahan wajib diisi.");
            if (!kode.equals(i.kode())) {
                throw new PerubahanDitolak("indikator_kode_tetap", "Kode indikator tidak berubah antarversi.");
            }
            UUID lama = db.sql("select id from indikator where kode = ? and berlaku @> ?::date and lower(berlaku) < ?")
                .params(kode, mulai, mulai).query(UUID.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("indikator_tidak_berlaku",
                    "Indikator " + kode + " tidak berlaku sebelum " + mulai + "."));
            periksaIndikator(i);
            db.sql("update indikator set " + Pelaku.UBAH + ", berlaku = daterange(lower(berlaku), ?::date) where id = ?").params(mulai, lama).update();
            UUID id = sisipIndikator(i, mulai);
            jejak.catat("ubah_indikator", "perencanaan", "indikator", id, "Mengubah indikator " + kode + " mulai " + mulai);
            return id;
        });
    }

    private void periksaIndikator(IsianIndikator i) {
        wajib(i.kode(), "indikator_kode_wajib", "Kode indikator wajib diisi.");
        wajib(i.nama(), "indikator_nama_isi", "Nama indikator wajib diisi.");
        wajib(i.definisi(), "indikator_definisi_isi", "Definisi indikator wajib diisi.");
        wajib(i.satuan(), "indikator_satuan_wajib", "Satuan indikator wajib diisi.");
        wajib(i.arah(), "indikator_arah_wajib", "Arah indikator (naik atau turun) wajib diisi.");
        wajib(i.jenisPeriode(), "indikator_jenis_periode_wajib", "Jenis periode indikator wajib diisi.");
        wajib(i.agregasi(), "indikator_agregasi_wajib", "Aturan agregasi indikator wajib diisi.");
        if (i.metode() == null && !i.arsip()) {
            throw new PerubahanDitolak("indikator_metode_wajib", "Metode pengukuran indikator wajib diisi.");
        }
        if ("rata_tertimbang".equals(i.agregasi())) {
            wajib(i.bobotIndikator(), "indikator_bobot_tertimbang", "Rata-rata tertimbang memerlukan indikator bobotnya.");
            if (!db.sql("select exists (select 1 from indikator where kode = ?)").param(i.bobotIndikator()).query(Boolean.class).single()) {
                throw new PerubahanDitolak("indikator_bobot_tidak_ada", "Indikator bobot " + i.bobotIndikator() + " tidak ada.");
            }
        }
        if ("hitung".equals(i.metode())) {
            Pengukur u = kueri.pengukur().get(i.pengukur());
            if (u == null) {
                throw new PerubahanDitolak("indikator_pengukur_tidak_ada", "Pengukur " + i.pengukur() + " tidak dikenal.");
            }
            u.periksaParameter(i.parameter() == null || i.parameter().isBlank() ? null : bacaJson(i.parameter()));
        }
    }

    private UUID sisipIndikator(IsianIndikator i, LocalDate mulai) {
        UUID id = Uuid7.baru();
        db.sql("""
                insert into indikator (id, kode, nama, definisi, satuan, skala_kode, arah, metode, pengukur, parameter, sumber_luar,
                                       rujukan_luar, jenis_periode, jabatan_id, fungsi, agregasi, bobot_indikator, arsip, berlaku)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?, ?, ?, daterange(?, null))""")
            .params(id, i.kode().strip(), i.nama().strip(), i.definisi().strip(), i.satuan(), kosong(i.skalaKode()), i.arah(),
                kosong(i.metode()), kosong(i.pengukur()), kosong(i.parameter()), kosong(i.sumberLuar()), kosong(i.rujukanLuar()),
                i.jenisPeriode(), i.jabatanId(), kosong(i.fungsi()), i.agregasi(), kosong(i.bobotIndikator()), i.arsip(), mulai)
            .update();
        return id;
    }

    /** Cites an indicator as measuring a statement of a draft, as IKU or IKT. */
    public void kutipIndikator(UUID versi, UUID pernyataan, String kode, String klasifikasi) {
        jalankan(() -> {
            wajibDraf(versi);
            if (!kueri.satuPernyataan(pernyataan).versiId().equals(versi)) {
                throw new PerubahanDitolak("indikator_rencana_pernyataan", "Pernyataan itu bukan bagian versi ini.");
            }
            if (!db.sql("select exists (select 1 from indikator where kode = ?)").param(kode).query(Boolean.class).single()) {
                throw new PerubahanDitolak("indikator_tidak_ada", "Indikator " + kode + " tidak ada.");
            }
            db.sql("insert into indikator_rencana (versi_rencana_id, pernyataan_id, indikator_kode, klasifikasi) values (?, ?, ?, ?)")
                .params(versi, pernyataan, kode, klasifikasi).update();
            return null;
        });
    }

    public void lepasIndikator(UUID versi, UUID pernyataan, String kode) {
        jalankan(() -> {
            wajibDraf(versi);
            db.sql("delete from indikator_rencana where versi_rencana_id = ? and pernyataan_id = ? and indikator_kode = ?")
                .params(versi, pernyataan, kode).update();
            return null;
        });
    }

    /** Sets a target in a draft (A2); setting the same indicator, unit, and period again replaces it. */
    public void tetapkanTarget(UUID versi, IsianTarget i) {
        jalankan(() -> {
            wajibDraf(versi);
            wajib(i.indikatorKode(), "target_indikator_wajib", "Indikator target wajib diisi.");
            wajib(i.unitId(), "target_unit_wajib", "Unit target wajib diisi.");
            KueriStrategi.Indikator ind = kueri.riwayatIndikator(i.indikatorKode()).stream().reduce((a, b) -> b)
                .orElseThrow(() -> new PerubahanDitolak("indikator_tidak_ada", "Indikator " + i.indikatorKode() + " tidak ada."));
            periksaFormatPeriode(ind.jenisPeriode(), i.periode());
            Integer peringkat = peringkat(ind, i.nilai(), i.peringkat());
            db.sql("delete from target_indikator where versi_rencana_id = ? and indikator_kode = ? and unit_id = ? and periode = ?")
                .params(versi, i.indikatorKode(), i.unitId(), i.periode()).update();
            db.sql("""
                    insert into target_indikator (id, versi_rencana_id, indikator_kode, unit_id, periode, nilai, nilai_peringkat)
                    values (?, ?, ?, ?, ?, ?, ?)""")
                .params(Uuid7.baru(), versi, i.indikatorKode(), i.unitId(), i.periode(), peringkat == null ? i.nilai() : null, peringkat)
                .update();
            return null;
        });
    }

    public void hapusTarget(UUID id) {
        jalankan(() -> {
            UUID versi = db.sql("select versi_rencana_id from target_indikator where id = ?").param(id).query(UUID.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("target_tidak_ada", "Target " + id + " tidak ada."));
            wajibDraf(versi);
            db.sql("delete from target_indikator where id = ?").param(id).update();
            return null;
        });
    }

    private Integer peringkat(KueriStrategi.Indikator ind, BigDecimal nilai, String nama) {
        if (ind.satuan().equals("peringkat")) {
            wajib(nama, "nilai_peringkat_wajib", "Indikator " + ind.kode() + " diukur dengan peringkat; isi peringkatnya.");
            return db.sql("select peringkat from nilai_skala where skala_kode = ? and nama = ?").params(ind.skalaKode(), nama.strip())
                .query(Integer.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("nilai_skala_tidak_ada",
                    "Peringkat " + nama + " tidak ada pada skala " + ind.skalaKode() + "."));
        }
        wajib(nilai, "nilai_wajib", "Nilai wajib diisi.");
        return null;
    }

    private static void periksaFormatPeriode(String jenis, String periode) {
        wajib(periode, "periode_wajib", "Periode wajib diisi.");
        String pola = switch (jenis) {
            case "tahun" -> "[0-9]{4}";
            case "tahun_akademik" -> "[0-9]{4}/[0-9]{4}";
            case "semester" -> "[0-9]{4}[12]";
            default -> throw new IllegalStateException("jenis periode tidak dikenal: " + jenis);
        };
        if (!periode.matches(pola)) {
            throw new PerubahanDitolak("periode_sah", "Periode " + periode + " tidak sesuai jenis periode " + jenis + ".");
        }
    }

    // --- Realization (STR-21 to STR-24; A4)

    /** A realization reported for a unit and period, with its evidence. */
    public UUID laporCapaian(IsianCapaian i) {
        return jalankan(() -> {
            KueriStrategi.Indikator ind = kueri.riwayatIndikator(i.indikatorKode()).stream().reduce((a, b) -> b)
                .orElseThrow(() -> new PerubahanDitolak("indikator_tidak_ada", "Indikator " + i.indikatorKode() + " tidak ada."));
            wajib(i.unitId(), "capaian_unit_wajib", "Unit capaian wajib diisi.");
            periksaFormatPeriode(ind.jenisPeriode(), i.periode());
            wajibPelapor(ind, i.unitId());
            if ("hitung".equals(ind.metode()) && !i.baseline()) {
                throw new PerubahanDitolak("capaian_dihitung", "Capaian " + ind.kode() + " dihitung aplikasi, tidak dilaporkan.");
            }
            if (kueri.periodeTertutup(ind.kode(), i.periode())) {
                throw new PerubahanDitolak("capaian_periode_tertutup", "Periode " + i.periode() + " indikator " + ind.kode() + " sudah ditutup.");
            }
            if (db.sql("""
                    select exists (select 1 from capaian_indikator c where c.indikator_kode = ? and c.unit_id = ? and c.periode = ?
                                   and not exists (select 1 from capaian_indikator n where n.menggantikan_id = c.id))""")
                    .params(ind.kode(), i.unitId(), i.periode()).query(Boolean.class).single()) {
                throw new PerubahanDitolak("capaian_sudah_ada", "Capaian itu sudah dilaporkan; koreksi dengan alasan.");
            }
            Integer peringkat = peringkat(ind, i.nilai(), i.peringkat());
            List<String> bukti = periksaBukti(i.bukti());
            if (bukti.isEmpty() && (i.berkas() == null || i.berkas().length == 0)) {
                throw new PerubahanDitolak("capaian_lapor_berbukti", "Capaian dilaporkan dengan bukti: rujukan rekaman atau berkas.");
            }
            UUID id = Uuid7.baru();
            sisipCapaian(id, ind.kode(), i.unitId(), i.periode(), peringkat == null ? i.nilai() : null, peringkat,
                i.baseline() ? "baseline" : "lapor", bukti, i.berkasNama(),
                i.berkas() == null || i.berkas().length == 0 ? null : berkas.simpan(i.berkas()), null, null);
            jejak.catat("lapor_capaian", "penanggung_indikator", "capaian_indikator", id,
                "Melaporkan " + ind.kode() + " " + i.periode() + " untuk " + kueri.namaUnit(i.unitId(), hariIni()));
            return id;
        });
    }

    /** Corrects a reported value with a reason (STR-24); the earlier value stays readable. */
    public UUID koreksiCapaian(UUID id, BigDecimal nilai, String peringkatNama, String alasan) {
        return jalankan(() -> {
            KueriStrategi.Capaian c = kueri.capaianSatu(id);
            KueriStrategi.Indikator ind = kueri.riwayatIndikator(c.indikatorKode()).getLast();
            wajibPelapor(ind, c.unitId());
            wajib(alasan, "capaian_koreksi_beralasan", "Alasan koreksi wajib diisi.");
            if (!c.berlaku()) {
                throw new PerubahanDitolak("capaian_sudah_dikoreksi", "Capaian ini sudah dikoreksi; koreksi yang terbaru.");
            }
            if (c.asal().equals("hitung_beku")) {
                throw new PerubahanDitolak("capaian_beku", "Capaian periode tertutup tidak dikoreksi.");
            }
            Integer peringkat = peringkat(ind, nilai, peringkatNama);
            UUID baru = Uuid7.baru();
            sisipCapaian(baru, c.indikatorKode(), c.unitId(), c.periode(), peringkat == null ? nilai : null, peringkat, c.asal(),
                c.bukti(), c.berkasNama(), c.berkasSha256(), id, alasan.strip());
            jejak.catat("koreksi_capaian", "penanggung_indikator", "capaian_indikator", baru,
                "Mengoreksi " + c.indikatorKode() + " " + c.periode() + ": " + alasan.strip());
            return baru;
        });
    }

    private void sisipCapaian(UUID id, String kode, UUID unit, String periode, BigDecimal nilai, Integer peringkat, String asal,
                              List<String> bukti, String berkasNama, String sha, UUID menggantikan, String alasan) {
        db.sql("""
                insert into capaian_indikator (id, indikator_kode, unit_id, periode, nilai, nilai_peringkat, asal, bukti,
                                               berkas_sha256, berkas_nama, menggantikan_id, alasan)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
            .params(id, kode, unit, periode, nilai, peringkat, asal, bukti.toArray(String[]::new), sha,
                sha == null ? null : kosong(berkasNama), menggantikan, alasan)
            .update();
    }

    /** References of this application (Module 5 A7, and this module's); an unknown one is refused. */
    private List<String> periksaBukti(List<String> bukti) {
        List<String> hasil = new ArrayList<>();
        for (String r : bukti == null ? List.<String>of() : bukti) {
            if (r == null || r.isBlank()) {
                continue;
            }
            String x = r.strip();
            try {
                if (x.startsWith("pernyataan:") || x.startsWith("indikator:")) {
                    kueri.teksSubjek(x);
                } else {
                    kegiatan.status(x);
                }
            } catch (IllegalArgumentException | PerubahanDitolak e) {
                throw new PerubahanDitolak("capaian_bukti_tidak_dikenal", "Bukti " + x + " tidak dikenal.");
            }
            hasil.add(x);
        }
        return hasil;
    }

    /**
     * Closes a period when an RTM reads it (STR-24, Module 9 B6): the RTM's freeze, checked by the
     * quality module; a period already closed or not yet ended is left as it is.
     */
    public void tutupPeriodeUntukRtm(String kode, String periode) {
        if (kueri.periodeTertutup(kode, periode) || !kueri.periode(kode, periode).akhir().isBefore(hariIni())) {
            return;
        }
        tutup(kode, periode);
    }

    /** Stores the computed values of a period and closes it (A4): later changes in other modules do not move them. */
    public void tutupPeriode(String kode, String periode) {
        wajibPengelolaLembaga();
        tutup(kode, periode);
    }

    private void tutup(String kode, String periode) {
        jalankan(() -> {
            KueriStrategi.Indikator ind = kueri.riwayatIndikator(kode).stream().reduce((a, b) -> b)
                .orElseThrow(() -> new PerubahanDitolak("indikator_tidak_ada", "Indikator " + kode + " tidak ada."));
            periksaFormatPeriode(ind.jenisPeriode(), periode);
            PeriodeIndikator p = kueri.periode(kode, periode);
            if (!p.akhir().isBefore(hariIni())) {
                throw new PerubahanDitolak("periode_belum_berakhir", "Periode " + periode + " belum berakhir.");
            }
            if (kueri.periodeTertutup(kode, periode)) {
                throw new PerubahanDitolak("periode_sudah_ditutup", "Periode " + periode + " indikator " + kode + " sudah ditutup.");
            }
            Set<UUID> unit = new LinkedHashSet<>(db.sql("""
                    select distinct t.unit_id from target_indikator t join versi_rencana v on v.id = t.versi_rencana_id
                    where t.indikator_kode = ? and t.periode = ? and v.status <> 'batal'""").params(kode, periode).query(UUID.class).list());
            UUID lembaga = kueri.lembaga(hariIni());
            for (UUID u : List.copyOf(unit)) {
                Optional<UUID> x = kueri.indukDari(u, p.akhir());
                while (x.isPresent() && !x.get().equals(lembaga)) {
                    unit.add(x.get());
                    x = kueri.indukDari(x.get(), p.akhir());
                }
            }
            unit.add(lembaga);
            Map<UUID, KueriStrategi.Nilai> nilai = new HashMap<>();
            for (UUID u : unit) {
                nilai.put(u, kueri.nilai(kode, u, periode));
            }
            for (Map.Entry<UUID, KueriStrategi.Nilai> e : nilai.entrySet()) {
                KueriStrategi.Nilai n = e.getValue();
                if (n.ada() && n.capaianId() == null) {
                    sisipCapaian(Uuid7.baru(), kode, e.getKey(), periode, n.nilai(), n.peringkat(), "hitung_beku", n.rujukan(),
                        null, null, null, null);
                }
            }
            db.sql("insert into periode_tertutup (indikator_kode, periode, ditutup_tanggal) values (?, ?, ?)")
                .params(kode, periode, hariIni()).update();
            jejak.catat("tutup_periode", "perencanaan", "indikator", null, "Menutup periode " + periode + " indikator " + kode);
            return null;
        });
    }

    // --- Suspected findings (STR-13 third tier, STR-15; A5)

    /** Checks a version for near duplicates and empty or copied contributions, filing what it finds (A5). */
    public int periksaKemiripan(UUID versi) {
        return jalankan(() -> {
            KueriStrategi.Versi v = kueri.versi(versi);
            UUID akun = Pelaku.wajib();
            if (!kueri.pengelolaRencana(akun, v.rencanaId()) && !kueri.pembawaMutu(akun)) {
                throw bukanPengelola();
            }
            return kemiripan(versi, true);
        });
    }

    /** Files (or, with {@code simpan} false, only counts) the new suspected findings of a version. */
    private int kemiripan(UUID versi, boolean simpan) {
        double ambang = pengaturan.ambangKemiripan();
        int diajukan = 0;
        Set<String> dikutip = new LinkedHashSet<>();
        kueri.indikatorRencana(versi).forEach(x -> dikutip.add(x.indikatorKode()));
        kueri.target(versi).forEach(x -> dikutip.add(x.indikatorKode()));
        List<Object[]> pasangan = db.sql("""
                select a.kode, b.kode, similarity(a.nama, b.nama) from indikator a join indikator b on a.kode < b.kode
                where a.berlaku @> :t::date and b.berlaku @> :t::date and (a.kode = any(:k) or b.kode = any(:k))
                  and similarity(a.nama, b.nama) >= :ambang order by a.kode, b.kode""")
            .param("t", hariIni()).param("k", dikutip.toArray(String[]::new)).param("ambang", ambang)
            .query((rs, i) -> new Object[] {rs.getString(1), rs.getString(2), rs.getDouble(3)}).list();
        for (Object[] p : pasangan) {
            diajukan += ajukanJikaBaru(simpan, "duplikat", List.of(rujukanIndikator((String) p[0]), rujukanIndikator((String) p[1])),
                "Nama indikator %s dan %s hampir sama (kemiripan %.2f).".formatted(p[0], p[1], (Double) p[2]), "kemiripan");
        }
        List<Object[]> kembar = db.sql("""
                select a.id, b.id, a.kode, b.kode, similarity(a.teks, b.teks) from pernyataan a join pernyataan b
                  on a.versi_rencana_id = b.versi_rencana_id and a.jenis = b.jenis and a.id < b.id
                where a.versi_rencana_id = :v and similarity(a.teks, b.teks) >= :ambang order by a.kode, b.kode""")
            .param("v", versi).param("ambang", ambang)
            .query((rs, i) -> new Object[] {rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3),
                rs.getString(4), rs.getDouble(5)}).list();
        for (Object[] p : kembar) {
            diajukan += ajukanJikaBaru(simpan, "duplikat", List.of("pernyataan:" + p[0], "pernyataan:" + p[1]),
                "Teks %s dan %s hampir sama (kemiripan %.2f).".formatted(p[2], p[3], (Double) p[4]), "kemiripan");
        }
        List<KueriStrategi.Turunan> tautan = kueri.turunan(versi);
        for (KueriStrategi.Turunan t : tautan) {
            if (t.atasTeks() != null && similarity(kueri.satuPernyataan(t.pernyataanId()).teks(), t.atasTeks()) >= ambang) {
                diajukan += ajukanJikaBaru(simpan, "duplikat", List.of("pernyataan:" + t.pernyataanId()),
                    t.bawahKode() + " mengulang teks " + t.atasKode() + " yang menurunkannya.", "kemiripan");
            }
        }
        for (int i = 0; i < tautan.size(); i++) {
            for (int j = i + 1; j < tautan.size(); j++) {
                KueriStrategi.Turunan x = tautan.get(i);
                KueriStrategi.Turunan y = tautan.get(j);
                if (!x.pernyataanId().equals(y.pernyataanId()) && similarity(x.kontribusi(), y.kontribusi()) >= ambang) {
                    diajukan += ajukanJikaBaru(simpan, "kontribusi_kosong", List.of("turunan:" + x.id(), "turunan:" + y.id()),
                        "Pernyataan kontribusi " + x.bawahKode() + " dan " + y.bawahKode() + " hampir sama.", "kemiripan");
                }
            }
        }
        return diajukan;
    }

    private double similarity(String a, String b) {
        return db.sql("select similarity(?, ?)").params(a, b).query(Double.class).single();
    }

    /** The first version's id of an indicator code, so a finding names an indicator across its versions. */
    private String rujukanIndikator(String kode) {
        return "indikator:" + db.sql("select id from indikator where kode = ? order by lower(berlaku) limit 1").param(kode)
            .query(UUID.class).single();
    }

    private int ajukanJikaBaru(boolean simpan, String jenis, List<String> subjek, String alasan, String sumber) {
        List<String> urut = subjek.stream().sorted().toList();
        if (db.sql("select exists (select 1 from dugaan_rantai where jenis = ? and subjek = ?::text[])")
                .params(jenis, urut.toArray(String[]::new)).query(Boolean.class).single()) {
            return 0;
        }
        if (simpan) {
            sisipDugaan(jenis, urut, alasan, sumber);
        }
        return 1;
    }

    private UUID sisipDugaan(String jenis, List<String> subjek, String alasan, String sumber) {
        UUID id = Uuid7.baru();
        db.sql("""
                insert into dugaan_rantai (id, jenis, subjek, alasan, sumber, jejak_teks, status)
                values (?, ?, ?::text[], ?, ?, ?, 'terbuka')""")
            .params(id, jenis, subjek.toArray(String[]::new), alasan, sumber, kueri.jejakTeks(subjek)).update();
        return id;
    }

    /** A suspected finding filed by a person or an agent (STR-15): source {@code agen} when it came through a token. */
    public UUID ajukanDugaan(String jenis, List<String> subjek, String alasan) {
        return jalankan(() -> {
            wajib(jenis, "dugaan_jenis_wajib", "Jenis dugaan wajib diisi.");
            wajib(alasan, "dugaan_alasan_isi", "Alasan dugaan wajib diisi.");
            if (subjek == null || subjek.isEmpty()) {
                throw new PerubahanDitolak("dugaan_subjek_isi", "Sebutkan pernyataan, turunan, atau indikator yang diduga.");
            }
            List<String> urut = subjek.stream().map(String::strip).sorted().toList();
            urut.forEach(kueri::teksSubjek);
            if (!kueri.penilaiDugaan(Pelaku.wajib(), urut)) {
                throw new PerubahanDitolak("bukan_penilai_dugaan",
                    "Dugaan diajukan pengelola rencana yang bersangkutan atau pembawa fungsi penjaminan mutu.");
            }
            String sumber = Pelaku.token().isPresent() ? "agen" : "orang";
            UUID id = sisipDugaan(jenis, urut, alasan.strip(), sumber);
            jejak.catat("ajukan_dugaan", sumber, "dugaan_rantai", id, "Mengajukan dugaan " + jenis + ": " + alasan.strip());
            return id;
        });
    }

    /** Accepts or dismisses a suspected finding with a note (A7); the texts' hash is kept so a change opens it again. */
    public void putuskanDugaan(UUID id, boolean diterima, String catatan) {
        jalankan(() -> {
            KueriStrategi.Dugaan d = kueri.satuDugaan(id);
            if (!kueri.penilaiDugaan(Pelaku.wajib(), d.subjek())) {
                throw new PerubahanDitolak("bukan_penilai_dugaan",
                    "Dugaan dinilai pengelola rencana yang bersangkutan atau pembawa fungsi penjaminan mutu.");
            }
            wajib(catatan, "dugaan_catatan_wajib", "Catatan putusan wajib diisi.");
            db.sql("update dugaan_rantai set " + Pelaku.UBAH + """
                    , status = ?, diputuskan_oleh = ?, diputuskan_pada = ?, catatan_putusan = ?, jejak_teks = ?
                    where id = ?""")
                .params(diterima ? "diterima" : "ditolak", orang(), hariIni(), catatan.strip(), kueri.jejakTeks(d.subjek()), id)
                .update();
            jejak.catat("putuskan_dugaan", "penilai_dugaan", "dugaan_rantai", id, (diterima ? "Menerima" : "Menolak") + " dugaan: "
                + catatan.strip());
            return null;
        });
    }

    // --- Adoption (STR-03, STR-14; A6)

    /** Attaches a draft to a decree draft that will adopt it (design section 5). */
    public void lampirkanKeputusan(UUID versi, UUID keputusan) {
        jalankan(() -> {
            KueriStrategi.Versi v = wajibDraf(versi);
            if (v.jenis().equals("renop") && !v.unitId().equals(kueri.lembaga(hariIni()))) {
                throw new PerubahanDitolak("renop_unit_disetujui", "Rencana operasional unit disetujui kepala unit induknya, tanpa keputusan.");
            }
            String status = db.sql("select status || '/' || asal from keputusan where id = ?").param(keputusan).query(String.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("keputusan_tidak_ada", "Keputusan " + keputusan + " tidak ada."));
            if (!status.equals("draf/diterbitkan")) {
                throw new PerubahanDitolak("keputusan_bukan_draf", "Rencana dilampirkan pada draf keputusan yang akan diterbitkan.");
            }
            db.sql("update versi_rencana set " + Pelaku.UBAH + ", keputusan_id = ? where id = ?").params(keputusan, versi).update();
            jejak.catat("lampirkan_keputusan", kapasitas(v.rencanaId()), "versi_rencana", versi, "Melampirkan " + v.rencanaKode()
                + " pada draf keputusan");
            return null;
        });
    }

    /**
     * Records a version as it was in force, adopted by a recorded decree (STR-60): from the decree's
     * effective date, gaps included, without the adoption gate.
     */
    public void catatArsip(UUID versi, UUID keputusan) {
        jalankan(() -> {
            KueriStrategi.Versi v = wajibDraf(versi);
            Map<String, Object> k = db.sql("select status, tanggal_berlaku from keputusan where id = ?").param(keputusan).query()
                .listOfRows().stream().findFirst()
                .orElseThrow(() -> new PerubahanDitolak("keputusan_tidak_ada", "Keputusan " + keputusan + " tidak ada."));
            if (!"dicatat".equals(k.get("status"))) {
                throw new PerubahanDitolak("keputusan_bukan_arsip", "Rencana arsip ditetapkan dengan keputusan arsip atau eksternal yang tercatat.");
            }
            db.sql("update versi_rencana set " + Pelaku.UBAH + ", keputusan_id = ?, arsip = true where id = ?").params(keputusan, versi).update();
            berlakukan(versi, ((java.sql.Date) k.get("tanggal_berlaku")).toLocalDate());
            jejak.catat("catat_rencana_arsip", kapasitas(v.rencanaId()), "versi_rencana", versi, "Mencatat " + v.rencanaKode() + " dari arsip");
            return null;
        });
    }

    /**
     * The adoption gate (STR-14): blocking findings, open suspected findings, and suspected findings the
     * similarity check would file but nobody has run it for refuse. A refusal rolls back, so the check is not filed here.
     */
    void gerbang(UUID versi) {
        List<String> alasan = new ArrayList<>();
        KueriStrategi.Versi v = kueri.versi(versi);
        if (v.jenis().equals("standar")) {
            String yayasan = db.sql("select persetujuan_yayasan from versi_rencana where id = ?").param(versi)
                .query(String.class).optional().orElse(null);
            if (yayasan == null) {
                throw new PerubahanDitolak("standar_persetujuan_yayasan",
                    "Versi buku standar " + v.rencanaKode() + " belum mencantumkan persetujuan Yayasan (Permendiktisaintek 39/2025 Pasal 64 ayat 3).");
            }
            boolean dipertimbangkan = v.keputusanId() != null && db.sql("""
                    select exists (select 1 from keputusan k join item_perubahan i on i.perubahan_id = k.perubahan_id
                                   where k.id = ? and i.jenis = 'berlakukan_standar' and i.isi ->> 'versi' = ?)""")
                .params(v.keputusanId(), versi.toString()).query(Boolean.class).single();
            if (!dipertimbangkan) {
                throw new PerubahanDitolak("standar_pertimbangan_senat",
                    "Keputusan yang menetapkan " + v.rencanaKode() + " harus membawa perubahan berlakukan_standar untuk versi ini, "
                        + "agar Senat mempertimbangkannya pada rute persetujuan.");
            }
        }
        int baru = kemiripan(versi, false);
        if (baru > 0) {
            alasan.add("Pemeriksaan kemiripan menemukan " + baru + " dugaan baru; jalankan pemeriksaan, lalu nilai dugaannya.");
        }
        kueri.temuan(versi).stream().filter(KueriStrategi.Temuan::menghalangi).forEach(t -> alasan.add(t.pesan()));
        kueri.dugaanVersi(versi).stream().filter(KueriStrategi.Dugaan::terbuka)
            .forEach(d -> alasan.add("Dugaan " + d.jenis() + " belum dinilai: " + d.alasan()));
        if (!alasan.isEmpty()) {
            throw new PerubahanDitolak("rencana_belum_selaras", "Rencana " + kueri.versi(versi).rencanaKode()
                + " belum dapat ditetapkan: " + String.join(" ", alasan));
        }
    }

    /** The version in force from {@code mulai}; the one before it ends the day before. */
    void berlakukan(UUID versi, LocalDate mulai) {
        KueriStrategi.Versi v = kueri.versi(versi);
        for (Map<String, Object> lama : db.sql("""
                select id, lower(berlaku) as mulai from versi_rencana where rencana_id = ? and status = 'berlaku' and id <> ?""")
                .params(v.rencanaId(), versi).query().listOfRows()) {
            if (!((java.sql.Date) lama.get("mulai")).toLocalDate().isBefore(mulai)) {
                throw new PerubahanDitolak("versi_mulai_sesudah", "Versi baru harus berlaku sesudah versi yang digantikannya mulai.");
            }
            db.sql("update versi_rencana set " + Pelaku.UBAH + ", status = 'digantikan', berlaku = daterange(lower(berlaku), ?::date) where id = ?")
                .params(mulai, lama.get("id")).update();
        }
        db.sql("update versi_rencana set " + Pelaku.UBAH + ", status = 'berlaku', berlaku = daterange(?::date, null) where id = ?").params(mulai, versi).update();
    }

    /** The head of a unit submits its Renop to the head of the parent unit (R5, A6). */
    public void ajukanRenop(UUID versi) {
        jalankan(() -> {
            KueriStrategi.Versi v = kueri.versi(versi);
            if (!v.status().equals("draf")) {
                throw new PerubahanDitolak("versi_bukan_draf", "Hanya draf yang dapat diajukan.");
            }
            if (!v.jenis().equals("renop") || v.unitId().equals(kueri.lembaga(hariIni()))) {
                throw new PerubahanDitolak("bukan_renop_unit", "Hanya rencana operasional unit yang diajukan ke kepala unit induknya.");
            }
            if (!kueri.kepala(Pelaku.wajib(), v.unitId())) {
                throw bukanPengelola();
            }
            UUID induk = kueri.indukDari(v.unitId(), hariIni()).orElseThrow();
            boolean adaKepala = db.sql("select exists (select 1 from pelaksana_jabatan(kepala_unit_pada(?, ?), ?))")
                .params(induk, hariIni(), hariIni()).query(Boolean.class).single();
            if (!adaKepala) {
                beritahuSekali("tanpa_kepala:" + induk + ":" + hariIni(),
                    "Unit " + kueri.namaUnit(induk, hariIni()) + " tidak memiliki kepala hari ini; rencana operasional "
                        + v.rencanaKode() + " tidak dapat diajukan.", "versi:" + versi);
                throw new PerubahanDitolak("induk_tanpa_kepala",
                    "Unit " + kueri.namaUnit(induk, hariIni()) + " tidak memiliki kepala hari ini; administrator sudah diberi tahu.");
            }
            gerbang(versi);
            db.sql("update versi_rencana set " + Pelaku.UBAH + ", status = 'diajukan', diajukan_pada = ?, catatan_kembali = null where id = ?")
                .params(hariIni(), versi).update();
            jejak.catat("ajukan_renop", "kepala_unit", "versi_rencana", versi, "Mengajukan " + v.rencanaKode());
            for (UUID o : db.sql("select orang_id from pelaksana_jabatan(kepala_unit_pada(?, ?), ?)")
                    .params(induk, hariIni(), hariIni()).query(UUID.class).list()) {
                pemberitahuan.kirimRujukan(o, "Rencana operasional " + v.rencanaKode() + " dari " + kueri.namaUnit(v.unitId(), hariIni())
                    + " menunggu persetujuan Anda.", "versi:" + versi);
            }
            return null;
        });
    }

    public void setujuiRenop(UUID versi) {
        jalankan(() -> {
            KueriStrategi.Versi v = wajibPenyetuju(versi);
            gerbang(versi);
            db.sql("update versi_rencana set " + Pelaku.UBAH + ", disetujui_oleh = ?, disetujui_pada = ? where id = ?").params(orang(), hariIni(), versi).update();
            berlakukan(versi, hariIni());
            jejak.catat("setujui_renop", "kepala_unit_induk", "versi_rencana", versi, "Menyetujui " + v.rencanaKode());
            return null;
        });
    }

    public void kembalikanRenop(UUID versi, String catatan) {
        jalankan(() -> {
            KueriStrategi.Versi v = wajibPenyetuju(versi);
            wajib(catatan, "renop_kembali_beralasan", "Catatan pengembalian wajib diisi.");
            db.sql("update versi_rencana set " + Pelaku.UBAH + ", status = 'draf', catatan_kembali = ? where id = ?").params(catatan.strip(), versi).update();
            jejak.catat("kembalikan_renop", "kepala_unit_induk", "versi_rencana", versi, "Mengembalikan " + v.rencanaKode() + ": " + catatan.strip());
            return null;
        });
    }

    private KueriStrategi.Versi wajibPenyetuju(UUID versi) {
        KueriStrategi.Versi v = kueri.versi(versi);
        if (!v.status().equals("diajukan")) {
            throw new PerubahanDitolak("renop_belum_diajukan", "Rencana operasional ini tidak sedang diajukan.");
        }
        UUID induk = kueri.indukDari(v.unitId(), hariIni()).orElseThrow();
        if (!kueri.kepala(Pelaku.wajib(), induk)) {
            throw new PerubahanDitolak("bukan_kepala_induk", "Rencana operasional disetujui kepala unit induknya.");
        }
        return v;
    }

    /** In its own transaction: the refusal that follows rolls back the caller's, not this. */
    private void beritahuSekali(String kunci, String teks, String rujukan) {
        transaksiTerpisah.executeWithoutResult(tx -> beritahuSekaliDalam(kunci, teks, rujukan));
    }

    private void beritahuSekaliDalam(String kunci, String teks, String rujukan) {
        int baru = db.sql("insert into masalah_strategi (kunci, dikirim_tanggal) values (?, ?) on conflict do nothing")
            .params(kunci, hariIni()).update();
        if (baru == 0) {
            return;
        }
        for (UUID o : db.sql("select orang_id from peran_orang where peran = 'admin_organisasi' and dicabut_pada is null")
                .query(UUID.class).list()) {
            pemberitahuan.kirimRujukan(o, teks, rujukan);
        }
    }

    // --- Standards (Module 9 QC-01 to QC-04, B1, B2)

    /** A standard of a standards version: {@code kelompok} sn_dikti or melampaui. */
    public UUID tambahStandar(UUID versi, String kode, String teks, Integer urutan, String kelompok) {
        return jalankan(() -> {
            KueriStrategi.Versi v = wajibDraf(versi);
            wajibStandar(v);
            wajib(kode, "pernyataan_kode_wajib", "Kode pernyataan wajib diisi.");
            wajib(teks, "pernyataan_teks_wajib", "Teks pernyataan wajib diisi.");
            wajib(urutan, "pernyataan_urutan_wajib", "Urutan pernyataan wajib diisi.");
            wajib(kelompok, "standar_kelompok_wajib", "Kelompok standar (SN-Dikti atau melampaui) wajib diisi.");
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into pernyataan (id, versi_rencana_id, jenis, kode, teks, urutan, kelompok)
                    values (?, ?, 'standar', ?, ?, ?, ?)""").params(id, versi, kode.strip(), teks.strip(), urutan, kelompok).update();
            return id;
        });
    }

    /** The ABCD parts of a standard statement (QC-01); each optional, as the source gives them. */
    public record Abcd(String audience, String behavior, String condition, String degree) {
    }

    /** A statement of a standard; {@code indukKode} names a standard of the same version. */
    public UUID tambahButirStandar(UUID versi, String indukKode, String kode, String teks, Integer urutan, Abcd abcd) {
        return jalankan(() -> {
            KueriStrategi.Versi v = wajibDraf(versi);
            wajibStandar(v);
            wajib(indukKode, "butir_standar_induk_wajib", "Standar tempat pernyataan ini berada wajib diisi.");
            wajib(kode, "pernyataan_kode_wajib", "Kode pernyataan wajib diisi.");
            wajib(teks, "pernyataan_teks_wajib", "Teks pernyataan wajib diisi.");
            wajib(urutan, "pernyataan_urutan_wajib", "Urutan pernyataan wajib diisi.");
            if (!db.sql("select exists (select 1 from pernyataan where versi_rencana_id = ? and kode = ? and jenis = 'standar')")
                    .params(versi, indukKode.strip()).query(Boolean.class).single()) {
                throw new PerubahanDitolak("butir_standar_induk_tidak_ada",
                    "Standar " + indukKode.strip() + " tidak ada pada versi ini.");
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into pernyataan (id, versi_rencana_id, jenis, kode, teks, urutan, induk_kode, abcd)
                    values (?, ?, 'butir_standar', ?, ?, ?, ?, ?::jsonb)""")
                .params(id, versi, kode.strip(), teks.strip(), urutan, indukKode.strip(), abcd == null ? null : json.writeValueAsString(abcd))
                .update();
            return id;
        });
    }

    /** The regulation or accreditation criterion a standard statement serves (QC-04). */
    public void rujukStandar(UUID pernyataan, String jenis, String rujukan) {
        jalankan(() -> {
            KueriStrategi.Pernyataan p = kueri.satuPernyataan(pernyataan);
            wajibStandar(wajibDraf(p.versiId()));
            wajib(jenis, "rujukan_standar_jenis_wajib", "Jenis rujukan (regulasi atau akreditasi) wajib diisi.");
            wajib(rujukan, "rujukan_standar_isi", "Rujukan wajib diisi.");
            db.sql("insert into rujukan_standar (id, pernyataan_id, jenis, rujukan) values (?, ?, ?, ?)")
                .params(Uuid7.baru(), pernyataan, jenis, rujukan.strip()).update();
            return null;
        });
    }

    /** What moved a statement changed in a draft (QC-60): a finding, an RTM decision, a benchmarking, a statement, or a regulation. */
    public void catatAlasanRevisi(UUID pernyataan, String rujukan, String catatan) {
        jalankan(() -> {
            KueriStrategi.Pernyataan p = kueri.satuPernyataan(pernyataan);
            wajibStandar(wajibDraf(p.versiId()));
            wajib(rujukan, "alasan_revisi_rujukan_isi", "Sebutkan temuan, keputusan RTM, kegiatan, atau regulasi yang mendasari perubahan.");
            db.sql("insert into alasan_revisi (id, pernyataan_id, rujukan, catatan) values (?, ?, ?, ?)")
                .params(Uuid7.baru(), pernyataan, rujukan.strip(), kosong(catatan)).update();
            return null;
        });
    }

    /** B2: the Yayasan's approval, a recorded external decree or letter (DEC-40), named on the draft. */
    public void catatPersetujuanYayasan(UUID versi, UUID keputusanEksternal) {
        jalankan(() -> {
            KueriStrategi.Versi v = wajibDraf(versi);
            wajibStandar(v);
            String asal = db.sql("select asal from keputusan where id = ?").param(keputusanEksternal).query(String.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("keputusan_tidak_ada", "Keputusan " + keputusanEksternal + " tidak ada."));
            if (!asal.equals("eksternal")) {
                throw new PerubahanDitolak("persetujuan_yayasan_eksternal",
                    "Persetujuan Yayasan dicatat sebagai keputusan atau surat dari luar (Yayasan).");
            }
            db.sql("update versi_rencana set " + Pelaku.UBAH + ", persetujuan_yayasan = ? where id = ?").params("keputusan:" + keputusanEksternal, versi).update();
            jejak.catat("persetujuan_yayasan", "penjaminan_mutu", "versi_rencana", versi,
                "Mencatat persetujuan Yayasan atas " + v.rencanaKode());
            return null;
        });
    }

    private static void wajibStandar(KueriStrategi.Versi v) {
        if (!v.jenis().equals("standar")) {
            throw new PerubahanDitolak("bukan_buku_standar", "Hanya buku standar mutu yang memiliki standar dan pernyataan standar.");
        }
    }

    // --- Quotations (STR-30)

    public UUID tambahKutipan(UUID rencana, String kode, String dokumen) {
        return jalankan(() -> {
            wajibPengelola(rencana);
            wajib(kode, "kutipan_kode_wajib", "Kode pernyataan wajib diisi.");
            wajib(dokumen, "kutipan_dokumen_isi", "Dokumen yang mengutip wajib diisi.");
            UUID id = Uuid7.baru();
            db.sql("insert into kutipan_pernyataan (id, rencana_id, kode, dokumen) values (?, ?, ?, ?)")
                .params(id, rencana, kode.strip(), dokumen.strip()).update();
            return id;
        });
    }

    // --- Helpers

    private KueriStrategi.Versi wajibDraf(UUID versi) {
        KueriStrategi.Versi v = kueri.versi(versi);
        wajibPengelola(v.rencanaId());
        if (!v.status().equals("draf")) {
            throw new PerubahanDitolak("versi_bukan_draf", "Hanya draf yang dapat diubah; buka revisi untuk mengubah versi " + v.status() + ".");
        }
        if (v.keputusanId() != null && db.sql("select status <> 'draf' from keputusan where id = ?").param(v.keputusanId())
                .query(Boolean.class).single()) {
            throw new PerubahanDitolak("versi_menunggu_keputusan", "Draf ini sedang dalam proses penetapan keputusan.");
        }
        return v;
    }

    private void wajibPengelola(UUID rencana) {
        if (!kueri.pengelolaRencana(Pelaku.wajib(), rencana)) {
            throw bukanPengelola();
        }
    }

    private void wajibPengelolaLembaga() {
        if (!kueri.pengelolaLembaga(Pelaku.wajib())) {
            throw new PerubahanDitolak("bukan_pengelola_rencana",
                "Indikator dikelola administrator data organisasi atau pembawa fungsi perencanaan.");
        }
    }

    /** The indicator's person in charge, the head of the unit reported, or the administrator. */
    private void wajibPelapor(KueriStrategi.Indikator ind, UUID unit) {
        UUID akun = Pelaku.wajib();
        LocalDate t = hariIni();
        boolean penanggung = ind.jabatanId() != null
            ? db.sql("""
                    select exists (select 1 from akun a where a.id = ?
                                   and a.orang_id in (select orang_id from pelaksana_jabatan(?, ?)))""")
                .params(akun, ind.jabatanId(), t).query(Boolean.class).single()
            : db.sql("""
                    select exists (select 1 from akun a where a.id = ?
                                   and a.orang_id in (select orang_id from pembawa_fungsi(?, ?, ?)))""")
                .params(akun, ind.fungsi(), unit, t).query(Boolean.class).single();
        if (!penanggung && !kueri.kepala(akun, unit) && !hak.boleh(akun, Izin.LAPOR_CAPAIAN_SEMUA)) {
            throw new PerubahanDitolak("bukan_pelapor_capaian",
                "Capaian dilaporkan penanggung jawab indikator, kepala unit itu, atau administrator.");
        }
    }

    private String kapasitas(UUID rencana) {
        KueriStrategi.Rencana r = kueri.rencana(rencana);
        if (r.jenis().equals("standar")) {
            return "penjaminan_mutu";
        }
        return r.unitId().equals(kueri.lembaga(hariIni())) ? "perencanaan" : "kepala_unit";
    }

    private UUID orang() {
        return db.sql("select orang_id from akun where id = ?").param(Pelaku.wajib()).query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("akun_tanpa_orang", "Akun ini tidak terhubung dengan orang."));
    }

    private JsonNode bacaJson(String s) {
        try {
            return json.readTree(s);
        } catch (RuntimeException e) {
            throw new PerubahanDitolak("pengukur_parameter_sah", "Parameter bukan JSON yang sah: " + e.getMessage());
        }
    }

    private static PerubahanDitolak bukanPengelola() {
        return new PerubahanDitolak("bukan_pengelola_rencana",
            "Rencana lembaga dikelola administrator data organisasi atau pembawa fungsi perencanaan; rencana unit oleh kepala unitnya.");
    }

    private static String kosong(String s) {
        return s == null || s.isBlank() ? null : s.strip();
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
