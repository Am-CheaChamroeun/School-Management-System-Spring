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
import org.springframework.data.domain.Sort;

import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.grade.ExamType;
import school_management_system.com.school_management_system.grade.Grade;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.grade.GradeStatus;
import school_management_system.com.school_management_system.grading.AssessmentWeightRepository;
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

    @Mock
    private AssessmentWeightRepository weightRepository;

    @Mock
    private school_management_system.com.school_management_system.settings.SchoolProfile schoolProfile;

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

        when(classRoomRepository.findById(2L)).thenReturn(Optional.of(classRoom));
        when(enrollmentRepository.findByStudent_ClassRoom_Id(2L))
                .thenReturn(List.of(mathEnrollment, scienceEnrollment));
        when(gradeRepository.summariseByClassRoom(2L)).thenReturn(List.of(scoreTotals(10L, "Mathematics", 85.0, 2)));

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

        when(classRoomRepository.findAll(Sort.by("id"))).thenReturn(List.of(classRoomA, classRoomB));
        when(attendanceRepository.summariseByClassRoom(from, to))
                .thenReturn(List.of(attendanceTotals(1L, 20, 18, 1, 0)));

        AttendanceSummaryResponse result = reportService.getAttendanceSummary(from, to);

        assertThat(result.getFrom()).isEqualTo(from);
        assertThat(result.getTo()).isEqualTo(to);
        assertThat(result.getClassRooms()).hasSize(2);

        ClassRoomAttendanceRate rateA = result.getClassRooms().stream()
                .filter(c -> c.getClassRoomId().equals(1L))
                .findFirst().orElseThrow();
        assertThat(rateA.getAttendanceRate()).isEqualTo(90.0);
        assertThat(rateA.getLateCount()).isEqualTo(1);
        assertThat(rateA.getAbsentCount()).isEqualTo(1);

        ClassRoomAttendanceRate rateB = result.getClassRooms().stream()
                .filter(c -> c.getClassRoomId().equals(2L))
                .findFirst().orElseThrow();
        assertThat(rateB.getAttendanceRate()).isNull();
    }

    @Test
    void shouldRejectAttendanceSummaryWhenRangeIsBackwards() {
        assertThatThrownBy(() -> reportService.getAttendanceSummary(LocalDate.of(2026, 10, 7), LocalDate.of(2026, 10, 1)))
                .isInstanceOf(ApiException.class);
    }

    private SubjectScoreTotals scoreTotals(Long subjectId, String name, double average, long count) {
        return new SubjectScoreTotals() {
            public Long getSubjectId() {
                return subjectId;
            }

            public String getSubjectName() {
                return name;
            }

            public Double getAverageScore() {
                return average;
            }

            public long getGradeCount() {
                return count;
            }
        };
    }

    private ClassRoomAttendanceTotals attendanceTotals(Long classRoomId, long total, long present, long late, long excused) {
        return new ClassRoomAttendanceTotals() {
            public Long getClassRoomId() {
                return classRoomId;
            }

            public long getTotal() {
                return total;
            }

            public long getPresent() {
                return present;
            }

            public long getLate() {
                return late;
            }

            public long getExcused() {
                return excused;
            }
        };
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
        when(gradeRepository.findByEnrollment_IdInAndStatusInOrderByExamDateAscIdAsc(
                List.of(100L), GradeStatus.VISIBLE)).thenReturn(List.of(grade));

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
