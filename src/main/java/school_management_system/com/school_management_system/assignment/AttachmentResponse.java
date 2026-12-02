package school_management_system.com.school_management_system.assignment;

import java.time.LocalDateTime;

public record AttachmentResponse(
        Long id, String fileName, String contentType, long sizeBytes, Integer attempt, LocalDateTime uploadedAt) {

    static AttachmentResponse from(Attachment attachment) {
        return new AttachmentResponse(attachment.getId(), attachment.getOriginalName(),
                attachment.getContentType(), attachment.getSizeBytes(), attachment.getAttempt(),
                attachment.getUploadedAt());
    }
}
