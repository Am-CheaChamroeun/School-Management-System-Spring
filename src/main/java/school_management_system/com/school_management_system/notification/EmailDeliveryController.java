package school_management_system.com.school_management_system.notification;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/email-deliveries")
public class EmailDeliveryController {

    private final EmailDeliveryService deliveryService;

    public EmailDeliveryController(EmailDeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @Operation(summary = "Queued, sent and failed email")
    @GetMapping
    public PageResponse<EmailDeliveryResponse> search(
            @RequestParam(required = false) OutboxStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return deliveryService.search(status, page, size);
    }

    @Operation(summary = "Try a failed email again")
    @PostMapping("/{id}/retry")
    public EmailDeliveryResponse retry(@PathVariable Long id) {
        return deliveryService.retry(id);
    }
}
