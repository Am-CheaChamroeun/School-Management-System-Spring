package school_management_system.com.school_management_system.user;

import java.time.LocalDateTime;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.exception.AccountAlreadyExistsException;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;

@Service
public class UserAccountServiceImpl implements UserAccountService {

    private final UserRepository userRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;

    public UserAccountServiceImpl(
            UserRepository userRepository,
            TeacherRepository teacherRepository,
            StudentRepository studentRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public UserAccountResponse createTeacherAccount(CreateTeacherAccountRequest request) {
        Teacher teacher = teacherRepository.findById(request.teacherId())
                .orElseThrow(() -> new TeacherNotFoundException(request.teacherId()));

        if (teacher.getUser() != null) {
            throw new AccountAlreadyExistsException("Teacher " + request.teacherId() + " already has an account");
        }

        User user = createUser(teacher.getEmail(), request.password(), Role.TEACHER);
        teacher.setUser(user);
        teacherRepository.save(teacher);

        return toResponse(user);
    }

    @Override
    public UserAccountResponse createStudentAccount(CreateStudentAccountRequest request) {
        Student student = studentRepository.findById(request.studentId())
                .orElseThrow(() -> new StudentNotFoundException(request.studentId()));

        if (student.getUser() != null) {
            throw new AccountAlreadyExistsException("Student " + request.studentId() + " already has an account");
        }

        User user = createUser(student.getEmail(), request.password(), Role.STUDENT);
        student.setUser(user);
        studentRepository.save(student);

        return toResponse(user);
    }

    //   ========================= Private Helper Methods ========================

    private User createUser(String email, String rawPassword, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setEnabled(true);
        user.setCreatedAt(LocalDateTime.now());
        return userRepository.save(user);
    }

    private UserAccountResponse toResponse(User user) {
        return new UserAccountResponse(user.getId(), user.getEmail(), user.getRole());
    }
}
