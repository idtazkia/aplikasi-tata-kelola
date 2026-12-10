package id.ac.tazkia.tatakelola.akses;

/**
 * A sign-in, or a session, refused by a rule of ACC-02 to ACC-06. {@code kode} is shown on the
 * sign-in page, translated, and recorded in the audit trail.
 */
class MasukDitolak extends RuntimeException {

    final String kode;

    MasukDitolak(String kode) {
        super(kode);
        this.kode = kode;
    }
}
