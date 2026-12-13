package id.ac.tazkia.tatakelola.naskah;

/**
 * A module whose documents are signed through Tawqi (Module 5 design A5): decrees, activity
 * documents, and documents other applications request. {@link LayananPengajuan} reads Tawqi's outcome and hands it to the owner of the
 * submission, which updates its own records in its own transaction and closes the round with
 * {@link LayananPengajuan#selesai}.
 */
public interface PemilikPengajuan {

    /** The owner's kind, as in {@link LayananPengajuan.Pengajuan#pemilik()}: {@code keputusan}, {@code naskah} or
     * {@code permintaan}. */
    String pemilik();

    /** Tawqi reports {@code SIGNED}; {@code pdf} is the signed file. */
    void ditandatangani(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, byte[] pdf, String sumber);

    /** A signer rejected the document ({@code SIGNER_REJECTED}). */
    void ditolak(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, String alasan, String sumber);

    /**
     * A signer's term or holding ended while it waited ({@code HOLDER_ENDED}, {@code TERM_ENDED}):
     * closes the round as {@code berakhir} and records it. The document keeps its number and waits
     * for the new signer; nothing is resubmitted here.
     */
    void berakhir(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, String alasan, String sumber);

    /**
     * Resubmits a document whose round ended: the signers checked again for today, the document
     * re-rendered with the same number, a new round sent. Refused with {@code PerubahanDitolak}
     * while a signer is not ready (nobody exercises the position, Tawqi has another or no holder,
     * the holder has not activated).
     */
    LayananPengajuan.Kiriman ajukanUlang(java.util.UUID pemilikId);

    /**
     * The document still waits for a new signer, for this reason; told at every check. For an owner
     * that shows the reason on its own record; the round keeps it in any case.
     */
    default void menungguPenanda(java.util.UUID pemilikId, String karena) {
    }

    /** How the record is named in notifications, and its reference for the link (Module 5 design A7). */
    String label(java.util.UUID pemilikId);

    String rujukan(java.util.UUID pemilikId);
}
