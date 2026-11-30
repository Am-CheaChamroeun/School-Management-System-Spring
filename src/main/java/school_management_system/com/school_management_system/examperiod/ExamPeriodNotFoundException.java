package school_management_system.com.school_management_system.examperiod;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class ExamPeriodNotFoundException extends ResourceNotFoundException {

    public ExamPeriodNotFoundException(Long id) {
        super("Exam period not found: " + id);
    }
}
