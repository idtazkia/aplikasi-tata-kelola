package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** A number as stored, with the expected signer's name. */
public record Nomor(UUID id, UUID registerId, int urut, String sisipan, String klas, String subjenis, LocalDate tanggal,
                    String perihal, String teks, UUID penandatanganJabatanId, UUID penandatanganOrangId,
                    String penandatanganSebagai, String penandatangan, String status, String rujukanDokumen,
                    UUID merujukNomorId, String asal, String alasanBatal, String alasanSisipan, String berkasSha256,
                    String berkasNama, OffsetDateTime berkasPada, boolean perihalTertutup,
                    OffsetDateTime dicabutPada, String alasanCabut) {

    /** Whether {@code p} may read the subject and the file (Module 11 design section 3). */
    public boolean terbacaOleh(Pengguna p) {
        return !perihalTertutup || p.boleh(Izin.LIHAT_NOMOR_TERTUTUP)
            || (p.orangId() != null && p.orangId().equals(penandatanganOrangId));
    }
}
