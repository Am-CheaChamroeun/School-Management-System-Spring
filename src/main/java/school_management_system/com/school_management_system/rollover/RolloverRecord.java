package school_management_system.com.school_management_system.rollover;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** What happened to one student in one rollover cycle. At most one per student per cycle. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "rollover_records")
public class RolloverRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long studentId;
    private String cycle;
    private Long fromClassRoomId;
    private Long toClassRoomId;

    @Enumerated(EnumType.STRING)
    private RolloverOutcome outcome;

    private Long executedBy;
    private LocalDateTime executedAt;
}
