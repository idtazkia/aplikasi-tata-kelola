package id.ac.tazkia.tatakelola.ui;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import id.ac.tazkia.tatakelola.TestcontainersConfig;
import java.nio.file.Path;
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

    @BeforeEach
    void bukaHalaman() {
        context = browser.newContext();
        page = context.newPage();
        page.setDefaultTimeout(10_000);
    }

    @AfterEach
    void tutupHalaman() {
        // Closed after the TestWatcher has taken its screenshot.
        context.close();
    }

    protected String url(String path) {
        return "http://localhost:" + port + path;
    }
}
