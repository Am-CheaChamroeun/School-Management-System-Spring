package school_management_system.com.school_management_system.common.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.UserPrincipal;

/**
 * Central place to ask "who is calling right now, and if they're a student
 * or teacher, which Student/Teacher row is theirs" - keeps that lookup out
 * of every service that needs to scope data to the logged-in user.
 */
@Component
public class CurrentUserProvider {

    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;

    public CurrentUserProvider(StudentRepository studentRepository, TeacherRepository teacherRepository) {
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
    }

    public UserPrincipal getPrincipal() {
        return (UserPrincipal) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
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
}
