package school_management_system.com.school_management_system.grading;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api")
public class GradingController {

    private final GradingService gradingService;

    public GradingController(GradingService gradingService) {
        this.gradingService = gradingService;
    }

    @Operation(summary = "The default grading scale and any per-year scales")
    @GetMapping("/grading-scales")
    public List<GradingScaleResponse> getScales() {
        return gradingService.getScales();
    }

    @Operation(summary = "Replace the default scale; published grades keep their letters")
    @PutMapping("/grading-scales/default")
    public GradingScaleResponse saveDefaultScale(@Valid @RequestBody GradingScaleRequest request) {
        return gradingService.saveScale(null, request);
    }

    @Operation(summary = "Give an academic year its own scale")
    @PutMapping("/grading-scales/academic-years/{academicYearId}")
    public GradingScaleResponse saveYearScale(
            @PathVariable Long academicYearId, @Valid @RequestBody GradingScaleRequest request) {
        return gradingService.saveScale(academicYearId, request);
    }

    @Operation(summary = "Return an academic year to the default scale")
    @DeleteMapping("/grading-scales/academic-years/{academicYearId}")
    public void deleteYearScale(@PathVariable Long academicYearId) {
        gradingService.deleteYearScale(academicYearId);
    }

    @Operation(summary = "How exam types are weighted in a term")
    @GetMapping("/terms/{termId}/assessment-weights")
    public List<AssessmentWeightsResponse> getWeights(@PathVariable Long termId) {
        return gradingService.getWeights(termId);
    }

    @Operation(summary = "Set the weights of a term, or of one subject in it; they must total 100")
    @PutMapping("/terms/{termId}/assessment-weights")
    public AssessmentWeightsResponse saveWeights(
            @PathVariable Long termId, @Valid @RequestBody AssessmentWeightsRequest request) {
        return gradingService.saveWeights(termId, request);
    }

    @Operation(summary = "Remove weights, so a plain average is used")
    @DeleteMapping("/terms/{termId}/assessment-weights")
    public void deleteWeights(@PathVariable Long termId, @RequestParam(required = false) Long subjectId) {
        gradingService.deleteWeights(termId, subjectId);
    }
}
