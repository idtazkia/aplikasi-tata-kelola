package id.ac.tazkia.tatakelola.integrasi;

import id.ac.tazkia.tatakelola.bahan.PengamatBahan;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PengamatOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

/**
 * Events for other applications (INT-30 to INT-34, INT-44; design section 4): written to the outbox
 * in the transaction that causes them, sent from there over HTTPS. The stored body is what every
 * attempt sends.
 */
@Service
public class LayananPeristiwa implements PengamatOrganisasi, PengamatBahan {

    private static final Logger LOG = LoggerFactory.getLogger(LayananPeristiwa.class);

    private record Menunggu(UUID id, UUID aplikasiId, String urlCallback, String isi, int percobaan) {
    }

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final Pemberitahuan pemberitahuan;
    private final KueriPermintaan kueri;
    private final LayananAplikasi aplikasi;
    private final PengaturanIntegrasi pengaturan;
    private final ObjectMapper json;
    private final HttpClient http;

    LayananPeristiwa(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, Pemberitahuan pemberitahuan,
                     KueriPermintaan kueri, LayananAplikasi aplikasi, PengaturanIntegrasi pengaturan, ObjectMapper json) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.pemberitahuan = pemberitahuan;
        this.kueri = kueri;
        this.aplikasi = aplikasi;
        this.pengaturan = pengaturan;
        this.json = json;
        // A redirect would carry the signed body to an address nobody registered.
        this.http = HttpClient.newBuilder().connectTimeout(pengaturan.batasWaktu())
            .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    // --- Writing, inside the transaction that causes the event

    /** The request reached {@code status}: ditandatangani, ditolak or dicabut. Called after its row is updated. */
    void naskah(UUID permintaan, String status) {
        UUID a = db.sql("select aplikasi_id from permintaan_naskah where id = ?").param(permintaan).query(UUID.class).single();
        tulis(a, permintaan, "naskah." + status, Map.of("naskah", kueri.naskah(permintaan)));
    }

    @Override
    public void berubah(List<String> jenis, LocalDate berlaku) {
        for (UUID a : db.sql("select id from aplikasi where baca_organisasi and dinonaktifkan_pada is null")
                .query(UUID.class).list()) {
            Map<String, Object> isi = new LinkedHashMap<>();
            isi.put("berlaku", berlaku);
            isi.put("jenis", jenis);
            tulis(a, null, "organisasi.berubah", isi);
        }
    }

    @Override
    public void berubah(PengamatBahan.Berubah b) {
        String peristiwa = "bahan-wawancara." + (b.status().equals("ditarik") ? "ditarik" : b.versi() == 1 ? "terbit" : "diganti");
        for (UUID a : db.sql("select id from aplikasi where baca_bahan and dinonaktifkan_pada is null").query(UUID.class).list()) {
            tulis(a, null, peristiwa, Map.of("bahan", b));
        }
    }

    private void tulis(UUID aplikasiId, UUID permintaan, String peristiwa, Map<String, Object> isi) {
        UUID id = Uuid7.baru();
        OffsetDateTime kini = OffsetDateTime.now(jam);
        Map<String, Object> badan = new LinkedHashMap<>();
        badan.put("id", id);
        badan.put("peristiwa", peristiwa);
        badan.put("waktu", kini);
        badan.putAll(isi);
        db.sql("""
                insert into peristiwa_aplikasi (id, aplikasi_id, permintaan_id, peristiwa, isi, status, percobaan, kirim_pada)
                values (?, ?, ?, ?, ?, 'menunggu', 0, ?)""")
            .params(id, aplikasiId, permintaan, peristiwa, json.writeValueAsString(badan), kini).update();
    }

    // --- Sending

    /** Sends what is due, oldest first. An application that fails is left for its next interval. */
    void kirimMenunggu() {
        Set<UUID> gagal = new HashSet<>();
        for (Menunggu m : db.sql("""
                select e.id, e.aplikasi_id, a.url_callback, e.isi, e.percobaan
                from peristiwa_aplikasi e join aplikasi a on a.id = e.aplikasi_id
                where e.status = 'menunggu' and e.kirim_pada <= ? and a.dinonaktifkan_pada is null
                order by e.dibuat_pada, e.id limit 100""").param(OffsetDateTime.now(jam)).query(Menunggu.class).list()) {
            if (!gagal.contains(m.aplikasiId()) && ambil(m) && !kirim(m)) {
                gagal.add(m.aplikasiId());
            }
        }
    }

