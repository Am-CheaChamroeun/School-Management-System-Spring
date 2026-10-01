package school_management_system.com.school_management_system.teacher;

public class TeacherNotFoundException extends RuntimeException {

    public TeacherNotFoundException(Long id) {
        super("Teacher not found: " + id);
    }
}
