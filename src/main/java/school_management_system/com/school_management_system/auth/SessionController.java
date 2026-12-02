package school_management_system.com.school_management_system.auth;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/users/me/sessions")
public class SessionController {

    private final SessionService sessionService;

    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Operation(summary = "Where you are signed in")
    @GetMapping
    public List<SessionResponse> getOwn() {
        return sessionService.getOwn();
    }

    @Operation(summary = "End one of your sessions")
    @DeleteMapping("/{sessionId}")
    public void revoke(@PathVariable String sessionId) {
        sessionService.revokeOwn(sessionId);
    }

    @Operation(summary = "Sign out your other sessions")
    @DeleteMapping
    public void revokeOthers() {
        sessionService.revokeOthers();
    }
}
