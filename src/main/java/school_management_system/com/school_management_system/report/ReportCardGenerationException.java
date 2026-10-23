package school_management_system.com.school_management_system.report;

public class ReportCardGenerationException extends RuntimeException {

    public ReportCardGenerationException(Throwable cause) {
        super("Failed to generate report card PDF", cause);
    }
}
