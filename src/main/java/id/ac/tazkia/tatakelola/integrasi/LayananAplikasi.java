package id.ac.tazkia.tatakelola.integrasi;

import id.ac.tazkia.tatakelola.bersama.AkunSistem;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.LayananRegister;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Other applications, their keys, permissions and callback secrets (INT-01 to INT-05; design
 * section 1). Every change is the system administrator's.
 */
@Service
public class LayananAplikasi {

    /** What the administrator enters; {@code kode} only at registration. */
    public record Isian(String kode, String nama, UUID penanggungJawab, String urlCallback, boolean bacaOrganisasi,
                        boolean bacaBahan) {
    }

    public record Aplikasi(UUID id, String kode, String nama, UUID penanggungJawabId, String penanggungJawab,
                           String urlCallback, int versiRahasia, boolean bacaOrganisasi, boolean bacaBahan,
                           OffsetDateTime dinonaktifkanPada, UUID akunId) {
    }

    /** A key as listed; the secret is never read back. */
    public record Kunci(UUID id, String nama, OffsetDateTime dibuatPada, LocalDate berakhir, OffsetDateTime dicabutPada) {
    }

    public record Izin(UUID id, String jenis, String penerbit, String klas) {
    }

    /** The application a request came from. */
    public record Pemakai(UUID aplikasiId, String kode, UUID akunId, String namaKunci, boolean bacaOrganisasi, boolean bacaBahan) {

        static final String ATRIBUT = "aplikasi";
    }

    private static final String AWALAN = "ak_";

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final AkunSistem akun;
    private final LayananRegister register;
    private final PengaturanIntegrasi pengaturan;
    private final SecureRandom acak = new SecureRandom();

