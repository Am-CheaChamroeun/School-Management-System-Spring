package school_management_system.com.school_management_system.bulk;

import school_management_system.com.school_management_system.student.StudentStatus;
import org.springframework.security.access.prepost.PreAuthorize;

/** Downloads records as CSV, using the same column names the import reads. */
public interface ExportService {

    @PreAuthorize("hasRole('ADMIN')")
    byte[] students(StudentStatus status, Long classRoomId);

    @PreAuthorize("hasRole('ADMIN')")
    byte[] teachers();
}
