package id.ac.tazkia.tatakelola.bersama;

import java.util.UUID;

/** A module that closes records of its own to some employees (Module 13, UI-30, UI-36). */
public interface BatasBaca {

    /** False when the record is closed to the account; true also for a record this module does not close. */
    boolean boleh(UUID akun, Rujukan.Bagian rekaman);
}
