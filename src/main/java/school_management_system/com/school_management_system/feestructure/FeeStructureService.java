package school_management_system.com.school_management_system.feestructure;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface FeeStructureService {

    @PreAuthorize("hasRole('ADMIN')")
    FeeStructureResponse create(FeeStructureRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    FeeStructureResponse getById(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    PageResponse<FeeStructureResponse> getAll(int page, int size);

    @PreAuthorize("hasRole('ADMIN')")
    FeeStructureResponse update(Long id, FeeStructureRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
