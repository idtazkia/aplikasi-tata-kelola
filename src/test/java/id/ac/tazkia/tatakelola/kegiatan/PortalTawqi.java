package id.ac.tazkia.tatakelola.kegiatan;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.WaitForSelectorState;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Acts as an official in the Tawqi sandbox (Tawqi developer guide, "Sandbox for client CI"):
 * signs or rejects through the portal with the authenticator code computed from the holder's
 * seed in docker/tawqi-uji/pack.yml, and ends a holding through the admin API. Each official
 * signs in a browser context of their own.
 */
final class PortalTawqi implements AutoCloseable {

    static final String PORTAL = "http://sign.localhost:8080";
    static final String API = PORTAL + "/api/v1";
    static final String KUNCI_API = "tq_2_FcC_glNH78PADIJRTqoY9aZWvdwTxBjGNOTegZ7so";  // gitleaks:allow (sandbox-only, public by design)
    static final String RAHASIA_WEBHOOK = "UPlGJsnvhR3xs1BdxO8I8PEWAt4V_2iqczqGlO4ynx4";  // gitleaks:allow (sandbox-only, public by design)
    static final String TOKEN_ADMIN = "tqa_py_xV2TI-kmdVMfL_L0VXC-VIjRwekSeVyBrv2-cBt0";  // gitleaks:allow (sandbox-only, public by design)

    /** The officials of the pack: email to TOTP seed (base32); a successor's is added when activated. */
    static final Map<String, String> BENIH = new ConcurrentHashMap<>(Map.of(
        "rina@contoh.invalid", "2GCQ672JIHXDGUN7SNW2L5E7LOG6C7BK",  // gitleaks:allow
        "budi@contoh.invalid", "SXPUFOSEGXBDNNWWV2AYG4QTUX52BXVO",  // gitleaks:allow
        "sari@contoh.invalid", "OFFLNWACKALFUSKQ6RLEHNXDJ2R26LLG",  // gitleaks:allow
        "fajar@contoh.invalid", "IS27EG2UH6VIJKFXSDJRJ3GSAYKG6A4Q",  // gitleaks:allow
        "lina@contoh.invalid", "5HWQHR7FA4J26EMGYHI2M45SOGQH7Y5F"));  // gitleaks:allow

    /** The last time step used per official: Tawqi accepts a code once, and only for a later step. */
    private static final Map<String, Long> LANGKAH_TERAKHIR = new ConcurrentHashMap<>();

    private final Playwright playwright = Playwright.create();
    private final Browser browser = playwright.chromium().launch();

    /** Signs as the official, in their own session. */
    void tandatangani(String dokumenId, String email) {
        try (BrowserContext c = browser.newContext()) {
            Page p = buka(c, dokumenId, email);
            p.locator("[data-tawqi=sign-confirm]").check();
            p.locator("[data-tawqi=sign-code]").fill(kode(email));
            p.locator("[data-tawqi=sign-submit]").click();
            tunggu(p, "signed");
        }
    }

    void tolak(String dokumenId, String email, String alasan) {
        try (BrowserContext c = browser.newContext()) {
            Page p = buka(c, dokumenId, email);
            p.locator("[data-tawqi=reject-reason]").fill(alasan);
            p.locator("[data-tawqi=reject-submit]").click();
            tunggu(p, "rejected");
        }
    }

    /**
     * Activates an appointed holder through the portal, as the official does (Tawqi developer guide,
     * "Sandbox for client CI"): signs in, reads the authenticator key shown for enrollment, confirms
     * with its current code. The key is kept for signing; the code's step is used up.
     */
    void aktivasi(String email) {
        try (BrowserContext c = browser.newContext()) {
            Page p = c.newPage();
            masuk(p, PORTAL + "/aktivasi", email);
            langkah(p, "halaman aktivasi", () -> {
                p.navigate(PORTAL + "/aktivasi");
                p.locator("[data-tawqi=activate-form]").waitFor();
            });
            String benih = p.locator("[data-tawqi=totp-secret]").innerText().replaceAll("\\s+", "");
            BENIH.put(email, benih);
            p.locator("[data-tawqi=activate-code]").fill(kode(email));
            p.locator("[data-tawqi=activate-consent]").check();
            p.locator("[data-tawqi=activate-submit]").click();
            tunggu(p, "activated");
        }
    }

