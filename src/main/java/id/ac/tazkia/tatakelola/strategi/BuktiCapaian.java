package id.ac.tazkia.tatakelola.strategi;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Evidence references of a realization as titled links, for pages (bean {@code buktiCapaian}). */
@Component
public class BuktiCapaian {

    public record Tautan(String rujukan, String judul, String halaman) {
    }

    private final KueriStrategi kueri;
    private final KueriKegiatan kegiatan;

    BuktiCapaian(KueriStrategi kueri, KueriKegiatan kegiatan) {
        this.kueri = kueri;
        this.kegiatan = kegiatan;
    }

    public List<Tautan> daftar(List<String> rujukan) {
        return rujukan.stream().map(this::tautan).toList();
    }

    private Tautan tautan(String r) {
        if (r.startsWith("indikator:")) {
            String kode = kueri.kodeIndikator(UUID.fromString(r.substring("indikator:".length())));
            return new Tautan(r, kueri.teksSubjek(r), "/strategi/indikator/" + kode);
        }
        if (r.startsWith("pernyataan:")) {
            return new Tautan(r, kueri.teksSubjek(r), Rujukan.halaman(r));
        }
        UUID akun = Pelaku.wajib();
        return new Tautan(r, kegiatan.statusUntuk(akun, r).judul(), kegiatan.bolehBaca(akun, r) ? Rujukan.halaman(r) : null);
    }
}
