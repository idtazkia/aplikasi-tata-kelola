package id.ac.tazkia.tatakelola.bersama;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The application's clock, in the institution's time zone; tests replace it to fix "now". */
@Configuration
class KonfigurasiWaktu {

    @Bean
    Clock jam() {
        return Clock.system(ZoneId.of("Asia/Jakarta"));
    }
}
