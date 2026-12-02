package school_management_system.com.school_management_system.attendancecorrection;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface AttendanceCorrectionService {

    /** Students for themselves, parents for their children, teachers for lessons they record. */
    CorrectionResponse request(CorrectionRequest request);

    PageResponse<CorrectionResponse> getAll(CorrectionStatus status, int page, int size);

    CorrectionResponse getById(Long id);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    CorrectionResponse approve(Long id, CorrectionDecisionRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    CorrectionResponse reject(Long id, CorrectionDecisionRequest request);

    CorrectionResponse cancel(Long id);
}
