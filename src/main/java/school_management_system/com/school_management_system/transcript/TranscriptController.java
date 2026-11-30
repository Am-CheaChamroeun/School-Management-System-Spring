package school_management_system.com.school_management_system.transcript;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/students")
public class TranscriptController {

    private final TranscriptService transcriptService;

    public TranscriptController(TranscriptService transcriptService) {
        this.transcriptService = transcriptService;
    }

    @Operation(summary = "My results across every term, with GPA")
    @GetMapping("/me/transcript")
    public TranscriptResponse getMyTranscript() {
        return transcriptService.getMyTranscript();
    }

    @Operation(summary = "My transcript as a PDF")
    @GetMapping(value = "/me/transcript/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> getMyTranscriptPdf() {
        return pdf(transcriptService.getMyTranscriptPdf(), "transcript.pdf");
    }

    @Operation(summary = "A student's results across every term, with GPA")
    @GetMapping("/{id}/transcript")
    public TranscriptResponse getTranscript(@PathVariable Long id) {
        return transcriptService.getTranscript(id);
    }

    @Operation(summary = "A student's transcript as a PDF")
    @GetMapping(value = "/{id}/transcript/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> getTranscriptPdf(@PathVariable Long id) {
        return pdf(transcriptService.getTranscriptPdf(id), "transcript-" + id + ".pdf");
    }

    private ResponseEntity<byte[]> pdf(byte[] content, String fileName) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .body(content);
    }
}
