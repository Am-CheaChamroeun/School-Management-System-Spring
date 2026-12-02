package school_management_system.com.school_management_system.examperiod;

import io.swagger.v3.oas.annotations.Operation;
import java.util.List;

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

@RestController
@RequestMapping("api/exam-periods")
public class ExamPeriodController {

    private final ExamPeriodService examPeriodService;

    public ExamPeriodController(ExamPeriodService examPeriodService) {
        this.examPeriodService = examPeriodService;
    }

    @Operation(summary = "Create; dates must fall inside term")
    @PostMapping
    public ExamPeriodResponse create(@Valid @RequestBody ExamPeriodRequest request) {
        return examPeriodService.create(request);
    }

    @Operation(summary = "View one exam period")
    @GetMapping("/{id}")
    public ExamPeriodResponse getById(@PathVariable Long id) {
        return examPeriodService.getById(id);
    }

    @Operation(summary = "List exam periods, optionally by term (unpaged)")
    @GetMapping
    public List<ExamPeriodResponse> getAll(@RequestParam(required = false) Long termId) {
        return examPeriodService.getAll(termId);
    }

    @Operation(summary = "Replace exam period")
    @PutMapping("/{id}")
    public ExamPeriodResponse update(@PathVariable Long id, @Valid @RequestBody ExamPeriodRequest request) {
        return examPeriodService.update(id, request);
    }

    @Operation(summary = "Delete exam period (hard delete)")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        examPeriodService.delete(id);
    }
}
