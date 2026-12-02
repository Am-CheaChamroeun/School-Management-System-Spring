package school_management_system.com.school_management_system.common.export;

import java.nio.charset.StandardCharsets;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Responses that save as a file. */
public final class Downloads {

    private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private Downloads() {
    }

    public static ResponseEntity<byte[]> csv(byte[] content, String fileName) {
        return file(content, CSV, fileName);
    }

    public static ResponseEntity<byte[]> pdf(byte[] content, String fileName) {
        return file(content, MediaType.APPLICATION_PDF, fileName);
    }

    public static ResponseEntity<byte[]> file(byte[] content, MediaType type, String fileName) {
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(fileName, StandardCharsets.UTF_8).build().toString())
                .body(content);
    }
}
