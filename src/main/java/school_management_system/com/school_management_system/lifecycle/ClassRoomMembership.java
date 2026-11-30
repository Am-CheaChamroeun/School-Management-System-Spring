package school_management_system.com.school_management_system.lifecycle;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.student.Student;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "class_room_memberships")
public class ClassRoomMembership {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_room_id")
    private ClassRoom classRoom;

    private LocalDate startDate;
    private LocalDate endDate;
    private String startReason;
    private String endReason;
    private boolean backfilled;
    private Long recordedBy;
    private LocalDateTime recordedAt;
}
