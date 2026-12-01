package school_management_system.com.school_management_system.grade;

import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import org.springframework.data.domain.Sort;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentNotFoundException;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.grading.GradingScaleRepository;
import school_management_system.com.school_management_system.grading.GradingScales;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.subject.Subject;

@ExtendWith(MockitoExtension.class)
class GradeServiceImplTest {

    @Mock
    private GradeRepository gradeRepository;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private AcademicYearGuard academicYearGuard;

    @Spy
    private GradeMarker gradeMarker = new GradeMarker(new GradingScales(mock(GradingScaleRepository.class)));

    @Spy
    private GradeWorkflow workflow = new GradeWorkflow(GradeStatus.PUBLISHED, mock(GradeHistoryRepository.class),
            mock(CurrentUserProvider.class), Clock.systemUTC(),
            mock(NotificationService.class));

    @Spy
    private Clock clock = Clock.systemDefaultZone();

    @InjectMocks
    private GradeServiceImpl gradeService;

    @Test
    void shouldReturnGradeResponseWhenIdExists() {
        Grade grade = buildGrade(85);

        when(gradeRepository.findById(1L)).thenReturn(Optional.of(grade));

        GradeResponse result = gradeService.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getEnrollmentId()).isEqualTo(5L);
        assertThat(result.getStudent().getFirstName()).isEqualTo("Olivia");
        assertThat(result.getSubject().getName()).isEqualTo("Mathematics");
        assertThat(result.getScore()).isEqualTo(85);
        assertThat(result.getLetterGrade()).isEqualTo("B");
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(gradeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> gradeService.getById(999L))
                .isInstanceOf(GradeNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldDenyStudentAccessToAnotherStudentsGrade() {
        Grade grade = buildGrade(85);

        when(gradeRepository.findById(1L)).thenReturn(Optional.of(grade));
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(2L);

        assertThatThrownBy(() -> gradeService.getById(1L))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void shouldScopeGetAllToOwnGradesForStudent() {
        Grade grade = buildGrade(85);

        Page<Grade> page = new PageImpl<>(List.of(grade), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(gradeRepository.findByEnrollment_Student_IdAndStatusIn(
                1L, GradeStatus.VISIBLE, PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<GradeResponse> result = gradeService.getAll(null, 1, 10);

        assertThat(result.getData()).hasSize(1);
        verify(gradeRepository, never()).findAll(any(PageRequest.class));
    }

    @ParameterizedTest
    @CsvSource({
            "100, A",
            "90, A",
            "89, B",
            "80, B",
            "79, C",
            "70, C",
            "69, D",
            "60, D",
            "59, F",
            "0, F"
    })
    void shouldComputeLetterGradeFromScore(int score, String expectedLetter) {
        Grade grade = buildGrade(score);

        when(gradeRepository.findById(1L)).thenReturn(Optional.of(grade));

        GradeResponse result = gradeService.getById(1L);

        assertThat(result.getLetterGrade()).isEqualTo(expectedLetter);
    }

    @Test
    void shouldCreateAndReturnGrade() {
        GradeRequest request = new GradeRequest();
        request.setEnrollmentId(5L);
        request.setExamType(ExamType.MIDTERM);
        request.setScore(92);
        request.setExamDate(LocalDate.of(2026, 10, 1));

        Enrollment enrollment = buildEnrollment();

        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(enrollment));
        when(gradeRepository.save(any(Grade.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GradeResponse result = gradeService.create(request);

        assertThat(result.getEnrollmentId()).isEqualTo(5L);
        assertThat(result.getExamType()).isEqualTo(ExamType.MIDTERM);
        assertThat(result.getScore()).isEqualTo(92);
        assertThat(result.getLetterGrade()).isEqualTo("A");

        ArgumentCaptor<GradePostedEvent> eventCaptor = ArgumentCaptor.forClass(GradePostedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());

        GradePostedEvent event = eventCaptor.getValue();
        assertThat(event.studentEmail()).isEqualTo("olivia.harris@student.school.edu");
        assertThat(event.studentFirstName()).isEqualTo("Olivia");
        assertThat(event.subjectName()).isEqualTo("Mathematics");
        assertThat(event.examType()).isEqualTo(ExamType.MIDTERM);
        assertThat(event.score()).isEqualTo(92);
        assertThat(event.letterGrade()).isEqualTo("A");
        assertThat(event.examDate()).isEqualTo(LocalDate.of(2026, 10, 1));
    }

    @Test
    void shouldDenyTeacherCreatingGradeForSubjectTheyDoNotTeach() {
        GradeRequest request = new GradeRequest();
        request.setEnrollmentId(5L);
        request.setExamType(ExamType.MIDTERM);
        request.setScore(92);
        request.setExamDate(LocalDate.of(2026, 10, 1));

        Enrollment enrollment = buildEnrollment();

        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(enrollment));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.teacherTeachesSubject(10L)).thenReturn(false);

        assertThatThrownBy(() -> gradeService.create(request))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);

        verify(gradeRepository, never()).save(any(Grade.class));
    }

    @Test
    void shouldAllowTeacherCreatingGradeForSubjectTheyTeach() {
        GradeRequest request = new GradeRequest();
        request.setEnrollmentId(5L);
        request.setExamType(ExamType.MIDTERM);
        request.setScore(92);
        request.setExamDate(LocalDate.of(2026, 10, 1));

        Enrollment enrollment = buildEnrollment();

        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(enrollment));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.teacherTeachesSubject(10L)).thenReturn(true);
        when(currentUserProvider.teacherAssignedTo(10L, null)).thenReturn(true);
        when(gradeRepository.save(any(Grade.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GradeResponse result = gradeService.create(request);

        assertThat(result.getScore()).isEqualTo(92);
    }

    @Test
    void shouldCreateBulkGradesForMultipleStudentsInOneSubject() {
        Enrollment enrollmentA = buildEnrollment();

        Student studentB = new Student();
        studentB.setId(2L);
        studentB.setFirstName("Liam");
        studentB.setLastName("Walker");
        studentB.setEmail("liam.walker@student.school.edu");

        Enrollment enrollmentB = new Enrollment();
        enrollmentB.setId(6L);
        enrollmentB.setStudent(studentB);
        enrollmentB.setSubject(enrollmentA.getSubject());
        enrollmentB.setEnrolledDate(LocalDate.of(2026, 9, 1));
        enrollmentB.setStatus(EnrollmentStatus.ACTIVE);

        BulkGradeEntry entryA = new BulkGradeEntry();
        entryA.setEnrollmentId(5L);
        entryA.setScore(92);

        BulkGradeEntry entryB = new BulkGradeEntry();
        entryB.setEnrollmentId(6L);
        entryB.setScore(65);

        BulkGradeRequest request = new BulkGradeRequest();
        request.setExamType(ExamType.MIDTERM);
        request.setExamDate(LocalDate.of(2026, 10, 1));
        request.setEntries(List.of(entryA, entryB));

        when(enrollmentRepository.findAllById(List.of(5L, 6L))).thenReturn(List.of(enrollmentA, enrollmentB));
        when(gradeRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<GradeResponse> result = gradeService.createBulk(request);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getScore()).isEqualTo(92);
        assertThat(result.get(0).getLetterGrade()).isEqualTo("A");
        assertThat(result.get(1).getScore()).isEqualTo(65);
        assertThat(result.get(1).getLetterGrade()).isEqualTo("D");

        verify(eventPublisher, org.mockito.Mockito.times(2)).publishEvent(any(GradePostedEvent.class));
    }

    @Test
    void shouldThrowWhenBulkGradeEntriesSpanMultipleSubjects() {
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

        BulkGradeEntry entryA = new BulkGradeEntry();
        entryA.setEnrollmentId(5L);
        entryA.setScore(90);

        BulkGradeEntry entryB = new BulkGradeEntry();
        entryB.setEnrollmentId(6L);
        entryB.setScore(80);

        BulkGradeRequest request = new BulkGradeRequest();
        request.setExamType(ExamType.MIDTERM);
        request.setExamDate(LocalDate.of(2026, 10, 1));
        request.setEntries(List.of(entryA, entryB));

        when(enrollmentRepository.findAllById(List.of(5L, 6L))).thenReturn(List.of(enrollmentA, enrollmentB));

        assertThatThrownBy(() -> gradeService.createBulk(request))
                .isInstanceOf(BulkGradeSubjectMismatchException.class);

        verify(gradeRepository, never()).saveAll(any());
    }

    @Test
    void shouldThrowWhenBulkGradeEntryReferencesNonExistentEnrollment() {
        BulkGradeEntry entry = new BulkGradeEntry();
        entry.setEnrollmentId(999L);
        entry.setScore(90);

        BulkGradeRequest request = new BulkGradeRequest();
        request.setExamType(ExamType.MIDTERM);
        request.setExamDate(LocalDate.of(2026, 10, 1));
        request.setEntries(List.of(entry));

        when(enrollmentRepository.findAllById(List.of(999L))).thenReturn(List.of());

        assertThatThrownBy(() -> gradeService.createBulk(request))
                .isInstanceOf(EnrollmentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldDenyBulkGradesForTeacherNotTeachingTheSubject() {
        Enrollment enrollment = buildEnrollment();

        BulkGradeEntry entry = new BulkGradeEntry();
        entry.setEnrollmentId(5L);
        entry.setScore(90);

        BulkGradeRequest request = new BulkGradeRequest();
        request.setExamType(ExamType.MIDTERM);
        request.setExamDate(LocalDate.of(2026, 10, 1));
        request.setEntries(List.of(entry));

        when(enrollmentRepository.findAllById(List.of(5L))).thenReturn(List.of(enrollment));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.teacherTeachesSubject(10L)).thenReturn(false);

        assertThatThrownBy(() -> gradeService.createBulk(request))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);

        verify(gradeRepository, never()).saveAll(any());
    }

    @Test
    void shouldThrowWhenCreatingWithNonExistentEnrollment() {
        GradeRequest request = new GradeRequest();
        request.setEnrollmentId(999L);
        request.setExamType(ExamType.QUIZ);
        request.setScore(75);
        request.setExamDate(LocalDate.of(2026, 10, 1));

        when(enrollmentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> gradeService.create(request))
                .isInstanceOf(EnrollmentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldReturnPagedGrades() {
        Grade grade = buildGrade(85);

        Page<Grade> page = new PageImpl<>(List.of(grade), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(gradeRepository.findByStatusIn(
                EnumSet.allOf(GradeStatus.class), PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<GradeResponse> result = gradeService.getAll(null, 1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getMetadata().getTotalElements()).isEqualTo(1);
        assertThat(result.getMetadata().getPage()).isEqualTo(1);
    }

    @Test
    void shouldUpdateGradeScore() {
        Grade grade = buildGrade(85);

        GradeRequest request = new GradeRequest();
        request.setEnrollmentId(5L);
        request.setExamType(grade.getExamType());
        request.setScore(55);
        request.setExamDate(grade.getExamDate());
        request.setReason("Marking error");

        when(gradeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(grade));
        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(grade.getEnrollment()));
        when(gradeRepository.save(any(Grade.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GradeResponse result = gradeService.update(1L, request);

        assertThat(result.getScore()).isEqualTo(55);
        assertThat(result.getLetterGrade()).isEqualTo("F");
    }

    @Test
    void shouldDeleteGrade() {
        gradeService.delete(1L);

        verify(gradeRepository).deleteById(1L);
    }

    private Enrollment buildEnrollment() {
        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        student.setEmail("olivia.harris@student.school.edu");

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

    private Grade buildGrade(int score) {
        Grade grade = new Grade();
        grade.setId(1L);
        grade.setEnrollment(buildEnrollment());
        grade.setExamType(ExamType.MIDTERM);
        grade.setScore(score);
        grade.setExamDate(LocalDate.of(2026, 10, 1));
        return grade;
    }

    @Test
    void shouldRequireAReasonToCorrectAPublishedGrade() {
        Grade grade = buildGrade(85);
        GradeRequest request = new GradeRequest();
        request.setEnrollmentId(5L);
        request.setExamType(grade.getExamType());
        request.setScore(55);
        request.setExamDate(grade.getExamDate());
        when(gradeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(grade));
        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(grade.getEnrollment()));

        assertThatThrownBy(() -> gradeService.update(1L, request)).hasMessageContaining("reason is required");

        assertThat(grade.getScore()).isEqualTo(85);
    }

    @Test
    void shouldNotDeleteAPublishedGrade() {
        when(gradeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(buildGrade(85)));

        assertThatThrownBy(() -> gradeService.delete(1L)).hasMessageContaining("cannot be deleted");

        verify(gradeRepository, never()).deleteById(1L);
    }

    // ---- Audit C1: the stored grade decides who may edit it ----

    @Test
    void shouldNotLetATeacherOverwriteAnotherTeachersGradeByNamingTheirOwnEnrollment() {
        Grade someoneElses = buildGrade(85);

        Subject ownSubject = new Subject();
        ownSubject.setId(11L);
        Enrollment ownEnrollment = buildEnrollment();
        ownEnrollment.setId(77L);
        ownEnrollment.setSubject(ownSubject);

        GradeRequest request = new GradeRequest();
        request.setEnrollmentId(77L);
        request.setExamType(ExamType.MIDTERM);
        request.setScore(1);
        request.setExamDate(someoneElses.getExamDate());

        when(gradeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(someoneElses));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.teacherTeachesSubject(10L)).thenReturn(false);
        org.mockito.Mockito.lenient().when(enrollmentRepository.findById(77L)).thenReturn(Optional.of(ownEnrollment));
        org.mockito.Mockito.lenient().when(currentUserProvider.teacherTeachesSubject(11L)).thenReturn(true);

        assertThatThrownBy(() -> gradeService.update(1L, request))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);

        assertThat(someoneElses.getScore()).isEqualTo(85);
        verify(gradeRepository, org.mockito.Mockito.never()).save(any(Grade.class));
    }

    @Test
    void shouldNotMoveAGradeToAnotherEnrollment() {
        Grade grade = buildGrade(85);
        Enrollment other = buildEnrollment();
        other.setId(6L);

        GradeRequest request = new GradeRequest();
        request.setEnrollmentId(6L);
        request.setExamType(grade.getExamType());
        request.setScore(90);
        request.setExamDate(grade.getExamDate());

        when(gradeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(grade));
        when(enrollmentRepository.findById(6L)).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> gradeService.update(1L, request))
                .hasMessageContaining("cannot be moved");
        verify(gradeRepository, org.mockito.Mockito.never()).save(any(Grade.class));
    }

    @Test
    void shouldDenyTeacherGradingAStudentInAClassNotAssignedToThem() {
        GradeRequest request = new GradeRequest();
        request.setEnrollmentId(5L);
        request.setExamType(ExamType.MIDTERM);
        request.setScore(92);
        request.setExamDate(LocalDate.of(2026, 10, 1));

        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(buildEnrollment()));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.teacherTeachesSubject(10L)).thenReturn(true);
        when(currentUserProvider.teacherAssignedTo(10L, null)).thenReturn(false);

        assertThatThrownBy(() -> gradeService.create(request))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        verify(gradeRepository, org.mockito.Mockito.never()).save(any(Grade.class));
    }

    @Test
    void shouldRejectASecondGradeForTheSameExam() {
        GradeRequest request = new GradeRequest();
        request.setEnrollmentId(5L);
        request.setExamType(ExamType.MIDTERM);
        request.setScore(92);
        request.setExamDate(LocalDate.of(2026, 10, 1));

        when(enrollmentRepository.findById(5L)).thenReturn(Optional.of(buildEnrollment()));
        when(gradeRepository.existsByEnrollment_IdAndExamTypeAndExamDateAndLegacyDuplicateFalse(
                5L, ExamType.MIDTERM, LocalDate.of(2026, 10, 1))).thenReturn(true);

        assertThatThrownBy(() -> gradeService.create(request)).hasMessageContaining("already exists");
        verify(gradeRepository, org.mockito.Mockito.never()).save(any(Grade.class));
    }
}
