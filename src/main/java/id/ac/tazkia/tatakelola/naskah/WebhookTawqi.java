package id.ac.tazkia.tatakelola.naskah;

import id.ac.tazkia.tatakelola.bersama.AkunSistem;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Tawqi's webhook and the poll (DEC-14; design section 2). The body is only a trigger: the
 * status is read back from Tawqi. Both act as the Tawqi system account.
 */
@RestController
public class WebhookTawqi {

    private static final Logger LOG = LoggerFactory.getLogger(WebhookTawqi.class);

    private final LayananPengajuan layanan;
    private final AkunSistem akun;
    private final JdbcClient db;
    private final ObjectMapper json;
    private final Clock jam;
    private final byte[] rahasia;

    WebhookTawqi(LayananPengajuan layanan, AkunSistem akun, JdbcClient db, ObjectMapper json, Clock jam,
                 PengaturanNaskah.Tawqi pengaturan) {
        this.layanan = layanan;
        this.akun = akun;
        this.db = db;
        this.json = json;
        this.jam = jam;
        this.rahasia = pengaturan.rahasiaWebhook().getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping("/tawqi/webhook")
    ResponseEntity<Void> terima(@RequestBody byte[] isi,
                                @RequestHeader(name = "X-Tawqi-Signature", required = false) String tanda,
                                @RequestHeader(name = "X-Tawqi-Delivery", required = false) String kiriman) {
        if (tanda == null || kiriman == null || kiriman.isBlank() || !sah(isi, tanda)) {
            LOG.error("Webhook Tawqi ditolak: tanda tangan HMAC tidak ada atau tidak cocok (kiriman {})", kiriman);
            return ResponseEntity.status(401).build();
        }
        JsonNode badan = json.readTree(isi);
        String dokumen = badan.path("documentId").asString(null);
        if (dokumen == null || dokumen.isBlank()) {
            LOG.error("Webhook Tawqi {} tanpa documentId", kiriman);
            return ResponseEntity.badRequest().build();
        }
        boolean selesai = Pelaku.sebagai(akun.tawqi(), () -> {
            int baru = db.sql("""
                    insert into kiriman_tawqi (id, diterima_pada, dokumen_tawqi_id, status) values (?, ?, ?, ?)
                    on conflict (id) do nothing""")
                .params(kiriman, OffsetDateTime.now(jam), dokumen, badan.path("status").asString("")).update();
            if (baru == 0) {
                return true;
            }
            try {
                layanan.tangani(dokumen, "kiriman " + kiriman);
                return true;
            } catch (RuntimeException e) {
                // Released so that Tawqi's retry is handled, not dropped as a duplicate.
                db.sql("delete from kiriman_tawqi where id = ?").param(kiriman).update();
                LOG.error("Webhook Tawqi {} untuk dokumen {} gagal ditangani: {}", kiriman, dokumen, e.getMessage(), e);
                return false;
            }
        });
        return selesai ? ResponseEntity.ok().build() : ResponseEntity.internalServerError().build();
    }

    /** Submissions left waiting, checked with Tawqi (DEC-14). The schedule "-" turns it off. */
    @Scheduled(cron = "${tatakelola.tawqi.jadwal-periksa}")
    void periksa() {
        Pelaku.sebagai(akun.tawqi(), () -> {
            layanan.periksaTertunda();
            layanan.cobaSemua();
            return null;
        });
    }

    private boolean sah(byte[] isi, String tanda) {
        if (!tanda.startsWith("sha256=")) {
            return false;
        }
        byte[] diharapkan = hmac(rahasia, isi);
        byte[] diterima;
        try {
            diterima = HexFormat.of().parseHex(tanda.substring("sha256=".length()));
        } catch (IllegalArgumentException e) {
            return false;
        }
        return MessageDigest.isEqual(diharapkan, diterima);
    }

    /** HMAC-SHA256 of the body under the webhook secret; public for the stand-in Tawqi of the tests. */
    public static byte[] hmac(byte[] kunci, byte[] isi) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(kunci, "HmacSHA256"));
            return mac.doFinal(isi);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException(e);
        }
    }
}
