package school_management_system.com.school_management_system.examperiod;

public class ExamPeriodOutsideTermRangeException extends RuntimeException {

    public ExamPeriodOutsideTermRangeException(String message) {
        super(message);
    }
}
