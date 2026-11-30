package school_management_system.com.school_management_system.common.time;

import java.time.Clock;
import java.time.ZoneId;
import java.util.TimeZone;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * One source of "now" for business rules, so "today" does not depend on how the
 * server happens to be configured, and tests can fix the date.
 */
@Configuration
public class ClockConfig {

    /**
     * A configured zone also becomes the JVM default, so every "now" in the
     * application agrees with it.
     */
    public ClockConfig(@Value("${app.time-zone:}") String timeZone) {
        if (!timeZone.isBlank()) {
            TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(timeZone)));
        }
    }

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
