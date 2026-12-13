package id.ac.tazkia.tatakelola.strategi;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Home page: unit plans to decide on or to revise, and indicators whose value is due (Module 13, UI-12). */
@Component
class BerandaStrategi implements SumberTugas {

    private record Rencana(UUID id, String kode, UUID unitId, String status, String catatanKembali) {
    }

    private record Nilai(String indikatorKode, String nama, UUID unitId, String periode) {
    }

    private final JdbcClient db;
    private final KueriStrategi kueri;

    BerandaStrategi(JdbcClient db, KueriStrategi kueri) {
        this.db = db;
        this.kueri = kueri;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        if (p.orangId() == null) {
            return List.of();
        }
        List<Tugas> hasil = new ArrayList<>();
        for (Rencana r : db.sql("""
                select v.id, r.kode, r.unit_id, v.status, v.catatan_kembali from versi_rencana v join rencana r on r.id = v.rencana_id
                where r.jenis = 'renop' and (v.status = 'diajukan' or (v.status = 'draf' and v.catatan_kembali is not null))
                order by v.diajukan_pada, r.kode""").query(Rencana.class).list()) {
            String tautan = "/strategi/versi/" + r.id();
            if (r.status().equals("draf")) {
                if (kueri.kepala(p.akunId(), r.unitId())) {
                    hasil.add(new Tugas(SumberTugas.Jenis.rencana, "Perbaiki rencana operasional " + r.kode(),
                        "Dikembalikan: " + r.catatanKembali(), null, tautan));
                }
            } else if (kueri.indukDari(r.unitId(), t).filter(induk -> kueri.kepala(p.akunId(), induk)).isPresent()) {
                hasil.add(new Tugas(SumberTugas.Jenis.persetujuan, "Setujui rencana operasional " + r.kode(),
                    kueri.namaUnit(r.unitId(), t), null, tautan));
            }
        }
        for (Nilai n : perluNilai(p.orangId(), t)) {
            if (kueri.periode(n.indikatorKode(), n.periode()).akhir().isBefore(t) && belumAda(n)) {
                hasil.add(new Tugas(SumberTugas.Jenis.rencana, "Laporkan capaian " + n.indikatorKode() + " periode " + n.periode(),
                    n.nama() + ", " + kueri.namaUnit(n.unitId(), t), null, "/strategi/indikator/" + n.indikatorKode()));
            }
        }
        return hasil;
    }

    /**
     * Targets of plans in force without a reported value, for the person in charge of the indicator.
     * A computed indicator needs no report; a closed period takes none.
     */
    private List<Nilai> perluNilai(UUID orang, LocalDate t) {
        return db.sql("""
                select distinct x.indikator_kode, i.nama, x.unit_id, x.periode
                from target_indikator x join versi_rencana v on v.id = x.versi_rencana_id
                join indikator i on i.kode = x.indikator_kode and i.berlaku @> :t::date
                where v.status = 'berlaku' and v.berlaku @> :t::date and i.metode is distinct from 'hitung'
                  and ((i.jabatan_id is not null and :orang in (select orang_id from pelaksana_jabatan(i.jabatan_id, :t)))
                       or (i.fungsi is not null and :orang in (select orang_id from pembawa_fungsi(i.fungsi, x.unit_id, :t))))
                  and not exists (select 1 from periode_tertutup c where c.indikator_kode = x.indikator_kode and c.periode = x.periode)
                  and not exists (select 1 from capaian_indikator c
                                  where c.indikator_kode = x.indikator_kode and c.unit_id = x.unit_id and c.periode = x.periode)
                order by x.periode, x.indikator_kode""").param("t", t).param("orang", orang).query(Nilai.class).list();
    }

    /** An aggregate needs no report of its own: the units it waits for have their own lines. */
    private boolean belumAda(Nilai n) {
        KueriStrategi.Nilai nilai = kueri.nilai(n.indikatorKode(), n.unitId(), n.periode());
        return !nilai.ada() && nilai.kurang().isEmpty();
    }
}
