package id.ac.tazkia.tatakelola.bersama;

/** A record looked up by its id does not exist: 404 on a page and in the API. */
public class CatatanTidakAda extends IllegalArgumentException {

    public CatatanTidakAda(String pesan) {
        super(pesan);
    }
}
