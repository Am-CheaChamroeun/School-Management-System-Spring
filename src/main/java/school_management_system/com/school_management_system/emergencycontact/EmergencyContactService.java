package school_management_system.com.school_management_system.emergencycontact;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface EmergencyContactService {

    List<EmergencyContactResponse> getAll(Long studentId);

    @PreAuthorize("hasRole('ADMIN')")
    EmergencyContactResponse create(Long studentId, EmergencyContactRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    EmergencyContactResponse update(Long studentId, Long contactId, EmergencyContactRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long studentId, Long contactId);
}
