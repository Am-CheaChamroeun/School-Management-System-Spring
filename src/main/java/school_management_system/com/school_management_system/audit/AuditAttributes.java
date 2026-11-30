package school_management_system.com.school_management_system.audit;

/** Request attributes the audit log reads. */
public final class AuditAttributes {

    /** Set where the caller is identified by something other than an access token, such as sign-in. */
    public static final String ACTOR_USER_ID = "audit.actorUserId";

    private AuditAttributes() {
    }
}
