package school_management_system.com.school_management_system.enrollment;

import school_management_system.com.school_management_system.student.StudentStatus;

public class StudentNotActiveException extends RuntimeException {

    public StudentNotActiveException(Long studentId, StudentStatus status) {
        super("Student " + studentId + " is " + status + " and can no longer be enrolled");
    }
}
