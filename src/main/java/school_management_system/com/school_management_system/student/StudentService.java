package school_management_system.com.school_management_system.student;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface StudentService {

    @PreAuthorize("hasRole('ADMIN')")
    StudentResponse create(StudentRequest request);

    StudentResponse getById(Long id);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    PageResponse<StudentResponse> getAll(StudentStatus status, int page, int size);

    @PreAuthorize("hasRole('STUDENT')")
    StudentMeResponse getMe();

    @PreAuthorize("hasRole('STUDENT')")
    StudentResponse updateOwnPhoneNumber(UpdateOwnPhoneNumberRequest request);

    @PreAuthorize("hasRole('PARENT')")
    StudentMeResponse getSummaryForGuardian(Long studentId);

    @PreAuthorize("hasRole('ADMIN')")
    StudentResponse update(Long id, StudentRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
