package id.ac.tazkia.tatakelola.prodi;

import id.ac.tazkia.tatakelola.bersama.AkunSistem;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PembawaFungsi;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The daily check of accreditation (PRG-32, PRG-34; design A5): for each decision in force, its
 * unit's head and whoever carries quality assurance for the unit are told once at each lead time
 * before it ends; a decision that ended with nothing newer is reported once to the administrators.
 * A unit without a head is an error, logged and told to the administrators, as in Module 5.
 */
@Component
public class PemeriksaProdi {

    private static final Logger LOG = LoggerFactory.getLogger(PemeriksaProdi.class);

    private final JdbcClient db;
    private final Clock jam;
    private final KueriProdi kueri;
    private final KueriOrganisasi organisasi;
    private final PembawaFungsi pembawa;
    private final Pemberitahuan pemberitahuan;
    private final AkunSistem akun;
    private final Jejak jejak;
    private final PengaturanProdi pengaturan;

    PemeriksaProdi(JdbcClient db, Clock jam, KueriProdi kueri, KueriOrganisasi organisasi, PembawaFungsi pembawa,
                   Pemberitahuan pemberitahuan, AkunSistem akun, Jejak jejak, PengaturanProdi pengaturan) {
        this.db = db;
        this.jam = jam;
        this.kueri = kueri;
        this.organisasi = organisasi;
        this.pembawa = pembawa;
        this.pemberitahuan = pemberitahuan;
        this.akun = akun;
        this.jejak = jejak;
        this.pengaturan = pengaturan;
    }

    @Scheduled(cron = "${tatakelola.prodi.jadwal-periksa}")
    void terjadwal() {
        periksa();
    }

    public void periksa() {
        Pelaku.sebagai(akun.penjadwal(), () -> {
            LocalDate t = LocalDate.now(jam);
            for (KueriProdi.Pengingat a : kueri.berlaku(t)) {
                // The nearest lead time already reached is sent once; earlier ones it passed are covered by it,
                // so a decision recorded late gives one reminder, not several at once.
                List<Integer> lewat = pengaturan.pengingatBulan().stream()
                    .filter(bulan -> !t.isBefore(a.sampai().plusDays(1).minusMonths(bulan))).sorted().toList();
                if (!lewat.isEmpty() && !sudah(a.akreditasiId(), lewat.getFirst())) {
                    ingatkan(a, lewat.getFirst(), t);
                    lewat.stream().skip(1).filter(b -> !sudah(a.akreditasiId(), b)).forEach(b -> catat(a.akreditasiId(), b));
                }
            }
            for (KueriProdi.Pengingat a : kueri.kedaluwarsa(t)) {
                if (!sudah(a.akreditasiId(), 0)) {
                    for (UUID admin : admin()) {
                        pemberitahuan.kirimRujukan(admin, "Akreditasi %s (%s) berakhir %s dan belum ada keputusan yang baru."
                            .formatted(a.unit(), a.nomor(), a.sampai()), null);
                    }
                    catat(a.akreditasiId(), 0);
                }
            }
            return null;
        });
    }

    private void ingatkan(KueriProdi.Pengingat a, int bulan, LocalDate t) {
        Set<UUID> penerima = new LinkedHashSet<>();
        Optional<UUID> kepala = organisasi.kepalaUnit(a.unitId(), t);
        if (kepala.isEmpty()) {
            LOG.error("Pengingat akreditasi {}: unit {} tidak memiliki kepala yang tercatat", a.nomor(), a.unit());
            for (UUID admin : admin()) {
                pemberitahuan.kirimRujukan(admin, "Akreditasi %s berakhir %s, tetapi unit %s tidak memiliki kepala yang tercatat."
                    .formatted(a.unit(), a.sampai(), a.unit()), null);
            }
        } else {
            penerima.addAll(db.sql("select orang_id from pelaksana_jabatan(?, ?)").params(kepala.get(), t).query(UUID.class).list());
        }
        try {
            penerima.addAll(pembawa.pembawa("penjaminan_mutu", a.unitId(), t));
        } catch (PembawaFungsi.TanpaPembawa e) {
            // Logged and told to the administrators by PembawaFungsi; the head is still reminded.
        }
        String rujukan = programDariUnit(a.unitId()).map(id -> "prodi:" + id).orElse(null);
        for (UUID orang : penerima) {
            pemberitahuan.kirimRujukan(orang, "Akreditasi %s (%s) berakhir %s, %d bulan lagi. Siapkan reakreditasi."
                .formatted(a.unit(), a.nomor(), a.sampai(), bulan), rujukan);
        }
        jejak.catat("pengingat_akreditasi", "sistem", "akreditasi", a.akreditasiId(),
            "Pengingat %d bulan sebelum %s berakhir, kepada %d orang".formatted(bulan, a.nomor(), penerima.size()));
        catat(a.akreditasiId(), bulan);
    }

    private Optional<UUID> programDariUnit(UUID unit) {
        return db.sql("select id from program_studi where unit_id = ?").param(unit).query(UUID.class).optional();
    }

    private List<UUID> admin() {
        return db.sql("select orang_id from peran_orang where peran = 'admin_organisasi' and dicabut_pada is null")
            .query(UUID.class).list();
    }

    private boolean sudah(UUID akreditasi, int bulan) {
        return db.sql("select exists (select 1 from pengingat_akreditasi where akreditasi_id = ? and bulan = ?)")
            .params(akreditasi, bulan).query(Boolean.class).single();
    }

    private void catat(UUID akreditasi, int bulan) {
        db.sql("insert into pengingat_akreditasi (akreditasi_id, bulan, dikirim_pada) values (?, ?, ?)")
            .params(akreditasi, bulan, OffsetDateTime.now(jam)).update();
    }
}
