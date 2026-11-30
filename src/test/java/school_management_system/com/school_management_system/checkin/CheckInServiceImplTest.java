package school_management_system.com.school_management_system.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.user.Role;

@ExtendWith(MockitoExtension.class)
class CheckInServiceImplTest {

    @Mock
    private CheckInRepository checkInRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private IpAllowlist ipAllowlist;

    @InjectMocks
    private CheckInServiceImpl checkInService;

    private static final String OFFICE_IP = "192.168.1.57";
    private static final String HOME_IP = "8.8.8.8";

    private Student student(Long id) {
        Student student = new Student();
        student.setId(id);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        return student;
    }

    private Teacher teacher(Long id) {
        Teacher teacher = new Teacher();
        teacher.setId(id);
        teacher.setFirstName("Daniel");
        teacher.setLastName("Lee");
        return teacher;
    }

    private CheckIn openStudentSession(Long id, Long studentId) {
        CheckIn checkIn = new CheckIn();
        checkIn.setId(id);
        checkIn.setRequesterRole(Role.STUDENT);
        checkIn.setStudent(student(studentId));
        checkIn.setCheckInTime(java.time.LocalDateTime.now());
        checkIn.setCheckInIpAddress(OFFICE_IP);
        return checkIn;
    }

    @Test
    void shouldCheckInStudentFromOfficeNetwork() {
        when(ipAllowlist.isAllowed(OFFICE_IP)).thenReturn(true);
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(checkInRepository.findByStudent_IdAndCheckOutTimeIsNull(5L)).thenReturn(Optional.empty());
        when(studentRepository.findById(5L)).thenReturn(Optional.of(student(5L)));
        when(checkInRepository.save(any(CheckIn.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CheckInResponse result = checkInService.checkIn(OFFICE_IP);

        assertThat(result.getRequesterRole()).isEqualTo(Role.STUDENT);
        assertThat(result.getStudent().getId()).isEqualTo(5L);
        assertThat(result.getCheckOutTime()).isNull();
    }

    @Test
    void shouldRejectCheckInFromOffNetworkIp() {
        when(ipAllowlist.isAllowed(HOME_IP)).thenReturn(false);

        assertThatThrownBy(() -> checkInService.checkIn(HOME_IP))
                .isInstanceOf(NotOnCompanyNetworkException.class);

        verify(checkInRepository, never()).save(any());
    }

    @Test
    void shouldRejectCheckInWhenAlreadyCheckedIn() {
        when(ipAllowlist.isAllowed(OFFICE_IP)).thenReturn(true);
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(checkInRepository.findByStudent_IdAndCheckOutTimeIsNull(5L))
                .thenReturn(Optional.of(openStudentSession(1L, 5L)));

        assertThatThrownBy(() -> checkInService.checkIn(OFFICE_IP))
                .isInstanceOf(AlreadyCheckedInException.class);

        verify(checkInRepository, never()).save(any());
    }

    @Test
    void shouldCheckInTeacherWhenNotStudent() {
        when(ipAllowlist.isAllowed(OFFICE_IP)).thenReturn(true);
        when(currentUserProvider.isStudent()).thenReturn(false);
        when(currentUserProvider.getOwnTeacherId()).thenReturn(7L);
        when(checkInRepository.findByTeacher_IdAndCheckOutTimeIsNull(7L)).thenReturn(Optional.empty());
        when(teacherRepository.findById(7L)).thenReturn(Optional.of(teacher(7L)));
        when(checkInRepository.save(any(CheckIn.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CheckInResponse result = checkInService.checkIn(OFFICE_IP);

        assertThat(result.getRequesterRole()).isEqualTo(Role.TEACHER);
        assertThat(result.getTeacher().getId()).isEqualTo(7L);
    }

    @Test
    void shouldCheckOutOpenSessionFromOfficeNetwork() {
        CheckIn open = openStudentSession(1L, 5L);

        when(ipAllowlist.isAllowed(OFFICE_IP)).thenReturn(true);
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(checkInRepository.findByStudent_IdAndCheckOutTimeIsNull(5L)).thenReturn(Optional.of(open));
        when(checkInRepository.save(any(CheckIn.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CheckInResponse result = checkInService.checkOut(OFFICE_IP);

        assertThat(result.getCheckOutTime()).isNotNull();
        assertThat(result.getCheckOutIpAddress()).isEqualTo(OFFICE_IP);
    }

    @Test
    void shouldRejectCheckOutFromOffNetworkIp() {
        when(ipAllowlist.isAllowed(HOME_IP)).thenReturn(false);

        assertThatThrownBy(() -> checkInService.checkOut(HOME_IP))
                .isInstanceOf(NotOnCompanyNetworkException.class);

        verify(checkInRepository, never()).save(any());
    }

    @Test
    void shouldRejectCheckOutWhenNoOpenSession() {
        when(ipAllowlist.isAllowed(OFFICE_IP)).thenReturn(true);
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(checkInRepository.findByStudent_IdAndCheckOutTimeIsNull(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> checkInService.checkOut(OFFICE_IP))
                .isInstanceOf(NoOpenCheckInException.class);

        verify(checkInRepository, never()).save(any());
    }

    @Test
    void shouldScopeGetMineToOwnSessionsForStudent() {
        Page<CheckIn> page = new PageImpl<>(java.util.List.of(openStudentSession(1L, 5L)), PageRequest.of(0, 10, Sort.by(Sort.Order.desc("checkInTime"), Sort.Order.desc("id"))), 1);

        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(checkInRepository.findByStudent_Id(5L, PageRequest.of(0, 10, Sort.by(Sort.Order.desc("checkInTime"), Sort.Order.desc("id"))))).thenReturn(page);

        PageResponse<CheckInResponse> result = checkInService.getMine(1, 10);

        assertThat(result.getData()).hasSize(1);
        verify(checkInRepository, never()).findByTeacher_Id(any(), any());
    }

    @Test
    void shouldReturnAllSessionsForAdmin() {
        Page<CheckIn> page = new PageImpl<>(java.util.List.of(openStudentSession(1L, 5L)), PageRequest.of(0, 10, Sort.by(Sort.Order.desc("checkInTime"), Sort.Order.desc("id"))), 1);
        when(checkInRepository.findAll(PageRequest.of(0, 10, Sort.by(Sort.Order.desc("checkInTime"), Sort.Order.desc("id"))))).thenReturn(page);

        PageResponse<CheckInResponse> result = checkInService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
    }
}
