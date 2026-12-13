package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Decides whether a Google identity may sign in (ACC-02 to ACC-05, ACC-15; design, section 1),
 * and links it to an account. Checks run in a fixed order; the first failure refuses. A refusal
 * is recorded outside the decision's transaction, so that rolling back the decision keeps it.
 */
@Service
public class LayananMasuk {

    /** The claims of a verified ID token that the decision needs. {@code hd} is Google's hosted domain. */
    public record Klaim(String subjek, String email, boolean terverifikasi, String hd) {}

    private record AkunTercatat(UUID id, UUID orangId, String email, String jenis) {}

    private record OrangTercatat(UUID id, String nama, String jenis, UUID akunId) {}

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Jejak jejak;
    private final PengaturanAkses pengaturan;
    private final Clock jam;

    LayananMasuk(JdbcClient db, PlatformTransactionManager tm, Jejak jejak, PengaturanAkses pengaturan, Clock jam) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jejak = jejak;
        this.pengaturan = pengaturan;
        this.jam = jam;
    }

    /** The account admitted for {@code klaim}; refused with {@link MasukDitolak}. */
    public UUID terima(Klaim klaim) {
        try {
            return transaksi.execute(tx -> putuskan(klaim));
        } catch (MasukDitolak d) {
            jejak.catatDitolak(klaim.email(), "Masuk ditolak (" + d.kode + "), subjek Google " + klaim.subjek());
            throw d;
        }
    }

    private UUID putuskan(Klaim k) {
        if (!k.terverifikasi() || k.email() == null) {
            throw new MasukDitolak("email_belum_terverifikasi");
        }
        String email = k.email().toLowerCase(Locale.ROOT);
        String domainEmail = email.substring(email.indexOf('@') + 1);
        if (!pengaturan.domainDiizinkan(k.hd()) || !pengaturan.domainDiizinkan(domainEmail)) {
            throw new MasukDitolak("domain_tidak_diizinkan");
        }
        Optional<AkunTercatat> akun = db.sql("""
                select a.id, a.orang_id, o.email, o.jenis
                from akun a left join orang o on o.id = a.orang_id
                where a.subjek = ?""")
            .param(k.subjek()).query(AkunTercatat.class).optional();
        Optional<OrangTercatat> orang = db.sql("""
                select o.id, o.nama, o.jenis, a.id as akun_id
                from orang o left join akun a on a.orang_id = o.id
                where o.email = ?""")
            .param(email).query(OrangTercatat.class).optional();
        boolean pegawai = orang.isPresent() && orang.get().jenis().equals("pegawai");

        if (akun.isPresent() && akun.get().orangId() != null) {
            AkunTercatat a = akun.get();
            if (!email.equals(a.email())) {
                throw new MasukDitolak("akun_tidak_cocok");
            }
            if (!a.jenis().equals("pegawai")) {
                throw new MasukDitolak("bukan_pegawai");
            }
            return masukSebagaiOrang(a.id(), orang.orElseThrow(), email);
        }
        if (pegawai) {
            OrangTercatat o = orang.get();
            if (o.akunId() != null) {
                throw new MasukDitolak("akun_tidak_cocok");
            }
            UUID id;
            if (akun.isPresent()) {
                // The installation account, now that its email is an employee (design A1).
                id = akun.get().id();
                db.sql("update akun set orang_id = ? where id = ?").params(o.id(), id).update();
            } else {
                id = buatAkun(k.subjek(), o.id(), false);
            }
            return masukSebagaiOrang(id, o, email);
        }
        if (pengaturan.adminAwal(email) && orang.isEmpty() && !adaAdminSistem()) {
            return masukSebagaiInstalasi(akun.map(AkunTercatat::id), k.subjek());
        }
        if (pengaturan.adminAwal(email) && orang.isEmpty()) {
            throw new MasukDitolak("instalasi_berakhir");
        }
        throw new MasukDitolak(akun.isPresent() ? "akun_tidak_cocok" : "bukan_pegawai");
    }

    private UUID masukSebagaiOrang(UUID akun, OrangTercatat orang, String email) {
        boolean diblokir = db.sql("select exists (select 1 from blokir_masuk where orang_id = ? and sampai is null)")
            .param(orang.id()).query(Boolean.class).single();
        if (diblokir) {
            throw new MasukDitolak("diblokir");
        }
        if (pengaturan.adminAwal(email) && !adaAdminSistem()) {
            UUID hibah = Uuid7.baru();
            db.sql("""
                    insert into peran_orang (id, orang_id, peran, diberikan_pada, diberikan_oleh, alasan_beri)
                    values (?, ?, ?, ?, null, 'Administrator awal menurut konfigurasi instalasi')""")
                .params(hibah, orang.id(), Peran.ADMIN_SISTEM.kode(), OffsetDateTime.now(jam)).update();
            jejak.catatKonfigurasi("beri_peran", "peran_orang", hibah,
                "Memberi peran administrator sistem kepada " + orang.nama() + " menurut konfigurasi instalasi");
        }
        jejak.catatOleh(akun, "masuk", "Masuk: " + orang.nama());
        return akun;
    }

    private UUID masukSebagaiInstalasi(Optional<UUID> akun, String subjek) {
        if (akun.isEmpty() && db.sql("select exists (select 1 from akun where instalasi)")
                .query(Boolean.class).single()) {
            throw new MasukDitolak("akun_tidak_cocok");
        }
        UUID id = akun.orElseGet(() -> buatAkun(subjek, null, true));
        jejak.catatOleh(id, "masuk", "Masuk: administrator instalasi");
        return id;
    }

    private UUID buatAkun(String subjek, UUID orang, boolean instalasi) {
        UUID id = Uuid7.baru();
        db.sql("insert into akun (id, subjek, orang_id, instalasi, dibuat_pada) values (?, ?, ?, ?, ?)")
            .params(id, subjek, orang, instalasi, OffsetDateTime.now(jam)).update();
        return id;
    }

    private boolean adaAdminSistem() {
        return db.sql("select exists (select 1 from peran_orang where peran = ? and dicabut_pada is null)")
            .param(Peran.ADMIN_SISTEM.kode()).query(Boolean.class).single();
    }
}
