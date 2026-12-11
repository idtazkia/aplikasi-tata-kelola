package id.ac.tazkia.tatakelola.organisasi;

import java.util.List;

/**
 * What a change set would cause in other modules, shown on its page before it is enacted. A
 * module that depends on Organization implements it; Organization knows no other module. For now
 * one: documents waiting for the signature of a position whose holding ends, which Tawqi will send
 * back as HOLDER_ENDED and this application will send again to the new holder.
 */
public interface DampakPerubahan {

    /** Sentences for the change set's page, one per consequence; empty when there is none. */
    List<String> dampak(List<ItemPerubahan> item);
}
