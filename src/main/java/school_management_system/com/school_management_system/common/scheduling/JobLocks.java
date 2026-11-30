package school_management_system.com.school_management_system.common.scheduling;

/** Keys for PostgreSQL advisory locks. Each must stay unique. */
public final class JobLocks {

    public static final long OVERDUE_INVOICES = 7_001L;
    public static final long FEE_INVOICES = 7_002L;
    public static final long TERM_ACTIVATION = 7_003L;
    public static final long ROLLOVER = 7_004L;
    /** Lesson changes and exam sessions are checked for clashes one at a time. */
    public static final long SCHEDULE = 7_005L;
    public static final long PAYMENT_REMINDERS = 7_006L;

    private JobLocks() {
    }
}
