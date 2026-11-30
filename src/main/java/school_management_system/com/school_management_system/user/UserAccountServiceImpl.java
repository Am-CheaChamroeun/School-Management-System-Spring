package school_management_system.com.school_management_system.user;

import java.time.LocalDateTime;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.AccountAlreadyExistsException;
import school_management_system.com.school_management_system.auth.RefreshTokenStore;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianNotFoundException;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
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
    private final GuardianRepository guardianRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserProvider currentUserProvider;
    private final RefreshTokenStore refreshTokenStore;

    public UserAccountServiceImpl(
            UserRepository userRepository,
            TeacherRepository teacherRepository,
            StudentRepository studentRepository,
            GuardianRepository guardianRepository,
            PasswordEncoder passwordEncoder,
            CurrentUserProvider currentUserProvider,
            RefreshTokenStore refreshTokenStore) {
        this.userRepository = userRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.guardianRepository = guardianRepository;
        this.passwordEncoder = passwordEncoder;
        this.currentUserProvider = currentUserProvider;
        this.refreshTokenStore = refreshTokenStore;
    }

    @Override
    @Transactional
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
    @Transactional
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

    @Override
    @Transactional
    public UserAccountResponse createGuardianAccount(CreateGuardianAccountRequest request) {
        Guardian guardian = guardianRepository.findById(request.guardianId())
                .orElseThrow(() -> new GuardianNotFoundException(request.guardianId()));

        if (guardian.getUser() != null) {
            throw new AccountAlreadyExistsException("Guardian " + request.guardianId() + " already has an account");
        }

        User user = createUser(guardian.getEmail(), request.password(), Role.PARENT);
        guardian.setUser(user);
        guardianRepository.save(guardian);

        return toResponse(user);
    }

    @Override
    @Transactional
    public void changeOwnPassword(ChangePasswordRequest request) {
        Long userId = currentUserProvider.getPrincipal().getId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found: " + userId));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Current password is incorrect");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setPasswordChangedAt(LocalDateTime.now());
        // Signs out every device, this one included: the caller logs in again.
        user.invalidateTokens();
        userRepository.save(user);
        refreshTokenStore.revokeAll(userId);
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
