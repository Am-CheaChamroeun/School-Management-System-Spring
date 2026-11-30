package school_management_system.com.school_management_system.auth;

import java.io.IOException;

import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import school_management_system.com.school_management_system.user.UserPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// A missing/invalid token is left anonymous here; anyRequest().authenticated()
// in SecurityConfig is what turns that into the actual 401.
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;
    private final SessionRegistry sessions;

    public JwtAuthenticationFilter(JwtService jwtService, UserDetailsService userDetailsService,
            SessionRegistry sessions) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.sessions = sessions;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(BEARER_PREFIX.length());

        if (jwtService.isAccessToken(token) && SecurityContextHolder.getContext().getAuthentication() == null) {
            authenticate(request, token);
        }

        filterChain.doFilter(request, response);
    }

    /**
     * The account is re-read on every request, so disabling it or changing the
     * password takes effect immediately. A rejected token leaves the request
     * anonymous, which ends in a 401.
     */
    private void authenticate(HttpServletRequest request, String token) {
        UserDetails userDetails;
        try {
            userDetails = userDetailsService.loadUserByUsername(jwtService.extractEmail(token));
        } catch (UsernameNotFoundException e) {
            log.debug("Token refers to an account that no longer exists");
            return;
        }
        if (!userDetails.isEnabled() || isOutdated(userDetails, token)) {
            return;
        }
        String sessionId = jwtService.extractSessionId(token);
        if (sessionId != null) {
            if (sessions.isRevoked(sessionId)) {
                return;
            }
            if (userDetails instanceof UserPrincipal principal) {
                userDetails = principal.inSession(sessionId);
            }
        }
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private boolean isOutdated(UserDetails userDetails, String token) {
        return userDetails instanceof UserPrincipal principal
                && principal.getTokenVersion() != jwtService.extractTokenVersion(token);
    }
}
