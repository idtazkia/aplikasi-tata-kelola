package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.naskah.WebhookTawqi;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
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
    public static final String KUNCI_PEMEGANG = "kunci-pemegang-uji";
    public static final String RAHASIA = "rahasia-uji";

    /** A position as Tawqi holds it; {@code email} null for no holder in term. */
    public record Posisi(String kode, String judul, String nama, String email, boolean aktif) {
    }

    /** A Plh in term beside the holder of the position. */
    public record Plh(String nama, String email, boolean aktif) {
    }

    /** A holder appointed through the admin API; {@code status} as Tawqi's. */
    public static final class Pemegang {
        public final String id = UUID.randomUUID().toString();
        public final JsonNode metadata;
        public final byte[] sk;
        public volatile String nip;
        public volatile String nidn;
        public volatile String status = "PENDING_ACTIVATION";
        public volatile String alasanAkhir;
        public volatile String alasanKoreksi;

        Pemegang(JsonNode metadata, byte[] sk) {
            this.metadata = metadata;
            this.sk = sk;
            this.nip = teks("nip");
            this.nidn = teks("nidn");
        }

        public String teks(String medan) {
            return metadata.hasNonNull(medan) ? metadata.get(medan).asString() : null;
        }

        public boolean plh() {
            return metadata.get("acting").asBoolean();
        }

        LocalDate mulai() {
            return LocalDate.parse(teks("termStart"));
        }

        LocalDate sampai() {
            return LocalDate.parse(teks("termEnd"));
        }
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
        /** Each signer's status by position code, in the submitted order. */
        public final Map<String, String> statusPenanda = java.util.Collections.synchronizedMap(new LinkedHashMap<>());
        final Map<String, String> waktuPenanda = new ConcurrentHashMap<>();
        volatile String penolak;

        Dokumen(String kode, String referensi, JsonNode metadata, byte[] pdf) {
            this.kode = kode;
            this.referensi = referensi;
            this.metadata = metadata;
            this.pdf = pdf;
            for (JsonNode s : metadata.get("signers")) {
                statusPenanda.put(s.get("username").asString(), "PENDING");
            }
        }

        /** The first signer's position code. */
        public String kodeJabatan() {
            return metadata.get("signers").get(0).get("username").asString();
        }

        public List<String> kodePenanda() {
            List<String> k = new ArrayList<>();
            metadata.get("signers").forEach(s -> k.add(s.get("username").asString()));
            return k;
        }

        public JsonNode kotak() {
            return metadata.get("signers").get(0).get("signaturePlacement");
        }

        public JsonNode kotak(String kode) {
            for (JsonNode s : metadata.get("signers")) {
                if (s.get("username").asString().equals(kode)) {
                    return s.get("signaturePlacement");
                }
            }
            throw new IllegalArgumentException("bukan penanda tangan: " + kode);
        }

        public String alur() {
            return metadata.get("workflow").asString();
        }

        public String jenisDokumen() {
            return metadata.get("documentType").asString();
        }
    }

    /** A webhook as Tawqi would send it. */
    public record Webhook(String isi, String tanda, String kiriman) {
    }

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final Map<String, Posisi> POSISI = new ConcurrentHashMap<>();
    private static final Map<String, Plh> PLH = new ConcurrentHashMap<>();
    private static final List<Pemegang> PEMEGANG = java.util.Collections.synchronizedList(new ArrayList<>());
    private static final List<Map<String, Object>> DARURAT = java.util.Collections.synchronizedList(new ArrayList<>());
    /** The email of a holder Tawqi answers without an NIP; null for none. */
    public static volatile String tanpaNip;
    private static volatile int gagalAdmin;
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
        PLH.clear();
        PEMEGANG.clear();
        DARURAT.clear();
        gagalAdmin = 0;
        tanpaNip = null;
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

    /** The position's acting holder in term today. */
    public static void plh(String kode, String nama, String email, boolean aktif) {
        PLH.put(kode, new Plh(nama, email, aktif));
    }

    public static void hapusPlh(String kode) {
        PLH.remove(kode);
    }

    /** Every admin API call answers {@code status} (401, 503), until 0. */
    public static void gagalkanAdmin(int status) {
        gagalAdmin = status;
    }

    /** Holders appointed through the admin API, in order. */
    public static List<Pemegang> pemegang() {
        return List.copyOf(PEMEGANG);
    }

    /** The official activates: the holding in term today becomes the one that signs. */
    public static void aktivasi(Pemegang p) {
        p.status = "ACTIVE";
        if (p.plh()) {
            plh(p.teks("position"), p.teks("displayName"), p.teks("email"), true);
        } else {
            posisi(p.teks("position"), POSISI.get(p.teks("position")).judul(), p.teks("displayName"), p.teks("email"), true);
        }
    }

    /** Ended on Tawqi's admin pages with an emergency reason. */
    public static void akhiriDarurat(Pemegang p, String alasan) {
        p.status = "ENDED";
        p.alasanAkhir = alasan;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("at", java.time.Instant.now(JamUji.JAM).toString());
        m.put("actor", "admin@contoh.invalid");
        m.put("change", "end");
        m.put("entityType", "PositionHolder");
        m.put("entityId", p.id);
        m.put("reason", alasan);
        DARURAT.add(m);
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

    /** Every signer signs: the signed PDF is the submitted one with a marker appended, still a PDF. */
    public static Webhook tandatangani(Dokumen d) {
        Webhook w = null;
        for (String k : d.kodePenanda()) {
            if (d.statusPenanda.get(k).equals("PENDING")) {
                w = tandatanganiOleh(d, k);
            }
        }
        return w;
    }

    /**
     * One signer signs, in any order (ANY_ORDER). Returns the webhook when this was the last
     * signature, null otherwise: Tawqi sends no webhook per signer.
     */
    public static Webhook tandatanganiOleh(Dokumen d, String kode) {
        if (!"PENDING".equals(d.statusPenanda.get(kode)) || !d.status.equals("PENDING")) {
            throw new IllegalStateException("penanda " + kode + " tidak menunggu pada " + d.kode);
        }
        d.statusPenanda.put(kode, "SIGNED");
        d.waktuPenanda.put(kode, "2027-01-11T02:%02d:00Z".formatted(d.waktuPenanda.size()));
        if (d.statusPenanda.values().stream().allMatch("SIGNED"::equals)) {
            d.ditandatangani = gabung(d.pdf, ("\n%% ditandatangani " + d.kode + "\n").getBytes(StandardCharsets.US_ASCII));
            d.status = "SIGNED";
            return webhook(d, null);
        }
        return null;
    }

    /** The first signer still waiting rejects. {@code jenis}: SIGNER_REJECTED, HOLDER_ENDED, TERM_ENDED. */
    public static Webhook tolak(Dokumen d, String jenis, String alasan) {
        String kode = d.kodePenanda().stream().filter(k -> d.statusPenanda.get(k).equals("PENDING")).findFirst()
            .orElseThrow(() -> new IllegalStateException("tidak ada penanda yang menunggu pada " + d.kode));
        return tolakOleh(d, kode, jenis, alasan);
    }

    /** One rejection ends the whole document. */
    public static Webhook tolakOleh(Dokumen d, String kode, String jenis, String alasan) {
        d.statusPenanda.put(kode, "REJECTED");
        d.penolak = kode;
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
            if (jalur.startsWith("/api/v1/admin/")) {
                layaniAdmin(x, metode, jalur.substring("/api/v1/admin".length()));
                return;
            }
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

    private static final Pattern PEMEGANG_ID = Pattern.compile("/holders/([^/]+)(/end|/identifiers)?");

    /** The admin API as an API client with holder-admin reaches it (Tawqi PositionService, release 2026.12.12). */
    private static synchronized void layaniAdmin(HttpExchange x, String metode, String jalur) throws IOException {
        if (!("Bearer " + KUNCI_PEMEGANG).equals(x.getRequestHeaders().getFirst("Authorization"))) {
            masalah(x, 401, "Missing, unknown or revoked token");
            return;
        }
        if (gagalAdmin != 0) {
            masalah(x, gagalAdmin, "Refused by the test");
            return;
        }
        Matcher m = PEMEGANG_ID.matcher(jalur);
        if (metode.equals("GET") && jalur.equals("/manual-overrides")) {
            java.time.Instant.parse(x.getRequestURI().getQuery().substring("since=".length()));
            json(x, 200, List.copyOf(DARURAT));
        } else if (metode.equals("POST") && jalur.equals("/appointments")) {
            angkat(x);
        } else if (m.matches()) {
            Pemegang p = PEMEGANG.stream().filter(h -> h.id.equals(m.group(1))).findFirst().orElse(null);
            if (p == null) {
                masalah(x, 404, "Unknown holder");
            } else if (metode.equals("GET") && m.group(2) == null) {
                json(x, 200, pemegangJson(p));
            } else if (p.status.equals("ENDED")) {
                masalah(x, 409, "Holder already ended");
            } else {
                JsonNode isi = JSON.readTree(x.getRequestBody().readAllBytes());
                if ("/end".equals(m.group(2))) {
                    p.status = "ENDED";
                    p.alasanAkhir = isi.get("reason").asString();
                } else {
                    p.nip = isi.get("nip").asString();
                    p.nidn = isi.hasNonNull("nidn") ? isi.get("nidn").asString() : null;
                    p.alasanKoreksi = isi.get("reason").asString();
                }
                json(x, 200, pemegangJson(p));
            }
        } else {
            masalah(x, 403, "Not a holder endpoint");
        }
    }

    private static void angkat(HttpExchange x) throws IOException {
        Map<String, byte[]> bagian = multipart(x);
        Pemegang baru = new Pemegang(JSON.readTree(bagian.get("metadata")), bagian.get("skFile"));
        for (String wajib : List.of("position", "email", "displayName", "nip", "skNumber", "skDate", "termStart", "termEnd",
                "emailNamedInSk", "acting")) {
            if (!baru.metadata.hasNonNull(wajib)) {
                masalah(x, 400, wajib + " is required");
                return;
            }
        }
        if (!POSISI.containsKey(baru.teks("position"))) {
            masalah(x, 404, "Unknown position " + baru.teks("position"));
            return;
        }
        for (Pemegang p : PEMEGANG) {
            if (!p.status.equals("ENDED") && p.teks("position").equals(baru.teks("position")) && java.util.Arrays.equals(p.sk, baru.sk)) {
                json(x, 200, pemegangJson(p));
                return;
            }
        }
        if (!baru.metadata.get("emailNamedInSk").asBoolean()) {
            masalah(x, 400, "The email must be named in the SK");
        } else if (!baru.sampai().isAfter(baru.mulai())) {
            masalah(x, 400, "termEnd must be after termStart");
        } else if (baru.sampai().isBefore(LocalDate.now(JamUji.JAM))) {
            masalah(x, 400, "termEnd is in the past");
        } else if (PEMEGANG.stream().anyMatch(p -> !p.status.equals("ENDED") && p.teks("position").equals(baru.teks("position"))
            && p.plh() == baru.plh() && !baru.mulai().isAfter(p.sampai()) && !baru.sampai().isBefore(p.mulai()))) {
            masalah(x, 409, "Term overlaps another holder of " + baru.teks("position"));
        } else {
            PEMEGANG.add(baru);
            json(x, 201, pemegangJson(baru));
        }
    }

    private static Map<String, Object> pemegangJson(Pemegang p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.id);
        for (String medan : List.of("position", "email", "displayName", "skNumber", "skDate", "termStart", "termEnd")) {
            m.put(medan, p.teks(medan));
        }
        m.put("nip", p.nip);
        m.put("nidn", p.nidn);
        m.put("acting", p.plh());
        m.put("status", p.status);
        return m;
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
                if (!java.util.Arrays.equals(d.pdf, pdf) || !d.metadata.equals(metadata)) {
                    masalah(x, 409, "externalReference exists with different content");
                    return;
                }
                json(x, 200, dokumenJson(d));
                return;
            }
        }
        JsonNode penanda = metadata.get("signers");
        String alur = metadata.get("workflow").asString();
        if (!(penanda.size() == 1 ? "SINGLE" : "ANY_ORDER").equals(alur) && !(penanda.size() > 1 && alur.equals("SEQUENTIAL"))) {
            masalah(x, 400, "Workflow " + alur + " does not fit " + penanda.size() + " signers");
            return;
        }
        if (!metadata.hasNonNull("documentType")) {
            masalah(x, 400, "documentType is required");
            return;
        }
        if (metadata.get("title").asString().length() > 500 || metadata.get("subject").get("name").asString().length() > 255) {
            masalah(x, 400, "title takes 500 characters, subject.name 255");
            return;
        }
        for (JsonNode s : penanda) {
            Posisi p = POSISI.get(s.get("username").asString());
            Plh plh = PLH.get(s.get("username").asString());
            boolean siap = s.get("acting").asBoolean() ? plh != null && plh.aktif()
                : p != null && p.email() != null && p.aktif();
            if (!siap) {
                masalah(x, 403, "Signer without an active certificate or outside the term of office");
                return;
            }
        }
        Dokumen d = new Dokumen("UJI-2027-%05d".formatted(++urutKode), referensi, metadata, pdf);
        DOKUMEN.put(d.id, d);
        json(x, 201, dokumenJson(d));
    }

    /** An invented NIP, different for each holder; {@link #tanpaNip} takes one away. */
    public static String nip(String email) {
        return email.equals(tanpaNip) ? null : "T-" + email.substring(0, email.indexOf('@')).toUpperCase(java.util.Locale.ROOT);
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
            h.put("nip", nip(p.email()));
            h.put("activated", p.aktif());
            m.put("holder", h);
        }
        Plh plh = PLH.get(p.kode());
        if (plh == null) {
            m.put("actingHolder", null);
        } else {
            m.put("actingHolder", Map.of("name", plh.nama(), "email", plh.email(), "nip", nip(plh.email()), "activated", plh.aktif()));
        }
        return m;
    }

    private static Map<String, Object> dokumenJson(Dokumen d) {
        List<Map<String, Object>> daftar = new ArrayList<>();
        for (String k : d.kodePenanda()) {
            Map<String, Object> penanda = new LinkedHashMap<>();
            Posisi p = POSISI.get(k);
            penanda.put("username", k);
            penanda.put("name", p == null ? null : p.nama());
            penanda.put("status", d.statusPenanda.get(k));
            penanda.put("signedAt", d.waktuPenanda.get(k));
            penanda.put("rejectionKind", k.equals(d.penolak) ? d.jenisTolak : null);
            penanda.put("rejectionReason", k.equals(d.penolak) ? d.alasan : null);
            daftar.add(penanda);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.id);
        m.put("documentCode", d.kode);
        m.put("externalReference", d.referensi);
        m.put("status", d.status);
        m.put("verificationUrl", "https://verifikasi.contoh.invalid/d/" + d.kode);
        m.put("signers", daftar);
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
