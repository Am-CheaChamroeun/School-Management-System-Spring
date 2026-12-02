package school_management_system.com.school_management_system.student;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.report.ReportService;

@RestController
@RequestMapping("api/students")
public class StudentController {

    private final StudentService studentService;
    private final ReportService reportService;

    public StudentController(StudentService studentService, ReportService reportService) {
        this.studentService = studentService;
        this.reportService = reportService;
    }

    @Operation(summary = "Create student")
    @PostMapping
    public StudentResponse create(@Valid @RequestBody StudentRequest request) {
        return studentService.create(request);
    }

    @Operation(summary = "Student dashboard")
    @GetMapping("/me")
    public StudentMeResponse getMe() {
        return studentService.getMe();
    }

    @Operation(summary = "Own report card for a term")
    @GetMapping("/me/report-card")
    public ResponseEntity<byte[]> getMyReportCard(@RequestParam Long termId) {
        return pdfResponse(reportService.generateMyReportCard(termId), "report-card.pdf");
    }

    @Operation(summary = "Update own phone number")
    @PatchMapping("/me")
    public StudentResponse updateOwnPhoneNumber(@Valid @RequestBody UpdateOwnPhoneNumberRequest request) {
        return studentService.updateOwnPhoneNumber(request);
    }

    @Operation(summary = "View student; self, linked children, or the teacher's own students")
    @GetMapping("/{id}")
    public StudentResponse getById(@PathVariable Long id) {
        return studentService.getById(id);
    }

    @Operation(summary = "Report card; linked parents, and teachers only as homeroom teacher")
    @GetMapping("/{id}/report-card")
    public ResponseEntity<byte[]> getReportCard(@PathVariable Long id, @RequestParam Long termId) {
        return pdfResponse(reportService.generateReportCard(id, termId), "report-card-" + id + ".pdf");
    }

    @Operation(summary = "Student directory (status defaults to ACTIVE); teachers see their own students")
    @GetMapping
    public PageResponse<StudentResponse> getAll(
            @RequestParam(defaultValue = "ACTIVE") StudentStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return studentService.getAll(status, page, size);
    }

    @Operation(summary = "Replace student")
    @PutMapping("/{id}")
    public StudentResponse update(@PathVariable Long id, @Valid @RequestBody StudentRequest request) {
        return studentService.update(id, request);
    }

    @Operation(summary = "Delete student (hard delete)")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        studentService.delete(id);
    }

    private ResponseEntity<byte[]> pdfResponse(byte[] pdf, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(pdf);
    }
}
