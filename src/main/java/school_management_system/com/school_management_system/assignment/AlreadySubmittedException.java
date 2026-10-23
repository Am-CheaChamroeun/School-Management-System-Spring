package school_management_system.com.school_management_system.assignment;

public class AlreadySubmittedException extends RuntimeException {

    public AlreadySubmittedException(Long assignmentId) {
        super("Already submitted assignment " + assignmentId);
    }
}
