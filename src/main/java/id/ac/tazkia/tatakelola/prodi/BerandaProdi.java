package id.ac.tazkia.tatakelola.prodi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.SumberAcara;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Home page: accreditations that end (HOM-10, HOM-20). The lead time is the longest of the
 * reminders (PRG-32), since a reaccreditation takes longer than the home page looks ahead.
 */
@Component
class BerandaProdi implements SumberTugas, SumberAcara {

    private final JdbcClient db;
    private final KueriProdi kueri;
    private final PengaturanProdi pengaturan;

    BerandaProdi(JdbcClient db, KueriProdi kueri, PengaturanProdi pengaturan) {
        this.db = db;
        this.kueri = kueri;
        this.pengaturan = pengaturan;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        LocalDate pengingat = t.plusMonths(Collections.max(pengaturan.pengingatBulan()));
        List<Tugas> hasil = new ArrayList<>();
        for (KueriProdi.Pengingat a : kueri.berlaku(t)) {
            if (!a.sampai().isAfter(pengingat) && penanggung(p, a.unitId(), t)) {
                hasil.add(new Tugas(SumberTugas.Jenis.mutu, "Siapkan reakreditasi " + a.unit(), "Akreditasi " + a.nomor() + " berakhir", a.sampai(), tautan(a.unitId())));
            }
        }
        for (KueriProdi.Pengingat a : kueri.kedaluwarsa(t)) {
            if (p.boleh(Izin.KELOLA_PRODI) || penanggung(p, a.unitId(), t)) {
                hasil.add(new Tugas(SumberTugas.Jenis.mutu, "Akreditasi " + a.unit() + " sudah berakhir", a.nomor() + ", belum ada keputusan yang baru", a.sampai(),
                    tautan(a.unitId())));
            }
        }
        return hasil;
    }

    @Override
    public List<Acara> acara(LocalDate dari, LocalDate sampai) {
        return db.sql("""
                select a.unit_id, (select nama from nama_unit_pada(a.unit_id, upper(a.berlaku) - 1)) as unit, upper(a.berlaku) - 1 as sampai
                from akreditasi a
                where upper(a.berlaku) - 1 between ? and ? and not exists (select 1 from akreditasi g where g.menggantikan_id = a.id)
                order by sampai""").params(dari, sampai)
            .query((rs, i) -> new Acara(SumberAcara.Jenis.akreditasi, rs.getObject("sampai", LocalDate.class), rs.getObject("sampai", LocalDate.class),
                "Akreditasi berakhir", rs.getObject("unit_id", UUID.class), rs.getString("unit"), null,
                tautan(rs.getObject("unit_id", UUID.class)))).list();
    }

    /** The unit's head, or whoever carries quality assurance for it: those the reminder goes to. */
    private boolean penanggung(Pengguna p, UUID unit, LocalDate t) {
        return p.orangId() != null && db.sql("""
                select :orang in (select orang_id from pelaksana_jabatan(kepala_unit_pada(:unit, :t), :t))
                    or :orang in (select orang_id from pembawa_fungsi('penjaminan_mutu', :unit, :t))""")
            .param("orang", p.orangId()).param("unit", unit).param("t", t).query(Boolean.class).single();
    }

    /** The program's page; the institution's accreditation has its own. */
    private String tautan(UUID unit) {
        return db.sql("select id from program_studi where unit_id = ?").param(unit).query(UUID.class).optional()
            .map(id -> "/prodi/" + id).orElse("/akreditasi-institusi");
    }
}
