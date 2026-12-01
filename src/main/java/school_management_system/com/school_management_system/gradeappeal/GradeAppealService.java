package school_management_system.com.school_management_system.gradeappeal;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface GradeAppealService {

    /** A student asks for one of their published grades to be looked at again. */
    @PreAuthorize("hasRole('STUDENT')")
    GradeAppealResponse create(GradeAppealRequest request);

    /** Own for students, children's for parents, decidable ones for teachers, all for administrators. */
    PageResponse<GradeAppealResponse> getAll(GradeAppealStatus status, int page, int size);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    GradeAppealResponse accept(Long id, GradeAppealDecisionRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    GradeAppealResponse reject(Long id, GradeAppealDecisionRequest request);

    @PreAuthorize("hasRole('STUDENT')")
    GradeAppealResponse withdraw(Long id);
}
