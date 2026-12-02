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
import school_management_system.com.school_management_system.teacher.Teacher;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "homeroom_assignments")
public class HomeroomAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_room_id")
    private ClassRoom classRoom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id")
    private Teacher teacher;

    private LocalDate startDate;
    private LocalDate endDate;
    private boolean backfilled;
    private Long recordedBy;
    private LocalDateTime recordedAt;
}
