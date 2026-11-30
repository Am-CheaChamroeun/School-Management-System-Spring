package school_management_system.com.school_management_system.assignment;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Data;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.SubjectSummary;

@Data
public class AssignmentResponse {
    private Long id;
    private SubjectSummary subject;
    private TeacherSummary teacher;
    private String title;
    private String description;
    private LocalDate dueDate;
    private AssignmentStatus status;
    private LocalDateTime publishedAt;
    private BigDecimal maxScore;
}
