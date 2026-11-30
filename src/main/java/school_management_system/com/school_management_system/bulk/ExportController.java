package school_management_system.com.school_management_system.bulk;

import school_management_system.com.school_management_system.common.export.Downloads;
import school_management_system.com.school_management_system.student.StudentStatus;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/exports")
public class ExportController {

    private final ExportService exportService;

    public ExportController(ExportService exportService) {
        this.exportService = exportService;
    }

    @Operation(summary = "Students as a CSV file")
    @GetMapping("/students")
    public ResponseEntity<byte[]> students(@RequestParam(required = false) StudentStatus status,
            @RequestParam(required = false) Long classRoomId) {
        return Downloads.csv(exportService.students(status, classRoomId), "students.csv");
    }

    @Operation(summary = "Teachers as a CSV file")
    @GetMapping("/teachers")
    public ResponseEntity<byte[]> teachers() {
        return Downloads.csv(exportService.teachers(), "teachers.csv");
    }
}
