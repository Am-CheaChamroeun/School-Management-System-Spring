package school_management_system.com.school_management_system.invoice;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @Operation(summary = "Create invoice")
    @PostMapping
    public InvoiceResponse create(@Valid @RequestBody InvoiceRequest request) {
        return invoiceService.create(request);
    }

    @Operation(summary = "View with balance; owner, linked parent or admin")
    @GetMapping("/{id}")
    public InvoiceResponse getById(@PathVariable Long id) {
        return invoiceService.getById(id);
    }

    @Operation(summary = "List; students and parents see their own; teachers have no access")
    @GetMapping
    public PageResponse<InvoiceResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return invoiceService.getAll(page, size);
    }

    @Operation(summary = "Update; student and amount are frozen once money is recorded")
    @PutMapping("/{id}")
    public InvoiceResponse update(@PathVariable Long id, @Valid @RequestBody InvoiceRequest request) {
        return invoiceService.update(id, request);
    }

    @Operation(summary = "Cancel an invoice", description = "Allowed only when nothing is paid on it. The record is kept.")
    @PatchMapping("/{id}/cancel")
    public InvoiceResponse cancel(@PathVariable Long id, @Valid @RequestBody CancelInvoiceRequest request) {
        return invoiceService.cancel(id, request);
    }

    @Operation(summary = "Add a charge, discount, scholarship or credit")
    @PostMapping("/{id}/adjustments")
    public AdjustmentResponse addAdjustment(
            @PathVariable Long id,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody AdjustmentRequest request) {
        request.setIdempotencyKey(IdempotencyKeys.resolve(idempotencyKey, request.getIdempotencyKey()));
        return invoiceService.addAdjustment(id, request);
    }

    @Operation(summary = "Adjustment history; owner, linked parent or admin")
    @GetMapping("/{id}/adjustments")
    public List<AdjustmentResponse> getAdjustments(@PathVariable Long id) {
        return invoiceService.getAdjustments(id);
    }

    @Operation(summary = "Delete only if there is no payment or adjustment history")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        invoiceService.delete(id);
    }
}
