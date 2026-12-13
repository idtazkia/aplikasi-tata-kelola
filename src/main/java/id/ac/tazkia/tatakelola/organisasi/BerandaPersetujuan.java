package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

/** Home page: approval steps waiting for the person (HOM-10). */
@Component
class BerandaPersetujuan implements SumberTugas {

    private final LayananPersetujuan persetujuan;

    BerandaPersetujuan(LayananPersetujuan persetujuan) {
        this.persetujuan = persetujuan;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        return persetujuan.tugas(p).stream().map(x -> new Tugas(SumberTugas.Jenis.persetujuan, "Putuskan perubahan: " + x.judul(),
            "Sebagai " + x.jabatan() + (x.atasNama() ? ", dicatat atas nama" : ""), null, "/perubahan/" + x.perubahanId())).toList();
    }
}
