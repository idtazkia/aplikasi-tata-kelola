package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.mutu.LayananMutu;
import id.ac.tazkia.tatakelola.prodi.LayananProdi;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;

/** Programs, a composer, and material to publish, shared by the tests of interview material. Fajar composes. */
abstract class DasarSusunan extends DasarBahan {

    @Autowired
    LayananBahan bahan;
    @Autowired
    KueriBahan kueriBahan;
    @Autowired
    AksesBahan aksesBahan;
    @Autowired
    PemeriksaBahan pemeriksa;
    @Autowired
    Pemberitahuan pemberitahuan;
    @Autowired
    LayananMutu mutu;

    UUID ti;
    /** Without a PDDikti code. */
    UUID si;

    @BeforeEach
    void programTi() {
        pada("2027-01-20");
        ti = program("Teknik Informatika", "ti", "2003-06-10");
        si = program("Sistem Informasi", "si", "2023-08-01");
        oleh("wati", () -> prodi.kodePddikti(ti, "00001"));
        sebagai("fajar");
    }

    /** Puts a plan of the sample chain in force without its decree, whose making is tested in Module 8. */
    void berlaku(String rencana) {
        db.sql("""
                update versi_rencana set status = 'berlaku', berlaku = daterange('2027-01-01', null), disetujui_oleh = ?, disetujui_pada = '2027-01-01'
                where rencana_id = (select id from rencana where kode = ?)""").params(h.id("rina"), rencana).update();
    }

    UUID program(String nama, String unit, String mulai) {
        return oleh("wati", () -> prodi.catatTerpasang(new LayananProdi.Terpasang("S1", nama, "S.Kom.", "Ilmu Komputer", h.id(unit),
            keputusan.catatEksternal(new LayananKeputusan.Eksternal("Kementerian Contoh", "IZIN/" + unit, t(mulai), t(mulai), t(mulai), null,
                "Izin penyelenggaraan " + nama, null, List.of(new LayananKeputusan.Pembaca("semua_pegawai", null)), "izin.pdf",
                ("%PDF-1.4\n% " + unit).getBytes(StandardCharsets.US_ASCII))), t(mulai))));
    }

    static LayananBahan.Kepala kepala(String mulai, String selesai) {
        return new LayananBahan.Kepala("Bahan wawancara", "Asesmen lapangan", t(mulai), t(selesai));
    }

    UUID mahasiswaTi() {
        return bahan.buat(akreditasiTi, "mahasiswa", ti, List.of(), kepala("2027-01-25", "2027-02-05"));
    }

    UUID tendik(UUID... unit) {
        UUID b = bahan.buat(akreditasiTi, "tendik", null, List.of(unit), kepala("2027-01-20", "2027-02-05"));
        teks(b, "Asesor berkunjung dua hari.");
        return b;
    }

    void teks(UUID b, String teks) {
        bahan.tambahButir(b, bahan.tambahBagian(b, "Umum"), "teks", null, null, null, teks);
    }
}
