package id.ac.tazkia.tatakelola.bersama;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;

/**
 * One page of a list that grows (Module 13, UI-41). {@code nomor} counts from 1; {@code jumlah} is
 * the number of rows on all pages. The links come from {@link Tautan}, so a page keeps its filters.
 */
public record Halaman<T>(List<T> isi, int nomor, long jumlah) {

    /** Rows on a page; the same on every list. */
    public static final int UKURAN = 25;

    /** The request parameter that carries the page number. */
    public static final String PARAMETER = "hal";

    /** {@code sql} without limit, with named parameters; it must state its order down to a unique column. */
    public static <T> Halaman<T> ambil(JdbcClient db, String sql, Map<String, ?> params, Class<T> kelas, Integer hal) {
        int nomor = nomor(hal);
        long jumlah = db.sql("select count(*) from (" + sql + ") semua").params(params).query(Long.class).single();
        Map<String, Object> p = new HashMap<>(params);
        p.put("batas", UKURAN);
        p.put("lewati", (nomor - 1) * UKURAN);
        return new Halaman<>(db.sql(sql + " limit :batas offset :lewati").params(p).query(kelas).list(), nomor, jumlah);
    }

    /** For a list that is computed in Java before it can be counted. */
    public static <T> Halaman<T> dari(List<T> semua, Integer hal) {
        int nomor = nomor(hal);
        return new Halaman<>(semua.stream().skip((long) (nomor - 1) * UKURAN).limit(UKURAN).toList(), nomor, semua.size());
    }

    /** No parameter is the first page; a number below one is an address nobody links to. */
    private static int nomor(Integer hal) {
        if (hal == null) {
            return 1;
        }
        if (hal < 1) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "halaman " + hal);
        }
        return hal;
    }

    public int banyak() {
        return (int) Math.max(1, (jumlah + UKURAN - 1) / UKURAN);
    }

    /** The first and last row of this page, counted over all of them. */
    public long dari() {
        return isi.isEmpty() ? 0 : (long) (nomor - 1) * UKURAN + 1;
    }

    public long hingga() {
        return isi.isEmpty() ? 0 : dari() + isi.size() - 1;
    }

    public boolean kosong() {
        return isi.isEmpty();
    }
}
