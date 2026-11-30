package school_management_system.com.school_management_system.examperiod;

import java.time.LocalDate;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.TermSummary;
import school_management_system.com.school_management_system.grade.ExamType;

@Data
public class ExamPeriodResponse {
    private Long id;
    private TermSummary term;
    private ExamType examType;
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
}
