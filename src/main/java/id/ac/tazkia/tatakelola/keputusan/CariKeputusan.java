package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Label;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberCari;
import java.util.List;
import org.springframework.stereotype.Component;

/** Search: decrees the person may read, in force or not. */
@Component
class CariKeputusan implements SumberCari {

    private final KueriKeputusan kueri;
    private final Label label;

    CariKeputusan(KueriKeputusan kueri, Label label) {
        this.kueri = kueri;
        this.label = label;
    }

    @Override
    public Jenis jenis() {
        return Jenis.keputusan;
    }

    @Override
    public List<Hasil> cari(Pengguna p, String teks, int batas) {
        if (!p.boleh(Izin.LIHAT_KEPUTUSAN)) {
            return List.of();
        }
        return kueri.daftar(p, teks, false).stream().limit(batas).map(k -> new Hasil(k.tentang(),
            (k.nomor().isEmpty() ? "" : k.nomor() + ", ") + label.statusKeputusan(k.status())
                + (k.berlaku() ? ", berlaku" : ""), "/keputusan/" + k.id())).toList();
    }
}
