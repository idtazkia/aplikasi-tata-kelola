package id.ac.tazkia.tatakelola.bersama;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * Roles a person holds because of facts a module keeps (Module 13 design section 1): a position, a
 * function, an audit team, a grant. {@link HakAkses} adds up the answers of all modules.
 */
public interface SumberPeran {

    Set<Peran> peran(UUID orang, LocalDate t);
}
