package school_management_system.com.school_management_system.report;

import school_management_system.com.school_management_system.settings.SchoolProfile;
import school_management_system.com.school_management_system.grading.WeightPlan;
import school_management_system.com.school_management_system.grading.ResultCalculator;
import school_management_system.com.school_management_system.grading.AssessmentWeightRepository;
import school_management_system.com.school_management_system.grade.ExamType;
import java.util.Objects;
import java.math.BigDecimal;
import school_management_system.com.school_management_system.grade.GradeStatus;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.grade.Grade;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermNotFoundException;
import school_management_system.com.school_management_system.term.TermRepository;

@Service
public class ReportServiceImpl implements ReportService {

    private final ClassRoomRepository classRoomRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final GradeRepository gradeRepository;
    private final AttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;
    private final TermRepository termRepository;
    private final CurrentUserProvider currentUserProvider;
    private final AssessmentWeightRepository weightRepository;
    private final SchoolProfile schoolProfile;

    public ReportServiceImpl(
            ClassRoomRepository classRoomRepository,
            EnrollmentRepository enrollmentRepository,
            GradeRepository gradeRepository,
            AttendanceRepository attendanceRepository,
            StudentRepository studentRepository,
            TermRepository termRepository,
            CurrentUserProvider currentUserProvider,
            AssessmentWeightRepository weightRepository,
            SchoolProfile schoolProfile) {
        this.classRoomRepository = classRoomRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.gradeRepository = gradeRepository;
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
        this.termRepository = termRepository;
        this.currentUserProvider = currentUserProvider;
        this.weightRepository = weightRepository;
        this.schoolProfile = schoolProfile;
    }

