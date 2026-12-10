package id.ac.tazkia.tatakelola.register;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** A number as stored, with the expected signer's name. */
public record Nomor(UUID id, UUID registerId, int urut, String sisipan, String klas, String subjenis, LocalDate tanggal,
                    String perihal, String teks, UUID penandatanganJabatanId, UUID penandatanganOrangId,
                    String penandatanganSebagai, String penandatangan, String status, String rujukanDokumen,
                    UUID merujukNomorId, String asal, String alasanBatal, String alasanSisipan, String berkasSha256,
                    String berkasNama, OffsetDateTime berkasPada) {
}
