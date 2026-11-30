package school_management_system.com.school_management_system.common.exception;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ValidationErrorDetail {
    private String field;
    private String message;
}
