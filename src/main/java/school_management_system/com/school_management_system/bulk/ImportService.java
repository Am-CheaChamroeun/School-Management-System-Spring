package school_management_system.com.school_management_system.bulk;

import org.springframework.security.access.prepost.PreAuthorize;

/** Creates many records from one CSV file. Either every row is imported or none is. */
public interface ImportService {

    @PreAuthorize("hasRole('ADMIN')")
    ImportResult importStudents(byte[] content, boolean dryRun);

    @PreAuthorize("hasRole('ADMIN')")
    ImportResult importTeachers(byte[] content, boolean dryRun);

    @PreAuthorize("hasRole('ADMIN')")
    byte[] studentTemplate();

    @PreAuthorize("hasRole('ADMIN')")
    byte[] teacherTemplate();
}
