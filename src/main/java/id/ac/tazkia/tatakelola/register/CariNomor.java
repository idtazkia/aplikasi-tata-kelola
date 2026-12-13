package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.SumberCari;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriUtils;

/**
 * Search: register numbers by text or subject, those of the archive after those of the registers.
 * The subject of a closed number is neither shown nor searched for who may not read it.
 */
@Component
class CariNomor implements SumberCari {

    private final KueriRegister kueri;

    CariNomor(KueriRegister kueri) {
        this.kueri = kueri;
    }

    @Override
    public Jenis jenis() {
        return Jenis.nomor;
    }

    @Override
    public List<Hasil> cari(Pengguna p, String teks, int batas) {
        if (!p.boleh(Izin.LIHAT_NOMOR)) {
            return List.of();
        }
        Stream<Hasil> nomor = kueri.cari(new KueriRegister.Filter(teks, null, null, null, null, null, null), p).stream()
            .map(n -> new Hasil(n.teks(), n.terbaca() ? n.perihal() : "Perihal tertutup", "/register/nomor/" + n.id()));
        // A number of the archive has no page of its own: the link opens the register's search on it.
        Stream<Hasil> arsip = kueri.cariArsip(teks).stream().map(a -> new Hasil(a.teks() == null ? "Nomor tidak terbaca" : a.teks(),
            "Arsip. " + a.perihal(),
            "/register?kelompok=arsip&teks=" + UriUtils.encode(a.teks() == null ? a.perihal() : a.teks(), StandardCharsets.UTF_8)));
        return Stream.concat(nomor, arsip).limit(batas).toList();
    }
}
