package school_management_system.com.school_management_system.attendance;

import school_management_system.com.school_management_system.attendancepolicy.AttendancePolicies;
import school_management_system.com.school_management_system.schedule.SubstituteAccess;
import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import org.springframework.data.domain.Sort;
import org.mockito.Spy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import school_management_system.com.school_management_system.holiday.HolidayRepository;
import school_management_system.com.school_management_system.term.Term;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentNotFoundException;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.subject.Subject;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceImplTest {

    @Mock
    private AttendanceRepository attendanceRepository;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private HolidayRepository holidayRepository;

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2026-10-20T12:00:00Z"), ZoneOffset.UTC);

    @Mock
    private AcademicYearGuard academicYearGuard;

    @Mock
    private SubstituteAccess substituteAccess;

    @Mock
    private AttendanceJournal journal;

    @Mock
    private AttendancePolicies policies;

    @Mock
    private org.springframework.context.ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private AttendanceServiceImpl attendanceService;

    @Test
    void shouldReturnAttendanceResponseWhenIdExists() {
        Attendance attendance = buildAttendance();

        when(attendanceRepository.findById(1L)).thenReturn(Optional.of(attendance));

        AttendanceResponse result = attendanceService.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getEnrollmentId()).isEqualTo(5L);
        assertThat(result.getStudent().getFirstName()).isEqualTo("Olivia");
        assertThat(result.getSubject().getName()).isEqualTo("Mathematics");
        assertThat(result.getStatus()).isEqualTo(AttendanceStatus.PRESENT);
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(attendanceRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> attendanceService.getById(999L))
                .isInstanceOf(AttendanceNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldDenyStudentAccessToAnotherStudentsAttendance() {
        Attendance attendance = buildAttendance();

        when(attendanceRepository.findById(1L)).thenReturn(Optional.of(attendance));
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(2L);

        assertThatThrownBy(() -> attendanceService.getById(1L))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void shouldScopeGetAllToOwnAttendanceForStudent() {
        Attendance attendance = buildAttendance();

        Page<Attendance> page = new PageImpl<>(List.of(attendance), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(attendanceRepository.findByEnrollment_Student_Id(1L, PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<AttendanceResponse> result = attendanceService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        verify(attendanceRepository, never()).findAll(any(PageRequest.class));
    }

    @Test
    void shouldCreateAndReturnAttendance() {
        AttendanceRequest request = new AttendanceRequest();
        request.setEnrollmentId(5L);
        request.setAttendanceDate(LocalDate.of(2026, 9, 2));
        request.setStatus(AttendanceStatus.PRESENT);

        Enrollment enrollment = buildEnrollment();

        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(enrollment));
        when(attendanceRepository.save(any(Attendance.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AttendanceResponse result = attendanceService.create(request);

        assertThat(result.getEnrollmentId()).isEqualTo(5L);
        assertThat(result.getStudent().getId()).isEqualTo(1L);
        assertThat(result.getSubject().getId()).isEqualTo(10L);
        assertThat(result.getAttendanceDate()).isEqualTo(LocalDate.of(2026, 9, 2));
        assertThat(result.getStatus()).isEqualTo(AttendanceStatus.PRESENT);
    }

    @Test
    void shouldDenyTeacherMarkingAttendanceForSubjectTheyDoNotTeach() {
        AttendanceRequest request = new AttendanceRequest();
        request.setEnrollmentId(5L);
        request.setAttendanceDate(LocalDate.of(2026, 9, 2));
        request.setStatus(AttendanceStatus.PRESENT);

        Enrollment enrollment = buildEnrollment();

        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(enrollment));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.teacherTeachesSubject(10L)).thenReturn(false);

        assertThatThrownBy(() -> attendanceService.create(request))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);

        verify(attendanceRepository, never()).save(any(Attendance.class));
    }

    @Test
    void shouldAllowTeacherMarkingAttendanceForSubjectTheyTeach() {
        AttendanceRequest request = new AttendanceRequest();
        request.setEnrollmentId(5L);
        request.setAttendanceDate(LocalDate.of(2026, 9, 2));
        request.setStatus(AttendanceStatus.PRESENT);

        Enrollment enrollment = buildEnrollment();

        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(enrollment));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.teacherTeachesSubject(10L)).thenReturn(true);
        when(currentUserProvider.teacherAssignedTo(10L, null)).thenReturn(true);
        when(attendanceRepository.save(any(Attendance.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AttendanceResponse result = attendanceService.create(request);

        assertThat(result.getStatus()).isEqualTo(AttendanceStatus.PRESENT);
    }

    @Test
    void shouldCreateBulkAttendanceForMultipleStudentsInOneSubject() {
        Enrollment enrollmentA = buildEnrollment();

        Student studentB = new Student();
        studentB.setId(2L);
        studentB.setFirstName("Liam");
        studentB.setLastName("Walker");

        Enrollment enrollmentB = new Enrollment();
        enrollmentB.setId(6L);
        enrollmentB.setStudent(studentB);
        enrollmentB.setSubject(enrollmentA.getSubject());
        enrollmentB.setEnrolledDate(LocalDate.of(2026, 9, 1));
        enrollmentB.setStatus(EnrollmentStatus.ACTIVE);

        BulkAttendanceEntry entryA = new BulkAttendanceEntry();
        entryA.setEnrollmentId(5L);
        entryA.setStatus(AttendanceStatus.PRESENT);

        BulkAttendanceEntry entryB = new BulkAttendanceEntry();
        entryB.setEnrollmentId(6L);
        entryB.setStatus(AttendanceStatus.ABSENT);

        BulkAttendanceRequest request = new BulkAttendanceRequest();
        request.setAttendanceDate(LocalDate.of(2026, 9, 2));
        request.setEntries(List.of(entryA, entryB));

        when(enrollmentRepository.findAllById(List.of(5L, 6L))).thenReturn(List.of(enrollmentA, enrollmentB));
        when(attendanceRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<AttendanceResponse> result = attendanceService.createBulk(request);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getStudent().getId()).isEqualTo(1L);
        assertThat(result.get(0).getStatus()).isEqualTo(AttendanceStatus.PRESENT);
        assertThat(result.get(1).getStudent().getId()).isEqualTo(2L);
        assertThat(result.get(1).getStatus()).isEqualTo(AttendanceStatus.ABSENT);
    }

    @Test
    void shouldThrowWhenBulkEntriesSpanMultipleSubjects() {
        Enrollment enrollmentA = buildEnrollment();

        Subject otherSubject = new Subject();
        otherSubject.setId(11L);
        otherSubject.setName("Science");

        Student studentB = new Student();
        studentB.setId(2L);

        Enrollment enrollmentB = new Enrollment();
        enrollmentB.setId(6L);
        enrollmentB.setStudent(studentB);
        enrollmentB.setSubject(otherSubject);
        enrollmentB.setStatus(EnrollmentStatus.ACTIVE);

        BulkAttendanceEntry entryA = new BulkAttendanceEntry();
        entryA.setEnrollmentId(5L);
        entryA.setStatus(AttendanceStatus.PRESENT);

        BulkAttendanceEntry entryB = new BulkAttendanceEntry();
        entryB.setEnrollmentId(6L);
        entryB.setStatus(AttendanceStatus.PRESENT);

        BulkAttendanceRequest request = new BulkAttendanceRequest();
        request.setAttendanceDate(LocalDate.of(2026, 9, 2));
        request.setEntries(List.of(entryA, entryB));

        when(enrollmentRepository.findAllById(List.of(5L, 6L))).thenReturn(List.of(enrollmentA, enrollmentB));

        assertThatThrownBy(() -> attendanceService.createBulk(request))
                .isInstanceOf(BulkAttendanceSubjectMismatchException.class);

        verify(attendanceRepository, never()).saveAll(any());
    }

    @Test
    void shouldThrowWhenBulkEntryReferencesNonExistentEnrollment() {
        BulkAttendanceEntry entry = new BulkAttendanceEntry();
        entry.setEnrollmentId(999L);
        entry.setStatus(AttendanceStatus.PRESENT);

        BulkAttendanceRequest request = new BulkAttendanceRequest();
        request.setAttendanceDate(LocalDate.of(2026, 9, 2));
        request.setEntries(List.of(entry));

        when(enrollmentRepository.findAllById(List.of(999L))).thenReturn(List.of());

        assertThatThrownBy(() -> attendanceService.createBulk(request))
                .isInstanceOf(EnrollmentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldDenyBulkAttendanceForTeacherNotTeachingTheSubject() {
        Enrollment enrollment = buildEnrollment();

        BulkAttendanceEntry entry = new BulkAttendanceEntry();
        entry.setEnrollmentId(5L);
        entry.setStatus(AttendanceStatus.PRESENT);

        BulkAttendanceRequest request = new BulkAttendanceRequest();
        request.setAttendanceDate(LocalDate.of(2026, 9, 2));
        request.setEntries(List.of(entry));

        when(enrollmentRepository.findAllById(List.of(5L))).thenReturn(List.of(enrollment));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.teacherTeachesSubject(10L)).thenReturn(false);

        assertThatThrownBy(() -> attendanceService.createBulk(request))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);

        verify(attendanceRepository, never()).saveAll(any());
    }

    @Test
    void shouldThrowWhenCreatingWithNonExistentEnrollment() {
        AttendanceRequest request = new AttendanceRequest();
        request.setEnrollmentId(999L);
        request.setAttendanceDate(LocalDate.of(2026, 9, 2));
        request.setStatus(AttendanceStatus.PRESENT);

        when(enrollmentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> attendanceService.create(request))
                .isInstanceOf(EnrollmentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldReturnPagedAttendances() {
        Attendance attendance = buildAttendance();

        Page<Attendance> page = new PageImpl<>(List.of(attendance), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(attendanceRepository.findAll(PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<AttendanceResponse> result = attendanceService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getMetadata().getTotalElements()).isEqualTo(1);
        assertThat(result.getMetadata().getPage()).isEqualTo(1);
    }

    @Test
    void shouldUpdateAttendanceStatus() {
        Attendance attendance = buildAttendance();

        AttendanceRequest request = new AttendanceRequest();
        request.setEnrollmentId(5L);
        request.setAttendanceDate(attendance.getAttendanceDate());
        request.setStatus(AttendanceStatus.ABSENT);

        when(attendanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(attendance));
        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(attendance.getEnrollment()));
        when(attendanceRepository.save(any(Attendance.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AttendanceResponse result = attendanceService.update(1L, request);

        assertThat(result.getStatus()).isEqualTo(AttendanceStatus.ABSENT);
    }

    @Test
    void shouldDeleteAttendance() {
        attendanceService.delete(1L);

        verify(attendanceRepository).deleteById(1L);
    }

    private Enrollment buildEnrollment() {
        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");

        Subject subject = new Subject();
        subject.setId(10L);
        subject.setName("Mathematics");

        Enrollment enrollment = new Enrollment();
        enrollment.setId(5L);
        enrollment.setStudent(student);
        enrollment.setSubject(subject);
        enrollment.setEnrolledDate(LocalDate.of(2026, 9, 1));
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        return enrollment;
    }

    private Attendance buildAttendance() {
        Attendance attendance = new Attendance();
        attendance.setId(1L);
        attendance.setEnrollment(buildEnrollment());
        attendance.setAttendanceDate(LocalDate.of(2026, 9, 2));
        attendance.setStatus(AttendanceStatus.PRESENT);
        return attendance;
    }

    // ---- Audit C2: the stored record decides who may edit it ----

    @Test
    void shouldNotLetATeacherOverwriteAnotherTeachersAttendance() {
        Attendance someoneElses = buildAttendance();

        AttendanceRequest request = new AttendanceRequest();
        request.setEnrollmentId(77L);
        request.setAttendanceDate(someoneElses.getAttendanceDate());
        request.setStatus(AttendanceStatus.ABSENT);

        when(attendanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(someoneElses));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.teacherTeachesSubject(10L)).thenReturn(false);

        assertThatThrownBy(() -> attendanceService.update(1L, request))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);

        assertThat(someoneElses.getStatus()).isEqualTo(AttendanceStatus.PRESENT);
        verify(attendanceRepository, never()).save(any(Attendance.class));
    }

    @Test
    void shouldNotMoveAttendanceToAnotherEnrollment() {
        Attendance attendance = buildAttendance();
        Enrollment other = buildEnrollment();
        other.setId(6L);

        AttendanceRequest request = new AttendanceRequest();
        request.setEnrollmentId(6L);
        request.setAttendanceDate(attendance.getAttendanceDate());
        request.setStatus(AttendanceStatus.ABSENT);

        when(attendanceRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(attendance));
        when(enrollmentRepository.findById(6L)).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> attendanceService.update(1L, request)).hasMessageContaining("cannot be moved");
        verify(attendanceRepository, never()).save(any(Attendance.class));
    }

    // ---- Audit M4: impossible dates ----

    @Test
    void shouldRejectFutureAttendance() {
        assertRejectedDate(LocalDate.of(2026, 10, 21), buildEnrollment(), "future");
    }

    @Test
    void shouldRejectAttendanceOutsideTheTerm() {
        Enrollment enrollment = buildEnrollment();
        Term term = new Term();
        term.setStartDate(LocalDate.of(2026, 9, 1));
        term.setEndDate(LocalDate.of(2026, 12, 15));
        enrollment.setTerm(term);

        assertRejectedDate(LocalDate.of(2026, 8, 31), enrollment, "outside");
    }

    @Test
    void shouldRejectAttendanceOnAHoliday() {
        LocalDate holiday = LocalDate.of(2026, 9, 24);
        when(holidayRepository.existsByStartDateLessThanEqualAndEndDateGreaterThanEqual(holiday, holiday))
                .thenReturn(true);

        assertRejectedDate(holiday, buildEnrollment(), "holiday");
    }

    private void assertRejectedDate(LocalDate date, Enrollment enrollment, String reason) {
        AttendanceRequest request = new AttendanceRequest();
        request.setEnrollmentId(5L);
        request.setAttendanceDate(date);
        request.setStatus(AttendanceStatus.PRESENT);
        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(enrollment));

        assertThatThrownBy(() -> attendanceService.create(request)).hasMessageContaining(reason);
        verify(attendanceRepository, never()).save(any(Attendance.class));
    }
}
