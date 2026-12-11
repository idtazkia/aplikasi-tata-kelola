package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.AkunSistem;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The daily check (ACT-31, ACT-41; design section 5): an activity that became overdue is notified
 * to whoever exercises its unit's head position (ORG-07d), a follow-up past its due date to whoever
 * exercises its owner position. Each is notified once. A unit with no head recorded, or a head
 * position nobody exercises, is an error: logged, and the administrators are told the head is
 * missing; nobody receives the notice in the head's place.
 */
@Component
public class PemeriksaKegiatan {

    private static final Logger LOG = LoggerFactory.getLogger(PemeriksaKegiatan.class);

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final KueriKegiatan kueri;
    private final KueriOrganisasi organisasi;
    private final Pemberitahuan pemberitahuan;
    private final AkunSistem akun;
    private final Jejak jejak;

    PemeriksaKegiatan(JdbcClient db, PlatformTransactionManager tm, Clock jam, KueriKegiatan kueri,
                      KueriOrganisasi organisasi, Pemberitahuan pemberitahuan, AkunSistem akun, Jejak jejak) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.kueri = kueri;
        this.organisasi = organisasi;
        this.pemberitahuan = pemberitahuan;
        this.akun = akun;
        this.jejak = jejak;
    }

    @Scheduled(cron = "${tatakelola.kegiatan.jadwal-periksa}")
    void terjadwal() {
        periksa();
    }

    /** Runs the check as the scheduler's system account; tests call it directly. */
    public void periksa() {
        Pelaku.sebagai(akun.penjadwal(), () -> {
            LocalDate t = LocalDate.now(jam);
            for (KueriKegiatan.Ringkas k : kueri.terlambat(t)) {
                transaksi.executeWithoutResult(tx -> terlambat(k, t));
            }
            for (KueriKegiatan.TindakLanjut x : lewatTenggat(t)) {
                transaksi.executeWithoutResult(tx -> lewatTenggat(x, t));
            }
            return null;
        });
    }

    private void terlambat(KueriKegiatan.Ringkas k, LocalDate t) {
        if (sudah("kegiatan_id", k.id(), "terlambat")) {
            return;
        }
        Optional<UUID> kepala = organisasi.kepalaUnit(k.unitId(), t);
        List<UUID> penerima = kepala.map(j -> pelaksana(j, t)).orElse(List.of());
        if (penerima.isEmpty()) {
            String sebab = kepala.isEmpty() ? "tidak memiliki kepala unit yang tercatat"
                : "kepala unitnya tidak dijalankan siapa pun hari ini";
            LOG.error("Pemberitahuan kegiatan terlambat {} tidak terkirim: unit {} {}", k.id(), k.unit(), sebab);
            for (UUID admin : adminOrganisasi()) {
                pemberitahuan.kirimRujukan(admin, "Kegiatan %s terlambat dilengkapi, tetapi unit %s %s."
                    .formatted(k.judul(), k.unit(), sebab), "kegiatan:" + k.id());
            }
            jejak.catat("peringatan_tanpa_kepala", "sistem", "kegiatan", k.id(),
                "Unit " + k.unit() + " " + sebab + "; kegiatan " + k.judul() + " terlambat dilengkapi");
        } else {
            for (UUID orang : penerima) {
                pemberitahuan.kirimRujukan(orang, "Bukti kegiatan %s (%s) belum lengkap melewati batas waktunya."
                    .formatted(k.judul(), k.unit()), "kegiatan:" + k.id());
            }
            jejak.catat("peringatan_terlambat", "sistem", "kegiatan", k.id(),
                "Kegiatan " + k.judul() + " terlambat dilengkapi; kepala unit " + k.unit() + " diberi tahu");
        }
        catat("kegiatan_id", k.id(), "terlambat");
    }

    private void lewatTenggat(KueriKegiatan.TindakLanjut x, LocalDate t) {
        if (sudah("tindak_lanjut_id", x.id(), "lewat_tenggat")) {
            return;
        }
        List<UUID> penerima = pelaksana(x.jabatanId(), t);
        if (penerima.isEmpty()) {
            LOG.error("Pemberitahuan tindak lanjut {} tidak terkirim: jabatan {} tidak dijalankan siapa pun", x.id(), x.jabatan());
            for (UUID admin : adminOrganisasi()) {
                pemberitahuan.kirimRujukan(admin, "Tindak lanjut %s lewat tenggat, tetapi jabatan %s tidak dijalankan siapa pun."
                    .formatted(x.uraian(), x.jabatan()), "tindak_lanjut:" + x.id());
            }
        } else {
            for (UUID orang : penerima) {
                pemberitahuan.kirimRujukan(orang, "Tindak lanjut %s dari kegiatan %s lewat tenggat %s."
                    .formatted(x.uraian(), x.kegiatan(), x.tenggat()), "tindak_lanjut:" + x.id());
            }
        }
        jejak.catat("peringatan_tenggat", "sistem", "tindak_lanjut", x.id(), "Tindak lanjut " + x.uraian() + " lewat tenggat");
        catat("tindak_lanjut_id", x.id(), "lewat_tenggat");
    }

    private List<KueriKegiatan.TindakLanjut> lewatTenggat(LocalDate t) {
        return db.sql("select id from tindak_lanjut where status = 'terbuka' and tenggat < ?").param(t)
            .query(UUID.class).list().stream().map(kueri::tindakLanjut).toList();
    }

    private List<UUID> pelaksana(UUID jabatan, LocalDate t) {
        return db.sql("select orang_id from pelaksana_jabatan(?, ?)").params(jabatan, t).query(UUID.class).list();
    }

    private List<UUID> adminOrganisasi() {
        return db.sql("select orang_id from peran_orang where peran = 'admin_organisasi' and dicabut_pada is null")
            .query(UUID.class).list();
    }

    private boolean sudah(String kolom, UUID id, String jenis) {
        return db.sql("select exists (select 1 from peringatan_kegiatan where " + kolom + " = ? and jenis = ?)")
            .params(id, jenis).query(Boolean.class).single();
    }

    private void catat(String kolom, UUID id, String jenis) {
        db.sql("insert into peringatan_kegiatan (id, " + kolom + ", jenis, dikirim_pada) values (?, ?, ?, ?)")
            .params(Uuid7.baru(), id, jenis, OffsetDateTime.now(jam)).update();
    }
}
