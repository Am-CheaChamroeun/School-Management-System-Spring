package school_management_system.com.school_management_system.grade;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.grading.GradingScales;
import school_management_system.com.school_management_system.grading.Mark;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.teacher.SubjectSummary;

/** Reads a grade against the grading scale. */
@Component
public class GradeMarker {

    private final GradingScales gradingScales;

    public GradeMarker(GradingScales gradingScales) {
        this.gradingScales = gradingScales;
    }

    /** The letter fixed at publication, or today's reading of an unpublished score. */
    public Mark markOf(Grade grade) {
        if (grade.getStatus().isVisible() && grade.getLetterGrade() != null) {
            return new Mark(grade.getLetterGrade(), grade.getGradePoint());
        }
        return read(grade);
    }

    /** Stores the current reading on the grade. */
    public void fix(Grade grade) {
        Mark mark = read(grade);
        grade.setLetterGrade(mark.letter());
        grade.setGradePoint(mark.gradePoint());
    }

    public GradeResponse toResponse(Grade grade) {
        GradeResponse response = new GradeResponse();
        response.setId(grade.getId());

        Enrollment enrollment = grade.getEnrollment();
        response.setEnrollmentId(enrollment.getId());

        Student student = enrollment.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        Subject subject = enrollment.getSubject();
        response.setSubject(new SubjectSummary(subject.getId(), subject.getName()));

        Mark mark = markOf(grade);
        response.setExamType(grade.getExamType());
        response.setScore(grade.getScore());
        response.setLetterGrade(mark.letter());
        response.setGradePoint(mark.gradePoint());
        response.setStatus(grade.getStatus());
        response.setExamDate(grade.getExamDate());
        return response;
    }

    private Mark read(Grade grade) {
        return gradingScales.mark(BigDecimal.valueOf(grade.getScore()), grade.getEnrollment().getTerm());
    }
}
