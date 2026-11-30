package school_management_system.com.school_management_system.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.grade.ExamType;
import school_management_system.com.school_management_system.grade.Grade;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermNotFoundException;
import school_management_system.com.school_management_system.term.TermRepository;

@ExtendWith(MockitoExtension.class)
class ReportServiceImplTest {

    @Mock
    private ClassRoomRepository classRoomRepository;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private GradeRepository gradeRepository;

    @Mock
    private AttendanceRepository attendanceRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private TermRepository termRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @InjectMocks
    private ReportServiceImpl reportService;

    @Test
    void shouldComputeAverageScorePerSubjectForClassRoom() {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(2L);
        classRoom.setName("Grade 5 - A");

        Subject math = new Subject();
        math.setId(10L);
        math.setName("Mathematics");

        Subject science = new Subject();
        science.setId(11L);
        science.setName("Science");

        Enrollment mathEnrollment = new Enrollment();
        mathEnrollment.setId(100L);
        mathEnrollment.setSubject(math);
        mathEnrollment.setStatus(EnrollmentStatus.ACTIVE);

        Enrollment scienceEnrollment = new Enrollment();
        scienceEnrollment.setId(101L);
        scienceEnrollment.setSubject(science);
        scienceEnrollment.setStatus(EnrollmentStatus.ACTIVE);

        Grade gradeA = new Grade();
        gradeA.setId(1L);
        gradeA.setEnrollment(mathEnrollment);
        gradeA.setExamType(ExamType.MIDTERM);
        gradeA.setScore(80);

        Grade gradeB = new Grade();
        gradeB.setId(2L);
        gradeB.setEnrollment(mathEnrollment);
        gradeB.setExamType(ExamType.FINAL);
        gradeB.setScore(90);

        when(classRoomRepository.findById(2L)).thenReturn(Optional.of(classRoom));
        when(enrollmentRepository.findByStudent_ClassRoom_Id(2L))
                .thenReturn(List.of(mathEnrollment, scienceEnrollment));
        when(gradeRepository.findByEnrollment_IdIn(List.of(100L, 101L)))
                .thenReturn(List.of(gradeA, gradeB));

        ClassPerformanceResponse result = reportService.getClassPerformance(2L);

        assertThat(result.getClassRoomId()).isEqualTo(2L);
        assertThat(result.getSubjectAverages()).hasSize(2);

        SubjectAverageScore mathAverage = result.getSubjectAverages().stream()
                .filter(s -> s.getSubjectId().equals(10L))
                .findFirst().orElseThrow();
        assertThat(mathAverage.getAverageScore()).isEqualTo(85.0);
        assertThat(mathAverage.getGradeCount()).isEqualTo(2);

        SubjectAverageScore scienceAverage = result.getSubjectAverages().stream()
                .filter(s -> s.getSubjectId().equals(11L))
                .findFirst().orElseThrow();
        assertThat(scienceAverage.getAverageScore()).isNull();
        assertThat(scienceAverage.getGradeCount()).isEqualTo(0);
    }

