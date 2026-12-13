package id.ac.tazkia.tatakelola.bersama;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Links to the page being shown with one parameter changed, for pages and tabs of a list:
 * {@code ${@tautan.halaman(2)}} keeps the filters, {@code ${@tautan.dengan('kelompok', 'luar')}}
 * keeps them too and goes back to the first page.
 */
@Component("tautan")
public class Tautan {

    public String halaman(int nomor) {
        return susun(kini().replaceQueryParam(Halaman.PARAMETER, nomor));
    }

    public String dengan(String nama, Object nilai) {
        UriComponentsBuilder u = kini().replaceQueryParam(Halaman.PARAMETER);
        return susun(nilai == null ? u.replaceQueryParam(nama) : u.replaceQueryParam(nama, nilai));
    }

    private static UriComponentsBuilder kini() {
        return ServletUriComponentsBuilder.fromCurrentRequest();
    }

    /** Path and query only: the host is the browser's business, not a proxy header's. */
    private static String susun(UriComponentsBuilder u) {
        var c = u.build(true);
        return c.getPath() + (c.getQuery() == null ? "" : "?" + c.getQuery());
    }
}
