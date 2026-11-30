package school_management_system.com.school_management_system.bulk;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.export.Downloads;
import io.swagger.v3.oas.annotations.Operation;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("api/imports")
public class ImportController {

    private static final long MAX_BYTES = 1024 * 1024;

    private final ImportService importService;

    public ImportController(ImportService importService) {
        this.importService = importService;
    }

    @Operation(summary = "Check or import students from a CSV file",
            description = "dryRun=true (the default) only checks the file. With dryRun=false every row is "
                    + "imported, or none: a file with errors returns 422 and the list of errors.")
    @PostMapping(value = "/students", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportResult> students(@RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "true") boolean dryRun) {
        return respond(importService.importStudents(read(file), dryRun));
    }

    @Operation(summary = "Check or import teachers from a CSV file",
            description = "Works like the student import.")
    @PostMapping(value = "/teachers", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportResult> teachers(@RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "true") boolean dryRun) {
        return respond(importService.importTeachers(read(file), dryRun));
    }

    @Operation(summary = "Empty student CSV file with the expected column names")
    @GetMapping("/students/template")
    public ResponseEntity<byte[]> studentTemplate() {
        return Downloads.csv(importService.studentTemplate(), "students-template.csv");
    }

    @Operation(summary = "Empty teacher CSV file with the expected column names")
    @GetMapping("/teachers/template")
    public ResponseEntity<byte[]> teacherTemplate() {
        return Downloads.csv(importService.teacherTemplate(), "teachers-template.csv");
    }

    private ResponseEntity<ImportResult> respond(ImportResult result) {
        boolean rejected = !result.dryRun() && !result.errors().isEmpty();
        return ResponseEntity.status(rejected ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.OK).body(result);
    }

    private byte[] read(MultipartFile file) {
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "A CSV file can be at most 1 MB");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
