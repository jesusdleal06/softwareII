package co.edu.unipamplona.villadent.shared.clock;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /**
     * Legacy zone kept as the fallback for work without a resolved clinic. Business
     * decisions use the zone of the clinic that owns the data.
     */
    public static final ZoneId ZONE = ZoneId.of("America/Bogota");

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
