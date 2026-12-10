package id.ac.tazkia.tatakelola.organisasi;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Transactional operations and history queries for {@link Orang} (ORG-10, ORG-10a, ORG-17, ORG-27).
 */
@Service
class OrangService {

    private final OrangRepository orangRepo;
    private final KoreksiRepository koreksiRepo;
    private final JdbcTemplate jdbc;

    OrangService(OrangRepository orangRepo, KoreksiRepository koreksiRepo, JdbcTemplate jdbc) {
        this.orangRepo = orangRepo;
        this.koreksiRepo = koreksiRepo;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    List<Orang> semuaUrutNama() {
        return orangRepo.findAllByOrderByNama();
    }

    @Transactional(readOnly = true)
    Orang cari(UUID id) {
        return orangRepo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "orang " + id + " tidak ada"));
    }

    @Transactional
    Orang simpanBaru(OrangForm form) {
        validasiAturanJenis(form);
        return orangRepo.saveAndFlush(new Orang(
            form.jenis(), form.nama(), form.email(), form.ponsel(), form.nip(), form.nidn()
        ));
    }

    @Transactional
    void simpanKoreksi(UUID id, OrangForm form) {
        validasiAturanJenis(form);
        Orang orang = cari(id);

        String namaBaru = form.nama().trim();
        String emailBaru = Orang.normalisasiEmail(form.email());
        String ponselBaru = form.ponsel().trim();
        String nipBaru = Orang.normalisasiOpsional(form.nip());
        String nidnBaru = Orang.normalisasiOpsional(form.nidn());

        List<PerubahanKolom> berubah = new ArrayList<>();
        catatJikaBerubah(berubah, "jenis", orang.getJenis(), form.jenis());
        catatJikaBerubah(berubah, "nama", orang.getNama(), namaBaru);
        catatJikaBerubah(berubah, "email", orang.getEmail(), emailBaru);
        catatJikaBerubah(berubah, "ponsel", orang.getPonsel(), ponselBaru);
        catatJikaBerubah(berubah, "nip", orang.getNip(), nipBaru);
        catatJikaBerubah(berubah, "nidn", orang.getNidn(), nidnBaru);

        if (berubah.isEmpty()) {
            return;
        }
        if (form.alasan().isBlank()) {
            throw new AlasanKoreksiKosongException();
        }

        OffsetDateTime sekarang = OffsetDateTime.now();
        List<Koreksi> log = berubah.stream()
            .map(p -> new Koreksi("orang", id, p.kolom(), p.lama(), p.baru(), form.alasan(), sekarang))
            .toList();
        koreksiRepo.saveAll(log);

        orang.koreksi(form.jenis(), namaBaru, emailBaru, ponselBaru, nipBaru, nidnBaru);
        orangRepo.saveAndFlush(orang);
    }

    @Transactional
    String hapus(UUID id) {
        Orang orang = cari(id);
        String nama = orang.getNama();
        orangRepo.delete(orang);
        orangRepo.flush();
        return nama;
    }

    @Transactional(readOnly = true)
    List<RiwayatJabatanOrang> riwayatJabatan(UUID orangId) {
        return jdbc.query("""
            select p.status,
                   lower(p.berlaku) as mulai,
                   case when upper_inf(p.berlaku) then null else (upper(p.berlaku) - 1) end as selesai,
                   jn.kode as kode_jabatan,
                   jn.nama as nama_jabatan,
                   un.nama as nama_unit
            from pemegang_jabatan p
            join jabatan_nama jn on jn.jabatan_id = p.jabatan_id
                and jn.berlaku @> lower(p.berlaku)
            join jabatan_unit ju on ju.jabatan_id = p.jabatan_id
                and ju.berlaku @> lower(p.berlaku)
            join unit_nama un on un.unit_id = ju.unit_id
                and un.berlaku @> lower(p.berlaku)
            where p.orang_id = ?
            order by lower(p.berlaku) desc, jn.kode
            """,
            (rs, rowNum) -> new RiwayatJabatanOrang(
                rs.getString("status"),
                rs.getDate("mulai").toLocalDate(),
                rs.getDate("selesai") == null ? null : rs.getDate("selesai").toLocalDate(),
                rs.getString("kode_jabatan"),
                rs.getString("nama_jabatan"),
                rs.getString("nama_unit")
            ),
            orangId
        );
    }

    @Transactional(readOnly = true)
    List<RiwayatGelar> riwayatGelar(UUID orangId) {
        return jdbc.query("""
            select gelar_depan,
                   gelar_belakang,
                   lower(berlaku) as mulai,
                   case when upper_inf(berlaku) then null else (upper(berlaku) - 1) end as selesai
            from orang_gelar
            where orang_id = ?
            order by lower(berlaku) desc
            """,
            (rs, rowNum) -> new RiwayatGelar(
                rs.getString("gelar_depan"),
                rs.getString("gelar_belakang"),
                rs.getDate("mulai").toLocalDate(),
                rs.getDate("selesai") == null ? null : rs.getDate("selesai").toLocalDate()
            ),
            orangId
        );
    }

    @Transactional(readOnly = true)
    List<Koreksi> riwayatKoreksi(UUID orangId) {
        return koreksiRepo.findByTabelAndBarisIdOrderByWaktuDesc("orang", orangId);
    }

    private static void validasiAturanJenis(OrangForm form) {
        if ("pegawai".equals(form.jenis()) && form.nip().isBlank()) {
            throw new ValidasiOrangException("nip", "pegawai wajib memiliki NIP");
        }
        if ("eksternal".equals(form.jenis())) {
            if (!form.nip().isBlank()) {
                throw new ValidasiOrangException("nip", "orang eksternal tidak boleh memiliki NIP");
            }
            if (!form.nidn().isBlank()) {
                throw new ValidasiOrangException("nidn", "orang eksternal tidak boleh memiliki NIDN");
            }
        }
    }

    private static void catatJikaBerubah(List<PerubahanKolom> daftar, String kolom, String lama, String baru) {
        if (!Objects.equals(lama, baru)) {
            daftar.add(new PerubahanKolom(kolom, lama, baru));
        }
    }

    private record PerubahanKolom(String kolom, String lama, String baru) {
    }

    record RiwayatJabatanOrang(
        String status,
        java.time.LocalDate mulai,
        java.time.LocalDate selesai,
        String kodeJabatan,
        String namaJabatan,
        String namaUnit
    ) {
    }

    record RiwayatGelar(
        String gelarDepan,
        String gelarBelakang,
        java.time.LocalDate mulai,
        java.time.LocalDate selesai
    ) {
    }

    static final class ValidasiOrangException extends RuntimeException {
        private final String kolom;
        private final String pesan;

        ValidasiOrangException(String kolom, String pesan) {
            this.kolom = kolom;
            this.pesan = pesan;
        }

        String kolom() {
            return kolom;
        }

        String pesan() {
            return pesan;
        }
    }

    static final class AlasanKoreksiKosongException extends RuntimeException {
    }
}
