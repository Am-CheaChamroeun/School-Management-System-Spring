package school_management_system.com.school_management_system.auth;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserRepository;

/**
 * Creates the one admin account on startup, if it is configured and doesn't
 * exist yet - so there is a way to log in without a manual SQL insert. Safe to run
 * on every restart: it's a no-op once the account exists.
 */
@Component
public class AdminSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);
    private static final int MINIMUM_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminSeeder(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${admin.seed.email:}") String adminEmail,
            @Value("${admin.seed.password:}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            log.info("No admin account seeded: admin.seed.email and admin.seed.password are not both set");
            return;
        }
        if (userRepository.findByEmail(adminEmail).isPresent()) {
            return;
        }
        if (adminPassword.length() < MINIMUM_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "admin.seed.password must be at least " + MINIMUM_PASSWORD_LENGTH + " characters");
        }

        User admin = new User();
        admin.setEmail(adminEmail);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        admin.setCreatedAt(LocalDateTime.now());
        userRepository.save(admin);
    }
}
