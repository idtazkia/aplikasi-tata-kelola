package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

/** Home page of the administrator: numbers reserved too long without a signed file (HOM-11). */
@Component
class BerandaRegister implements SumberTugas {

    private final KueriRegister kueri;

    BerandaRegister(KueriRegister kueri) {
        this.kueri = kueri;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        if (!p.boleh(Izin.KELOLA_NOMOR)) {
            return List.of();
        }
        return kueri.cadanganTerlambat(p).stream().map(n -> new Tugas(SumberTugas.Jenis.naskah, "Lampirkan berkas atau batalkan " + n.teks(),
            n.perihal(), null, "/register/nomor/" + n.id())).toList();
    }
}
