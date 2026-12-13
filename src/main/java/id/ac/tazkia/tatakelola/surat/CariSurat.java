package id.ac.tazkia.tatakelola.surat;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Label;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberCari;
import java.util.List;
import org.springframework.stereotype.Component;

/** Search: letters by subject or number, only those the person may read (L9). */
@Component
class CariSurat implements SumberCari {

    private final KueriSurat kueri;
    private final Label label;

    CariSurat(KueriSurat kueri, Label label) {
        this.kueri = kueri;
        this.label = label;
    }

    @Override
    public Jenis jenis() {
        return Jenis.surat;
    }

    @Override
    public List<Hasil> cari(Pengguna p, String teks, int batas) {
        if (!p.boleh(Izin.LIHAT_SURAT) && !p.boleh(Izin.KELOLA_SURAT_SEMUA)) {
            return List.of();
        }
        return kueri.cari(p, teks, batas).stream().map(s -> new Hasil(s.perihal(),
            s.jenis().nama() + (s.nomor() == null ? "" : " " + s.nomor()) + ", " + label.statusSurat(s.status()), "/surat/" + s.id())).toList();
    }
}
