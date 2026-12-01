package school_management_system.com.school_management_system.dashboard;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.attendancesummary.AttendanceSummaryService;
import school_management_system.com.school_management_system.grade.GradeMarker;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.grade.GradeStatus;
import school_management_system.com.school_management_system.installment.InstallmentService;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.term.TermRepository;
import school_management_system.com.school_management_system.transcript.TranscriptService;

/**
 * Builds the per-student part of the dashboard from the services that already own
 * each figure, so the numbers and access rules match the detailed pages.
 */
@Component
class StudentOverviews {

    private static final int RECENT_GRADES = 3;

    private final StudentRepository studentRepository;
    private final TermRepository termRepository;
    private final GradeRepository gradeRepository;
    private final GradeMarker gradeMarker;
    private final AttendanceSummaryService attendanceSummaryService;
    private final InstallmentService installmentService;
    private final TranscriptService transcriptService;
    private final OverviewCounts counts;

    StudentOverviews(StudentRepository studentRepository, TermRepository termRepository,
            GradeRepository gradeRepository, GradeMarker gradeMarker,
            AttendanceSummaryService attendanceSummaryService, InstallmentService installmentService,
            TranscriptService transcriptService, OverviewCounts counts) {
        this.studentRepository = studentRepository;
        this.termRepository = termRepository;
        this.gradeRepository = gradeRepository;
        this.gradeMarker = gradeMarker;
        this.attendanceSummaryService = attendanceSummaryService;
        this.installmentService = installmentService;
        this.transcriptService = transcriptService;
        this.counts = counts;
    }

    List<StudentOverview> of(Collection<Long> studentIds, LocalDate today) {
        return studentRepository.findAllById(studentIds).stream()
                .sorted(Comparator.comparing(Student::getId))
                .map(student -> of(student, today))
                .toList();
    }

    private StudentOverview of(Student student, LocalDate today) {
        Long id = student.getId();
        Map<String, Long> assignments = counts.forStudents(Set.of(id), today);
        var attendance = termRepository.findByCurrentTrue()
                .map(term -> attendanceSummaryService
                        .getSummary(id, term.getStartDate(), term.getEndDate()).totals())
                .orElse(null);
        var recentGrades = gradeRepository.findByEnrollment_Student_IdAndStatusIn(id, GradeStatus.VISIBLE,
                        PageRequest.of(0, RECENT_GRADES,
                                Sort.by(Sort.Order.desc("examDate"), Sort.Order.desc("id"))))
                .stream()
                .map(gradeMarker::toResponse)
                .toList();
        return new StudentOverview(id, student.getFirstName(), student.getLastName(),
                student.getClassRoom() == null ? null : student.getClassRoom().getName(),
                attendance,
                assignments.get("assignmentsDue"),
                assignments.get("assignmentsOverdue"),
                counts.outstanding(Set.of(id)),
                nextPayment(id),
                recentGrades,
                transcriptService.getTranscript(id).cumulativeGpa());
    }

    // The earliest unpaid installment, or the invoice itself when it has no plan.
    private StudentOverview.NextPayment nextPayment(Long studentId) {
        return counts.openInvoices(studentId).stream()
                .map(invoice -> installmentService.get(invoice.invoiceId()).installments().stream()
                        .filter(line -> line.remaining().signum() > 0)
                        .findFirst()
                        .map(line -> new StudentOverview.NextPayment(
                                invoice.invoiceId(), line.dueDate(), line.remaining()))
                        .orElse(invoice))
                .filter(payment -> Objects.nonNull(payment.dueDate()))
                .min(Comparator.comparing(StudentOverview.NextPayment::dueDate)
                        .thenComparing(StudentOverview.NextPayment::invoiceId))
                .orElse(null);
    }
}
