package school_management_system.com.school_management_system.feestructure;

import java.math.BigDecimal;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.TermSummary;

@Data
public class FeeStructureResponse {
    private Long id;
    private Integer gradeLevel;
    private TermSummary term;
    private String description;
    private BigDecimal amount;
}
