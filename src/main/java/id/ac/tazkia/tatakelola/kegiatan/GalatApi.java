package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import tools.jackson.core.JacksonException;

/**
 * Errors of the agent API (design section 12): a refusal by a rule is 422 with its rule code, a
 * malformed or missing field 400, a record that does not exist 404. Always
 * {@code {"aturan", "pesan"}}.
 */
// Ahead of Spring's problem-details handler, which would answer 400 in its own format.
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {ApiKegiatanController.class, id.ac.tazkia.tatakelola.prodi.ApiProdiController.class,
    id.ac.tazkia.tatakelola.kewajiban.ApiKewajibanController.class, id.ac.tazkia.tatakelola.strategi.ApiStrategiController.class,
    id.ac.tazkia.tatakelola.mutu.ApiMutuController.class,
    id.ac.tazkia.tatakelola.akreditasi.ApiAkreditasiController.class, id.ac.tazkia.tatakelola.bahan.ApiDataRujukanController.class,
    id.ac.tazkia.tatakelola.bahan.ApiBahanController.class,
    id.ac.tazkia.tatakelola.integrasi.ApiIntegrasiController.class})
class GalatApi {

    private static final Logger LOG = LoggerFactory.getLogger(GalatApi.class);

    @ExceptionHandler(PerubahanDitolak.class)
    ResponseEntity<Map<String, String>> ditolak(PerubahanDitolak e) {
        String pesan = e.isPesanSendiri() ? e.getMessage() : "Ditolak aturan " + e.getAturan() + ".";
        int kode = e.getAturan().endsWith("_tidak_ada") ? 404 : 422;
        return ResponseEntity.status(kode).body(ApiKegiatanController.galat(e.getAturan(), pesan));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
        MissingServletRequestPartException.class, MethodArgumentTypeMismatchException.class, JacksonException.class})
    ResponseEntity<Map<String, String>> salahBentuk(Exception e) {
        return ResponseEntity.badRequest().body(ApiKegiatanController.galat("permintaan_tidak_sah", pesan(e)));
    }

    /** Names the field for a body that does not parse, so the agent knows what to correct. */
    private static String pesan(Exception e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof JacksonException j && !j.getPath().isEmpty()) {
                String medan = j.getPath().stream().map(r -> r.getPropertyName() != null ? r.getPropertyName()
                    : "[" + r.getIndex() + "]").collect(java.util.stream.Collectors.joining("."));
                return "Medan " + medan + " tidak sah: " + j.getOriginalMessage();
            }
        }
        return e.getMessage();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> tidakAda(IllegalArgumentException e) {
        LOG.info("API: {}", e.getMessage());
        return ResponseEntity.status(404).body(ApiKegiatanController.galat("tidak_ada", e.getMessage()));
    }
}
