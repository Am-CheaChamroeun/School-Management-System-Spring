package school_management_system.com.school_management_system.student;

import school_management_system.com.school_management_system.lifecycle.ClassRoomMembershipRepository;
import school_management_system.com.school_management_system.lifecycle.StudentStatusChangeRepository;
import school_management_system.com.school_management_system.lifecycle.LifecycleRecorder;
import school_management_system.com.school_management_system.classroom.ClassRoomSeats;
import org.mockito.Spy;
import java.time.Clock;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.springframework.security.access.AccessDeniedException;
import java.util.Set;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.grade.ExamType;
import school_management_system.com.school_management_system.grade.Grade;
import school_management_system.com.school_management_system.grade.GradeMarker;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.grade.GradeStatus;
import school_management_system.com.school_management_system.grading.GradingScaleRepository;
import school_management_system.com.school_management_system.grading.GradingScales;
import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceRepository;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.timetable.Timetable;
import school_management_system.com.school_management_system.timetable.TimetableRepository;

@ExtendWith(MockitoExtension.class)
class StudentServiceImplTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private ClassRoomSeats seats;

    @Mock
    private LifecycleRecorder recorder;

    @Mock
    private StudentStatusChangeRepository statusRepository;

    @Mock
    private ClassRoomMembershipRepository membershipRepository;

    @Spy
    private Clock clock = Clock.systemUTC();

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private TimetableRepository timetableRepository;

    @Mock
    private GradeRepository gradeRepository;

    @Mock
    private AttendanceRepository attendanceRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Spy
    private GradeMarker gradeMarker = new GradeMarker(new GradingScales(mock(GradingScaleRepository.class)));

    @InjectMocks
    private StudentServiceImpl studentService;

    @Test
    void shouldReturnStudentResponseWhenIdExists() {
        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        student.setEmail("olivia.harris@student.school.edu");

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));

        StudentResponse result = studentService.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getFirstName()).isEqualTo("Olivia");
        assertThat(result.getEmail()).isEqualTo("olivia.harris@student.school.edu");
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(studentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.getById(999L))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldCreateAndReturnStudent() {
        StudentRequest request = new StudentRequest();
        request.setFirstName("Liam");
        request.setLastName("Walker");
        request.setEmail("liam.walker@student.school.edu");
        request.setDateOfBirth(LocalDate.of(2010, 7, 22));

        Student saved = new Student();
        saved.setId(5L);
        saved.setFirstName("Liam");
        saved.setLastName("Walker");
        saved.setEmail("liam.walker@student.school.edu");

        when(studentRepository.save(org.mockito.ArgumentMatchers.any(Student.class))).thenReturn(saved);

        StudentResponse result = studentService.create(request);

        assertThat(result.getId()).isEqualTo(5L);
        assertThat(result.getFirstName()).isEqualTo("Liam");
    }

    @Test
    void shouldReturnPagedStudents() {
        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        student.setEmail("olivia.harris@student.school.edu");

        Page<Student> page = new PageImpl<>(java.util.List.of(student), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(studentRepository.findByStatus(StudentStatus.ACTIVE, PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<StudentResponse> result = studentService.getAll(StudentStatus.ACTIVE, 1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getMetadata().getTotalElements()).isEqualTo(1);
        assertThat(result.getMetadata().getPage()).isEqualTo(1);
    }

    @Test
    void shouldDeleteStudent() {
        studentService.delete(1L);

        verify(studentRepository).deleteById(1L);
    }

    @Test
    void shouldAssignClassRoomOnCreate() {
        StudentRequest request = new StudentRequest();
        request.setFirstName("Noah");
        request.setLastName("Allen");
        request.setEmail("noah.allen@student.school.edu");
        request.setClassRoomId(2L);

        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(2L);
        classRoom.setName("Grade 5 - A");

        when(seats.claim(2L)).thenReturn(classRoom);
        when(studentRepository.save(any(Student.class))).thenAnswer(invocation -> invocation.getArgument(0));

        StudentResponse result = studentService.create(request);

        assertThat(result.getClassRoom()).isNotNull();
        assertThat(result.getClassRoom().getId()).isEqualTo(2L);
        assertThat(result.getClassRoom().getName()).isEqualTo("Grade 5 - A");
    }

    @Test
    void shouldBuildMeResponseForLoggedInStudent() {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(2L);
        classRoom.setName("Grade 5 - A");

        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        student.setEmail("olivia.harris@student.school.edu");
        student.setClassRoom(classRoom);

        Subject subject = new Subject();
        subject.setId(10L);
        subject.setName("Mathematics");

        Teacher teacher = new Teacher();
        teacher.setId(20L);
        teacher.setFirstName("Jane");
        teacher.setLastName("Smith");

        Timetable timetable = new Timetable();
        timetable.setId(30L);
        timetable.setTitle("Math Class");
        timetable.setDayOfWeek(DayOfWeek.MONDAY);
        timetable.setStartTime(LocalTime.of(9, 0));
        timetable.setEndTime(LocalTime.of(10, 0));
        timetable.setClassRoom(classRoom);
        timetable.setSubject(subject);
        timetable.setTeacher(teacher);

        Enrollment enrollment = new Enrollment();
        enrollment.setId(5L);
        enrollment.setStudent(student);
        enrollment.setSubject(subject);
        enrollment.setStatus(EnrollmentStatus.ACTIVE);

        Grade grade = new Grade();
        grade.setId(40L);
        grade.setEnrollment(enrollment);
        grade.setExamType(ExamType.MIDTERM);
        grade.setScore(88);
        grade.setExamDate(LocalDate.of(2026, 10, 1));

        Invoice invoice = new Invoice();
        invoice.setId(50L);
        invoice.setStudent(student);
        invoice.setDescription("Term fee");
        invoice.setAmount(new java.math.BigDecimal("100.00"));
        invoice.setStatus(InvoiceStatus.UNPAID);
        invoice.setDueDate(LocalDate.of(2026, 11, 1));

        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(timetableRepository.findByClassRoomId(2L)).thenReturn(List.of(timetable));
        when(gradeRepository.findByEnrollment_Student_IdAndStatusIn(org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(GradeStatus.VISIBLE), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new PageImpl<>(List.of(grade)));
        when(attendanceRepository.countByEnrollment_Student_Id(1L)).thenReturn(10L);
        when(attendanceRepository.countByEnrollment_Student_IdAndStatus(1L, AttendanceStatus.PRESENT)).thenReturn(9L);
        when(invoiceRepository.findByStudentIdAndStatusIn(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of(invoice));

        StudentMeResponse result = studentService.getMe();

        assertThat(result.getProfile().getId()).isEqualTo(1L);
        assertThat(result.getWeeklyTimetable()).hasSize(1);
        assertThat(result.getWeeklyTimetable().get(0).getTeacher().getFirstName()).isEqualTo("Jane");
        assertThat(result.getRecentGrades()).hasSize(1);
        assertThat(result.getRecentGrades().get(0).getLetterGrade()).isEqualTo("B");
        assertThat(result.getAttendanceRate()).isEqualTo(90.0);
        assertThat(result.getOutstandingInvoices()).hasSize(1);
        assertThat(result.getOutstandingInvoices().get(0).getStatus()).isEqualTo(InvoiceStatus.UNPAID);
    }

    @Test
    void shouldReturnSummaryForGuardianWhenStudentIsTheirChild() {
        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");

        when(currentUserProvider.getOwnStudentIds()).thenReturn(java.util.Set.of(1L, 2L));
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(gradeRepository.findByEnrollment_Student_IdAndStatusIn(org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(GradeStatus.VISIBLE), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new PageImpl<>(List.of()));
        when(attendanceRepository.countByEnrollment_Student_Id(1L)).thenReturn(0L);
        when(invoiceRepository.findByStudentIdAndStatusIn(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());

        StudentMeResponse result = studentService.getSummaryForGuardian(1L);

        assertThat(result.getProfile().getId()).isEqualTo(1L);
        assertThat(result.getProfile().getFirstName()).isEqualTo("Olivia");
    }

    @Test
    void shouldDenyGuardianAccessToUnlinkedStudent() {
        when(currentUserProvider.getOwnStudentIds()).thenReturn(java.util.Set.of(2L, 3L));

        assertThatThrownBy(() -> studentService.getSummaryForGuardian(1L))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void shouldUpdateOwnPhoneNumber() {
        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        student.setPhoneNumber("0000000000");

        UpdateOwnPhoneNumberRequest request = new UpdateOwnPhoneNumberRequest();
        request.setPhoneNumber("0791234567");

        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(studentRepository.save(any(Student.class))).thenAnswer(invocation -> invocation.getArgument(0));

        StudentResponse result = studentService.updateOwnPhoneNumber(request);

        assertThat(result.getPhoneNumber()).isEqualTo("0791234567");
    }

    @Test
    void shouldThrowWhenAssigningNonExistentClassRoom() {
        StudentRequest request = new StudentRequest();
        request.setFirstName("Noah");
        request.setLastName("Allen");
        request.setEmail("noah.allen@student.school.edu");
        request.setClassRoomId(999L);

        when(seats.claim(999L)).thenThrow(new ClassRoomNotFoundException(999L));

        assertThatThrownBy(() -> studentService.create(request))
                .isInstanceOf(ClassRoomNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldStopStudentViewingAnotherStudentsProfile() {
        Student other = new Student();
        other.setId(2L);
        when(studentRepository.findById(2L)).thenReturn(Optional.of(other));
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);

        assertThatThrownBy(() -> studentService.getById(2L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldStopParentViewingProfileOfChildThatIsNotTheirs() {
        Student other = new Student();
        other.setId(2L);
        when(studentRepository.findById(2L)).thenReturn(Optional.of(other));
        when(currentUserProvider.isParent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(1L));

        assertThatThrownBy(() -> studentService.getById(2L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldLetParentViewOwnChildsProfile() {
        Student child = new Student();
        child.setId(1L);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(child));
        when(currentUserProvider.isParent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(1L));

        StudentResponse result = studentService.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
    }
}
