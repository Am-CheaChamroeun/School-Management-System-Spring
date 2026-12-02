package school_management_system.com.school_management_system.assignment;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import school_management_system.com.school_management_system.common.export.Downloads;

@RestController
@RequestMapping("api/assignments/{assignmentId}")
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @Operation(summary = "Files attached to the assignment")
    @GetMapping("/attachments")
    public List<AttachmentResponse> getForAssignment(@PathVariable Long assignmentId) {
        return attachmentService.getForAssignment(assignmentId);
    }

    @Operation(summary = "Attach a file to the assignment")
    @PostMapping(value = "/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AttachmentResponse addToAssignment(
            @PathVariable Long assignmentId, @RequestPart("file") MultipartFile file) {
        return attachmentService.addToAssignment(assignmentId, file);
    }

    @Operation(summary = "Download an assignment file")
    @GetMapping("/attachments/{attachmentId}")
    public ResponseEntity<byte[]> downloadFromAssignment(
            @PathVariable Long assignmentId, @PathVariable Long attachmentId) {
        return download(attachmentService.downloadFromAssignment(assignmentId, attachmentId));
    }

    @Operation(summary = "Remove an assignment file")
    @DeleteMapping("/attachments/{attachmentId}")
    public void removeFromAssignment(@PathVariable Long assignmentId, @PathVariable Long attachmentId) {
        attachmentService.removeFromAssignment(assignmentId, attachmentId);
    }

    @Operation(summary = "Attach a file to your submission")
    @PostMapping(value = "/submissions/{submissionId}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AttachmentResponse addToSubmission(@PathVariable Long assignmentId, @PathVariable Long submissionId,
            @RequestPart("file") MultipartFile file) {
        return attachmentService.addToSubmission(assignmentId, submissionId, file);
    }

    @Operation(summary = "Download a submission file")
    @GetMapping("/submissions/{submissionId}/attachments/{attachmentId}")
    public ResponseEntity<byte[]> downloadFromSubmission(@PathVariable Long assignmentId,
            @PathVariable Long submissionId, @PathVariable Long attachmentId) {
        return download(attachmentService.downloadFromSubmission(assignmentId, submissionId, attachmentId));
    }

    @Operation(summary = "Remove a file from your submission")
    @DeleteMapping("/submissions/{submissionId}/attachments/{attachmentId}")
    public void removeFromSubmission(@PathVariable Long assignmentId, @PathVariable Long submissionId,
            @PathVariable Long attachmentId) {
        attachmentService.removeFromSubmission(assignmentId, submissionId, attachmentId);
    }

    private static ResponseEntity<byte[]> download(AttachmentContent content) {
        return Downloads.file(content.bytes(), MediaType.parseMediaType(content.contentType()), content.fileName());
    }
}
