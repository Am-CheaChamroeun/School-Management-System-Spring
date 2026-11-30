package school_management_system.com.school_management_system.auth;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Limits for the endpoints that need no sign-in. */
@ConfigurationProperties("app.rate-limit")
public record AuthRateLimitProperties(
        @DefaultValue("true") boolean enabled,
        /** Failed sign-ins for one email from one address. */
        @DefaultValue("5") int loginPerAccount,
        /** Failed sign-ins from one address, over all accounts. A school may share one address. */
        @DefaultValue("30") int loginPerAddress,
        @DefaultValue("15m") Duration loginWindow,
        @DefaultValue("3") int forgotPerAccount,
        @DefaultValue("10") int forgotPerAddress,
        @DefaultValue("10") int resetPerAddress,
        @DefaultValue("1h") Duration passwordWindow) {
}
