package school_management_system.com.school_management_system.absence;

import school_management_system.com.school_management_system.attendance.AttendanceJournal;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import school_management_system.com.school_management_system.attendance.Attendance;
import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserPrincipal;

@ExtendWith(MockitoExtension.class)
class AbsenceExcuseServiceImplTest {

    @Mock
    private AbsenceExcuseRepository absenceExcuseRepository;

    @Mock
    private AttendanceRepository attendanceRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private GuardianRepository guardianRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private NotificationService notificationService;

    @Mock
    private AcademicYearGuard academicYearGuard;

    @Mock
    private AttendanceJournal attendanceJournal;

    @InjectMocks
    private AbsenceExcuseServiceImpl absenceExcuseService;

    private User user(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        return user;
    }

    private Student studentInHomeroomOf(Long studentId, Long homeroomTeacherId) {
        Teacher teacher = new Teacher();
        teacher.setId(homeroomTeacherId);
        teacher.setUser(user(20L, Role.TEACHER));

        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(3L);
        classRoom.setHomeroomTeacher(teacher);

        Student student = new Student();
        student.setId(studentId);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        student.setClassRoom(classRoom);
        return student;
    }

    private Guardian guardian() {
        Guardian guardian = new Guardian();
        guardian.setId(8L);
        guardian.setFirstName("Emma");
        guardian.setLastName("Harris");
        guardian.setUser(user(40L, Role.PARENT));
        return guardian;
    }

    private AbsenceExcuseRequest request(Long studentId, LocalDate start, LocalDate end) {
        AbsenceExcuseRequest request = new AbsenceExcuseRequest();
        request.setStudentId(studentId);
        request.setStartDate(start);
        request.setEndDate(end);
        request.setReason("Fever");
        return request;
    }

    private AbsenceExcuse pendingExcuse(Long id, Long homeroomTeacherId) {
        AbsenceExcuse absenceExcuse = new AbsenceExcuse();
        absenceExcuse.setId(id);
        absenceExcuse.setStudent(studentInHomeroomOf(5L, homeroomTeacherId));
        absenceExcuse.setGuardian(guardian());
        absenceExcuse.setStartDate(LocalDate.now().minusDays(2));
        absenceExcuse.setEndDate(LocalDate.now().minusDays(1));
        absenceExcuse.setReason("Fever");
        absenceExcuse.setStatus(AbsenceExcuseStatus.PENDING);
        return absenceExcuse;
    }

    private Attendance absence() {
        Attendance attendance = new Attendance();
        attendance.setEnrollment(new Enrollment());
        attendance.setStatus(AttendanceStatus.ABSENT);
        return attendance;
    }