    LayananAplikasi(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, AkunSistem akun,
                    LayananRegister register, PengaturanIntegrasi pengaturan) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.akun = akun;
        this.register = register;
        this.pengaturan = pengaturan;
    }

    // --- Applications

    public UUID daftarkan(Isian a) {
        if (a.kode() == null || !a.kode().matches("[a-z][a-z0-9-]{0,15}")) {
            throw new PerubahanDitolak("aplikasi_kode_sah",
                "Kode aplikasi paling panjang 16 karakter: huruf kecil, angka, dan tanda hubung, diawali huruf.");
        }
        periksa(a);
        return jalankan(() -> {
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into aplikasi (id, kode, nama, penanggung_jawab_id, url_callback, versi_rahasia, baca_organisasi, baca_bahan, akun_id)
                    values (?, ?, ?, ?, ?, 1, ?, ?, ?)""")
                .params(id, a.kode(), a.nama().strip(), a.penanggungJawab(), a.urlCallback().strip(), a.bacaOrganisasi(), a.bacaBahan(),
                    akun.aplikasi(a.kode())).update();
            jejak.catat("daftarkan_aplikasi", Peran.ADMIN_SISTEM, "aplikasi", id, "Mendaftarkan aplikasi " + uraian(id));
            return id;
        });
    }

    public void ubah(UUID id, Isian a) {
        periksa(a);
        jalankan(() -> {
            wajibAktif(id);
            db.sql("update aplikasi set " + Pelaku.UBAH + """
                    , nama = ?, penanggung_jawab_id = ?, url_callback = ?, baca_organisasi = ?, baca_bahan = ? where id = ?""")
                .params(a.nama().strip(), a.penanggungJawab(), a.urlCallback().strip(), a.bacaOrganisasi(), a.bacaBahan(), id).update();
            jejak.catat("ubah_aplikasi", Peran.ADMIN_SISTEM, "aplikasi", id, "Mengubah aplikasi " + uraian(id));
            return null;
        });
    }

    /**
     * Stops an application: its keys open nothing, no event is sent to it, and its requests that
     * have no number yet are withdrawn. Documents already with a signer go on.
     */
    public void nonaktifkan(UUID id, String alasan) {
        if (alasan == null || alasan.isBlank()) {
            throw new PerubahanDitolak("alasan_wajib", "Isi alasan menonaktifkan aplikasi.");
        }
        jalankan(() -> {
            wajibAktif(id);
            OffsetDateTime kini = OffsetDateTime.now(jam);
            db.sql("update aplikasi set " + Pelaku.UBAH + ", dinonaktifkan_pada = ? where id = ?").params(kini, id).update();
            int n = db.sql("update permintaan_naskah set " + Pelaku.UBAH + """
                    , status = 'ditarik', alasan = ?, tertunda_karena = null, coba_lagi_pada = null, berubah_pada = ?
                    where aplikasi_id = ? and status = 'diterima'""")
                .params("Aplikasi dinonaktifkan: " + alasan.strip(), kini, id).update();
            jejak.catat("nonaktifkan_aplikasi", Peran.ADMIN_SISTEM, "aplikasi", id,
                "Menonaktifkan aplikasi %s; %d permintaan ditarik. Alasan: %s".formatted(aplikasi(id).kode(), n, alasan.strip()));
            return null;
        });
    }

    private void periksa(Isian a) {
        if (a.nama() == null || a.nama().isBlank()) {
            throw new PerubahanDitolak("aplikasi_nama_isi", "Isi nama aplikasi.");
        }
        if (a.penanggungJawab() == null) {
            throw new PerubahanDitolak("penanggung_jawab_wajib", "Pilih penanggung jawab aplikasi.");
        }
        URI u;
        try {
            u = new URI(a.urlCallback() == null ? "" : a.urlCallback().strip());
        } catch (URISyntaxException e) {
            throw callbackTidakSah();
        }
        if (!pengaturan.skemaCallback().equals(u.getScheme()) || u.getHost() == null || u.getUserInfo() != null
                || u.getFragment() != null) {
            throw callbackTidakSah();
        }
    }

    private PerubahanDitolak callbackTidakSah() {
        return new PerubahanDitolak("url_callback_tidak_sah",
            "Alamat callback harus lengkap dan diawali " + pengaturan.skemaCallback() + "://, tanpa nama pengguna dan tanpa tanda #.");
    }

    // --- Keys (INT-02)

    /** Makes a key and returns its secret, which is not kept. */
    public String buatKunci(UUID id, String nama, LocalDate berakhir) {
        LocalDate t = LocalDate.now(jam);
        if (nama == null || nama.isBlank()) {
            throw new PerubahanDitolak("kunci_nama_wajib", "Isi nama kunci.");
        }
        if (berakhir == null || !berakhir.isAfter(t) || berakhir.isAfter(t.plusDays(pengaturan.kunciMaksHari()))) {
            throw new PerubahanDitolak("kunci_berakhir_sah",
                "Tanggal berakhir kunci wajib diisi, sesudah hari ini dan paling lambat %d hari lagi."
                    .formatted(pengaturan.kunciMaksHari()));
        }
        byte[] b = new byte[32];
        acak.nextBytes(b);
        String rahasia = AWALAN + Base64.getUrlEncoder().withoutPadding().encodeToString(b);
        jalankan(() -> {
            wajibAktif(id);
            db.sql("insert into kunci_aplikasi (id, aplikasi_id, nama, hash, berakhir) values (?, ?, ?, ?, ?)")
                .params(Uuid7.baru(), id, nama.strip(), sha256(rahasia), berakhir).update();
            jejak.catat("buat_kunci_aplikasi", Peran.ADMIN_SISTEM, "aplikasi", id,
                "Membuat kunci %s untuk aplikasi %s, berakhir %s".formatted(nama.strip(), aplikasi(id).kode(), berakhir));
            return null;
        });
        return rahasia;
    }

    public void cabutKunci(UUID id, UUID kunci) {
        jalankan(() -> {
            int n = db.sql("update kunci_aplikasi set " + Pelaku.UBAH + """
                    , dicabut_pada = ? where id = ? and aplikasi_id = ? and dicabut_pada is null""")
                .params(OffsetDateTime.now(jam), kunci, id).update();
            if (n == 0) {
                throw new PerubahanDitolak("kunci_tidak_aktif", "Kunci ini tidak ada atau sudah dicabut.");
            }
            jejak.catat("cabut_kunci_aplikasi", Peran.ADMIN_SISTEM, "aplikasi", id,
                "Mencabut kunci %s aplikasi %s".formatted(db.sql("select nama from kunci_aplikasi where id = ?").param(kunci)
                    .query(String.class).single(), aplikasi(id).kode()));
            return null;
        });
    }

    /** The active application a presented key belongs to; its key not revoked nor past its end date. */
    Optional<Pemakai> pemakai(String rahasia) {
        if (!rahasia.startsWith(AWALAN)) {
            return Optional.empty();
        }
        return db.sql("""
                select a.id as aplikasi_id, a.kode, a.akun_id, k.nama as nama_kunci, a.baca_organisasi, a.baca_bahan
                from kunci_aplikasi k join aplikasi a on a.id = k.aplikasi_id
                where k.hash = ? and k.dicabut_pada is null and k.berakhir >= ? and a.dinonaktifkan_pada is null""")
            .params(sha256(rahasia), LocalDate.now(jam)).query(Pemakai.class).optional();
    }

    // --- Permissions (INT-03)

    public void beriIzin(UUID id, String jenis, String penerbit, String klas) {
        if (!IsiPermintaan.JENIS_TAWQI.containsKey(jenis) && !IsiPermintaan.JENIS_KEPUTUSAN.equals(jenis)) {
            throw new PerubahanDitolak("jenis_tidak_dilayani",
                "Aplikasi lain dapat meminta naskah berjenis S, ST, MEMO, dan SK.");
        }
        jalankan(() -> {
            wajibAktif(id);
            // As the register itself checks it, so a permission never names what no number can have.
            register.periksaPenerbit(jenis, penerbit, klas, LocalDate.now(jam));
            db.sql("insert into izin_aplikasi (id, aplikasi_id, jenis, penerbit, klas) values (?, ?, ?, ?, ?)")
                .params(Uuid7.baru(), id, jenis, penerbit, klas).update();
            jejak.catat("beri_izin_aplikasi", Peran.ADMIN_SISTEM, "aplikasi", id,
                "Mengizinkan aplikasi %s meminta naskah %s-%s/%s".formatted(aplikasi(id).kode(), jenis, penerbit, klas));
            return null;
        });
    }

    public void cabutIzin(UUID id, UUID izin) {
        jalankan(() -> {
            Izin i = db.sql("select id, jenis, penerbit, klas from izin_aplikasi where id = ? and aplikasi_id = ?")
                .params(izin, id).query(Izin.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("izin_aplikasi_tidak_ada", "Izin ini sudah dicabut."));
            db.sql("delete from izin_aplikasi where id = ?").param(izin).update();
            jejak.catat("cabut_izin_aplikasi", Peran.ADMIN_SISTEM, "aplikasi", id,
                "Mencabut izin aplikasi %s meminta naskah %s-%s/%s".formatted(aplikasi(id).kode(), i.jenis(), i.penerbit(), i.klas()));
            return null;
        });
    }

    // --- The callback secret (INT-31)

    /** Replaces the callback secret and returns the new one; events from now on are signed with it. */
    public String gantiRahasia(UUID id) {
        return jalankan(() -> {
            wajibAktif(id);
            db.sql("update aplikasi set " + Pelaku.UBAH + ", versi_rahasia = versi_rahasia + 1 where id = ?").param(id).update();
            jejak.catat("ganti_rahasia_aplikasi", Peran.ADMIN_SISTEM, "aplikasi", id,
                "Mengganti rahasia callback aplikasi " + aplikasi(id).kode());
            return rahasiaCallback(id);
        });
    }

    /** Derived, not stored: a copy of the database alone does not reveal it (design section 1). */
    public String rahasiaCallback(UUID id) {
        return "cb_" + Base64.getUrlEncoder().withoutPadding().encodeToString(
            hmac(pengaturan.kunciInduk(), id + ":" + aplikasi(id).versiRahasia()));
    }

    static byte[] hmac(String kunci, String isi) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(kunci.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(isi.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    static String sha256(String isi) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(isi.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    // --- Reading

    private static final String SELECT = """
        select a.id, a.kode, a.nama, a.penanggung_jawab_id, o.nama as penanggung_jawab, a.url_callback, a.versi_rahasia,
               a.baca_organisasi, a.baca_bahan, a.dinonaktifkan_pada, a.akun_id
        from aplikasi a join orang o on o.id = a.penanggung_jawab_id""";

    public List<Aplikasi> daftar() {
        return db.sql(SELECT + " order by a.dinonaktifkan_pada is not null, a.nama").query(Aplikasi.class).list();
    }

    public Aplikasi aplikasi(UUID id) {
        return db.sql(SELECT + " where a.id = ?").param(id).query(Aplikasi.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("aplikasi_tidak_ada", "Aplikasi " + id + " tidak ada."));
    }

    public List<Kunci> kunci(UUID id) {
        return db.sql("""
                select id, nama, dibuat_pada, berakhir, dicabut_pada from kunci_aplikasi where aplikasi_id = ?
                order by dicabut_pada nulls first, dibuat_pada desc""").param(id).query(Kunci.class).list();
    }

    public List<Izin> izin(UUID id) {
        return db.sql("select id, jenis, penerbit, klas from izin_aplikasi where aplikasi_id = ? order by jenis, penerbit, klas")
            .param(id).query(Izin.class).list();
    }

    private void wajibAktif(UUID id) {
        db.sql("select id from aplikasi where id = ? for no key update").param(id).query(UUID.class).optional();
        Aplikasi a = aplikasi(id);
        if (a.dinonaktifkanPada() != null) {
            throw new PerubahanDitolak("aplikasi_nonaktif", "Aplikasi " + a.nama() + " sudah dinonaktifkan.");
        }
    }

    private String uraian(UUID id) {
        Aplikasi a = aplikasi(id);
        return "%s (%s), penanggung jawab %s, callback %s, %s membaca data organisasi, %s membaca bahan wawancara".formatted(a.nama(), a.kode(),
            a.penanggungJawab(), a.urlCallback(), a.bacaOrganisasi() ? "boleh" : "tidak boleh", a.bacaBahan() ? "boleh" : "tidak boleh");
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
