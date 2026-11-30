package school_management_system.com.school_management_system.common.security;

/**
 * How far a teacher's access to student records reaches.
 */
public enum TeacherScopeMode {
    /**
     * Only classes the teacher is actually assigned to: a timetable slot for the
     * subject in the student's classroom, or being that classroom's homeroom
     * teacher. The default (least privilege).
     */
    CLASSROOM,
    /** Every student taking a subject the teacher is qualified in. */
    SUBJECT
}
