package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.Label;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Requested data on the home page of the unit's head and recorders, until a version is published (RUJ-11). */
@Component
class BerandaBahan implements SumberTugas {

    private final KueriLembar kueri;
    private final LayananPermintaanData permintaan;
    private final Label label;

    BerandaBahan(KueriLembar kueri, LayananPermintaanData permintaan, Label label) {
        this.kueri = kueri;
        this.permintaan = permintaan;
        this.label = label;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        List<Tugas> hasil = new ArrayList<>();
        for (KueriLembar.Permintaan r : kueri.permintaanTerbuka()) {
            if (!r.tenggat().isAfter(batas) && permintaan.penerima(r.unitId(), t).contains(p.orangId())) {
                hasil.add(new Tugas(SumberTugas.Jenis.mutu, "Isi data " + r.topik() + " " + r.unit(),
                    r.keperluanJudul() + " — " + label.lembar(r.status()).toLowerCase(java.util.Locale.ROOT), r.tenggat(),
                    "/data-rujukan/topik/" + r.topikId()));
            }
        }
        return hasil;
    }
}
