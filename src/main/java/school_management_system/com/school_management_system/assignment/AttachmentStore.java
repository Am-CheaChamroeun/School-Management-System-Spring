package school_management_system.com.school_management_system.assignment;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.function.IntConsumer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;

/** Keeps attachment rows and their files in step with the surrounding transaction. */
@Component
public class AttachmentStore {

    private final AttachmentRepository repository;
    private final FileStorage storage;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;
    private final long maxSizeBytes;

    public AttachmentStore(
            AttachmentRepository repository,
            FileStorage storage,
            CurrentUserProvider currentUserProvider,
            Clock clock,
            @Value("${app.files.max-size}") DataSize maxSize) {
        this.repository = repository;
        this.storage = storage;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
        this.maxSizeBytes = maxSize.toBytes();
    }

    /** Checks the upload, writes the file and saves its row. The caller sets nothing else. */
    Attachment add(MultipartFile file, Long assignmentId, Long submissionId, Integer attempt) {
        if (file.isEmpty()) {
            throw ApiException.badRequest("The file is empty");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "The uploaded file is too large");
        }
        String name = FileRules.cleanName(file.getOriginalFilename());
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("The upload could not be read", e);
        }
        Attachment attachment = new Attachment();
        attachment.setContentType(FileRules.contentType(name, content));
        attachment.setAssignmentId(assignmentId);
        attachment.setSubmissionId(submissionId);
        attachment.setAttempt(attempt);
        attachment.setOriginalName(name);
        attachment.setSizeBytes(content.length);
        attachment.setUploadedBy(currentUserProvider.getPrincipal().getId());
        attachment.setUploadedAt(LocalDateTime.now(clock));
        String key = storage.save(content);
        // A file whose row is never committed must not stay behind.
        afterTransaction(status -> {
            if (status != TransactionSynchronization.STATUS_COMMITTED) {
                storage.delete(key);
            }
        });
        attachment.setStorageKey(key);
        return repository.save(attachment);
    }

    AttachmentContent read(Attachment attachment) {
        return new AttachmentContent(attachment.getOriginalName(), attachment.getContentType(),
                storage.read(attachment.getStorageKey()));
    }

    /** The file is removed only once the row's deletion has been committed. */
    void remove(Attachment attachment) {
        repository.delete(attachment);
        String key = attachment.getStorageKey();
        afterTransaction(status -> {
            if (status == TransactionSynchronization.STATUS_COMMITTED) {
                storage.delete(key);
            }
        });
    }

    void removeForAssignment(Long assignmentId) {
        repository.findByAssignmentIdOrderByIdAsc(assignmentId).forEach(this::remove);
    }

    private static void afterTransaction(IntConsumer action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                action.accept(status);
            }
        });
    }
}