    @Test
    void shouldCreatePendingExcuseForOwnChildAndNotifyHomeroomTeacher() {
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(5L));
        when(currentUserProvider.getOwnGuardianId()).thenReturn(8L);
        when(studentRepository.findById(5L)).thenReturn(Optional.of(studentInHomeroomOf(5L, 7L)));
        when(guardianRepository.findById(8L)).thenReturn(Optional.of(guardian()));
        when(absenceExcuseRepository.save(any(AbsenceExcuse.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AbsenceExcuseResponse result = absenceExcuseService.create(
                request(5L, LocalDate.now().minusDays(2), LocalDate.now().minusDays(1)));

        assertThat(result.getStatus()).isEqualTo(AbsenceExcuseStatus.PENDING);
        assertThat(result.getStudent().getId()).isEqualTo(5L);
        assertThat(result.getGuardian().getId()).isEqualTo(8L);
        verify(notificationService).notify(eq(20L), eq(NotificationType.ABSENCE_EXCUSE_SUBMITTED), anyString());
    }

    @Test
    void shouldRejectExcuseForSomeoneElsesChild() {
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(5L));

        assertThatThrownBy(() -> absenceExcuseService.create(
                request(6L, LocalDate.now().minusDays(1), LocalDate.now().minusDays(1))))
                .isInstanceOf(AccessDeniedException.class);

        verify(absenceExcuseRepository, never()).save(any());
    }

    @Test
    void shouldRejectEndDateBeforeStartDate() {
        assertThatThrownBy(() -> absenceExcuseService.create(
                request(5L, LocalDate.now().minusDays(1), LocalDate.now().minusDays(3))))
                .isInstanceOf(InvalidAbsenceExcuseDateRangeException.class);
    }

    @Test
    void shouldRejectFutureDates() {
        assertThatThrownBy(() -> absenceExcuseService.create(
                request(5L, LocalDate.now(), LocalDate.now().plusDays(1))))
                .isInstanceOf(InvalidAbsenceExcuseDateRangeException.class);

        verify(absenceExcuseRepository, never()).save(any());
    }

    @Test
    void shouldTurnAbsencesIntoExcusedWhenApprovedAndNotifyParent() {
        AbsenceExcuse absenceExcuse = pendingExcuse(1L, 7L);
        Attendance first = absence();
        Attendance second = absence();
        when(currentUserProvider.getPrincipal()).thenReturn(new UserPrincipal(user(1L, Role.ADMIN)));
        when(absenceExcuseRepository.findById(1L)).thenReturn(Optional.of(absenceExcuse));
        when(attendanceRepository.findByEnrollment_Student_IdAndAttendanceDateBetweenAndStatus(
                5L, absenceExcuse.getStartDate(), absenceExcuse.getEndDate(), AttendanceStatus.ABSENT))
                .thenReturn(List.of(first, second));
        when(absenceExcuseRepository.save(any(AbsenceExcuse.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AbsenceExcuseResponse result = absenceExcuseService.approve(1L, new AbsenceExcuseDecisionRequest());

        assertThat(result.getStatus()).isEqualTo(AbsenceExcuseStatus.APPROVED);
        assertThat(result.getExcusedAttendanceCount()).isEqualTo(2);
        assertThat(first.getStatus()).isEqualTo(AttendanceStatus.EXCUSED);
        assertThat(second.getStatus()).isEqualTo(AttendanceStatus.EXCUSED);
        verify(attendanceRepository).saveAll(List.of(first, second));
        verify(notificationService).notify(eq(40L), eq(NotificationType.ABSENCE_EXCUSE_APPROVED), anyString());
    }

    @Test
    void shouldLeaveAttendanceUntouchedWhenRejected() {
        when(currentUserProvider.getPrincipal()).thenReturn(new UserPrincipal(user(1L, Role.ADMIN)));
        when(absenceExcuseRepository.findById(1L)).thenReturn(Optional.of(pendingExcuse(1L, 7L)));
        when(absenceExcuseRepository.save(any(AbsenceExcuse.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AbsenceExcuseDecisionRequest decision = new AbsenceExcuseDecisionRequest();
        decision.setNote("Please attach a doctor's note");
        AbsenceExcuseResponse result = absenceExcuseService.reject(1L, decision);

        assertThat(result.getStatus()).isEqualTo(AbsenceExcuseStatus.REJECTED);
        assertThat(result.getReviewNote()).isEqualTo("Please attach a doctor's note");
        verify(attendanceRepository, never()).saveAll(any());
        verify(notificationService).notify(eq(40L), eq(NotificationType.ABSENCE_EXCUSE_REJECTED), anyString());
    }

    @Test
    void shouldStopTeacherDecidingExcuseOutsideOwnHomeroom() {
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.getOwnTeacherId()).thenReturn(99L);
        when(absenceExcuseRepository.findById(1L)).thenReturn(Optional.of(pendingExcuse(1L, 7L)));

        assertThatThrownBy(() -> absenceExcuseService.approve(1L, new AbsenceExcuseDecisionRequest()))
                .isInstanceOf(AccessDeniedException.class);

        verify(attendanceRepository, never()).saveAll(any());
    }

    @Test
    void shouldNotDecideSameExcuseTwice() {
        AbsenceExcuse absenceExcuse = pendingExcuse(1L, 7L);
        absenceExcuse.setStatus(AbsenceExcuseStatus.APPROVED);
        when(absenceExcuseRepository.findById(1L)).thenReturn(Optional.of(absenceExcuse));

        assertThatThrownBy(() -> absenceExcuseService.reject(1L, new AbsenceExcuseDecisionRequest()))
                .isInstanceOf(AbsenceExcuseAlreadyDecidedException.class);

        verify(notificationService, never()).notify(anyLong(), any(), anyString());
    }
}
