package school_management_system.com.school_management_system.auth;

import java.util.List;

import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.user.UserPrincipal;

@Service
public class SessionServiceImpl implements SessionService {

    private final SessionRegistry sessions;
    private final CurrentUserProvider currentUserProvider;
    private final JwtService jwtService;

    public SessionServiceImpl(SessionRegistry sessions, CurrentUserProvider currentUserProvider,
            JwtService jwtService) {
        this.sessions = sessions;
        this.currentUserProvider = currentUserProvider;
        this.jwtService = jwtService;
    }

    @Override
    public List<SessionResponse> getOwn() {
        UserPrincipal principal = currentUserProvider.getPrincipal();
        return sessions.list(principal.getId(), principal.getSessionId());
    }

    @Override
    public void revokeOwn(String sessionId) {
        if (!sessions.revoke(currentUserProvider.getPrincipal().getId(), sessionId,
                jwtService.getRefreshTokenExpirationMs())) {
            throw ApiException.notFound("Session not found");
        }
    }

    @Override
    public void revokeOthers() {
        UserPrincipal principal = currentUserProvider.getPrincipal();
        sessions.list(principal.getId(), principal.getSessionId()).stream()
                .filter(session -> !session.current())
                .forEach(session -> sessions.revoke(
                        principal.getId(), session.id(), jwtService.getRefreshTokenExpirationMs()));
    }
}