    @Override
    @Transactional(readOnly = true)
    public ClassPerformanceResponse getClassPerformance(Long classRoomId) {
        ClassRoom classRoom = classRoomRepository.findById(classRoomId)
                .orElseThrow(() -> new ClassRoomNotFoundException(classRoomId));
        if (currentUserProvider.isTeacher() && !currentUserProvider.isHomeroomTeacherOf(classRoom)) {
            throw new AccessDeniedException("Only the homeroom teacher can view this class's performance");
        }

        // Results come from the classroom recorded on each grade, not from who sits there today.
        Map<Long, SubjectAverageScore> bySubjectId = new TreeMap<>();
        for (SubjectScoreTotals totals : gradeRepository.summariseByClassRoom(classRoomId)) {
            bySubjectId.put(totals.getSubjectId(), new SubjectAverageScore(totals.getSubjectId(),
                    totals.getSubjectName(), round2(totals.getAverageScore()), totals.getGradeCount()));
        }
        // Subjects today's class is taking but has no grade in yet are listed as empty.
        for (Enrollment enrollment : enrollmentRepository.findByStudent_ClassRoom_Id(classRoomId)) {
            Subject subject = enrollment.getSubject();
            bySubjectId.putIfAbsent(subject.getId(),
                    new SubjectAverageScore(subject.getId(), subject.getName(), null, 0));
        }
        List<SubjectAverageScore> subjectAverages = List.copyOf(bySubjectId.values());

        ClassPerformanceResponse response = new ClassPerformanceResponse();
        response.setClassRoomId(classRoom.getId());
        response.setClassRoomName(classRoom.getName());
        response.setSubjectAverages(subjectAverages);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public AttendanceSummaryResponse getAttendanceSummary(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw ApiException.badRequest("from must not be after to");
        }
        Map<Long, ClassRoomAttendanceTotals> totalsById = attendanceRepository.summariseByClassRoom(from, to).stream()
                .collect(Collectors.toMap(ClassRoomAttendanceTotals::getClassRoomId, totals -> totals));
        List<ClassRoomAttendanceRate> rates = classRoomRepository.findAll(Sort.by("id")).stream()
                .map(classRoom -> buildAttendanceRate(classRoom, totalsById.get(classRoom.getId())))
                .toList();

        AttendanceSummaryResponse response = new AttendanceSummaryResponse();
        response.setFrom(from);
        response.setTo(to);
        response.setClassRooms(rates);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generateReportCard(Long studentId, Long termId) {
        // Checked before the lookup, so a parent cannot probe which student ids exist.
        if (currentUserProvider.isParent() && !currentUserProvider.getOwnStudentIds().contains(studentId)) {
            throw new AccessDeniedException("You can only download your own children's report cards");
        }
        Student student = findStudent(studentId);
        // A report card covers every subject, so among teachers only the homeroom teacher may read it.
        if (currentUserProvider.isTeacher() && !currentUserProvider.isHomeroomTeacherOf(student.getClassRoom())) {
            throw new AccessDeniedException("Only the homeroom teacher can download this student's report card");
        }
        Term term = findTerm(termId);
        return buildReportCardPdf(student, term);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generateMyReportCard(Long termId) {
        Student student = findStudent(currentUserProvider.getOwnStudentId());
        Term term = findTerm(termId);
        return buildReportCardPdf(student, term);
    }

    //   ========================= Private Helper Methods ========================

    private record SubjectReportSection(
            String subjectName, List<Grade> grades, Double averageScore, boolean weighted, boolean dropped) {
    }

    private byte[] buildReportCardPdf(Student student, Term term) {
        List<Enrollment> enrollments = enrollmentRepository.findByStudent_IdAndTerm_Id(student.getId(), term.getId());

        Map<Long, List<Enrollment>> bySubjectId = new LinkedHashMap<>();
        for (Enrollment enrollment : enrollments) {
            bySubjectId.computeIfAbsent(enrollment.getSubject().getId(), id -> new ArrayList<>()).add(enrollment);
        }

        List<Long> allEnrollmentIds = enrollments.stream().map(Enrollment::getId).toList();
        Map<Long, List<Grade>> gradesByEnrollmentId = allEnrollmentIds.isEmpty()
                ? Map.of()
                : gradeRepository
                        .findByEnrollment_IdInAndStatusInOrderByExamDateAscIdAsc(allEnrollmentIds, GradeStatus.VISIBLE)
                        .stream()
                        .filter(g -> !g.isLegacyDuplicate())
                        .collect(Collectors.groupingBy(g -> g.getEnrollment().getId()));

        WeightPlan weights = new WeightPlan(weightRepository.findByTermIdIn(List.of(term.getId())));
        List<SubjectReportSection> sections = bySubjectId.entrySet().stream()
                .map(entry -> {
                    List<Enrollment> ofSubject = entry.getValue();
                    List<Grade> grades = ofSubject.stream()
                            .flatMap(e -> gradesByEnrollmentId.getOrDefault(e.getId(), List.of()).stream())
                            .toList();
                    Map<ExamType, BigDecimal> subjectWeights = weights.weightsFor(term.getId(), entry.getKey());
                    BigDecimal result = ResultCalculator.subjectResult(grades.stream()
                            .map(g -> new ResultCalculator.Score(g.getExamType(), g.getScore()))
                            .toList(), subjectWeights).score();
                    boolean dropped = ofSubject.stream().allMatch(e -> e.getStatus() == EnrollmentStatus.DROPPED);
                    return new SubjectReportSection(ofSubject.get(0).recordedSubjectName(), grades,
                            result == null ? null : result.doubleValue(), !subjectWeights.isEmpty(), dropped);
                })
                // As on the transcript: a dropped subject appears only if it has results.
                .filter(section -> !section.dropped() || !section.grades().isEmpty())
                .toList();

        return renderReportCardPdf(student, term, sections);
    }

    private byte[] renderReportCardPdf(Student student, Term term, List<SubjectReportSection> sections) {
        Document document = new Document(PageSize.A4);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try {
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
            Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 12);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);

            schoolProfile.addLetterhead(document);
            document.add(new Paragraph("Report Card", titleFont));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Student: " + student.getFirstName() + " " + student.getLastName(), normalFont));
            document.add(new Paragraph(
                    "Term: " + term.getName() + " (" + term.getStartDate() + " - " + term.getEndDate() + ")", normalFont));
            document.add(new Paragraph(" "));

            List<Grade> allGrades = sections.stream().flatMap(s -> s.grades().stream()).toList();
            if (allGrades.isEmpty()) {
                document.add(new Paragraph("No grades recorded for this term.", normalFont));
            } else {
                PdfPTable gradesTable = new PdfPTable(4);
                gradesTable.setWidthPercentage(100);
                addHeaderCell(gradesTable, "Subject");
                addHeaderCell(gradesTable, "Exam Type");
                addHeaderCell(gradesTable, "Score");
                addHeaderCell(gradesTable, "Exam Date");

                for (SubjectReportSection section : sections) {
                    for (Grade grade : section.grades()) {
                        gradesTable.addCell(section.subjectName());
                        gradesTable.addCell(grade.getExamType().toString());
                        gradesTable.addCell(String.valueOf(grade.getScore()));
                        gradesTable.addCell(grade.getExamDate().toString());
                    }
                }
                document.add(gradesTable);
                document.add(new Paragraph(" "));

                document.add(new Paragraph("Subject Averages", boldFont));
                PdfPTable averagesTable = new PdfPTable(2);
                averagesTable.setWidthPercentage(60);
                addHeaderCell(averagesTable, "Subject");
                addHeaderCell(averagesTable, "Average Score");
                for (SubjectReportSection section : sections) {
                    averagesTable.addCell(section.subjectName());
                    averagesTable.addCell(section.averageScore() == null ? "-" : String.valueOf(section.averageScore()));
                }
                document.add(averagesTable);
                document.add(new Paragraph(" "));

                // With weights in play, averaging raw scores would contradict the subject results.
                // A dropped subject is listed but, as in the GPA, does not count.
                List<SubjectReportSection> counted = sections.stream().filter(s -> !s.dropped()).toList();
                double overallAverage = round2(counted.stream().anyMatch(SubjectReportSection::weighted)
                        ? counted.stream().map(SubjectReportSection::averageScore).filter(Objects::nonNull)
                                .mapToDouble(Double::doubleValue).average().orElse(0)
                        : counted.stream().flatMap(s -> s.grades().stream())
                                .mapToInt(Grade::getScore).average().orElse(0));
                document.add(new Paragraph("Overall Average: " + overallAverage, boldFont));
            }

            schoolProfile.addFooter(document);
            document.close();
        } catch (DocumentException e) {
            throw new ReportCardGenerationException(e);
        }

        return out.toByteArray();
    }

    private void addHeaderCell(PdfPTable table, String text) {
        table.addCell(new PdfPCell(new Phrase(text, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11))));
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private Student findStudent(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
    }

    private Term findTerm(Long termId) {
        return termRepository.findById(termId)
                .orElseThrow(() -> new TermNotFoundException(termId));
    }

    private ClassRoomAttendanceRate buildAttendanceRate(ClassRoom classRoom, ClassRoomAttendanceTotals totals) {
        if (totals == null || totals.getTotal() == 0) {
            return new ClassRoomAttendanceRate(classRoom.getId(), classRoom.getName(), null, 0, 0, 0, 0, 0);
        }
        double rate = Math.round(totals.getPresent() * 10000.0 / totals.getTotal()) / 100.0;
        long absent = totals.getTotal() - totals.getPresent() - totals.getLate() - totals.getExcused();
        return new ClassRoomAttendanceRate(classRoom.getId(), classRoom.getName(), rate, totals.getTotal(),
                totals.getPresent(), totals.getLate(), totals.getExcused(), absent);
    }
}
