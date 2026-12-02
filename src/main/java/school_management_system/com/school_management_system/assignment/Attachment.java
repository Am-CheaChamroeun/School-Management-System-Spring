package school_management_system.com.school_management_system.assignment;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "attachments")
public class Attachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    private Long assignmentId;
    private Long submissionId;
    /** For submission files: the attempt they were handed in with. */
    private Integer attempt;
    private String originalName;
    private String contentType;
    private long sizeBytes;
    private String storageKey;
    private Long uploadedBy;
    private LocalDateTime uploadedAt;
}
