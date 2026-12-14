package id.ac.tazkia.tatakelola.ui;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.AriaRole;
import id.ac.tazkia.tatakelola.DataUji;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.extension.TestWatcher;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/**
 * Browser tests: the application runs on a random port with a PostgreSQL container, and a real
 * Chromium drives its pages. One browser per test class, a fresh context (cookies, storage) per
 * test. A failing test leaves a screenshot in {@code target/playwright-debug/}.
 *
 * <p>To watch the browser: {@code ./mvnw verify -Dplaywright.headless=false -Dplaywright.slowmo=300}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
public abstract class PlaywrightTestBase {

    private static final Path DEBUG = Path.of("target", "playwright-debug");

    static Playwright playwright;
    static Browser browser;
    BrowserContext context;
    protected Page page;

    @LocalServerPort
    int port;

    @RegisterExtension
    final TestWatcher simpanBuktiGagal = new TestWatcher() {
        @Override
        public void testFailed(ExtensionContext ctx, Throwable cause) {
            if (page != null) {
                String nama = ctx.getRequiredTestClass().getSimpleName() + "-" + ctx.getRequiredTestMethod().getName();
                page.screenshot(new Page.ScreenshotOptions().setPath(DEBUG.resolve(nama + ".png")).setFullPage(true));
            }
        }
    };

    @BeforeAll
    static void bukaBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
            .setHeadless(!"false".equals(System.getProperty("playwright.headless")))
            .setSlowMo(Double.parseDouble(System.getProperty("playwright.slowmo", "0"))));
    }

    @AfterAll
    static void tutupBrowser() {
        browser.close();
        playwright.close();
    }

    /** Script errors and console errors (a CSP violation is one) seen by the page during the test. */
    protected final List<String> galatHalaman = new ArrayList<>();

    /** Further browsers opened by a test, for a second user signed in at the same time. */
    final List<BrowserContext> konteksLain = new ArrayList<>();

    private static BrowserContext konteksBaru() {
        BrowserContext k = browser.newContext();
        // The stand-in provider's login page loads a web font from the internet; answering it
        // locally keeps sign-in fast and the tests independent of the network.
        k.route("**://fonts.googleapis.com/**",
            r -> r.fulfill(new Route.FulfillOptions().setStatus(200).setContentType("text/css").setBody("")));
        return k;
    }

    /** A page in a separate browser (own cookies), for a second user. Closed after the test. */
    protected Page halamanLain() {
        BrowserContext k = konteksBaru();
        konteksLain.add(k);
        Page p = k.newPage();
        p.setDefaultTimeout(10_000);
        return p;
    }

    @BeforeEach
    void bukaHalaman() {
        context = konteksBaru();
        page = context.newPage();
        page.setDefaultTimeout(10_000);
        page.onPageError(galatHalaman::add);
        page.onConsoleMessage(m -> {
            if (m.type().equals("error")) {
                galatHalaman.add(m.text());
            }
        });
    }

    @AfterEach
    void tutupHalaman() {
        tutupKonteks();
        // A page that broke its own scripts fails the test even when the assertions passed:
        // under the CSP (ADR-0006) a blocked inline handler fails silently otherwise.
        org.assertj.core.api.Assertions.assertThat(galatHalaman).as("galat di halaman").isEmpty();
    }

    /**
     * Closes the browsers of this test; closing again does nothing. A subclass that empties the
     * database after a test calls this first: JUnit runs its clean-up before {@link #tutupHalaman},
     * and a page still loading, e.g. the PDF inside it, would ask for a record already removed.
     */
    protected void tutupKonteks() {
        konteksLain.forEach(BrowserContext::close);
        context.close();
    }

    protected String url(String path) {
        return "http://localhost:" + port + path;
    }

    /** Signs in with a verified office account of the allowed domain; the email is also the Google subject. */
    protected void masuk(String email) {
        masuk(page, email, email, true, "contoh.invalid");
    }

    protected void masuk(Page p, String email) {
        masuk(p, email, email, true, "contoh.invalid");
    }

    /** Signs in as the first administrator, with the installation account's subject ({@link DataUji}). */
    protected void masukSebagaiPemasang() {
        masuk(page, DataUji.SUBJEK_PEMASANG, "admin@contoh.invalid", true, "contoh.invalid");
    }

    /**
     * From the sign-in page through the stand-in provider's form (Access design, section 1), with
     * the claims a test chooses; {@code hd} null leaves the claim out, as for a personal Google
     * account. Ends on whatever page the application sends the browser to.
     */
    protected void masuk(Page p, String subjek, String email, boolean terverifikasi, String hd) {
        p.navigate(url("/masuk"));
        p.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Masuk dengan Google")).click();
        p.locator("input[name=username]").fill(subjek);
        p.locator("textarea[name=claims]").fill("{\"email\":\"" + email + "\",\"email_verified\":" + terverifikasi
            + (hd == null ? "" : ",\"hd\":\"" + hd + "\"") + "}");
        p.locator("input[type=submit]").click();
        p.waitForURL(u -> u.startsWith(url("/")) && !u.contains("/login/oauth2/"));
    }
}
