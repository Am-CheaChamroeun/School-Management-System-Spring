// The adapter/translation layer between our User entity and Spring Security's UserDetails interface. This allows Spring Security to work with our custom User entity without needing to know its internal structure.
package school_management_system.com.school_management_system.user;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Adapts our {@link User} entity to the shape Spring Security expects
 * ({@link UserDetails}), so the rest of the security machinery (filters,
 * AuthenticationManager) never has to know about our entity directly.
 */
public class UserPrincipal implements UserDetails {

    private final User user;

    private final String sessionId;

    public UserPrincipal(User user) {
        this(user, null);
    }

    public UserPrincipal(User user, String sessionId) {
        this.user = user;
        this.sessionId = sessionId;
    }

    public UserPrincipal inSession(String id) {
        return new UserPrincipal(user, id);
    }

    /** The sign-in this principal belongs to; null for tokens issued before sessions existed. */
    public String getSessionId() {
        return sessionId;
    }

    public Long getId() {
        return user.getId();
    }

    public int getTokenVersion() {
        return user.getTokenVersion();
    }

    public Role getRole() {
        return user.getRole();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
    }

    @Override
    public String getPassword() {
        return user.getPasswordHash();
    }

    @Override
    public String getUsername() {
        return user.getEmail();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return user.isEnabled();
    }
}
