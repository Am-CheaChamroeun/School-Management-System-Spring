package school_management_system.com.school_management_system.feestructure;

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

    @PostMapping
    public FeeStructureResponse create(@Valid @RequestBody FeeStructureRequest request) {
        return feeStructureService.create(request);
    }

    @GetMapping("/{id}")
    public FeeStructureResponse getById(@PathVariable Long id) {
        return feeStructureService.getById(id);
    }

    @GetMapping
    public PageResponse<FeeStructureResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return feeStructureService.getAll(page, size);
    }

    @PutMapping("/{id}")
    public FeeStructureResponse update(@PathVariable Long id, @Valid @RequestBody FeeStructureRequest request) {
        return feeStructureService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        feeStructureService.delete(id);
    }
}
