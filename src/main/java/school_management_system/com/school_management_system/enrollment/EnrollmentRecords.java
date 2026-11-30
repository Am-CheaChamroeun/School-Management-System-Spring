package school_management_system.com.school_management_system.enrollment;

/**
 * Something recorded against an enrollment, such as grades. While any exists,
 * the enrollment may not move to another student, subject or term.
 */
public interface EnrollmentRecords {

    void assertNone(Long enrollmentId);
}
