package school_management_system.com.school_management_system.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import school_management_system.com.school_management_system.common.exception.AccountAlreadyExistsException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.user.UserPrincipal;

@ExtendWith(MockitoExtension.class)
class UserAccountServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private school_management_system.com.school_management_system.auth.RefreshTokenStore refreshTokenStore;

    @InjectMocks
    private UserAccountServiceImpl userAccountService;

    @Test
    void shouldCreateTeacherAccount() {
        Teacher teacher = new Teacher();
        teacher.setId(1L);
        teacher.setEmail("teacher@school.edu");

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(10L);
            return user;
        });

        UserAccountResponse response = userAccountService.createTeacherAccount(
                new CreateTeacherAccountRequest(1L, "password123"));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.email()).isEqualTo("teacher@school.edu");
        assertThat(response.role()).isEqualTo(Role.TEACHER);
        assertThat(teacher.getUser()).isNotNull();
    }

    @Test
    void shouldThrowTeacherNotFoundWhenTeacherMissing() {
        when(teacherRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userAccountService.createTeacherAccount(
                new CreateTeacherAccountRequest(99L, "password123")))
                .isInstanceOf(TeacherNotFoundException.class);
    }

    @Test
    void shouldThrowAccountAlreadyExistsWhenTeacherAlreadyLinked() {
        Teacher teacher = new Teacher();
        teacher.setId(1L);
        teacher.setUser(new User());

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));

        assertThatThrownBy(() -> userAccountService.createTeacherAccount(
                new CreateTeacherAccountRequest(1L, "password123")))
                .isInstanceOf(AccountAlreadyExistsException.class);
    }

    @Test
    void shouldCreateStudentAccount() {
        Student student = new Student();
        student.setId(2L);
        student.setEmail("student@school.edu");

        when(studentRepository.findById(2L)).thenReturn(Optional.of(student));
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(20L);
            return user;
        });

        UserAccountResponse response = userAccountService.createStudentAccount(
                new CreateStudentAccountRequest(2L, "password123"));

        assertThat(response.id()).isEqualTo(20L);
        assertThat(response.email()).isEqualTo("student@school.edu");
        assertThat(response.role()).isEqualTo(Role.STUDENT);
        assertThat(student.getUser()).isNotNull();
    }

    @Test
    void shouldThrowStudentNotFoundWhenStudentMissing() {
        when(studentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userAccountService.createStudentAccount(
                new CreateStudentAccountRequest(99L, "password123")))
                .isInstanceOf(StudentNotFoundException.class);
    }

    @Test
    void shouldThrowAccountAlreadyExistsWhenStudentAlreadyLinked() {
        Student student = new Student();
        student.setId(2L);
        student.setUser(new User());

        when(studentRepository.findById(2L)).thenReturn(Optional.of(student));

        assertThatThrownBy(() -> userAccountService.createStudentAccount(
                new CreateStudentAccountRequest(2L, "password123")))
                .isInstanceOf(AccountAlreadyExistsException.class);
    }

    @Test
    void shouldChangeOwnPasswordWhenCurrentPasswordMatches() {
        User user = new User();
        user.setId(1L);
        user.setEmail("user@school.edu");
        user.setPasswordHash("old-hashed");
        user.setRole(Role.STUDENT);

        when(currentUserProvider.getPrincipal()).thenReturn(new UserPrincipal(user));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old-password", "old-hashed")).thenReturn(true);
        when(passwordEncoder.encode("new-password123")).thenReturn("new-hashed");

        userAccountService.changeOwnPassword(new ChangePasswordRequest("old-password", "new-password123"));

        assertThat(user.getPasswordHash()).isEqualTo("new-hashed");
    }

    @Test
    void shouldThrowWhenCurrentPasswordIsWrong() {
        User user = new User();
        user.setId(1L);
        user.setPasswordHash("old-hashed");
        user.setRole(Role.STUDENT);

        when(currentUserProvider.getPrincipal()).thenReturn(new UserPrincipal(user));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "old-hashed")).thenReturn(false);

        assertThatThrownBy(() -> userAccountService.changeOwnPassword(
                new ChangePasswordRequest("wrong-password", "new-password123")))
                .isInstanceOf(BadCredentialsException.class);
    }
}
