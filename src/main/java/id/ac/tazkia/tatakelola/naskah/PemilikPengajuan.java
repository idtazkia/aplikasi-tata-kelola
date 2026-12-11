package id.ac.tazkia.tatakelola.naskah;

/**
 * A module whose documents are signed through Tawqi (Module 5 design A5): decrees and activity
 * documents. {@link LayananPengajuan} reads Tawqi's outcome and hands it to the owner of the
 * submission, which updates its own records in its own transaction and closes the round with
 * {@link LayananPengajuan#selesai}.
 */
public interface PemilikPengajuan {

    /** The owner's kind, as in {@link LayananPengajuan.Pengajuan#pemilik()}: {@code keputusan} or {@code naskah}. */
    String pemilik();

    /** Tawqi reports {@code SIGNED}; {@code pdf} is the signed file. */
    void ditandatangani(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, byte[] pdf, String sumber);

    /** A signer rejected the document ({@code SIGNER_REJECTED}). */
    void ditolak(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, String alasan, String sumber);

    /** A signer's term or holding ended while it waited ({@code HOLDER_ENDED}, {@code TERM_ENDED}). */
    void berakhir(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, String alasan, String sumber);
}
