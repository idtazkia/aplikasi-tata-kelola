package id.ac.tazkia.tatakelola.bersama;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.CssLinkResourceTransformer;
import org.springframework.web.servlet.resource.VersionResourceResolver;

/**
 * The theme of the installation (ADR-0008), served from its directory at {@code /tema/}. Its
 * addresses carry a hash of the content, as those of {@code css/} and {@code js/} do, so a browser
 * keeps a file until it changes.
 */
@Configuration
@EnableConfigurationProperties(PengaturanTampilan.class)
class KonfigurasiTampilan implements WebMvcConfigurer {

    private final Path tema;
    private final PemeriksaTindakan tindakan;

    KonfigurasiTampilan(PengaturanTampilan pengaturan, PemeriksaTindakan tindakan) {
        this.tema = Path.of(pengaturan.tema()).toAbsolutePath();
        this.tindakan = tindakan;
        if (!Files.isReadable(tema.resolve("tema.css"))) {
            throw new IllegalStateException("tatakelola.tampilan.tema: tidak ada tema.css yang terbaca di " + tema);
        }
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry r) {
        r.addResourceHandler("/tema/**").addResourceLocations(tema.toUri().toString())
            .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic())
            .resourceChain(true)
            .addResolver(new VersionResourceResolver().addContentVersionStrategy("/**"))
            .addTransformer(new CssLinkResourceTransformer());
    }

    @Override
    public void addInterceptors(InterceptorRegistry r) {
        r.addInterceptor(tindakan);
    }

    @ControllerAdvice
    static class ModelTampilan {

        private final PengaturanTampilan pengaturan;

        ModelTampilan(PengaturanTampilan pengaturan) {
            this.pengaturan = pengaturan;
        }

        @ModelAttribute("institusi")
        String institusi() {
            return pengaturan.institusi();
        }
    }
}
