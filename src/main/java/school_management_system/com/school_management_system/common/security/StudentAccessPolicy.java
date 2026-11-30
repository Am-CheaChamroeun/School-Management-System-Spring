package school_management_system.com.school_management_system.common.security;

import org.springframework.security.access.AccessDeniedException;

/**
 * Who may look at one student's records: an administrator, the student, a linked
 * parent, or a teacher who currently teaches or supervises them.
 */
public final class StudentAccessPolicy {

    private StudentAccessPolicy() {
    }

    public static void assertCanView(CurrentUserProvider user, Long studentId) {
        boolean allowed = true;
        if (user.isStudent()) {
            allowed = studentId.equals(user.getOwnStudentId());
        } else if (user.isParent()) {
            allowed = user.getOwnStudentIds().contains(studentId);
        } else if (user.isTeacher()) {
            allowed = user.getTeacherStudentIds().contains(studentId);
        }
        if (!allowed) {
            throw new AccessDeniedException("You do not have access to this student's records");
        }
    }
}
