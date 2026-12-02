package school_management_system.com.school_management_system.audit;

import java.time.LocalDate;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface AuditLogService {

    @PreAuthorize("hasRole('ADMIN')")
    PageResponse<AuditEntryResponse> search(Long actorUserId, String method, String route,
            LocalDate from, LocalDate to, int page, int size);
}
