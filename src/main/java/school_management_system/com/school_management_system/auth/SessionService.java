package school_management_system.com.school_management_system.auth;

import java.util.List;

public interface SessionService {

    List<SessionResponse> getOwn();

    void revokeOwn(String sessionId);

    /** Ends every session except the one making the request. */
    void revokeOthers();
}
