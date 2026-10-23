package school_management_system.com.school_management_system.report;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class SubjectAverageScore {
    private Long subjectId;
    private String subjectName;
    private Double averageScore;
    private long gradeCount;
}
