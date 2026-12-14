package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.bersama.SumberMasalah;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Facts whose decree no longer applies (DEC-32), decrees and terms near their end (DEC-23). */
@Component
class MasalahKeputusan implements SumberMasalah {

    private final KueriKeputusan kueri;

    MasalahKeputusan(KueriKeputusan kueri) {
        this.kueri = kueri;
    }

    @Override
    public List<Masalah> masalah(LocalDate t) {
        List<Masalah> hasil = new ArrayList<>(kueri.dasarGugur().stream()
            .map(g -> new Masalah(Jenis.dasar_gugur, "dasar_gugur:" + g.faktaId(), g.uraian(),
                "Keputusan dasarnya, " + g.nomor() + ", " + g.sebab() + ".", null, "/keputusan/" + g.keputusanId())).toList());
        kueri.peringatan().forEach(x -> hasil.add(new Masalah(Jenis.segera_berakhir, "segera_berakhir:" + x.objekId(),
            x.objekId().equals(x.keputusanId()) ? x.nomor() + " berakhir" : x.uraian(),
            x.nomor() + " tentang " + x.tentang() + ".", x.tanggal(), "/keputusan/" + x.keputusanId())));
        return hasil;
    }
}
