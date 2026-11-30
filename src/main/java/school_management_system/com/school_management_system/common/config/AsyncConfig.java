package school_management_system.com.school_management_system.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Without this, @Async methods (e.g. notification email sends) would run
 * synchronously on the calling thread like any other method call - Spring
 * only hands them off to a separate thread when async support is enabled.
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
