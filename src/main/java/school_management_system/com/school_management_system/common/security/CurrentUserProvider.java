package school_management_system.com.school_management_system.common.security;

import java.time.LocalDate;
import java.time.Clock;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.timetable.TimetableRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.UserPrincipal;

/**
 * Central place to ask "who is calling right now, and if they're a student,
 * teacher, or parent, which Student/Teacher/Guardian row is theirs" - keeps
 * that lookup out of every service that needs to scope data to the logged-in
 * user.
 */
@Component
public class CurrentUserProvider {

    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final GuardianRepository guardianRepository;
    private final TimetableRepository timetableRepository;
    private final TeacherScopeMode teacherScope;
    private final Clock clock;

    public CurrentUserProvider(
            StudentRepository studentRepository,
            TeacherRepository teacherRepository,
            GuardianRepository guardianRepository,
            TimetableRepository timetableRepository,
            @Value("${app.security.teacher-scope:CLASSROOM}") TeacherScopeMode teacherScope,
            Clock clock) {
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.guardianRepository = guardianRepository;
        this.timetableRepository = timetableRepository;
        this.teacherScope = teacherScope;
        this.clock = clock;
    }

    public UserPrincipal getPrincipal() {
        return (UserPrincipal) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    /** For "who did this" columns; null when there is no signed-in user (scheduled jobs). */
    public Long getUserIdOrNull() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return null;
        }
        return principal.getId();
    }

    public boolean isStudent() {
        return getPrincipal().getRole() == Role.STUDENT;
    }

    public Long getOwnStudentId() {
        Long userId = getPrincipal().getId();
        return studentRepository.findByUserId(userId)
                .map(Student::getId)
                .orElseThrow(() -> new AccessDeniedException("No student record linked to this account"));
    }

    public boolean isTeacher() {
        return getPrincipal().getRole() == Role.TEACHER;
    }

    public Long getOwnTeacherId() {
        Long userId = getPrincipal().getId();
        return teacherRepository.findByUserId(userId)
                .map(Teacher::getId)
                .orElseThrow(() -> new AccessDeniedException("No teacher record linked to this account"));
    }

    public boolean teacherTeachesSubject(Long subjectId) {
        return teacherRepository.existsByIdAndSubjects_Id(getOwnTeacherId(), subjectId);
    }

    /**
     * Is the calling teacher assigned to teach this subject to this classroom?
     * Being qualified in the subject ({@link #teacherTeachesSubject}) is checked
     * separately.
     */
    public boolean teacherAssignedTo(Long subjectId, ClassRoom classRoom) {
        if (teacherScope == TeacherScopeMode.SUBJECT) {
            return true;
        }
        if (classRoom == null) {
            return false;
        }
        return isHomeroomTeacherOf(classRoom) || timetableRepository
                .teachesSubjectToClassOn(classRoom.getId(), getOwnTeacherId(), subjectId, LocalDate.now(clock));
    }

    public boolean isHomeroomTeacherOf(ClassRoom classRoom) {
        return classRoom != null && classRoom.getHomeroomTeacher() != null
                && classRoom.getHomeroomTeacher().getId().equals(getOwnTeacherId());
    }

    /** Every student the calling teacher currently has a reason to see. */
    public Set<Long> getTeacherStudentIds() {
        return studentRepository.findIdsVisibleToTeacher(getOwnTeacherId(), isSubjectWideTeacherScope(),
                LocalDate.now(clock));
    }

    public boolean isSubjectWideTeacherScope() {
        return teacherScope == TeacherScopeMode.SUBJECT;
    }

    public boolean isParent() {
        return getPrincipal().getRole() == Role.PARENT;
    }

    public Long getOwnGuardianId() {
        Long userId = getPrincipal().getId();
        return guardianRepository.findByUserId(userId)
                .map(Guardian::getId)
                .orElseThrow(() -> new AccessDeniedException("No guardian record linked to this account"));
    }

    /** Transactional because the guardian's children are loaded lazily. */
    @Transactional(readOnly = true)
    public Set<Long> getOwnStudentIds() {
        Long userId = getPrincipal().getId();
        Guardian guardian = guardianRepository.findByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("No guardian record linked to this account"));
        return guardian.getStudents().stream().map(Student::getId).collect(Collectors.toSet());
    }
}
