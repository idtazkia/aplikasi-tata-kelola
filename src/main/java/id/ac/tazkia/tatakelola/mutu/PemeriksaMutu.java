package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.AkunSistem;
import id.ac.tazkia.tatakelola.bersama.HariKerja;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The daily check of the Quality cycle: a finding with no RTL after the working days allowed
 * (QC-28) is notified once to the auditee's head and quality assurance; an RTM whose meeting has
 * started has its inputs frozen (B6).
 */
@Component
class PemeriksaMutu {

    private static final Logger LOG = LoggerFactory.getLogger(PemeriksaMutu.class);

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final KueriMutu kueri;
    private final LayananMutu mutu;
    private final HariKerja hariKerja;
    private final Pemberitahuan pemberitahuan;
    private final AkunSistem akun;
    private final PengaturanMutu pengaturan;

    PemeriksaMutu(JdbcClient db, PlatformTransactionManager tm, Clock jam, KueriMutu kueri, LayananMutu mutu, HariKerja hariKerja,
                  Pemberitahuan pemberitahuan, AkunSistem akun, PengaturanMutu pengaturan) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.kueri = kueri;
        this.mutu = mutu;
        this.hariKerja = hariKerja;
        this.pemberitahuan = pemberitahuan;
        this.akun = akun;
        this.pengaturan = pengaturan;
    }

    @Scheduled(cron = "${tatakelola.mutu.jadwal-periksa}")
    void terjadwal() {
        periksa();
    }

    /** Runs the check as the scheduler's system account; tests call it directly. */
    public void periksa() {
        Pelaku.sebagai(akun.penjadwal(), () -> {
            LocalDate t = LocalDate.now(jam);
            for (KueriMutu.Temuan x : kueri.tanpaRtl(t)) {
                transaksi.executeWithoutResult(tx -> tanpaRtl(x, t));
            }
            List<UUID> mulai = db.sql("""
                    select r.kegiatan_id from rtm r join kegiatan k on k.id = r.kegiatan_id
                    where r.dibekukan_pada is null and k.dibatalkan_pada is null and k.mulai <= ? order by k.mulai""")
                .param(t).query(UUID.class).list();
            for (UUID r : mulai) {
                transaksi.executeWithoutResult(tx -> mutu.bekukanSekarang(r));
            }
            return null;
        });
    }

    private void tanpaRtl(KueriMutu.Temuan x, LocalDate t) {
        HariKerja.Hasil batas = hariKerja.tambah(x.laporanFinalPada(), pengaturan.hariRtl());
        if (batas.tahunTanpaLibur() != null) {
            masalah("libur:" + batas.tahunTanpaLibur(), "Hari libur tahun %d belum ditetapkan; batas RTL temuan audit tidak dapat dihitung."
                .formatted(batas.tahunTanpaLibur()), admin(), null);
            return;
        }
        if (!batas.tanggal().isBefore(t)) {
            return;
        }
        Set<UUID> penerima = new LinkedHashSet<>(kueri.pelaksanaKepala(kueri.auditi(x.auditiId()).unitId(), t));
        penerima.addAll(kueri.pembawaMutu(t));
        masalah("rtl:" + x.id(), "Temuan %s (%s) belum memiliki RTL; batasnya %s.".formatted(x.kode(), x.unit(), batas.tanggal()),
            List.copyOf(penerima), "temuan:" + x.id());
    }

    private void masalah(String kunci, String pesan, List<UUID> penerima, String rujukan) {
        int baru = db.sql("insert into masalah_mutu (kunci, dikirim_tanggal) values (?, ?) on conflict (kunci) do nothing")
            .params(kunci, LocalDate.now(jam)).update();
        if (baru == 0) {
            return;
        }
        LOG.error(pesan);
        for (UUID o : penerima) {
            pemberitahuan.kirimRujukan(o, pesan, rujukan);
        }
    }

    private List<UUID> admin() {
        return db.sql("select orang_id from peran_orang where peran = 'admin_organisasi' and dicabut_pada is null order by orang_id")
            .query(UUID.class).list();
    }
}
