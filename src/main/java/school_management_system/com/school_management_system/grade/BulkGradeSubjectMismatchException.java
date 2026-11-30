package school_management_system.com.school_management_system.grade;

public class BulkGradeSubjectMismatchException extends RuntimeException {

    public BulkGradeSubjectMismatchException() {
        super("All enrollments in a bulk grade request must belong to the same subject");
    }
}
