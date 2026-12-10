package id.ac.tazkia.tatakelola.organisasi;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Header of a change set (ORG-21, ORG-11a, ORG-11b). Values are the database's words: presisi
 * hari | bulan | tahun; jenisDasar sk | bukti_lain | tidak_terdokumentasi; rute persetujuan |
 * catat_saja | impor. The database refuses anything else.
 */
public record Perubahan(
    UUID id,
    String judul,
    LocalDate tanggalBerlaku,
    String presisiTanggal,
    String jenisDasar,
    String keteranganDasar,
    String rute) {
}