    @Test
    void shouldThrowWhenClassRoomDoesNotExist() {
        when(classRoomRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reportService.getClassPerformance(999L))
                .isInstanceOf(ClassRoomNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldReturnEmptySubjectListWhenClassRoomHasNoEnrollments() {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(3L);
        classRoom.setName("Grade 6 - A");

        when(classRoomRepository.findById(3L)).thenReturn(Optional.of(classRoom));
        when(enrollmentRepository.findByStudent_ClassRoom_Id(3L)).thenReturn(List.of());

        ClassPerformanceResponse result = reportService.getClassPerformance(3L);

        assertThat(result.getSubjectAverages()).isEmpty();
    }

    @Test
    void shouldComputeAttendanceRatePerClassRoom() {
        ClassRoom classRoomA = new ClassRoom();
        classRoomA.setId(1L);
        classRoomA.setName("Grade 5 - A");

        ClassRoom classRoomB = new ClassRoom();
        classRoomB.setId(2L);
        classRoomB.setName("Grade 5 - B");

        LocalDate from = LocalDate.of(2026, 10, 1);
        LocalDate to = LocalDate.of(2026, 10, 7);

        when(classRoomRepository.findAll()).thenReturn(List.of(classRoomA, classRoomB));
        when(attendanceRepository.countByEnrollment_Student_ClassRoom_IdAndAttendanceDateBetween(1L, from, to))
                .thenReturn(20L);
        when(attendanceRepository.countByEnrollment_Student_ClassRoom_IdAndAttendanceDateBetweenAndStatus(
                1L, from, to, AttendanceStatus.PRESENT))
                .thenReturn(18L);
        when(attendanceRepository.countByEnrollment_Student_ClassRoom_IdAndAttendanceDateBetween(2L, from, to))
                .thenReturn(0L);

        AttendanceSummaryResponse result = reportService.getAttendanceSummary(from, to);

        assertThat(result.getFrom()).isEqualTo(from);
        assertThat(result.getTo()).isEqualTo(to);
        assertThat(result.getClassRooms()).hasSize(2);

        ClassRoomAttendanceRate rateA = result.getClassRooms().stream()
                .filter(c -> c.getClassRoomId().equals(1L))
                .findFirst().orElseThrow();
        assertThat(rateA.getAttendanceRate()).isEqualTo(90.0);

        ClassRoomAttendanceRate rateB = result.getClassRooms().stream()
                .filter(c -> c.getClassRoomId().equals(2L))
                .findFirst().orElseThrow();
        assertThat(rateB.getAttendanceRate()).isNull();
    }

    private Term buildTerm() {
        Term term = new Term();
        term.setId(5L);
        term.setName("Fall 2026");
        term.setStartDate(LocalDate.of(2026, 9, 1));
        term.setEndDate(LocalDate.of(2026, 12, 15));
        return term;
    }

    private Student buildStudent() {
        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        return student;
    }

    @Test
    void shouldGenerateReportCardPdfWithGrades() {
        Student student = buildStudent();
        Term term = buildTerm();

        Subject math = new Subject();
        math.setId(10L);
        math.setName("Mathematics");

        Enrollment enrollment = new Enrollment();
        enrollment.setId(100L);
        enrollment.setStudent(student);
        enrollment.setSubject(math);
        enrollment.setTerm(term);
        enrollment.setStatus(EnrollmentStatus.ACTIVE);

        Grade grade = new Grade();
        grade.setId(1L);
        grade.setEnrollment(enrollment);
        grade.setExamType(ExamType.MIDTERM);
        grade.setScore(88);
        grade.setExamDate(LocalDate.of(2026, 10, 1));

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(termRepository.findById(5L)).thenReturn(Optional.of(term));
        when(enrollmentRepository.findByStudent_IdAndTerm_Id(1L, 5L)).thenReturn(List.of(enrollment));
        when(gradeRepository.findByEnrollment_IdIn(List.of(100L))).thenReturn(List.of(grade));

        byte[] pdf = reportService.generateReportCard(1L, 5L);

        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
    }

    @Test
    void shouldGenerateReportCardPdfWhenStudentHasNoGrades() {
        Student student = buildStudent();
        Term term = buildTerm();

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(termRepository.findById(5L)).thenReturn(Optional.of(term));
        when(enrollmentRepository.findByStudent_IdAndTerm_Id(1L, 5L)).thenReturn(List.of());

        byte[] pdf = reportService.generateReportCard(1L, 5L);

        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
    }

    @Test
    void shouldThrowWhenGeneratingReportCardForNonExistentStudent() {
        when(studentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reportService.generateReportCard(999L, 5L))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldThrowWhenGeneratingReportCardForNonExistentTerm() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(buildStudent()));
        when(termRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reportService.generateReportCard(1L, 999L))
                .isInstanceOf(TermNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldGenerateMyReportCardUsingOwnStudentId() {
        Student student = buildStudent();
        Term term = buildTerm();

        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(termRepository.findById(5L)).thenReturn(Optional.of(term));
        when(enrollmentRepository.findByStudent_IdAndTerm_Id(1L, 5L)).thenReturn(List.of());

        byte[] pdf = reportService.generateMyReportCard(5L);

        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
    }
}
