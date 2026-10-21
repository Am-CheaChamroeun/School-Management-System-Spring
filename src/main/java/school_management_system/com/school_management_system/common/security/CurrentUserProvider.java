package school_management_system.com.school_management_system.common.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.UserPrincipal;

/**
 * Central place to ask "who is calling right now, and if they're a student,
 * which Student row is theirs" - keeps that lookup out of every service that
 * needs to scope data to the logged-in STUDENT.
 */
@Component
public class CurrentUserProvider {

    private final StudentRepository studentRepository;

    public CurrentUserProvider(StudentRepository studentRepository) {
        this.studentRepository = studentRepository;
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
}
