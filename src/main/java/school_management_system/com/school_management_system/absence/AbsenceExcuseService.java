package school_management_system.com.school_management_system.absence;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface AbsenceExcuseService {

    @PreAuthorize("hasRole('PARENT')")
    AbsenceExcuseResponse create(AbsenceExcuseRequest request);

    @PreAuthorize("hasRole('PARENT')")
    PageResponse<AbsenceExcuseResponse> getMine(int page, int size);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    PageResponse<AbsenceExcuseResponse> getAll(AbsenceExcuseStatus status, int page, int size);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    AbsenceExcuseResponse approve(Long id, AbsenceExcuseDecisionRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    AbsenceExcuseResponse reject(Long id, AbsenceExcuseDecisionRequest request);
}