    /**
     * Claims one attempt by moving the next one forward: another instance then finds nothing due,
     * and an attempt cut off by a restart is made again at its interval.
     */
    private boolean ambil(Menunggu m) {
        return db.sql("update peristiwa_aplikasi set " + Pelaku.UBAH + """
                , percobaan = percobaan + 1, kirim_pada = ? where id = ? and status = 'menunggu' and percobaan = ?""")
            .params(OffsetDateTime.now(jam).plus(jeda(m.percobaan())), m.id(), m.percobaan()).update() == 1;
    }

    private java.time.Duration jeda(int percobaanSebelumnya) {
        List<java.time.Duration> j = pengaturan.jedaKirim();
        return j.get(Math.min(percobaanSebelumnya, j.size() - 1));
    }

    private boolean kirim(Menunggu m) {
        String galat = panggil(m);
        if (galat == null) {
            db.sql("update peristiwa_aplikasi set " + Pelaku.UBAH + ", status = 'terkirim', terkirim_pada = ?, galat = null where id = ?")
                .params(OffsetDateTime.now(jam), m.id()).update();
            return true;
        }
        boolean terakhir = m.percobaan() + 1 > pengaturan.jedaKirim().size();
        LayananAplikasi.Aplikasi a = aplikasi.aplikasi(m.aplikasiId());
        LOG.error("Pengiriman peristiwa {} ke aplikasi {} gagal (percobaan {}): {}", m.id(), a.kode(), m.percobaan() + 1, galat);
        transaksi.executeWithoutResult(tx -> {
            db.sql("update peristiwa_aplikasi set " + Pelaku.UBAH + ", status = ?, galat = ? where id = ?")
                .params(terakhir ? "gagal" : "menunggu", galat, m.id()).update();
            if (terakhir) {
                beriTahuAdministrator("Peristiwa untuk aplikasi %s gagal dikirim sesudah %d percobaan: %s. Kirim ulang dari halaman Permintaan naskah."
                    .formatted(a.nama(), m.percobaan() + 1, galat), null);
            }
        });
        return false;
    }

    /** One attempt; null when the receiver answered 2xx, otherwise what went wrong. */
    private String panggil(Menunggu m) {
        long waktu = jam.instant().getEpochSecond();
        String tanda = HexFormat.of().formatHex(
            LayananAplikasi.hmac(aplikasi.rahasiaCallback(m.aplikasiId()), waktu + "." + m.isi()));
        HttpRequest r = HttpRequest.newBuilder(URI.create(m.urlCallback())).timeout(pengaturan.batasWaktu())
            .header("Content-Type", "application/json; charset=UTF-8")
            .header("X-TataKelola-Delivery", m.id().toString())
            .header("X-TataKelola-Timestamp", Long.toString(waktu))
            .header("X-TataKelola-Signature", "sha256=" + tanda)
            .POST(HttpRequest.BodyPublishers.ofString(m.isi(), StandardCharsets.UTF_8)).build();
        try {
            int kode = http.send(r, HttpResponse.BodyHandlers.discarding()).statusCode();
            return kode >= 200 && kode < 300 ? null : "penerima menjawab " + kode;
        } catch (IOException e) {
            return e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "pengiriman terputus karena aplikasi berhenti";
        }
    }

    /** Sends a failed event again, from the page (INT-32). */
    public void kirimUlang(UUID id) {
        transaksi.executeWithoutResult(tx -> {
            int n = db.sql("update peristiwa_aplikasi set " + Pelaku.UBAH + """
                    , status = 'menunggu', percobaan = 0, kirim_pada = ? where id = ? and status = 'gagal'""")
                .params(OffsetDateTime.now(jam), id).update();
            if (n == 0) {
                throw new PerubahanDitolak("peristiwa_tidak_gagal", "Pemberitahuan ini tidak sedang gagal.");
            }
            jejak.catat("kirim_ulang_peristiwa", Peran.ADMIN_ORGANISASI, "peristiwa_aplikasi", id,
                "Mengirim ulang peristiwa " + id + " ke aplikasi penerimanya");
        });
    }

    /** Tells every administrator of organization data; {@code rujukan} may be null. */
    void beriTahuAdministrator(String teks, String rujukan) {
        for (UUID o : db.sql("select orang_id from peran_orang where peran = ? and dicabut_pada is null")
                .param(Peran.ADMIN_ORGANISASI.kode()).query(UUID.class).list()) {
            pemberitahuan.kirimRujukan(o, teks, rujukan);
        }
    }
}
