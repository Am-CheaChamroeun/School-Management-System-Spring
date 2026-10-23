package school_management_system.com.school_management_system.report;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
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

    public ReportServiceImpl(
            ClassRoomRepository classRoomRepository,
            EnrollmentRepository enrollmentRepository,
            GradeRepository gradeRepository,
            AttendanceRepository attendanceRepository,
            StudentRepository studentRepository,
            TermRepository termRepository,
            CurrentUserProvider currentUserProvider) {
        this.classRoomRepository = classRoomRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.gradeRepository = gradeRepository;
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
        this.termRepository = termRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public ClassPerformanceResponse getClassPerformance(Long classRoomId) {
        ClassRoom classRoom = classRoomRepository.findById(classRoomId)
                .orElseThrow(() -> new ClassRoomNotFoundException(classRoomId));

        List<Enrollment> enrollments = enrollmentRepository.findByStudent_ClassRoom_Id(classRoomId);

        Map<Long, Subject> subjectsById = new LinkedHashMap<>();
        Map<Long, List<Long>> enrollmentIdsBySubjectId = new LinkedHashMap<>();
        for (Enrollment enrollment : enrollments) {
            Subject subject = enrollment.getSubject();
            subjectsById.putIfAbsent(subject.getId(), subject);
            enrollmentIdsBySubjectId.computeIfAbsent(subject.getId(), id -> new ArrayList<>()).add(enrollment.getId());
        }

        List<Long> allEnrollmentIds = enrollments.stream().map(Enrollment::getId).toList();
        Map<Long, List<Grade>> gradesByEnrollmentId = allEnrollmentIds.isEmpty()
                ? Map.of()
                : gradeRepository.findByEnrollment_IdIn(allEnrollmentIds).stream()
                        .collect(Collectors.groupingBy(g -> g.getEnrollment().getId()));

        List<SubjectAverageScore> subjectAverages = subjectsById.values().stream()
                .map(subject -> buildSubjectAverage(subject, enrollmentIdsBySubjectId.get(subject.getId()), gradesByEnrollmentId))
                .toList();

        ClassPerformanceResponse response = new ClassPerformanceResponse();
        response.setClassRoomId(classRoom.getId());
        response.setClassRoomName(classRoom.getName());
        response.setSubjectAverages(subjectAverages);
        return response;
    }

    @Override
    public AttendanceSummaryResponse getAttendanceSummary(LocalDate from, LocalDate to) {
        List<ClassRoomAttendanceRate> rates = classRoomRepository.findAll().stream()
                .map(classRoom -> buildAttendanceRate(classRoom, from, to))
                .toList();

        AttendanceSummaryResponse response = new AttendanceSummaryResponse();
        response.setFrom(from);
        response.setTo(to);
        response.setClassRooms(rates);
        return response;
    }

    @Override
    public byte[] generateReportCard(Long studentId, Long termId) {
        Student student = findStudent(studentId);
        Term term = findTerm(termId);
        return buildReportCardPdf(student, term);
    }

    @Override
    public byte[] generateMyReportCard(Long termId) {
        Student student = findStudent(currentUserProvider.getOwnStudentId());
        Term term = findTerm(termId);
        return buildReportCardPdf(student, term);
    }

    //   ========================= Private Helper Methods ========================

    private record SubjectReportSection(Subject subject, List<Grade> grades, Double averageScore) {
    }

    private byte[] buildReportCardPdf(Student student, Term term) {
        List<Enrollment> enrollments = enrollmentRepository.findByStudent_IdAndTerm_Id(student.getId(), term.getId());

        Map<Long, Subject> subjectsById = new LinkedHashMap<>();
        Map<Long, List<Long>> enrollmentIdsBySubjectId = new LinkedHashMap<>();
        for (Enrollment enrollment : enrollments) {
            Subject subject = enrollment.getSubject();
            subjectsById.putIfAbsent(subject.getId(), subject);
            enrollmentIdsBySubjectId.computeIfAbsent(subject.getId(), id -> new ArrayList<>()).add(enrollment.getId());
        }

        List<Long> allEnrollmentIds = enrollments.stream().map(Enrollment::getId).toList();
        Map<Long, List<Grade>> gradesByEnrollmentId = allEnrollmentIds.isEmpty()
                ? Map.of()
                : gradeRepository.findByEnrollment_IdIn(allEnrollmentIds).stream()
                        .collect(Collectors.groupingBy(g -> g.getEnrollment().getId()));

        List<SubjectReportSection> sections = subjectsById.values().stream()
                .map(subject -> {
                    List<Grade> grades = enrollmentIdsBySubjectId.get(subject.getId()).stream()
                            .flatMap(id -> gradesByEnrollmentId.getOrDefault(id, List.of()).stream())
                            .toList();
                    Double average = grades.isEmpty() ? null : round2(grades.stream().mapToInt(Grade::getScore).average().orElse(0));
                    return new SubjectReportSection(subject, grades, average);
                })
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
                        gradesTable.addCell(section.subject().getName());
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
                    averagesTable.addCell(section.subject().getName());
                    averagesTable.addCell(section.averageScore() == null ? "-" : String.valueOf(section.averageScore()));
                }
                document.add(averagesTable);
                document.add(new Paragraph(" "));

                double overallAverage = round2(allGrades.stream().mapToInt(Grade::getScore).average().orElse(0));
                document.add(new Paragraph("Overall Average: " + overallAverage, boldFont));
            }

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

    private SubjectAverageScore buildSubjectAverage(
            Subject subject, List<Long> enrollmentIds, Map<Long, List<Grade>> gradesByEnrollmentId) {
        List<Grade> subjectGrades = enrollmentIds.stream()
                .flatMap(id -> gradesByEnrollmentId.getOrDefault(id, List.of()).stream())
                .toList();

        Double averageScore = subjectGrades.isEmpty()
                ? null
                : Math.round(subjectGrades.stream().mapToInt(Grade::getScore).average().orElse(0) * 100.0) / 100.0;

        return new SubjectAverageScore(subject.getId(), subject.getName(), averageScore, subjectGrades.size());
    }

    private ClassRoomAttendanceRate buildAttendanceRate(ClassRoom classRoom, LocalDate from, LocalDate to) {
        long total = attendanceRepository.countByEnrollment_Student_ClassRoom_IdAndAttendanceDateBetween(
                classRoom.getId(), from, to);

        Double rate = null;
        if (total > 0) {
            long present = attendanceRepository.countByEnrollment_Student_ClassRoom_IdAndAttendanceDateBetweenAndStatus(
                    classRoom.getId(), from, to, AttendanceStatus.PRESENT);
            rate = Math.round((present * 10000.0 / total)) / 100.0;
        }
        return new ClassRoomAttendanceRate(classRoom.getId(), classRoom.getName(), rate);
    }
}
