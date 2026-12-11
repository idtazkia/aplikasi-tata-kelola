package id.ac.tazkia.tatakelola.naskah;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({PengaturanNaskah.Naskah.class, PengaturanNaskah.Tawqi.class})
class KonfigurasiNaskah {
}
