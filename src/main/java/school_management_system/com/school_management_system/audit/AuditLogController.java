package school_management_system.com.school_management_system.audit;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/audit-log")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Operation(summary = "Who changed what, newest first",
            description = "route is the pattern, for example /api/invoices/{id}/cancel.")
    @GetMapping
    public PageResponse<AuditEntryResponse> search(
            @RequestParam(required = false) Long actorUserId,
            @RequestParam(required = false) String method,
            @RequestParam(required = false) String route,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return auditLogService.search(actorUserId, method, route, from, to, page, size);
    }
}
