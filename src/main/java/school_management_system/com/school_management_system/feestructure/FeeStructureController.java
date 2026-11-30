package school_management_system.com.school_management_system.feestructure;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/fee-structures")
public class FeeStructureController {

    private final FeeStructureService feeStructureService;

    public FeeStructureController(FeeStructureService feeStructureService) {
        this.feeStructureService = feeStructureService;
    }

    @Operation(summary = "Create fee structure")
    @PostMapping
    public FeeStructureResponse create(@Valid @RequestBody FeeStructureRequest request) {
        return feeStructureService.create(request);
    }

    @Operation(summary = "View one fee structure")
    @GetMapping("/{id}")
    public FeeStructureResponse getById(@PathVariable Long id) {
        return feeStructureService.getById(id);
    }

    @Operation(summary = "List fee structures")
    @GetMapping
    public PageResponse<FeeStructureResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return feeStructureService.getAll(page, size);
    }

    @Operation(summary = "Replace fee structure")
    @PutMapping("/{id}")
    public FeeStructureResponse update(@PathVariable Long id, @Valid @RequestBody FeeStructureRequest request) {
        return feeStructureService.update(id, request);
    }

    @Operation(summary = "Delete fee structure (hard delete)")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        feeStructureService.delete(id);
    }
}