    /**
     * Signs in through the mock provider, then opens the document. Where the login returns to is
     * Tawqi's choice, so the document is opened explicitly once the session exists.
     */
    private static Page buka(BrowserContext c, String dokumenId, String email) {
        Page p = c.newPage();
        masuk(p, PORTAL + "/dokumen/" + dokumenId, email);
        langkah(p, "halaman dokumen " + dokumenId, () -> {
            p.navigate(PORTAL + "/dokumen/" + dokumenId);
            p.locator("[data-tawqi=sign-form], [data-tawqi=reject-form]").first().waitFor();
        });
        return p;
    }

    private static void masuk(Page p, String tujuan, String email) {
        langkah(p, "halaman masuk", () -> {
            p.navigate(tujuan);
            p.locator("[data-tawqi=login]").click();
        });
        langkah(p, "formulir penyedia OIDC tiruan", () -> {
            p.locator("input[name=username]").fill(email);
            p.locator("textarea[name=claims]").fill("{\"email\":\"" + email + "\",\"email_verified\":true}");
            p.locator("input[type=submit]").click();
            p.waitForURL(u -> u.startsWith(PORTAL) && !u.contains("/masuk"));
        });
    }

    /** Runs one step of the portal; on failure, the URL, the page's text and a screenshot. */
    private static void langkah(Page p, String apa, Runnable kerja) {
        try {
            kerja.run();
        } catch (RuntimeException e) {
            java.nio.file.Path gambar = java.nio.file.Path.of("target", "playwright-debug",
                "tawqi-" + System.currentTimeMillis() + ".png");
            p.screenshot(new Page.ScreenshotOptions().setPath(gambar).setFullPage(true));
            String teks = p.locator("body").innerText();
            throw new IllegalStateException("Portal Tawqi gagal pada " + apa + " di " + p.url() + " (" + gambar + "): "
                + teks.substring(0, Math.min(600, teks.length())), e);
        }
    }

