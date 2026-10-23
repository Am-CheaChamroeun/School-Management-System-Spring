package school_management_system.com.school_management_system.enrollment;

import java.time.LocalDate;

import lombok.Data;
import school_management_system.com.school_management_system.teacher.SubjectSummary;

@Data
public class EnrollmentResponse {
    private Long id;
    private StudentSummary student;
    private SubjectSummary subject;
    private TermSummary term;
    private LocalDate enrolledDate;
    private EnrollmentStatus status;
}
