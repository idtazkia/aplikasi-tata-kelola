package id.ac.tazkia.tatakelola.bersama;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.RequestContextUtils;
import tools.jackson.databind.ObjectMapper;

/**
 * Two halves of one thing, a form on a page of its own (Module 13, UI-42 and UI-43). Opening it:
 * only a procedure declared with {@link Tindakan} and open to the person. Sending it: a refusal
 * ({@code galat} in the flash attributes) returns to the form, with what was typed, instead of to
 * the record, where the person would have to find the form again and fill it in from the start.
 */
@Component
public class PemeriksaTindakan implements HandlerInterceptor {

    public static final String PARAMETER = "aksi";
    /** The typed values and the address of their form; js/komponen.js puts them back. */
    public static final String ISIAN = "isian";
    public static final String ALAMAT_ISIAN = "alamatIsian";

    private static final Logger LOG = LoggerFactory.getLogger(PemeriksaTindakan.class);

    private final ObjectMapper json;

    PemeriksaTindakan(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws IOException {
        // Not on the error dispatch: reading a parameter of an upload that was too large fails again there.
        if (req.getDispatcherType() == DispatcherType.REQUEST && req.getMethod().equals("GET") && req.getParameter(PARAMETER) != null && handler instanceof HandlerMethod h
                && halaman(h) && tindakan(h, req).isEmpty()) {
            LOG.info("Tindakan {} tidak ada di {}", req.getParameter(PARAMETER), req.getRequestURI());
            res.sendError(HttpServletResponse.SC_NOT_FOUND);
            return false;
        }
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest req, HttpServletResponse res, Object handler, ModelAndView mav)
            throws IOException {
        if (mav == null || req.getDispatcherType() != DispatcherType.REQUEST || !(handler instanceof HandlerMethod h)) {
            return;
        }
        if (req.getMethod().equals("GET")) {
            Optional<Tindakan> t = tindakan(h, req);
            if (t.isEmpty()) {
                return;
            }
            if (!Boolean.TRUE.equals(mav.getModel().get(t.get().bila()))) {
                LOG.warn("Tindakan {} di {} ditolak: {} tidak terpenuhi", t.get().value(), req.getRequestURI(), t.get().bila());
                mav.clear();
                res.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            mav.setViewName(mav.getViewName() + "-" + t.get().value());
        } else if (mav.getViewName() != null && mav.getViewName().startsWith("redirect:")) {
            kembaliKeIsian(req, mav);
        }
    }

    private void kembaliKeIsian(HttpServletRequest req, ModelAndView mav) {
        FlashMap kirim = RequestContextUtils.getOutputFlashMap(req);
        if (kirim == null || !kirim.containsKey("galat")) {
            return;
        }
        Optional<URI> asal = asal(req);
        // Without a referrer (a client that sends none) the handler's own redirect stands.
        if (asal.isEmpty()) {
            return;
        }
        Map<String, String[]> isian = new HashMap<>(req.getParameterMap());
        isian.remove("_csrf");
        kirim.put(ISIAN, json.writeValueAsString(isian));
        kirim.put(ALAMAT_ISIAN, req.getRequestURI());
        String tujuan = asal.get().getRawPath() + (asal.get().getRawQuery() == null ? "" : "?" + asal.get().getRawQuery());
        mav.setViewName("redirect:" + tujuan.substring(req.getContextPath().length()));
    }

    /** The page the form stood on, when it is one of this application. */
    private static Optional<URI> asal(HttpServletRequest req) {
        return Optional.ofNullable(req.getHeader("Referer")).map(URI::create)
            .filter(u -> u.getHost() != null && u.getHost().equals(req.getServerName()) && u.getRawPath() != null
                && u.getRawPath().startsWith(req.getContextPath() + "/"));
    }

    /** Pages only: the agent API has parameters of its own. */
    private static boolean halaman(HandlerMethod h) {
        return h.getMethod().getReturnType() == String.class && !h.getBeanType().getSimpleName().startsWith("Api");
    }

    private static Optional<Tindakan> tindakan(HandlerMethod h, HttpServletRequest req) {
        String aksi = req.getParameter(PARAMETER);
        return aksi == null ? Optional.empty()
            : Arrays.stream(h.getMethod().getAnnotationsByType(Tindakan.class)).filter(t -> t.value().equals(aksi)).findFirst();
    }
}
