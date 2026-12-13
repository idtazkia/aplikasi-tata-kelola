package id.ac.tazkia.tatakelola.naskah;

import id.ac.tazkia.tatakelola.bersama.AkunSistem;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.TanggalBerpresisi;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends the holders of signing positions to Tawqi (docs/modules/04-decrees/tawqi-integration.md,
 * "Pushing holders to Tawqi", P1 to P8). Each run compares the holdings here with what was sent
 * and makes the calls that are missing: ends, then corrections, then appointments.
 */
@Service
public class LayananPemegang {

    private static final Logger LOG = LoggerFactory.getLogger(LayananPemegang.class);
    private static final byte[] TANDA_PDF = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    /** How far back the page lists changes made on Tawqi's admin pages (P8). */
    public static final Period JENDELA_DARURAT = Period.ofDays(90);

    /**
     * A holding as compared with Tawqi. {@code dokumen*}: the decree of its change set, or the
     * letter recorded here; {@code berSk} tells which. {@code sampai}: the last day, null for none.
     * {@code tertutup}: the holding was ended by a later change set.
     */
    public record Pemegang(UUID id, UUID jabatanId, String kode, String jabatan, UUID orangId, String nama, String email,
                           String nip, String nidn, String status, LocalDate mulai, LocalDate sampai, String alasanAkhir,
                           boolean berSk, UUID keputusanId, String dokumenNomor, LocalDate dokumenTanggal, String dokumenSha256,
                           boolean surelDikonfirmasi, UUID tawqiId, String nipTerkirim, String nidnTerkirim,
                           LocalDate sampaiTerkirim, OffsetDateTime diakhiriPada, String galat, String galatMuatan,
                           OffsetDateTime diberitahuPada) {

        public boolean plh() {
            return status.equals("plh");
        }

        boolean diTawqi() {
            return tawqiId != null && diakhiriPada == null;
        }

        /** Whether the appointing letter may still be recorded here: no decree appoints, Tawqi has nothing yet. */
        public boolean menungguSurat() {
            return !berSk && tawqiId == null;
        }

        public boolean menungguKonfirmasi() {
            return dokumenSha256 != null && !surelDikonfirmasi && tawqiId == null;
        }

        /** What Tawqi requires and this holding lacks (P4). */
        public List<String> kurang() {
            return lengkapi().stream().map(Kurang::uraian).toList();
        }

        public List<Kurang> lengkapi() {
            List<Kurang> k = new ArrayList<>();
            String surat = "/keputusan/tawqi?aksi=surat&pemegang=" + id;
            if (dokumenSha256 == null) {
                k.add(menungguSurat() ? new Kurang("dokumen pengangkatan belum ada", "Catat surat pengangkatan", surat)
                    : new Kurang("dokumen pengangkatan belum ada", berSk ? "Buka keputusan" : null,
                        berSk ? "/keputusan/" + keputusanId : null));
            } else {
                if (dokumenNomor == null) {
                    k.add(new Kurang("dokumen pengangkatan tanpa nomor", null, null));
                }
                if (dokumenTanggal == null) {
                    k.add(new Kurang("dokumen pengangkatan tanpa tanggal", null, null));
                }
                if (!surelDikonfirmasi) {
                    k.add(new Kurang("email " + email + " pada dokumen belum dikonfirmasi", "Konfirmasi email",
                        "/keputusan/tawqi?aksi=email&pemegang=" + id));
                }
            }
            if (nip == null) {
                k.add(new Kurang("NIP belum tercatat", "Catat NIP", "/organisasi/orang/" + orangId));
            }
            if (sampai == null) {
                k.add(new Kurang("hari terakhir masa jabatan belum ditetapkan", "Susun perubahan", "/perubahan/baru"));
            } else if (!sampai.isAfter(mulai)) {
                k.add(new Kurang("masa jabatan satu hari tidak diterima Tawqi", null, null));
            }
            return k;
        }
    }

    /** One thing missing, with the name and address of the page that completes it; null when no page does. */
    public record Kurang(String uraian, String tindakan, String alamat) {
    }

    /** A line of the page: the holding, its state, and what explains it. */
    public record Baris(Pemegang pemegang, String keadaan, List<String> uraian) {
    }

    /** The outcome of a run; {@code galat}: what stopped it, null when it finished. */
    public record Hasil(int terkirim, int ditolak, String galat) {
    }

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final KlienTawqi tawqi;
    private final PenyimpananBerkas berkas;
    private final Pemberitahuan pemberitahuan;
    private final AkunSistem akun;
    private final ReentrantLock kunci = new ReentrantLock();

