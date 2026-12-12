package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Personal API tokens (ACT-81; Module 5 design section 12): made by a person for themselves,
 * named, with an end date, shown once, stored as SHA-256 only, revocable. A token acts with its
 * person's rights on the day of each request.
 */
@Service
public class LayananToken {

    /** A token as listed to its owner; the secret is never read back. */
    public record Token(UUID id, String nama, OffsetDateTime dibuatPada, LocalDate berakhir, OffsetDateTime dicabutPada) {
    }

    /** The token a request came through. */
    record Pemakai(UUID akunId, String nama) {
    }

    private static final String AWALAN = "tk_";

    private final JdbcClient db;
    private final Clock jam;
    private final Jejak jejak;
    private final PengaturanApi pengaturan;
    private final SecureRandom acak = new SecureRandom();

    LayananToken(JdbcClient db, Clock jam, Jejak jejak, PengaturanApi pengaturan) {
        this.db = db;
        this.jam = jam;
        this.jejak = jejak;
        this.pengaturan = pengaturan;
    }

    /** Makes a token for the acting person and returns its secret, which is not kept. */
    public String buat(String nama, LocalDate berakhir) {
        UUID orang = orangPelaku();
        LocalDate t = LocalDate.now(jam);
        if (nama == null || nama.isBlank()) {
            throw new PerubahanDitolak("token_nama_wajib", "Nama token wajib diisi.");
        }
        if (berakhir == null || !berakhir.isAfter(t) || berakhir.isAfter(t.plusDays(pengaturan.tokenMaksHari()))) {
            throw new PerubahanDitolak("token_berakhir_sah",
                "Tanggal berakhir token wajib diisi, sesudah hari ini dan paling lambat %d hari lagi."
                    .formatted(pengaturan.tokenMaksHari()));
        }
        byte[] b = new byte[32];
        acak.nextBytes(b);
        String rahasia = AWALAN + Base64.getUrlEncoder().withoutPadding().encodeToString(b);
        UUID id = Uuid7.baru();
        try {
            db.sql("insert into token_api (id, orang_id, nama, hash, berakhir) values (?, ?, ?, ?, ?)")
                .params(id, orang, nama.strip(), hash(rahasia), berakhir).update();
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
        jejak.catat("buat_token", "pribadi", "token_api", id, "Membuat token API " + nama.strip() + " berakhir " + berakhir);
        return rahasia;
    }

    public void cabut(UUID id) {
        UUID orang = orangPelaku();
        int n = db.sql("update token_api set " + Pelaku.UBAH + ", dicabut_pada = ? where id = ? and orang_id = ? and dicabut_pada is null")
            .params(OffsetDateTime.now(jam), id, orang).update();
        if (n == 0) {
            throw new PerubahanDitolak("token_tidak_aktif", "Token ini tidak ada atau sudah dicabut.");
        }
        jejak.catat("cabut_token", "pribadi", "token_api", id, "Mencabut token API");
    }

    public List<Token> milik() {
        return db.sql("""
                select id, nama, dibuat_pada, berakhir, dicabut_pada from token_api where orang_id = ?
                order by dicabut_pada nulls first, dibuat_pada desc""").param(orangPelaku()).query(Token.class).list();
    }

    /** The account a presented secret acts as: active, not past its end date, of a person with an account. */
    Optional<Pemakai> pemakai(String rahasia) {
        if (rahasia == null || !rahasia.startsWith(AWALAN)) {
            return Optional.empty();
        }
        return db.sql("""
                select a.id as akun_id, t.nama from token_api t join akun a on a.orang_id = t.orang_id
                where t.hash = ? and t.dicabut_pada is null and t.berakhir >= ?""")
            .params(hash(rahasia), LocalDate.now(jam)).query(Pemakai.class).optional();
    }

    private UUID orangPelaku() {
        return db.sql("select orang_id from akun where id = ? and orang_id is not null").param(Pelaku.wajib())
            .query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("token_tanpa_orang", "Token API hanya dibuat oleh pegawai, untuk dirinya sendiri."));
    }

    static String hash(String rahasia) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(rahasia.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
