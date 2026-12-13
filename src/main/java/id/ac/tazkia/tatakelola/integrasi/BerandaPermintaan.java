package id.ac.tazkia.tatakelola.integrasi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Home page of the administrator: requests of other applications that need someone here (HOM-11). */
@Component
class BerandaPermintaan implements SumberTugas {

    private final KueriPermintaan kueri;

    BerandaPermintaan(KueriPermintaan kueri) {
        this.kueri = kueri;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        if (!p.boleh(Izin.KELOLA_PERMINTAAN)) {
            return List.of();
        }
        List<Tugas> hasil = new ArrayList<>();
        for (KueriPermintaan.Ringkas x : kueri.perluTindakan()) {
            boolean draf = x.status().equals("diperiksa");
            hasil.add(new Tugas(SumberTugas.Jenis.naskah, (draf ? "Periksa draf keputusan: " : "Naskah tertunda: ") + x.perihal(),
                draf ? "Dari " + x.aplikasi() : x.tertundaKarena(), null, "/permintaan/" + x.id()));
        }
        int gagal = kueri.peristiwaGagal().size();
        if (gagal > 0) {
            hasil.add(new Tugas(SumberTugas.Jenis.naskah, gagal + " pemberitahuan gagal dikirim ke aplikasi lain", "Hubungi penanggung jawab aplikasinya", null,
                "/permintaan?kelompok=gagal"));
        }
        return hasil;
    }
}
