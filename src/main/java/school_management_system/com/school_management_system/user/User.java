package school_management_system.com.school_management_system.user;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String email;
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    private Role role;

    private boolean enabled = true;
    private LocalDateTime createdAt;

    // Set by an administrator; while set, nothing else may enable the account.
    private LocalDateTime suspendedAt;

    private Long suspendedBy;

    private String suspensionReason;

    // Tokens carry this number. Raising it makes every token issued before invalid.
    private int tokenVersion;

    private LocalDateTime passwordChangedAt;

    /** Signs the user out everywhere: older tokens stop being accepted. */
    public void invalidateTokens() {
        tokenVersion++;
    }
}
