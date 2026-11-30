package school_management_system.com.school_management_system.examsession;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/exam-sessions")
public class ExamSessionController {

    private final ExamSessionService examSessionService;

    public ExamSessionController(ExamSessionService examSessionService) {
        this.examSessionService = examSessionService;
    }

    @Operation(summary = "Exam timetable, optionally for one exam period")
    @GetMapping
    public List<ExamSessionResponse> getAll(@RequestParam(required = false) Long examPeriodId) {
        return examSessionService.getAll(examPeriodId);
    }

    @Operation(summary = "Book a class's exam into a room at a time")
    @PostMapping
    public ExamSessionResponse create(@Valid @RequestBody ExamSessionRequest request) {
        return examSessionService.create(request);
    }

    @Operation(summary = "Change an exam session")
    @PutMapping("/{id}")
    public ExamSessionResponse update(@PathVariable Long id, @Valid @RequestBody ExamSessionRequest request) {
        return examSessionService.update(id, request);
    }

    @Operation(summary = "Remove an exam session")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        examSessionService.delete(id);
    }
}