    private static void tunggu(Page p, String status) {
        String galat = p.locator("[data-error]").count() > 0 ? p.locator("[data-error]").first().getAttribute("data-error")
            : "tanpa data-error";
        langkah(p, "hasil " + status + " (" + galat + ")", () -> p.locator("[data-status=" + status + "]")
            .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE)));
    }

    /**
     * The code for the official's next usable step: the current step, or the next one when the
     * current was already used (Tawqi accepts one step either way), waiting when both were.
     */
    static String kode(String email) {
        String benih = BENIH.get(email);
        if (benih == null) {
            throw new IllegalArgumentException("Tidak ada benih TOTP untuk " + email + " di pack.yml");
        }
        long sekarang = Instant.now().getEpochSecond() / 30;
        long langkah = Math.max(sekarang, LANGKAH_TERAKHIR.getOrDefault(email, Long.MIN_VALUE) + 1);
        if (langkah > sekarang + 1) {
            tidur((langkah - 1) * 30_000 - Instant.now().toEpochMilli() + 1_000);
        }
        LANGKAH_TERAKHIR.put(email, langkah);
        return totp(base32(benih), langkah);
    }

    /** RFC 6238: HMAC-SHA1, 6 digits. */
    static String totp(byte[] kunci, long langkah) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(kunci, "HmacSHA1"));
            byte[] h = mac.doFinal(ByteBuffer.allocate(8).putLong(langkah).array());
            int o = h[h.length - 1] & 0x0f;
            int bin = ((h[o] & 0x7f) << 24) | ((h[o + 1] & 0xff) << 16) | ((h[o + 2] & 0xff) << 8) | (h[o + 3] & 0xff);
            return String.format(Locale.ROOT, "%06d", bin % 1_000_000);
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    static byte[] base32(String s) {
        String abjad = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        int buffer = 0;
        int bit = 0;
        for (char ch : s.replace("=", "").toUpperCase(Locale.ROOT).toCharArray()) {
            int v = abjad.indexOf(ch);
            if (v < 0) {
                throw new IllegalArgumentException("Bukan base32: " + ch);
            }
            buffer = (buffer << 5) | v;
            bit += 5;
            if (bit >= 8) {
                o.write((buffer >> (bit - 8)) & 0xff);
                bit -= 8;
            }
        }
        return o.toByteArray();
    }

    /** Ends the active holding of a position through the admin API, as an early end of term. */
    static void akhiriPemegang(String kodeJabatan, String alasan) {
        JsonNode posisi = JsonMapper.builder().build().readTree(kirim("GET", "/admin/positions", null, null));
        for (JsonNode p : posisi) {
            if (kodeJabatan.equals(p.get("code").asString())) {
                for (JsonNode h : p.get("holders")) {
                    if ("ACTIVE".equals(h.get("status").asString())) {
                        kirim("POST", "/admin/holders/" + h.get("id").asString() + "/end",
                            HttpRequest.BodyPublishers.ofString("{\"reason\":\"" + alasan + "\"}"), "application/json");
                        return;
                    }
                }
            }
        }
        throw new IllegalStateException("Jabatan " + kodeJabatan + " tanpa pemegang aktif di /admin/positions: " + posisi);
    }

    /**
     * Appoints a holder through the admin API with the appointment decree's PDF, as tata-kelola will
     * push appointments made by decree (review R13). Today in real time: Tawqi's clock is real.
     */
    static void angkat(String kodeJabatan, String email, String namaTampil, String nip, String nomorSk, byte[] pdf) {
        java.time.LocalDate hariIni = java.time.LocalDate.now();
        String metadata = JsonMapper.builder().build().writeValueAsString(java.util.Map.of(
            "position", kodeJabatan, "email", email, "displayName", namaTampil, "nip", nip,
            "skNumber", nomorSk, "skDate", hariIni.toString(), "termStart", hariIni.toString(),
            "termEnd", hariIni.plusYears(4).toString(), "emailNamedInSk", false));
        String batas = "batas" + java.util.UUID.randomUUID();
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        o.writeBytes(("--" + batas + "\r\nContent-Disposition: form-data; name=\"metadata\"\r\nContent-Type: application/json\r\n\r\n"
            + metadata + "\r\n--" + batas + "\r\nContent-Disposition: form-data; name=\"skFile\"; filename=\"sk.pdf\"\r\n"
            + "Content-Type: application/pdf\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        o.writeBytes(pdf);
        o.writeBytes(("\r\n--" + batas + "--\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        kirim("POST", "/admin/appointments", HttpRequest.BodyPublishers.ofByteArray(o.toByteArray()),
            "multipart/form-data; boundary=" + batas);
    }

    private static String kirim(String metode, String jalur, HttpRequest.BodyPublisher isi, String jenis) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(API + jalur))
            .header("Authorization", "Bearer " + TOKEN_ADMIN);
        if (isi == null) {
            b.method(metode, HttpRequest.BodyPublishers.noBody());
        } else {
            b.header("Content-Type", jenis).method(metode, isi);
        }
        try {
            HttpResponse<String> r = HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() / 100 != 2) {
                throw new IllegalStateException(metode + " " + jalur + " -> " + r.statusCode() + ": " + r.body());
            }
            return r.body();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static void tidur(long ms) {
        try {
            Thread.sleep(Math.max(0, ms));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        browser.close();
        playwright.close();
    }
}
