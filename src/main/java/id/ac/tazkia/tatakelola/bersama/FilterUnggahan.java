package id.ac.tazkia.tatakelola.bersama;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses an upload above {@code tatakelola.berkas.ukuran-maks} before anything reads the form. Left
 * to the multipart parser, the form of a file that is too large arrives without its fields, the CSRF
 * check misses its token, and the person is told they have no permission.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FilterUnggahan extends OncePerRequestFilter {

    /** The limit in megabytes, for the page that explains the refusal. */
    public static final String BATAS_MB = "batasUnggahanMb";

    private static final Logger LOG = LoggerFactory.getLogger(FilterUnggahan.class);

    private final PenyimpananBerkas.Pengaturan pengaturan;

    FilterUnggahan(PenyimpananBerkas.Pengaturan pengaturan) {
        this.pengaturan = pengaturan;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain rantai)
            throws ServletException, IOException {
        String jenis = req.getContentType();
        long batas = pengaturan.ukuranMaks().toBytes();
        if (jenis != null && jenis.startsWith("multipart/") && req.getContentLengthLong() > batas) {
            LOG.warn("Unggahan {} byte ke {} ditolak; batasnya {} byte (tatakelola.berkas.ukuran-maks)",
                req.getContentLengthLong(), req.getRequestURI(), batas);
            req.setAttribute(BATAS_MB, pengaturan.ukuranMaks().toMegabytes());
            res.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
            return;
        }
        rantai.doFilter(req, res);
    }
}
