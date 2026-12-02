package school_management_system.com.school_management_system.transcript;

import school_management_system.com.school_management_system.grading.WeightPlan;
import school_management_system.com.school_management_system.grading.ResultCalculator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.common.security.StudentAccessPolicy;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.grade.Grade;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.grade.GradeStatus;
import school_management_system.com.school_management_system.grading.AssessmentWeightRepository;
import school_management_system.com.school_management_system.grading.GradingScales;
import school_management_system.com.school_management_system.grading.Mark;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.term.Term;

@Service
public class TranscriptServiceImpl implements TranscriptService {

    private final StudentRepository studentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final GradeRepository gradeRepository;
    private final AssessmentWeightRepository weightRepository;
    private final GradingScales gradingScales;
    private final TranscriptPdf transcriptPdf;
    private final CurrentUserProvider currentUserProvider;

    public TranscriptServiceImpl(
            StudentRepository studentRepository,
            EnrollmentRepository enrollmentRepository,
            GradeRepository gradeRepository,
            AssessmentWeightRepository weightRepository,
            GradingScales gradingScales,
            TranscriptPdf transcriptPdf,
            CurrentUserProvider currentUserProvider) {
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.gradeRepository = gradeRepository;
        this.weightRepository = weightRepository;
        this.gradingScales = gradingScales;
        this.transcriptPdf = transcriptPdf;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    @Transactional(readOnly = true)
    public TranscriptResponse getTranscript(Long studentId) {
        return build(findViewable(studentId));
    }

    @Override
    @Transactional(readOnly = true)
    public TranscriptResponse getMyTranscript() {
        return build(find(currentUserProvider.getOwnStudentId()));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] getTranscriptPdf(Long studentId) {
        return transcriptPdf.render(build(findViewable(studentId)));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] getMyTranscriptPdf() {
        return transcriptPdf.render(build(find(currentUserProvider.getOwnStudentId())));
    }

    //   ========================= Private Helper Methods ========================

    private Student findViewable(Long studentId) {
        Student student = find(studentId);
        // Every subject is on a transcript, so among teachers only the homeroom teacher may read it.
        if (currentUserProvider.isTeacher()) {
            if (!currentUserProvider.isHomeroomTeacherOf(student.getClassRoom())) {
                throw new AccessDeniedException("Only the homeroom teacher can read this student's transcript");
            }
        } else {
            StudentAccessPolicy.assertCanView(currentUserProvider, studentId);
        }
        return student;
    }

    private Student find(Long studentId) {
        return studentRepository.findById(studentId).orElseThrow(() -> new StudentNotFoundException(studentId));
    }

    private TranscriptResponse build(Student student) {
        List<Enrollment> all = enrollmentRepository.findByStudent_IdOrderByIdAsc(student.getId());
        Map<Long, List<Grade>> grades = all.isEmpty() ? Map.of() : gradeRepository
                .findByEnrollment_IdInAndStatusInOrderByExamDateAscIdAsc(
                        all.stream().map(Enrollment::getId).toList(), GradeStatus.VISIBLE)
                .stream()
                .filter(grade -> !grade.isLegacyDuplicate())
                .collect(Collectors.groupingBy(grade -> grade.getEnrollment().getId()));
        // A dropped subject appears only if it has results, and never counts towards the average.
        List<Enrollment> enrollments = all.stream()
                .filter(e -> e.getStatus() != EnrollmentStatus.DROPPED || grades.containsKey(e.getId()))
                .toList();
        List<Long> termIds = enrollments.stream()
                .map(Enrollment::getTerm)
                .filter(Objects::nonNull)
                .map(Term::getId)
                .distinct()
                .toList();
        WeightPlan weights = new WeightPlan(
                termIds.isEmpty() ? List.of() : weightRepository.findByTermIdIn(termIds));

        // Oldest term first; enrollments from before terms existed come last.
        List<Enrollment> ordered = enrollments.stream()
                .sorted(Comparator.comparing((Enrollment e) -> e.getTerm() == null
                                ? LocalDate.MAX : e.getTerm().getStartDate())
                        .thenComparing(e -> e.getTerm() == null ? Long.MAX_VALUE : e.getTerm().getId())
                        .thenComparing(Enrollment::recordedSubjectName))
                .toList();
        Map<Long, List<Enrollment>> byTerm = new LinkedHashMap<>();
        ordered.forEach(enrollment -> byTerm.computeIfAbsent(
                enrollment.getTerm() == null ? 0L : enrollment.getTerm().getId(), key -> new ArrayList<>())
                .add(enrollment));

        List<TranscriptResponse.TermResult> terms = new ArrayList<>();
        List<ResultCalculator.Points> allPoints = new ArrayList<>();
        for (List<Enrollment> inTerm : byTerm.values()) {
            Term term = inTerm.get(0).getTerm();
            List<TranscriptResponse.SubjectResult> subjects = inTerm.stream()
                    .map(enrollment -> subjectResult(enrollment,
                            grades.getOrDefault(enrollment.getId(), List.of()), weights))
                    .toList();
            List<ResultCalculator.Points> points = subjects.stream()
                    .filter(result -> result.gradePoint() != null && !result.dropped())
                    .map(result -> new ResultCalculator.Points(result.gradePoint(), result.credits()))
                    .toList();
            allPoints.addAll(points);
            terms.add(new TranscriptResponse.TermResult(
                    term != null ? term.getId() : null,
                    term != null ? term.getName() : null,
                    term != null && term.getAcademicYear() != null ? term.getAcademicYear().getName() : null,
                    subjects,
                    ResultCalculator.gradePointAverage(points),
                    points.stream().mapToInt(ResultCalculator.Points::credits).sum()));
        }
        return new TranscriptResponse(
                student.getId(),
                student.getStudentNumber(),
                student.getFirstName() + " " + student.getLastName(),
                terms,
                ResultCalculator.gradePointAverage(allPoints),
                allPoints.stream().mapToInt(ResultCalculator.Points::credits).sum());
    }

    private TranscriptResponse.SubjectResult subjectResult(
            Enrollment enrollment, List<Grade> grades, WeightPlan weights) {
        Subject subject = enrollment.getSubject();
        Term term = enrollment.getTerm();
        ResultCalculator.Result result = ResultCalculator.subjectResult(
                grades.stream().map(g -> new ResultCalculator.Score(g.getExamType(), g.getScore())).toList(),
                term != null ? weights.weightsFor(term.getId(), subject.getId()) : Map.of());
        Mark mark = result.score() != null ? gradingScales.mark(result.score(), term) : null;
        return new TranscriptResponse.SubjectResult(
                subject.getId(),
                enrollment.recordedSubjectCode(),
                enrollment.recordedSubjectName(),
                enrollment.recordedCredits(),
                result.score(),
                mark != null ? mark.letter() : null,
                mark != null ? mark.gradePoint() : null,
                result.complete(),
                enrollment.getStatus() == EnrollmentStatus.DROPPED);
    }
}
