package school_management_system.com.school_management_system.common.security;

import org.springframework.security.access.AccessDeniedException;

import school_management_system.com.school_management_system.enrollment.Enrollment;

/** The teacher rules shared by grades and attendance. */
public final class TeacherRecordPolicy {

    private TeacherRecordPolicy() {
    }

    /** Writing needs both the subject qualification and an assignment to the student's class. */
    public static void assertCanRecord(CurrentUserProvider currentUser, Enrollment enrollment, String action) {
        if (!currentUser.isTeacher()) {
            return;
        }
        Long subjectId = enrollment.getSubject().getId();
        if (!currentUser.teacherTeachesSubject(subjectId)) {
            throw new AccessDeniedException("Teachers can only " + action + " for subjects they teach");
        }
        if (!currentUser.teacherAssignedTo(subjectId, enrollment.getStudent().getClassRoom())) {
            throw new AccessDeniedException("Teachers can only " + action + " for classes assigned to them");
        }
    }

    public static boolean canRead(CurrentUserProvider currentUser, Enrollment enrollment) {
        try {
            assertCanRead(currentUser, enrollment);
            return true;
        } catch (AccessDeniedException e) {
            return false;
        }
    }

    /** Reading is the same, except a homeroom teacher may read every subject of their class. */
    public static void assertCanRead(CurrentUserProvider currentUser, Enrollment enrollment) {
        if (!currentUser.isTeacher() || currentUser.isHomeroomTeacherOf(enrollment.getStudent().getClassRoom())) {
            return;
        }
        Long subjectId = enrollment.getSubject().getId();
        if (!currentUser.teacherTeachesSubject(subjectId)
                || !currentUser.teacherAssignedTo(subjectId, enrollment.getStudent().getClassRoom())) {
            throw new AccessDeniedException("Teachers can only access records of students they teach");
        }
    }
}
