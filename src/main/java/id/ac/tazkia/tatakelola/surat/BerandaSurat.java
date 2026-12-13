package id.ac.tazkia.tatakelola.surat;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

/** Home page: letters that came back to whoever submitted them, with the reason. */
@Component
class BerandaSurat implements SumberTugas {

    private final KueriSurat kueri;

    BerandaSurat(KueriSurat kueri) {
        this.kueri = kueri;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        if (!p.boleh(Izin.TULIS_SURAT)) {
            return List.of();
        }
        return kueri.kembali(p).stream().map(s -> new Tugas(Jenis.naskah, "Perbaiki " + s.jenis().nama().toLowerCase(java.util.Locale.ROOT)
            + ": " + s.perihal(), "Dikembalikan: " + s.alasan(), null, "/surat/" + s.id())).toList();
    }
}
