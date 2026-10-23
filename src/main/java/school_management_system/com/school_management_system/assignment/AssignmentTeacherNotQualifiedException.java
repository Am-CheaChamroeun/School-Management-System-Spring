package school_management_system.com.school_management_system.assignment;

public class AssignmentTeacherNotQualifiedException extends RuntimeException {

    public AssignmentTeacherNotQualifiedException(Long teacherId, Long subjectId) {
        super("Teacher " + teacherId + " does not teach subject " + subjectId);
    }
}
