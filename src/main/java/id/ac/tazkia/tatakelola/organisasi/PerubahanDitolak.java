package id.ac.tazkia.tatakelola.organisasi;

import org.postgresql.util.PSQLException;
import org.springframework.dao.DataAccessException;

/**
 * A change refused by a rule of the database (ADR-0003). {@code aturan} is the rule's name,
 * the same for table constraints and for trigger rules, so callers recognise a refusal by name.
 */
public class PerubahanDitolak extends RuntimeException {

    private final String aturan;

    public PerubahanDitolak(String aturan, String pesan) {
        super(pesan);
        this.aturan = aturan;
    }

    public String getAturan() {
        return aturan;
    }

    /** Translates a refusal by the database; anything else is not a refusal and is rethrown. */
    static PerubahanDitolak dari(DataAccessException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof PSQLException p && p.getServerErrorMessage() != null
                    && p.getServerErrorMessage().getConstraint() != null) {
                return new PerubahanDitolak(p.getServerErrorMessage().getConstraint(),
                    p.getServerErrorMessage().getMessage());
            }
        }
        throw e;
    }
}
