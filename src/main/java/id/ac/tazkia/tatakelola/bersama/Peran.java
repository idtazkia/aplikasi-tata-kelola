package id.ac.tazkia.tatakelola.bersama;

/**
 * Roles (ACC-12, Q2), as stored in {@code peran_orang.peran} and used as authorities in URL rules.
 * Also the capacity recorded in the audit trail for actions done by a role (design, section 2).
 */
public final class Peran {

    public static final String ADMIN_ORGANISASI = "admin_organisasi";
    public static final String ADMIN_SISTEM = "admin_sistem";

    private Peran() {
    }
}
