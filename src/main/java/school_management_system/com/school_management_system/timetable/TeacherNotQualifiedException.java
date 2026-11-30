package school_management_system.com.school_management_system.timetable;

public class TeacherNotQualifiedException extends RuntimeException {

    public TeacherNotQualifiedException(Long teacherId, Long subjectId) {
        super("Teacher " + teacherId + " does not teach subject " + subjectId);
    }
}
