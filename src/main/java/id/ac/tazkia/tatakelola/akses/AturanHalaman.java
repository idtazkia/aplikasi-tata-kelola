package id.ac.tazkia.tatakelola.akses;

import static id.ac.tazkia.tatakelola.bersama.Izin.*;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;

import id.ac.tazkia.tatakelola.bersama.Izin;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * The permission of every address (Module 13, UI-09; design section 2). The first rule that matches
 * counts, so the narrow ones stand before the wide ones. An address without a rule is refused, and
 * {@code AturanHalamanTest} names it. Several permissions: any of them opens the address, and the
 * service decides on the record.
 */
final class AturanHalaman {

    record Aturan(RequestMatcher alamat, List<Izin> izin) {
    }

    private static final List<Aturan> HALAMAN = new ArrayList<>();
    private static final List<Aturan> API = new ArrayList<>();

    static {
        halaman(GET, izin(BERANDA), "/");
        // The search asks for the permission of each list it looks in.
        halaman(GET, izin(BERANDA), "/cari");
        halaman(GET, izin(LIHAT_RINGKASAN), "/ringkasan", "/ringkasan/*");
        halaman(null, izin(LIHAT_PEMBERITAHUAN), "/pemberitahuan", "/pemberitahuan/dibaca");
        halaman(null, izin(BUAT_TOKEN), "/akun/token", "/akun/token/*/cabut");

        // Organization. Someone with a step in a change set opens it without the administrator's
        // permission; the controller checks that they are involved.
        halaman(GET, izin(LIHAT_TUGAS_PERSETUJUAN), "/persetujuan");
        halaman(GET, izin(KELOLA_PERUBAHAN), "/perubahan/baru");
        halaman(GET, izin(PUTUSKAN_PERUBAHAN, KELOLA_PERUBAHAN), "/perubahan/*");
        halaman(POST, izin(PUTUSKAN_PERUBAHAN), "/perubahan/*/langkah");
        halaman(null, izin(KELOLA_PERUBAHAN), "/perubahan", "/perubahan/**");
        halaman(null, izin(IMPOR_SEJARAH), "/impor");
        halaman(null, izin(KELOLA_JENIS_UNIT), "/jenis-unit", "/jenis-unit/**");
        halaman(POST, izin(KOREKSI_ORGANISASI), "/organisasi/unit/*/koreksi-nama", "/organisasi/orang/*/koreksi",
            "/organisasi/orang/*/hapus");
        halaman(GET, izin(LIHAT_FAKTA_TANPA_SK), "/organisasi/fakta-tanpa-sk");
        // Whoever a problem was given to opens and closes it; the service answers 404 to anyone else (Module 16).
        halaman(GET, izin(BERANDA), "/masalah/rinci");
        halaman(POST, izin(BERANDA), "/masalah/tutup");
        halaman(null, izin(KELOLA_MASALAH), "/masalah/catat", "/masalah/tugaskan", "/masalah/buka");
        halaman(GET, izin(KELOLA_MASALAH), "/masalah");
        halaman(GET, izin(BERANDA), "/masalah/*");
        halaman(GET, izin(LIHAT_ORANG), "/organisasi/orang", "/organisasi/orang/*");
        halaman(GET, izin(LIHAT_STRUKTUR), "/organisasi", "/organisasi/unit/*");

        halaman(GET, izin(LIHAT_NOMOR), "/register", "/register/nomor/*", "/register/nomor/*/berkas");
        halaman(GET, izin(LIHAT_DOKUMEN_TERKENDALI), "/register/dokumen");
        halaman(POST, izin(KELOLA_DOKUMEN_TERKENDALI), "/register/dokumen", "/register/dokumen/*/revisi");
        halaman(null, izin(KELOLA_NOMOR), "/register/alokasi", "/register/nomor/**");
        halaman(null, izin(KELOLA_NASKAH_MASUK), "/register/masuk");
        halaman(null, izin(KELOLA_KODE_REGISTER), "/register/kode", "/register/kode/*", "/register/penerbit", "/register/izin");
        halaman(null, izin(IMPOR_REGISTER), "/register/impor");

        // Decrees: the controller answers 404 for one the person may not read (Module 4 design
        // section 6), and checks the drafting unit and the review step (section 10).
        halaman(null, izin(CATAT_KEPUTUSAN_LUAR), "/keputusan/eksternal");
        halaman(null, izin(IMPOR_KEPUTUSAN), "/keputusan/impor");
        halaman(null, izin(TAUTKAN_KEPUTUSAN), "/keputusan/tautan");
        halaman(null, izin(KELOLA_PEMEGANG_TAWQI), "/keputusan/tawqi", "/keputusan/tawqi/**");
        halaman(null, izin(SUSUN_KEPUTUSAN, KELOLA_KEPUTUSAN_SEMUA), "/keputusan/baru", "/keputusan/*/ubah");
        halaman(GET, izin(LIHAT_KEPUTUSAN), "/keputusan", "/keputusan/*", "/keputusan/*/berkas", "/keputusan/*/lampiran/*",
            "/keputusan/*/pratinjau");
        halaman(POST, izin(TELAAH_KEPUTUSAN), "/keputusan/*/telaah/*");
        halaman(POST, izin(KELOLA_KEPUTUSAN_SEMUA), "/keputusan/*/perubahan", "/keputusan/*/perubahan/lepas",
            "/keputusan/*/ajukan", "/keputusan/*/ajukan-ulang", "/keputusan/*/kirim-ulang", "/keputusan/*/tarik",
            "/keputusan/*/pembaca");
        halaman(POST, izin(SUSUN_KEPUTUSAN, KELOLA_KEPUTUSAN_SEMUA), "/keputusan/*/bagian/*", "/keputusan/*/mengingat",
            "/keputusan/*/diktum", "/keputusan/*/lampiran", "/keputusan/*/lampiran/*/hapus", "/keputusan/*/relasi",
            "/keputusan/*/relasi/*/hapus", "/keputusan/*/dokumen", "/keputusan/*/pembaca/tambah",
            "/keputusan/*/pembaca/*/hapus", "/keputusan/*/penelaah", "/keputusan/*/penelaah/*/hapus",
            "/keputusan/*/telaah", "/keputusan/*/buka");

        // Letters: a letter the person may not read answers 404, and the service checks the unit (Module 15).
        halaman(GET, izin(TULIS_SURAT), "/surat", "/surat/baru", "/surat/*/pratinjau");
        halaman(GET, izin(LIHAT_SURAT), "/surat/masuk");
        halaman(GET, izin(LIHAT_SURAT, TULIS_SURAT), "/surat/*", "/surat/*/berkas", "/surat/*/lampiran/*");
        halaman(POST, izin(TULIS_SURAT), "/surat/**");

        halaman(null, izin(KELOLA_JENIS_KEGIATAN), "/kegiatan/jenis", "/kegiatan/jenis/*");
        halaman(GET, izin(LIHAT_LAPORAN_KEGIATAN), "/kegiatan/laporan");
        halaman(null, izin(CATAT_KEGIATAN), "/kegiatan/baru");
        halaman(GET, izin(UBAH_KEGIATAN), "/kegiatan/*/ubah", "/kegiatan/*/naskah/baru");
        halaman(GET, izin(LIHAT_KEGIATAN), "/kegiatan", "/kegiatan/*", "/kegiatan/bukti/*", "/kegiatan/naskah/*",
            "/kegiatan/naskah/*/pratinjau", "/kegiatan/naskah/*/berkas");
        halaman(POST, izin(UBAH_KEGIATAN), "/kegiatan/**");
        halaman(GET, izin(LIHAT_TINDAK_LANJUT), "/tindak-lanjut", "/tindak-lanjut/*");
        halaman(POST, izin(TUTUP_TINDAK_LANJUT, TUTUP_TINDAK_LANJUT_SEMUA), "/tindak-lanjut/*/tutup", "/tindak-lanjut/*/buka");

        halaman(GET, izin(LIHAT_LAPORAN_PRODI), "/prodi/laporan");
        halaman(null, izin(CATAT_USULAN_PRODI), "/prodi/baru");
        halaman(GET, izin(LIHAT_PRODI), "/prodi", "/prodi/*");
        halaman(GET, izin(LIHAT_AKREDITASI_INSTITUSI), "/akreditasi-institusi");
        halaman(POST, izin(KELOLA_PRODI), "/prodi/**", "/akreditasi-institusi");

        // Plans. The standards book is a plan too, so its permission opens the same pages.
        halaman(GET, izin(LIHAT_VMTS), "/strategi/vmts");
        halaman(GET, izin(LIHAT_INDIKATOR), "/strategi/indikator", "/strategi/indikator/*");
        halaman(GET, izin(LIHAT_CAPAIAN), "/strategi/capaian");
        halaman(GET, izin(LIHAT_TEMUAN_RENCANA), "/strategi/temuan");
        halaman(GET, izin(LIHAT_RENCANA, LIHAT_STANDAR), "/strategi", "/strategi/rencana/*", "/strategi/versi/*",
            "/strategi/pernyataan/*");
        halaman(GET, izin(LIHAT_KEGIATAN), "/strategi/kegiatan/*");
        halaman(POST, izin(NILAI_TEMUAN_RENCANA), "/strategi/dugaan", "/strategi/dugaan/*/putuskan");
        halaman(POST, izin(LAPOR_CAPAIAN, LAPOR_CAPAIAN_SEMUA), "/strategi/indikator/*/capaian", "/strategi/capaian/*/koreksi");
        halaman(POST, izin(SUSUN_RENCANA_LEMBAGA), "/strategi/indikator", "/strategi/indikator/*/ubah", "/strategi/indikator/*/tutup");
        halaman(POST, izin(SUSUN_RENCANA_UNIT, SUSUN_RENCANA_LEMBAGA, KELOLA_MUTU), "/strategi", "/strategi/rencana/**",
            "/strategi/versi/**", "/strategi/pernyataan/**", "/strategi/turunan/**", "/strategi/target/**");

        halaman(GET, izin(LIHAT_AUDIT), "/mutu/audit", "/mutu/audit/*", "/mutu/auditi/*", "/mutu/auditi/*/butir/*/berkas");
        halaman(POST, izin(SETUJUI_RENCANA_AUDIT), "/mutu/audit/*/setujui", "/mutu/audit/*/kembalikan");
        halaman(POST, izin(JAWAB_AUDIT), "/mutu/auditi/*/butir/*/jawab", "/mutu/temuan/*/terima", "/mutu/temuan/*/sanggah",
            "/mutu/temuan/*/rtl", "/mutu/temuan/*/tenggat");
        halaman(POST, izin(PERIKSA_AUDIT), "/mutu/auditi/*/butir/*/liput", "/mutu/auditi/*/butir/*/nilai",
            "/mutu/auditi/*/temuan", "/mutu/auditi/*/final");
        halaman(GET, izin(LIHAT_TEMUAN_AUDIT), "/mutu/temuan", "/mutu/temuan/*");
        halaman(GET, izin(LIHAT_MONEV), "/mutu/monev");
        halaman(GET, izin(LIHAT_SURVEI), "/mutu/survei");
        halaman(GET, izin(LIHAT_RTM), "/mutu/rtm", "/mutu/rtm/*");
        halaman(GET, izin(LIHAT_SIKLUS), "/mutu/siklus");
        halaman(POST, izin(PERIKSA_AUDIT, KELOLA_MUTU), "/mutu/temuan/*/verifikasi");
        halaman(POST, izin(KELOLA_MUTU), "/mutu/**");

        halaman(null, izin(KELOLA_AKREDITASI), "/akreditasi/gelombang/baru", "/akreditasi/paket/*/berkas");
        halaman(GET, izin(LIHAT_INSTRUMEN), "/akreditasi/instrumen", "/akreditasi/instrumen/*");
        halaman(GET, izin(LIHAT_AKREDITASI), "/akreditasi", "/akreditasi/gelombang/*", "/akreditasi/pengajuan/*",
            "/akreditasi/temuan/*", "/akreditasi/paket/*", "/akreditasi/isian/*", "/akreditasi/isian/*/berkas/*");
        halaman(POST, izin(KUTIP_BUKTI), "/akreditasi/isian/*/kutip", "/akreditasi/isian/*/lepas");
        halaman(POST, izin(KELOLA_AKREDITASI), "/akreditasi/**");

        // Reference data: the service checks the unit, and a draft answers 404 to anyone else (Module 14).
        halaman(GET, izin(ISI_DATA_RUJUKAN), "/data-rujukan/unit", "/data-rujukan/lembar/*/ubah");
        halaman(GET, izin(LIHAT_DATA_RUJUKAN), "/data-rujukan", "/data-rujukan/topik/*", "/data-rujukan/lembar/*");
        halaman(POST, izin(ISI_DATA_RUJUKAN), "/data-rujukan/**");
        halaman(null, izin(KELOLA_BAHAN), "/bahan/keperluan/*/*", "/bahan/keperluan/*/*/permintaan", "/bahan/permintaan/*/jawab",
            "/bahan/permintaan/*/batal", "/bahan/keperluan/*/*/susun", "/bahan/*/ubah");
        // Material the reader may not open answers 404.
        halaman(GET, izin(LIHAT_BAHAN), "/bahan", "/bahan/*");
        halaman(POST, izin(KELOLA_BAHAN), "/bahan/**");

        halaman(GET, izin(LIHAT_KEWAJIBAN_SAYA), "/kewajiban/saya");
        halaman(GET, izin(LIHAT_JATUH_TEMPO), "/kewajiban/kalender", "/kewajiban/jatuh-tempo/*");
        halaman(GET, izin(LIHAT_LAPORAN_KEWAJIBAN), "/kewajiban/laporan");
        halaman(GET, izin(LIHAT_KALENDER), "/kewajiban/libur");
        halaman(POST, izin(KELOLA_HARI_LIBUR), "/kewajiban/libur");
        halaman(POST, izin(PENUHI_KEWAJIBAN), "/kewajiban/jatuh-tempo/*/tautkan");
        halaman(null, izin(KELOLA_KEWAJIBAN), "/kewajiban/baru");
        halaman(GET, izin(LIHAT_KEWAJIBAN), "/kewajiban", "/kewajiban/v/*");
        halaman(POST, izin(KELOLA_KEWAJIBAN), "/kewajiban/**");

        // The signer of a request opens it; the controller answers 404 to anyone else (Module 11).
        halaman(GET, izin(LIHAT_PERMINTAAN, KELOLA_PERMINTAAN), "/permintaan/*", "/permintaan/*/berkas");
        halaman(null, izin(KELOLA_PERMINTAAN), "/permintaan", "/permintaan/**");

        halaman(null, izin(KELOLA_PERAN), "/akses/peran");
        halaman(null, izin(KELOLA_PEREKAM), "/akses/perekam", "/akses/perekam/**");
        halaman(null, izin(KELOLA_APLIKASI), "/akses/aplikasi", "/akses/aplikasi/**");
        halaman(GET, izin(LIHAT_JEJAK), "/akses/jejak");
        halaman(null, izin(KELOLA_AKSES), "/akses", "/akses/orang/**");

        // The agent API (Module 5 design section 12): the same permissions as the pages.
        api(GET, izin(BUAT_TOKEN), "/openapi.json", "/status", "/jenis-kegiatan", "/jenis-artefak", "/lembaga-akreditasi");
        api(GET, izin(LIHAT_STRUKTUR), "/unit", "/jabatan");
        api(GET, izin(LIHAT_ORANG), "/orang");
        api(GET, izin(LIHAT_KEGIATAN), "/kegiatan", "/kegiatan/*");
        api(POST, izin(CATAT_KEGIATAN), "/kegiatan");
        api(null, izin(UBAH_KEGIATAN), "/kegiatan/**", "/bukti/*/final");
        api(POST, izin(TUTUP_TINDAK_LANJUT, TUTUP_TINDAK_LANJUT_SEMUA), "/tindak-lanjut/*/tutup", "/tindak-lanjut/*/buka");

        api(GET, izin(LIHAT_PRODI), "/prodi", "/prodi/*");
        api(POST, izin(CATAT_USULAN_PRODI), "/prodi/usulan");
        api(POST, izin(KELOLA_PRODI), "/prodi/**", "/akreditasi", "/lembaga-akreditasi");

        api(GET, izin(LIHAT_INDIKATOR), "/strategi/indikator");
        api(GET, izin(LIHAT_CAPAIAN), "/strategi/capaian", "/strategi/capaian/laporan");
        api(GET, izin(LIHAT_TEMUAN_RENCANA), "/strategi/temuan", "/strategi/dugaan");
        api(GET, izin(LIHAT_RENCANA, LIHAT_STANDAR), "/strategi/**");
        api(POST, izin(NILAI_TEMUAN_RENCANA), "/strategi/dugaan");
        api(POST, izin(LAPOR_CAPAIAN, LAPOR_CAPAIAN_SEMUA), "/strategi/capaian");
        api(POST, izin(SUSUN_RENCANA_LEMBAGA), "/strategi/indikator");
        api(POST, izin(SUSUN_RENCANA_UNIT, SUSUN_RENCANA_LEMBAGA, KELOLA_MUTU), "/strategi/**");

        api(GET, izin(LIHAT_STANDAR), "/mutu/standar/*");
        api(GET, izin(LIHAT_AUDIT), "/mutu/audit", "/mutu/audit/*", "/mutu/auditi/*");
        api(GET, izin(LIHAT_TEMUAN_AUDIT), "/mutu/temuan");
        api(GET, izin(LIHAT_RTM), "/mutu/rtm", "/mutu/rtm/*");
        api(GET, izin(LIHAT_SIKLUS), "/mutu/siklus");
        api(POST, izin(PERIKSA_AUDIT), "/mutu/auditi/*/temuan", "/mutu/auditi/*/final");
        api(POST, izin(JAWAB_AUDIT), "/mutu/temuan/*/rtl");
        api(POST, izin(KELOLA_MUTU), "/mutu/**");

        api(GET, izin(LIHAT_INSTRUMEN), "/akreditasi/instrumen", "/akreditasi/instrumen/*");
        api(GET, izin(KELOLA_AKREDITASI), "/akreditasi/paket/*/berkas");
        api(GET, izin(LIHAT_AKREDITASI), "/akreditasi/**");
        api(POST, izin(KUTIP_BUKTI), "/akreditasi/isian/*/bukti", "/akreditasi/isian/*/lepas");
        api(null, izin(KELOLA_AKREDITASI), "/akreditasi/**");

        api(GET, izin(LIHAT_DATA_RUJUKAN), "/data-rujukan", "/data-rujukan/lembar/*");
        api(null, izin(ISI_DATA_RUJUKAN), "/data-rujukan/**");
        api(GET, izin(KELOLA_BAHAN), "/bahan/*/draf");
        api(GET, izin(LIHAT_BAHAN), "/bahan/terbit", "/bahan/*");
        api(null, izin(KELOLA_BAHAN), "/bahan/**");

        api(GET, izin(LIHAT_KEWAJIBAN), "/kewajiban");
        api(GET, izin(LIHAT_JATUH_TEMPO), "/kewajiban/jatuh-tempo", "/kewajiban/jatuh-tempo/*");
        api(POST, izin(KELOLA_HARI_LIBUR), "/kalender-akademik/arsip", "/kewajiban/jatuh-tempo/arsip");
        api(POST, izin(KELOLA_KEWAJIBAN), "/kewajiban");
    }

    private AturanHalaman() {
    }

    static List<Aturan> halaman() {
        return Collections.unmodifiableList(HALAMAN);
    }

    static List<Aturan> api() {
        return Collections.unmodifiableList(API);
    }

    /** The permissions that open the address of a request; empty when it has no rule. */
    static Optional<List<Izin>> untuk(List<Aturan> aturan, HttpServletRequest req) {
        return aturan.stream().filter(a -> a.alamat().matches(req)).findFirst().map(Aturan::izin);
    }

    private static List<Izin> izin(Izin... izin) {
        return List.of(izin);
    }

    private static void halaman(HttpMethod metode, List<Izin> izin, String... pola) {
        tambah(HALAMAN, metode, izin, "", pola);
    }

    private static void api(HttpMethod metode, List<Izin> izin, String... pola) {
        tambah(API, metode, izin, "/api/v1", pola);
    }

    private static void tambah(List<Aturan> daftar, HttpMethod metode, List<Izin> izin, String awalan, String... pola) {
        Arrays.stream(pola).map(p -> PathPatternRequestMatcher.withDefaults().matcher(metode, awalan + p))
            .forEach(m -> daftar.add(new Aturan(m, izin)));
    }
}
