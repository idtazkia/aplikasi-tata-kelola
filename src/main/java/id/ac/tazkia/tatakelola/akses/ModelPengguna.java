package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.integrasi.KueriPermintaan;
import id.ac.tazkia.tatakelola.keputusan.KueriKeputusan;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.register.KueriRegister;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Puts the signed-in user into every page's model (absent on the sign-in and error pages before
 * sign-in), and the menu entry of the current page, which the sidebar marks.
 */
@ControllerAdvice
class ModelPengguna {

    private final LayananPersetujuan persetujuan;
    private final Pemberitahuan pemberitahuan;
    private final KueriRegister register;
    private final KueriKeputusan keputusan;
    private final KueriPermintaan permintaan;

    ModelPengguna(LayananPersetujuan persetujuan, Pemberitahuan pemberitahuan, KueriRegister register,
                  KueriKeputusan keputusan, KueriPermintaan permintaan) {
        this.permintaan = permintaan;
        this.persetujuan = persetujuan;
        this.pemberitahuan = pemberitahuan;
        this.register = register;
        this.keputusan = keputusan;
    }

    /** Decrees near an end (DEC-23), for the administrator only. */
    @ModelAttribute("jumlahPeringatanKeputusan")
    Integer jumlahPeringatanKeputusan(HttpServletRequest req) {
        Pengguna p = (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
        return p == null || !p.boleh(Peran.ADMIN_ORGANISASI) ? 0 : keputusan.peringatan().size();
    }

    /** Requests of other applications that wait for someone here, and events that failed (Module 11). */
    @ModelAttribute("jumlahPermintaan")
    Integer jumlahPermintaan(HttpServletRequest req) {
        Pengguna p = (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
        return p == null || !p.boleh(Peran.ADMIN_ORGANISASI) ? 0 : permintaan.jumlahPerluTindakan();
    }

    /** Reserved numbers past their limit without a file (REG-22), for the administrator only. */
    @ModelAttribute("jumlahCadangan")
    Integer jumlahCadangan(HttpServletRequest req) {
        Pengguna p = (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
        return p == null || !p.boleh(Peran.ADMIN_ORGANISASI) ? 0 : register.jumlahCadanganTerlambat();
    }

    /** Counts shown beside the approval entries of the menu; null before sign-in. */
    @ModelAttribute("jumlahTugas")
    Integer jumlahTugas(HttpServletRequest req) {
        Pengguna p = (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
        return p == null ? null : persetujuan.tugas(p).size();
    }

    @ModelAttribute("jumlahPemberitahuan")
    Integer jumlahPemberitahuan(HttpServletRequest req) {
        Pengguna p = (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
        return p == null || p.orangId() == null ? 0 : pemberitahuan.belumDibaca(p.orangId());
    }

    @ModelAttribute(Pengguna.ATRIBUT)
    Pengguna pengguna(HttpServletRequest req) {
        return (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
    }

    /** Path prefix → menu entry; the longest matching prefix wins, so /akses/jejak is not Akses. */
    private static final List<Map.Entry<String, String>> MENU = List.of(
        Map.entry("/organisasi/fakta-tanpa-sk", "fakta"),
        Map.entry("/organisasi/orang", "orang"),
        Map.entry("/organisasi", "struktur"),
        Map.entry("/perubahan", "perubahan"),
        Map.entry("/impor", "impor"),
        Map.entry("/jenis-unit", "jenis-unit"),
        Map.entry("/akses/jejak", "jejak"),
        Map.entry("/akses/aplikasi", "aplikasi"),
        Map.entry("/akses", "akses"),
        Map.entry("/permintaan", "permintaan"),
        Map.entry("/persetujuan", "tugas"),
        Map.entry("/pemberitahuan", "pemberitahuan"),
        Map.entry("/register/dokumen", "dokumen"),
        Map.entry("/register/alokasi", "alokasi"),
        Map.entry("/register/masuk", "masuk"),
        Map.entry("/register/kode", "kode"),
        Map.entry("/register/impor", "impor-register"),
        Map.entry("/register", "register"),
        Map.entry("/keputusan/baru", "keputusan-baru"),
        Map.entry("/keputusan/eksternal", "keputusan-eksternal"),
        Map.entry("/keputusan/impor", "keputusan-impor"),
        Map.entry("/keputusan/tautan", "keputusan-tautan"),
        Map.entry("/keputusan/tawqi", "keputusan-tawqi"),
        Map.entry("/keputusan", "keputusan"),
        Map.entry("/kegiatan/baru", "kegiatan-baru"),
        Map.entry("/kegiatan/laporan", "kegiatan-laporan"),
        Map.entry("/kegiatan/jenis", "kegiatan-jenis"),
        Map.entry("/kegiatan", "kegiatan"),
        Map.entry("/tindak-lanjut", "tindak-lanjut"),
        Map.entry("/akses/perekam", "perekam"),
        Map.entry("/akun/token", "token"),
        Map.entry("/kewajiban/baru", "kewajiban-baru"),
        Map.entry("/kewajiban/kalender", "kewajiban-kalender"),
        Map.entry("/kewajiban/jatuh-tempo", "kewajiban-kalender"),
        Map.entry("/kewajiban/saya", "kewajiban-saya"),
        Map.entry("/kewajiban/laporan", "kewajiban-laporan"),
        Map.entry("/kewajiban/libur", "kewajiban-libur"),
        Map.entry("/kewajiban", "kewajiban"),
        Map.entry("/mutu/audit", "mutu-audit"),
        Map.entry("/mutu/auditi", "mutu-audit"),
        Map.entry("/mutu/temuan", "mutu-temuan"),
        Map.entry("/mutu/monev", "mutu-monev"),
        Map.entry("/mutu/survei", "mutu-survei"),
        Map.entry("/mutu/rtm", "mutu-rtm"),
        Map.entry("/mutu/siklus", "mutu-siklus"),
        Map.entry("/strategi/vmts", "strategi-vmts"),
        Map.entry("/strategi/indikator", "strategi-indikator"),
        Map.entry("/strategi/capaian", "strategi-capaian"),
        Map.entry("/strategi/temuan", "strategi-temuan"),
        Map.entry("/strategi", "strategi"),
        Map.entry("/prodi/baru", "prodi-baru"),
        Map.entry("/prodi/laporan", "prodi-laporan"),
        Map.entry("/prodi", "prodi"),
        Map.entry("/akreditasi/instrumen", "akreditasi-instrumen"),
        Map.entry("/akreditasi", "akreditasi"),
        Map.entry("/akreditasi-institusi", "akreditasi-institusi"));

    @ModelAttribute("halaman")
    String halaman(HttpServletRequest req) {
        String jalur = req.getRequestURI().substring(req.getContextPath().length());
        if (jalur.equals("/")) {
            return "beranda";
        }
        return MENU.stream().filter(m -> jalur.equals(m.getKey()) || jalur.startsWith(m.getKey() + "/"))
            .map(Map.Entry::getValue).findFirst().orElse(null);
    }
}
