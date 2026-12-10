package id.ac.tazkia.tatakelola.ui;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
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
    final List<String> galatHalaman = new ArrayList<>();

    @BeforeEach
    void bukaHalaman() {
        context = browser.newContext();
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
        // Closed after the TestWatcher has taken its screenshot.
        context.close();
        // A page that broke its own scripts fails the test even when the assertions passed:
        // under the CSP (ADR-0006) a blocked inline handler fails silently otherwise.
        org.assertj.core.api.Assertions.assertThat(galatHalaman).as("galat di halaman").isEmpty();
    }

    protected String url(String path) {
        return "http://localhost:" + port + path;
    }
}
