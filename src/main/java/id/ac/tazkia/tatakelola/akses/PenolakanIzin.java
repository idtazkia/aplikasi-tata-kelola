package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Answers 403 and says which permission was missing (UI-09): on the page by its name, in the log by
 * its constant with the account and the address. The API gets JSON.
 */
class PenolakanIzin implements AccessDeniedHandler {

    /** Names of the permissions that would open the page, for the error page. */
    static final String IZIN_KURANG = "izinKurang";

    private static final Logger LOG = LoggerFactory.getLogger(PenolakanIzin.class);

    private final List<AturanHalaman.Aturan> aturan;
    private final boolean api;

    PenolakanIzin(List<AturanHalaman.Aturan> aturan, boolean api) {
        this.aturan = aturan;
        this.api = api;
    }

    @Override
    public void handle(HttpServletRequest req, HttpServletResponse res, AccessDeniedException e) throws IOException {
        Pengguna p = (Pengguna) req.getAttribute(Pengguna.ATRIBUT);
        // A refusal for another reason (the anti-forgery token, a record) is not a missing permission.
        List<Izin> kurang = p == null ? List.of() : AturanHalaman.untuk(aturan, req)
            .filter(izin -> izin.stream().noneMatch(p::boleh)).orElse(List.of());
        LOG.warn("Ditolak {} {} untuk akun {}: {}", req.getMethod(), req.getRequestURI(), p == null ? null : p.akunId(),
            kurang.isEmpty() ? e.getMessage() : "tanpa izin " + kurang);
        String nama = kurang.stream().map(Izin::nama).collect(Collectors.joining(" atau "));
        if (api) {
            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"aturan\":\"izin_kurang\",\"pesan\":\"%s\"}".formatted(nama.isEmpty()
                ? "Alamat ini tidak tersedia." : "Peran Anda tidak memiliki izin: " + nama + "."));
            return;
        }
        if (!nama.isEmpty()) {
            req.setAttribute(IZIN_KURANG, nama);
        }
        res.sendError(HttpServletResponse.SC_FORBIDDEN);
    }
}
