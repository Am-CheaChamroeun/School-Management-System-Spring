package school_management_system.com.school_management_system.enrollment;

public class AlreadyEnrolledException extends RuntimeException {

    public AlreadyEnrolledException(Long subjectId) {
        super("Already enrolled in subject " + subjectId + " for this term");
    }
}
