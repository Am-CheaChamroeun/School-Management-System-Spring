package school_management_system.com.school_management_system.timetable;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.LocalTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "timetables")
public class Timetable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;

    @Enumerated(EnumType.STRING)
    private DayOfWeek dayOfWeek;

    private LocalTime startTime;
    private LocalTime endTime;
    private String room;

    @ManyToOne
    @JoinColumn(name = "class_room_id")
    private ClassRoom classRoom;

    @ManyToOne
    @JoinColumn(name = "subject_id")
    private Subject subject;

    @ManyToOne
    @JoinColumn(name = "teacher_id")
    private Teacher teacher;

    // Set by migration V48 on slots that already overlapped; cleared once edited.
    private boolean conflictExempt;

    /** First and last date the slot is in force; null means no limit on that side. */
    private LocalDate validFrom;
    private LocalDate validTo;

    public boolean isInForceOn(LocalDate date) {
        return (validFrom == null || !date.isBefore(validFrom)) && !hasEndedBy(date);
    }

    /** True when the last day in force is before {@code date}. */
    public boolean hasEndedBy(LocalDate date) {
        return validTo != null && validTo.isBefore(date);
    }

    /** Do the two periods share at least one date? Null bounds are open. */
    public boolean sharesDatesWith(LocalDate from, LocalDate to) {
        return (validTo == null || from == null || !from.isAfter(validTo))
                && (validFrom == null || to == null || !to.isBefore(validFrom));
    }
}
