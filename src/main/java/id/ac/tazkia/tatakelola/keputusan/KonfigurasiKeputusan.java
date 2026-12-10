package id.ac.tazkia.tatakelola.keputusan;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({PengaturanKeputusan.Umum.class, PengaturanKeputusan.Naskah.class,
    PengaturanKeputusan.Tawqi.class})
class KonfigurasiKeputusan {
}
