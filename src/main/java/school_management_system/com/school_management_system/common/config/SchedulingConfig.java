package school_management_system.com.school_management_system.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Without this, @Scheduled methods (e.g. the overdue-invoice job) would
 * never fire - Spring only starts checking for them once scheduling support
 * is enabled.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
