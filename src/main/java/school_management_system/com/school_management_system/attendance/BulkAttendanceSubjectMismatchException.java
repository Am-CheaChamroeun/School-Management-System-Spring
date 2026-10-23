package school_management_system.com.school_management_system.attendance;

public class BulkAttendanceSubjectMismatchException extends RuntimeException {

    public BulkAttendanceSubjectMismatchException() {
        super("All enrollments in a bulk attendance request must belong to the same subject");
    }
}
