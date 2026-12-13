package id.ac.tazkia.tatakelola.kewajiban;

import id.ac.tazkia.tatakelola.bersama.Label;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberAcara;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Home page: a person's occurrences, and the dates of obligations, semesters and holidays (HOM-10, HOM-20). */
@Component
class BerandaKewajiban implements SumberTugas, SumberAcara {

    private final KueriKewajiban kueri;
    private final PemeriksaKewajiban pemeriksa;
    private final KueriOrganisasi organisasi;
    private final Label label;

    BerandaKewajiban(KueriKewajiban kueri, PemeriksaKewajiban pemeriksa, KueriOrganisasi organisasi, Label label) {
        this.kueri = kueri;
        this.pemeriksa = pemeriksa;
        this.organisasi = organisasi;
        this.label = label;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        if (p.orangId() == null) {
            return List.of();
        }
        return kueri.milik(p.orangId()).stream()
            .filter(j -> Set.of("menunggu", "berjalan", "terlewat").contains(j.status()) && !j.tanggal().isAfter(batas))
            .map(j -> new Tugas(SumberTugas.Jenis.kewajiban, j.judul(), j.unit() + ", " + j.periode(), j.tanggal(),
                j.kegiatanId() == null ? "/kewajiban/jatuh-tempo/" + j.id() : "/kegiatan/" + j.kegiatanId())).toList();
    }

    @Override
    public List<Acara> acara(LocalDate dari, LocalDate sampai) {
        List<Acara> hasil = new ArrayList<>();
        for (KueriKewajiban.TahunLibur th : kueri.libur()) {
            for (KueriKewajiban.Libur l : th.hari()) {
                tambah(hasil, dari, sampai, new Acara(SumberAcara.Jenis.libur, l.tanggal(), l.tanggal(), l.keterangan(), null, null, null, null));
            }
        }
        // The first version listed of each academic year is the one in force.
        Set<String> tahun = new HashSet<>();
        for (KueriKewajiban.Kalender k : kueri.kalenderAkademik()) {
            if (!tahun.add(k.tahunAkademik())) {
                continue;
            }
            k.tanggal().forEach((semester, tanggal) -> tanggal.forEach((acuan, d) -> {
                String a = label.acuanAkademik(acuan);
                tambah(hasil, dari, sampai, new Acara(SumberAcara.Jenis.akademik, d, d, Character.toUpperCase(a.charAt(0)) + a.substring(1)
                    + " " + semester + " " + k.tahunAkademik(), null, null, null, "/kegiatan/" + k.kegiatanId()));
            }));
        }
        for (KueriKewajiban.JatuhTempo j : kueri.kalender(dari, sampai, null, null, null)) {
            hasil.add(new Acara(SumberAcara.Jenis.kewajiban, j.tanggal(), j.tanggal(), j.judul(), j.unitId(), j.unit(), j.status(),
                "/kewajiban/jatuh-tempo/" + j.id(), j.kegiatanId() == null ? null : "/kegiatan/" + j.kegiatanId()));
        }
        for (PemeriksaKewajiban.Rencana r : pemeriksa.rencana(sampai)) {
            tambah(hasil, dari, sampai, new Acara(SumberAcara.Jenis.kewajiban, r.tanggal(), r.tanggal(), r.judul(), r.unitId(),
                organisasi.namaUnitPada(r.unitId(), r.tanggal()).orElseThrow().nama(), SumberAcara.DIRENCANAKAN, "/kewajiban/v/" + r.kode()));
        }
        return hasil;
    }

    private static void tambah(List<Acara> hasil, LocalDate dari, LocalDate sampai, Acara a) {
        if (!a.mulai().isBefore(dari) && !a.mulai().isAfter(sampai)) {
            hasil.add(a);
        }
    }
}
