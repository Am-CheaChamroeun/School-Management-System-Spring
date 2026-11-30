package school_management_system.com.school_management_system.schedule;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.timetable.Timetable;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "timetable_exceptions")
public class LessonChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "timetable_id")
    private Timetable timetable;

    private LocalDate lessonDate;

    @Enumerated(EnumType.STRING)
    private LessonChangeType type;

    private String title;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_room_id")
    private ClassRoom classRoom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id")
    private Subject subject;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "original_teacher_id")
    private Teacher originalTeacher;

    private LocalTime originalStartTime;
    private LocalTime originalEndTime;

    // When, where and by whom the lesson is actually held.
    private LocalDate newDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id")
    private Teacher teacher;

    private String reason;
    private Long createdBy;
    private LocalDateTime createdAt;
}
