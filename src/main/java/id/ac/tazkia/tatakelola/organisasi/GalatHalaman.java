package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.CatatanTidakAda;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * Opening a record that does not exist, e.g. through an old link, answers 404 (UI-46). The API has
 * its own answers, which come first. A refusal while something is being changed is not handled
 * here: the page of that change shows it.
 */
@ControllerAdvice(annotations = Controller.class)
class GalatHalaman {

    private static final Logger LOG = LoggerFactory.getLogger(GalatHalaman.class);

    @ExceptionHandler(CatatanTidakAda.class)
    void tidakAda(CatatanTidakAda e, HttpServletRequest req, HttpServletResponse res) throws IOException {
        jawab(e, req, res);
    }

    @ExceptionHandler(PerubahanDitolak.class)
    void ditolak(PerubahanDitolak e, HttpServletRequest req, HttpServletResponse res) throws IOException {
        if (!req.getMethod().equals("GET") || !e.getAturan().endsWith("_tidak_ada")) {
            throw e;
        }
        jawab(e, req, res);
    }

    private static void jawab(RuntimeException e, HttpServletRequest req, HttpServletResponse res) throws IOException {
        LOG.warn("{} {}: {}", req.getMethod(), req.getRequestURI(), e.getMessage());
        res.sendError(HttpServletResponse.SC_NOT_FOUND);
    }
}
