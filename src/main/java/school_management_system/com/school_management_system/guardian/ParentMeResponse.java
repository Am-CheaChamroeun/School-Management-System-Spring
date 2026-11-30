package school_management_system.com.school_management_system.guardian;

import java.util.List;

import lombok.Data;
import school_management_system.com.school_management_system.student.StudentMeResponse;

@Data
public class ParentMeResponse {
    private List<StudentMeResponse> children;
}
