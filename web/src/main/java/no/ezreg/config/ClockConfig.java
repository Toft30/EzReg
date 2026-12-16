package no.ezreg.config;

import java.time.Clock;
import no.ezreg.time.MutableClock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /** All kode som treng "no", spør denne klokka. Då kan testar og simulator styre tida. */
    @Bean
    Clock clock(@Value("${ezreg.clock.mutable:false}") boolean mutable) {
        return mutable ? new MutableClock(Clock.systemUTC()) : Clock.systemUTC();
    }
}