    LayananPemegang(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, KlienTawqi tawqi,
                    PenyimpananBerkas berkas, Pemberitahuan pemberitahuan, AkunSistem akun) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.tawqi = tawqi;
        this.berkas = berkas;
        this.pemberitahuan = pemberitahuan;
        this.akun = akun;
    }

    // --- Reading

    /** Every holding of a signing position in force or still to begin, or ended here and not yet in Tawqi. */
    public List<Baris> daftar() {
        List<Pemegang> semua = baca();
        return semua.stream().map(p -> baris(p, semua)).toList();
    }

    private Baris baris(Pemegang p, List<Pemegang> semua) {
        LocalDate t = hariIni();
        if (p.diTawqi()) {
            if (perluDiakhiri(p)) {
                return new Baris(p, "akan_diakhiri", penjelasan(p, "berakhir " + tanggal(p.sampai())));
            }
            return perluKoreksi(p) ? new Baris(p, "koreksi", penjelasan(p, "NIP atau NIDN dikoreksi setelah dikirim")) : new Baris(p, "terkirim", List.of());
        }
        if (!p.kurang().isEmpty()) {
            return new Baris(p, "belum_lengkap", p.kurang());
        }
        if (p.galat() != null && muatan(p).equals(p.galatMuatan())) {
            return new Baris(p, "ditolak", List.of(p.galat()));
        }
        Optional<Pemegang> pendahulu = semua.stream().filter(x -> x.diTawqi() && x.jabatanId().equals(p.jabatanId())
            && x.plh() == p.plh() && !x.sampaiTerkirim().isBefore(p.mulai()) && !x.sampaiTerkirim().isBefore(t)).findFirst();
        if (pendahulu.isPresent()) {
            return new Baris(p, "menunggu", List.of(pendahulu.get().nama() + " masih tercatat di Tawqi hingga "
                + tanggal(pendahulu.get().sampaiTerkirim())));
        }
        return new Baris(p, "siap", List.of());
    }

    /** Changes made on Tawqi's admin pages with an emergency reason, in the last 90 days. */
    public List<KlienTawqi.PerubahanDarurat> perubahanDarurat() {
        return tawqi.perubahanDarurat(OffsetDateTime.now(jam).minus(JENDELA_DARURAT).toInstant());
    }

    public byte[] dokumen(UUID id) {
        Pemegang p = satu(id);
        if (p.dokumenSha256() == null) {
            throw new PerubahanDitolak("pengangkatan_tanpa_dokumen", "Dokumen pengangkatan " + p.nama() + " belum ada.");
        }
        return berkas.baca(p.dokumenSha256());
    }

    // --- Completing a holding (P2, P3)

    /** Records the letter that appoints a holder whose change set has no decree; replaces an earlier one. */
    public void catatDokumen(UUID id, String nomor, LocalDate tanggal, String nama, byte[] pdf) {
        Pemegang p = satu(id);
        if (p.berSk()) {
            throw new PerubahanDitolak("pengangkatan_ber_sk", "Pengangkatan " + p.nama() + " sudah memiliki SK " + p.dokumenNomor() + ".");
        }
        belumDiTawqi(p);
        if (nomor == null || nomor.isBlank() || tanggal == null) {
            throw new PerubahanDitolak("pengangkatan_wajib_isi", "Isi nomor dan tanggal surat pengangkatan.");
        }
        if (pdf.length < TANDA_PDF.length || !java.util.Arrays.equals(TANDA_PDF, java.util.Arrays.copyOf(pdf, TANDA_PDF.length))) {
            throw new PerubahanDitolak("berkas_bukan_pdf", "File " + nama + " bukan PDF.");
        }
        String sha = berkas.simpan(pdf);
        jalankan(() -> {
            buatBaris(id);
            ubah(id, "dokumen_nomor = ?, dokumen_tanggal = ?, dokumen_sha256 = ?", nomor.strip(), tanggal, sha);
            catat("dokumen_pengangkatan", p, "Mencatat surat " + nomor.strip() + " untuk " + sebut(p));
        });
    }

    /** A person has read the document and states that the holder's email is printed in it. */
    public void konfirmasiSurel(UUID id) {
        Pemegang p = satu(id);
        belumDiTawqi(p);
        if (p.dokumenSha256() == null) {
            throw new PerubahanDitolak("pengangkatan_tanpa_dokumen", "Dokumen pengangkatan " + p.nama() + " belum ada.");
        }
        jalankan(() -> {
            buatBaris(id);
            ubah(id, "email_surel = ?, email_sha256 = ?", p.email(), p.dokumenSha256());
            catat("konfirmasi_surel_sk", p, "Menyatakan email " + p.email() + " tercantum pada dokumen " + p.dokumenNomor()
                + " untuk " + sebut(p));
        });
    }

    // --- Sending (P1)

    /** On the schedule; "-" turns it off. */
    @Scheduled(cron = "${tatakelola.tawqi.jadwal-pemegang}")
    public void berkala() {
        Pelaku.sebagai(akun.tawqi(), () -> {
            kirim("tawqi");
            beriTahuYangTertahan();
            return null;
        });
    }

    /** One run, by the person acting. */
    public Hasil kirimSekarang() {
        return kirim(Peran.ADMIN_ORGANISASI.kode());
    }

    private Hasil kirim(String kapasitas) {
        kunci.lock();
        try {
            int terkirim = 0;
            int ditolak = 0;
            try {
                for (Pemegang p : baca()) {
                    if (!p.diTawqi() || !perluDiakhiri(p) && !perluKoreksi(p)) {
                        continue;
                    }
                    if (catatHasil(p, () -> {
                        if (perluDiakhiri(p)) {
                            akhiri(p, kapasitas);
                        } else {
                            koreksi(p, kapasitas);
                        }
                    })) {
                        terkirim++;
                    } else {
                        ditolak++;
                    }
                }
                for (Baris b : daftar()) {
                    if (b.keadaan().equals("siap")) {
                        if (catatHasil(b.pemegang(), () -> angkat(b.pemegang(), kapasitas))) {
                            terkirim++;
                        } else {
                            ditolak++;
                        }
                    }
                }
            } catch (KlienTawqi.TawqiGagal e) {
                LOG.error("Pengiriman pemegang jabatan ke Tawqi berhenti: {}", e.getMessage());
                return new Hasil(terkirim, ditolak, e.getMessage());
            }
            return new Hasil(terkirim, ditolak, null);
        } finally {
            kunci.unlock();
        }
    }

    /**
     * Sends a refused holding again, or one that Tawqi's admin ended while it continues here (P6, P8).
     * Refused while Tawqi still holds it.
     */
    public Hasil kirimUlang(UUID id) {
        Pemegang p = satu(id);
        if (p.tawqiId() != null) {
            if (!tawqi.pemegang(p.tawqiId()).status().equals("ENDED")) {
                throw new PerubahanDitolak("pemegang_masih_di_tawqi", sebut(p) + " masih tercatat di Tawqi.");
            }
        }
        jalankan(() -> {
            buatBaris(id);
            ubah(id, """
                tawqi_id = null, nip = null, nidn = null, sampai = null, dikirim_pada = null, diakhiri_pada = null,
                galat = null, galat_muatan = null""");
        });
        return kirimSekarang();
    }

    /** Runs one call; a refusal about the holding is kept on it (P6), any other failure stops the run. */
    private boolean catatHasil(Pemegang p, Runnable kerja) {
        try {
            kerja.run();
            return true;
        } catch (KlienTawqi.TawqiGagal e) {
            if (e.status() != 400 && e.status() != 404 && e.status() != 409) {
                throw e;
            }
            tolak(p, e.getMessage());
            return false;
        }
    }

    private void tolak(Pemegang p, String galat) {
        LOG.error("Tawqi menolak {}: {}", sebut(p), galat);
        if (galat.equals(p.galat()) && muatan(p).equals(p.galatMuatan())) {
            return;
        }
        jalankan(() -> {
            buatBaris(p.id());
            ubah(p.id(), "galat = ?, galat_muatan = ?, diberitahu_pada = null", galat, muatan(p));
            catat("pemegang_tawqi_ditolak", p, "Tawqi menolak " + sebut(p) + ": " + galat);
        });
    }

    private void angkat(Pemegang p, String kapasitas) {
        KlienTawqi.PemegangAdmin h = tawqi.angkat(new KlienTawqi.Pengangkatan(p.kode(), p.email(), p.nama(), p.nip(), p.nidn(),
            p.dokumenNomor(), p.dokumenTanggal(), p.mulai(), p.sampai(), p.surelDikonfirmasi(), p.plh()),
            berkas.baca(p.dokumenSha256()));
        if (!p.email().equalsIgnoreCase(h.email()) || !p.mulai().equals(h.termStart()) || !p.sampai().equals(h.termEnd())
            || p.plh() != h.acting()) {
            // Tawqi answers with the holder this PDF appointed before (P7).
            throw new KlienTawqi.TawqiGagal(409, "Dokumen " + p.dokumenNomor() + " sudah digunakan di Tawqi untuk mengangkat "
                + h.email() + " pada jabatan " + p.kode() + ", " + tanggal(h.termStart()) + " hingga " + tanggal(h.termEnd())
                + "; pengangkatan lain membutuhkan dokumen lain");
        }
        jalankan(() -> {
            buatBaris(p.id());
            ubah(p.id(), "tawqi_id = ?, nip = ?, nidn = ?, sampai = ?, dikirim_pada = ?, galat = null, galat_muatan = null",
                h.id(), p.nip(), p.nidn(), p.sampai(), OffsetDateTime.now(jam));
            jejak.catat("angkat_tawqi", kapasitas, "pemegang_jabatan", p.id(), "Mengirim " + sebut(p) + " ke Tawqi, "
                + tanggal(p.mulai()) + " hingga " + tanggal(p.sampai()));
        });
    }

    private void akhiri(Pemegang p, String kapasitas) {
        try {
            tawqi.akhiri(p.tawqiId(), p.alasanAkhir());
        } catch (KlienTawqi.TawqiGagal e) {
            // Ended already, on Tawqi's admin pages or by a call whose answer was lost.
            if (e.status() != 409 || !tawqi.pemegang(p.tawqiId()).status().equals("ENDED")) {
                throw e;
            }
        }
        jalankan(() -> {
            ubah(p.id(), "diakhiri_pada = ?, galat = null, galat_muatan = null", OffsetDateTime.now(jam));
            jejak.catat("akhiri_tawqi", kapasitas, "pemegang_jabatan", p.id(), "Mengakhiri " + sebut(p) + " di Tawqi: "
                + p.alasanAkhir());
        });
    }

    private void koreksi(Pemegang p, String kapasitas) {
        String alasan = db.sql("""
                select alasan from koreksi where tabel = 'orang' and baris_id = ? and kolom in ('nip', 'nidn')
                order by waktu desc limit 1""").param(p.orangId()).query(String.class).single();
        tawqi.koreksiNomorInduk(p.tawqiId(), p.nip(), p.nidn(), alasan);
        jalankan(() -> {
            ubah(p.id(), "nip = ?, nidn = ?, galat = null, galat_muatan = null", p.nip(), p.nidn());
            jejak.catat("koreksi_tawqi", kapasitas, "pemegang_jabatan", p.id(), "Mengoreksi NIP dan NIDN " + sebut(p)
                + " di Tawqi: " + alasan);
        });
    }

    /** P4, P6: administrators are told once about a holding that cannot be sent until someone acts. */
    private void beriTahuYangTertahan() {
        for (Baris b : daftar()) {
            if (!b.keadaan().equals("belum_lengkap") && !b.keadaan().equals("ditolak") || b.pemegang().diberitahuPada() != null) {
                continue;
            }
            String teks = sebut(b.pemegang()) + " belum dapat dikirim ke Tawqi: " + String.join("; ", b.uraian())
                + ". Lengkapi di menu Pemeriksaan Tawqi.";
            LOG.warn(teks);
            jalankan(() -> {
                buatBaris(b.pemegang().id());
                ubah(b.pemegang().id(), "diberitahu_pada = ?", OffsetDateTime.now(jam));
                for (UUID orang : db.sql("select orang_id from peran_orang where peran = 'admin_organisasi' and dicabut_pada is null")
                        .query(UUID.class).list()) {
                    pemberitahuan.kirim(orang, teks, null);
                }
            });
        }
    }

    // --- Helpers

    /** Ended here before the term Tawqi has, and that day has come; Tawqi has not ended it by its term. */
    private boolean perluDiakhiri(Pemegang p) {
        LocalDate t = hariIni();
        return p.sampai() != null && p.sampai().isBefore(t) && !p.sampaiTerkirim().isBefore(t);
    }

    private static boolean perluKoreksi(Pemegang p) {
        return !p.nipTerkirim().equals(p.nip()) || !java.util.Objects.equals(p.nidnTerkirim(), p.nidn());
    }

    /** Hash of everything an appointment sends: a refused one is sent again when this changes. */
    private static String muatan(Pemegang p) {
        return PenyimpananBerkas.sha256(String.join("\n", List.of(p.kode(), p.email(), p.nama(), String.valueOf(p.nip()),
            String.valueOf(p.nidn()), p.status(), String.valueOf(p.mulai()), String.valueOf(p.sampai()),
            String.valueOf(p.dokumenNomor()), String.valueOf(p.dokumenTanggal()), String.valueOf(p.dokumenSha256())))
            .getBytes(StandardCharsets.UTF_8));
    }

    private static List<String> penjelasan(Pemegang p, String uraian) {
        return p.galat() == null ? List.of(uraian) : List.of(uraian, p.galat());
    }

    private static String tanggal(LocalDate t) {
        return TanggalBerpresisi.format(t, "hari");
    }

    private static String sebut(Pemegang p) {
        return p.nama() + " sebagai " + (p.plh() ? "Plh. " : p.status().equals("plt") ? "Plt. " : "") + p.jabatan();
    }

    private static void belumDiTawqi(Pemegang p) {
        if (p.tawqiId() != null) {
            throw new PerubahanDitolak("pengangkatan_terkirim", sebut(p) + " sudah dikirim ke Tawqi.");
        }
    }

    private void catat(String aksi, Pemegang p, String uraian) {
        jejak.catat(aksi, Pelaku.wajib().equals(akun.tawqi()) ? "tawqi" : Peran.ADMIN_ORGANISASI.kode(), "pemegang_jabatan", p.id(), uraian);
    }

    private void buatBaris(UUID id) {
        db.sql("""
                insert into pemegang_tawqi (pemegang_jabatan_id, dibuat_oleh, dibuat_pada) values (?, ?, ?)
                on conflict (pemegang_jabatan_id) do nothing""")
            .params(id, Pelaku.wajib(), OffsetDateTime.now(jam)).update();
    }

    /** Every update of the row goes through here, so that its author columns are always set. */
    private void ubah(UUID id, String kolom, Object... nilai) {
        List<Object> p = new ArrayList<>(java.util.Arrays.asList(nilai));
        p.add(Pelaku.wajib());
        p.add(OffsetDateTime.now(jam));
        p.add(id);
        db.sql("update pemegang_tawqi set " + kolom + ", diubah_oleh = ?, diubah_pada = ? where pemegang_jabatan_id = ?")
            .params(p).update();
    }

    private Pemegang satu(UUID id) {
        return baca().stream().filter(p -> p.id().equals(id)).findFirst()
            .orElseThrow(() -> new PerubahanDitolak("pemegang_tawqi_tidak_ada", "Pemegang jabatan " + id + " tidak ada dalam daftar."));
    }

    private List<Pemegang> baca() {
        return db.sql("""
                select x.*, coalesce(x.email_surel = x.email and x.email_sha256 = x.dokumen_sha256, false) as surel_dikonfirmasi
                from (
                    select p.id, p.jabatan_id, j.kode_tawqi as kode,
                           (select nama from jabatan_nama n where n.jabatan_id = j.id and n.berlaku && p.berlaku
                            order by lower(n.berlaku) desc limit 1) as jabatan,
                           o.id as orang_id,
                           concat_ws(', ', concat_ws(' ', g.gelar_depan, o.nama), nullif(g.gelar_belakang, '')) as nama,
                           o.email, o.nip, o.nidn, p.status, lower(p.berlaku) as mulai, upper(p.berlaku) - 1 as sampai,
                           pt.judul || ' (' || pt.keterangan_dasar || ')' as alasan_akhir,
                           k.id is not null as ber_sk, k.id as keputusan_id,
                           case when k.id is null then t.dokumen_nomor else coalesce(k.nomor_teks, na.teks) end as dokumen_nomor,
                           case when k.id is null then t.dokumen_tanggal else k.tanggal_ditetapkan end as dokumen_tanggal,
                           case when k.id is null then t.dokumen_sha256 else k.berkas_sha256 end as dokumen_sha256,
                           t.email_surel, t.email_sha256, t.tawqi_id, t.nip as nip_terkirim, t.nidn as nidn_terkirim,
                           t.sampai as sampai_terkirim, t.diakhiri_pada, t.galat, t.galat_muatan, t.diberitahu_pada
                    from pemegang_jabatan p
                    join jabatan j on j.id = p.jabatan_id and j.kode_tawqi is not null
                    join orang o on o.id = p.orang_id
                    left join orang_gelar g on g.orang_id = o.id and g.berlaku @> greatest(lower(p.berlaku), :t)
                    join perubahan pb on pb.id = p.perubahan_buka
                    left join perubahan pt on pt.id = p.perubahan_tutup
                    left join keputusan k on k.id = pb.keputusan_id and k.status in ('ditetapkan', 'dicatat')
                    left join nomor_arsip na on na.id = k.nomor_arsip_id
                    left join pemegang_tawqi t on t.pemegang_jabatan_id = p.id
                    where upper_inf(p.berlaku) or upper(p.berlaku) > :t
                       or t.tawqi_id is not null and t.diakhiri_pada is null and t.sampai >= :t
                ) x
                order by x.mulai, x.kode, x.status""")
            .param("t", hariIni()).query(Pemegang.class).list();
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    private void jalankan(Runnable kerja) {
        try {
            transaksi.executeWithoutResult(x -> kerja.run());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
