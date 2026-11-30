package school_management_system.com.school_management_system.attendancecorrection;

import jakarta.validation.constraints.Size;

public record CorrectionDecisionRequest(@Size(max = 500) String note) {
}
