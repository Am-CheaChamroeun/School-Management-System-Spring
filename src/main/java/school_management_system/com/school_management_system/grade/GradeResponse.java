package school_management_system.com.school_management_system.grade;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.teacher.SubjectSummary;

@Data
public class GradeResponse {
    private Long id;
    private Long enrollmentId;
    private StudentSummary student;
    private SubjectSummary subject;
    private ExamType examType;
    private Integer score;
    private String letterGrade;
    private LocalDate examDate;
    private BigDecimal gradePoint;
    private GradeStatus status;
}
