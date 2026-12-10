package id.ac.tazkia.tatakelola.organisasi;

import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataAccessException;

/**
 * A change refused by a rule (ADR-0003). {@code aturan} is the rule's name, the same for table
 * constraints and for trigger rules, so callers recognise a refusal by name.
 *
 * <p>{@code pesanSendiri} tells whether the message was written by this application (a trigger
 * rule or a Java check, in Indonesian, ids included) or is PostgreSQL's own generic text for a
 * table constraint, which is not shown to users. {@code rincian} is PostgreSQL's detail, which for
 * an exclusion constraint names the existing row in conflict.
 */
public class PerubahanDitolak extends RuntimeException {

    private final String aturan;
    private final boolean pesanSendiri;
    private final String rincian;

    public PerubahanDitolak(String aturan, String pesan) {
        this(aturan, pesan, true, null);
    }

    private PerubahanDitolak(String aturan, String pesan, boolean pesanSendiri, String rincian) {
        super(pesan);
        this.aturan = aturan;
        this.pesanSendiri = pesanSendiri;
        this.rincian = rincian;
    }

    public String getAturan() {
        return aturan;
    }

    public boolean isPesanSendiri() {
        return pesanSendiri;
    }

    public String getRincian() {
        return rincian;
    }

    /** Translates a refusal by the database; anything else is not a refusal and is rethrown. */
    public static PerubahanDitolak dari(DataAccessException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof PSQLException p && p.getServerErrorMessage() != null
                    && p.getServerErrorMessage().getConstraint() != null) {
                ServerErrorMessage m = p.getServerErrorMessage();
                // RAISE in PL/pgSQL (the tolak() helper) reports this routine; table constraints do not.
                boolean dariAturanPemicu = "exec_stmt_raise".equals(m.getRoutine());
                return new PerubahanDitolak(m.getConstraint(), m.getMessage(), dariAturanPemicu, m.getDetail());
            }
        }
        throw e;
    }
}
