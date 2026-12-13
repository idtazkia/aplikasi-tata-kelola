package id.ac.tazkia.tatakelola.bersama;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A procedure with a page of its own (Module 13, UI-42), at the address of the list or record it
 * belongs to: {@code /strategi/indikator/IKU-1?aksi=lapor}. The handler stays the one that shows
 * the record; the page is the template of the same name with the procedure after it,
 * {@code strategi/indikator-detail-lapor.html}.
 * {@link PemeriksaTindakan} answers 404 to a procedure the handler does not declare and 403 to one
 * the person may not carry out.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Repeatable(Tindakan.Daftar.class)
public @interface Tindakan {

    /** The value of the parameter {@code aksi}. */
    String value();

    /** The model attribute that must be true for the procedure to be open (UI-13). */
    String bila();

    @Documented
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface Daftar {
        Tindakan[] value();
    }
}
