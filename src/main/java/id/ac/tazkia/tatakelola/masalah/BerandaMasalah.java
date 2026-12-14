package id.ac.tazkia.tatakelola.masalah;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Home page: problems given to the person, and for the administrator how many nobody handles yet (DQ-21). */
@Component
class BerandaMasalah implements SumberTugas {

    private final LayananMasalah layanan;

    BerandaMasalah(LayananMasalah layanan) {
        this.layanan = layanan;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        List<Tugas> hasil = new ArrayList<>(layanan.milik(p).stream().filter(b -> !b.penanganan().tenggat().isAfter(batas))
            .map(b -> new Tugas(Jenis.naskah, "Bereskan: " + b.masalah().judul(), b.masalah().jenis().nama(), b.penanganan().tenggat(),
                MasalahController.alamat(b.masalah().kunci()))).toList());
        if (p.boleh(Izin.KELOLA_MASALAH)) {
            long belum = layanan.terbuka().stream().filter(b -> !b.ditugaskan()).count();
            if (belum > 0) {
                hasil.add(new Tugas(Jenis.naskah, "Tugaskan " + belum + " masalah data", "Belum ada penanggung jawabnya", null,
                    "/masalah?penanggung=belum"));
            }
        }
        return hasil;
    }
}
