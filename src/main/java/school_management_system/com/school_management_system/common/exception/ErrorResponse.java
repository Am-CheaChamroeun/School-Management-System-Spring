package school_management_system.com.school_management_system.common.exception;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {
    private int status;
    private String error;
    private String message;
    private List<ValidationErrorDetail> errors;

    public ErrorResponse(int status, String error, String message) {
        this(status, error, message, null);
    }
}
