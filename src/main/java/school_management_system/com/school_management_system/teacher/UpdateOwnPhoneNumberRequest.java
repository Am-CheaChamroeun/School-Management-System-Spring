package school_management_system.com.school_management_system.teacher;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateOwnPhoneNumberRequest {
    @Size(max = 50, message = "phoneNumber must be at most 50 characters")
    private String phoneNumber;
}
