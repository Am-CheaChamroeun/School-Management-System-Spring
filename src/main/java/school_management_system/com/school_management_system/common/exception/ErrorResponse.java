package school_management_system.com.school_management_system.common.exception;

import java.util.List;

import org.slf4j.MDC;

import com.fasterxml.jackson.annotation.JsonInclude;

import school_management_system.com.school_management_system.common.logging.RequestIdFilter;
import lombok.Data;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {
    private int status;
    private String error;
    private String message;
    private List<ValidationErrorDetail> errors;
    /** Matches the X-Request-Id response header and the server log line. */
    private String requestId;

    public ErrorResponse(int status, String error, String message) {
        this(status, error, message, null);
    }

    public ErrorResponse(int status, String error, String message, List<ValidationErrorDetail> errors) {
        this.status = status;
        this.error = error;
        this.message = message;
        this.errors = errors;
        this.requestId = MDC.get(RequestIdFilter.MDC_KEY);
    }
}
