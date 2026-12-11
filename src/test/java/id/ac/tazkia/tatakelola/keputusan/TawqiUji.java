package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.naskah.WebhookTawqi;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stand-in Tawqi (Module 4 design section 9): the calls this application makes, held in memory.
 * A plain HTTP server started once for every test context, as the OIDC stand-in is, so that tests
 * without a web server reach it too. A test signs or rejects a document here, then delivers the
 * webhook it builds ({@link #webhook}) to the application.
 */
public final class TawqiUji {

    public static final String KUNCI_API = "kunci-uji";
    public static final String RAHASIA = "rahasia-uji";

    /** A position as Tawqi holds it; {@code email} null for no holder in term. */
    public record Posisi(String kode, String judul, String nama, String email, boolean aktif) {
    }

    /** A submitted document. */
    public static final class Dokumen {
        public final String id = UUID.randomUUID().toString();
        public final String kode;
        public final String referensi;
        public final JsonNode metadata;
        public final byte[] pdf;
        public volatile String status = "PENDING";
        public volatile String jenisTolak;
        public volatile String alasan;
        public volatile String alasanCabut;
        public volatile byte[] ditandatangani;

        Dokumen(String kode, String referensi, JsonNode metadata, byte[] pdf) {
            this.kode = kode;
            this.referensi = referensi;
            this.metadata = metadata;
            this.pdf = pdf;
        }

        public String kodeJabatan() {
            return metadata.get("signers").get(0).get("username").asString();
        }

        public JsonNode kotak() {
            return metadata.get("signers").get(0).get("signaturePlacement");
        }
    }

    /** A webhook as Tawqi would send it. */
    public record Webhook(String isi, String tanda, String kiriman) {
    }

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final Map<String, Posisi> POSISI = new ConcurrentHashMap<>();
    private static final Map<String, Dokumen> DOKUMEN = new ConcurrentHashMap<>();
    private static final List<String> PANGGILAN = java.util.Collections.synchronizedList(new ArrayList<>());
    private static volatile int gagalAjukan;
    private static int urutKode;
    private static final HttpServer SERVER;

    static {
        try {
            SERVER = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        SERVER.createContext("/api/v1", TawqiUji::layani);
        SERVER.start();
    }

    private TawqiUji() {
    }

    public static String url() {
        return "http://127.0.0.1:" + SERVER.getAddress().getPort() + "/api/v1";
    }

    public static void kosongkan() {
        POSISI.clear();
        DOKUMEN.clear();
        PANGGILAN.clear();
        gagalAjukan = 0;
    }

    public static void posisi(String kode, String judul, String nama, String email, boolean aktif) {
        POSISI.put(kode, new Posisi(kode, judul, nama, email, aktif));
    }

    public static void hapusPosisi(String kode) {
        POSISI.remove(kode);
    }

    /** The next {@code n} submissions answer 503. */
    public static void gagalkanAjukan(int n) {
        gagalAjukan = n;
    }

    public static List<Dokumen> dokumen() {
        return DOKUMEN.values().stream().sorted(java.util.Comparator.comparing(d -> d.kode)).toList();
    }

    public static List<String> panggilan() {
        return List.copyOf(PANGGILAN);
    }

    public static Dokumen satuDokumen() {
        List<Dokumen> semua = dokumen();
        if (semua.size() != 1) {
            throw new IllegalStateException("Tawqi uji memegang " + semua.size() + " dokumen");
        }
        return semua.getFirst();
    }

    /** Signs: the signed PDF is the submitted one with a marker appended, still a PDF. */
    public static Webhook tandatangani(Dokumen d) {
        d.ditandatangani = gabung(d.pdf, ("\n%% ditandatangani " + d.kode + "\n").getBytes(StandardCharsets.US_ASCII));
        d.status = "SIGNED";
        return webhook(d, null);
    }

    /** {@code jenis}: SIGNER_REJECTED, HOLDER_ENDED, TERM_ENDED. */
    public static Webhook tolak(Dokumen d, String jenis, String alasan) {
        d.status = "REJECTED";
        d.jenisTolak = jenis;
        d.alasan = alasan;
        return webhook(d, alasan);
    }

    public static Webhook webhook(Dokumen d, String alasan) {
        Map<String, Object> isi = new LinkedHashMap<>();
        isi.put("documentId", d.id);
        isi.put("externalReference", d.referensi);
        isi.put("documentCode", d.kode);
        isi.put("status", d.status);
        isi.put("timestamp", "2027-01-11T02:00:00Z");
        if (alasan != null) {
            isi.put("reason", alasan);
        }
        if (d.jenisTolak != null) {
            isi.put("rejectionKind", d.jenisTolak);
        }
        String teks = JSON.writeValueAsString(isi);
        String tanda = "sha256=" + HexFormat.of().formatHex(
            WebhookTawqi.hmac(RAHASIA.getBytes(StandardCharsets.UTF_8), teks.getBytes(StandardCharsets.UTF_8)));
        return new Webhook(teks, tanda, UUID.randomUUID().toString());
    }

    // --- HTTP

    private static final Pattern DOKUMEN_ID = Pattern.compile("/api/v1/documents/([^/]+)(/signed\\.pdf|/revoke)?");
    private static final Pattern POSISI_KODE = Pattern.compile("/api/v1/positions/([^/]+)");

    private static void layani(HttpExchange x) throws IOException {
        try (x) {
            String jalur = x.getRequestURI().getPath();
            String metode = x.getRequestMethod();
            PANGGILAN.add(metode + " " + jalur);
            if (!KUNCI_API.equals(x.getRequestHeaders().getFirst("X-API-Key"))) {
                masalah(x, 401, "Missing, unknown or revoked API key");
                return;
            }
            Matcher m;
            if (metode.equals("GET") && jalur.equals("/api/v1/positions")) {
                List<Map<String, Object>> semua = POSISI.values().stream()
                    .sorted(java.util.Comparator.comparing(Posisi::kode)).map(TawqiUji::posisiJson).toList();
                json(x, 200, semua);
            } else if (metode.equals("GET") && (m = POSISI_KODE.matcher(jalur)).matches()) {
                Posisi p = POSISI.get(m.group(1));
                if (p == null) {
                    masalah(x, 404, "Position not granted to this key");
                } else if (p.email() == null) {
                    masalah(x, 409, "No holder in term today");
                } else {
                    json(x, 200, posisiJson(p));
                }
            } else if (metode.equals("POST") && jalur.equals("/api/v1/documents")) {
                ajukan(x);
            } else if ((m = DOKUMEN_ID.matcher(jalur)).matches()) {
                Dokumen d = DOKUMEN.get(m.group(1));
                if (d == null) {
                    masalah(x, 404, "Unknown document");
                } else if (m.group(2) == null && metode.equals("GET")) {
                    json(x, 200, dokumenJson(d));
                } else if ("/signed.pdf".equals(m.group(2)) && metode.equals("GET")) {
                    if (!d.status.equals("SIGNED")) {
                        masalah(x, 409, "Not signed");
                        return;
                    }
                    x.getResponseHeaders().set("Content-Type", "application/pdf");
                    x.sendResponseHeaders(200, d.ditandatangani.length);
                    x.getResponseBody().write(d.ditandatangani);
                } else if ("/revoke".equals(m.group(2)) && metode.equals("POST")) {
                    if (!d.status.equals("SIGNED")) {
                        masalah(x, 409, "Not signed");
                        return;
                    }
                    d.status = "REVOKED";
                    d.alasanCabut = JSON.readTree(x.getRequestBody().readAllBytes()).get("reason").asString();
                    json(x, 200, dokumenJson(d));
                } else {
                    masalah(x, 405, "Method not allowed");
                }
            } else {
                masalah(x, 404, "Not found");
            }
        } catch (RuntimeException e) {
            e.printStackTrace();
            throw e;
        }
    }

    private static synchronized void ajukan(HttpExchange x) throws IOException {
        if (gagalAjukan > 0) {
            gagalAjukan--;
            masalah(x, 503, "Storage unavailable; nothing was signed");
            return;
        }
        Map<String, byte[]> bagian = multipart(x);
        JsonNode metadata = JSON.readTree(bagian.get("metadata"));
        byte[] pdf = bagian.get("file");
        String referensi = metadata.get("externalReference").asString();
        for (Dokumen d : DOKUMEN.values()) {
            if (d.referensi.equals(referensi)) {
                if (!java.util.Arrays.equals(d.pdf, pdf)) {
                    masalah(x, 409, "externalReference exists with different content");
                    return;
                }
                json(x, 200, dokumenJson(d));
                return;
            }
        }
        String kode = metadata.get("signers").get(0).get("username").asString();
        Posisi p = POSISI.get(kode);
        if (p == null || p.email() == null || !p.aktif()) {
            masalah(x, 403, "Signer without an active certificate or outside the term of office");
            return;
        }
        Dokumen d = new Dokumen("UJI-2027-%05d".formatted(++urutKode), referensi, metadata, pdf);
        DOKUMEN.put(d.id, d);
        json(x, 201, dokumenJson(d));
    }

    private static Map<String, Object> posisiJson(Posisi p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", p.kode());
        m.put("title", p.judul());
        if (p.email() == null) {
            m.put("holder", null);
        } else {
            Map<String, Object> h = new LinkedHashMap<>();
            h.put("name", p.nama());
            h.put("email", p.email());
            h.put("activated", p.aktif());
            m.put("holder", h);
        }
        return m;
    }

    private static Map<String, Object> dokumenJson(Dokumen d) {
        Map<String, Object> penanda = new LinkedHashMap<>();
        penanda.put("username", d.kodeJabatan());
        penanda.put("status", d.status);
        penanda.put("rejectionKind", d.jenisTolak);
        penanda.put("rejectionReason", d.alasan);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.id);
        m.put("documentCode", d.kode);
        m.put("externalReference", d.referensi);
        m.put("status", d.status);
        m.put("signers", List.of(penanda));
        return m;
    }

    private static void json(HttpExchange x, int status, Object isi) throws IOException {
        byte[] b = JSON.writeValueAsBytes(isi);
        x.getResponseHeaders().set("Content-Type", "application/json");
        x.sendResponseHeaders(status, b.length);
        x.getResponseBody().write(b);
    }

    private static void masalah(HttpExchange x, int status, String detail) throws IOException {
        byte[] b = JSON.writeValueAsBytes(Map.of("status", status, "detail", detail));
        x.getResponseHeaders().set("Content-Type", "application/problem+json");
        x.sendResponseHeaders(status, b.length);
        x.getResponseBody().write(b);
    }

    /** Parts of a multipart body, by name. */
    private static Map<String, byte[]> multipart(HttpExchange x) throws IOException {
        String jenis = x.getRequestHeaders().getFirst("Content-Type");
        String batas = "--" + jenis.substring(jenis.indexOf("boundary=") + "boundary=".length()).replace("\"", "");
        byte[] isi = x.getRequestBody().readAllBytes();
        byte[] pemisah = batas.getBytes(StandardCharsets.US_ASCII);
        Map<String, byte[]> hasil = new LinkedHashMap<>();
        int i = cari(isi, pemisah, 0);
        while (i >= 0) {
            int mulai = i + pemisah.length;
            if (mulai + 1 < isi.length && isi[mulai] == '-' && isi[mulai + 1] == '-') {
                break;
            }
            int akhirKepala = cari(isi, "\r\n\r\n".getBytes(StandardCharsets.US_ASCII), mulai);
            String kepala = new String(isi, mulai, akhirKepala - mulai, StandardCharsets.UTF_8);
            Matcher m = Pattern.compile("name=\"([^\"]+)\"").matcher(kepala);
            if (!m.find()) {
                throw new IllegalStateException("bagian multipart tanpa nama: " + kepala);
            }
            int berikut = cari(isi, pemisah, akhirKepala + 4);
            hasil.put(m.group(1), java.util.Arrays.copyOfRange(isi, akhirKepala + 4, berikut - 2));
            i = berikut;
        }
        return hasil;
    }

    private static int cari(byte[] isi, byte[] pola, int dari) {
        outer:
        for (int i = dari; i <= isi.length - pola.length; i++) {
            for (int j = 0; j < pola.length; j++) {
                if (isi[i + j] != pola[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }

    private static byte[] gabung(byte[] a, byte[] b) {
        byte[] c = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, c, a.length, b.length);
        return c;
    }
}
