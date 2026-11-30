package school_management_system.com.school_management_system.schedule;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.holiday.HolidayRepository;
import school_management_system.com.school_management_system.timetable.Timetable;
import school_management_system.com.school_management_system.timetable.TimetableRepository;

/** The weekly timetable turned into dated lessons, with holidays and one-off changes applied. */
@Component
class LessonCalendar {

    private final TimetableRepository timetableRepository;
    private final LessonChangeRepository changeRepository;
    private final HolidayRepository holidayRepository;

    LessonCalendar(
            TimetableRepository timetableRepository,
            LessonChangeRepository changeRepository,
            HolidayRepository holidayRepository) {
        this.timetableRepository = timetableRepository;
        this.changeRepository = changeRepository;
        this.holidayRepository = holidayRepository;
    }

    boolean isHoliday(LocalDate date) {
        return holidayRepository.existsByStartDateLessThanEqualAndEndDateGreaterThanEqual(date, date);
    }

    /** Both dates included. A cancelled lesson is listed, marked as such. */
    List<Lesson> between(LocalDate from, LocalDate to) {
        List<Timetable> slots = timetableRepository.findAll();
        List<LessonChange> changes = changeRepository.findTouching(from, to);
        // These weekly slots do not follow the timetable on that date.
        Set<String> replaced = changes.stream()
                .filter(change -> change.getTimetable() != null)
                .map(change -> change.getTimetable().getId() + "@" + change.getLessonDate())
                .collect(Collectors.toSet());

        List<Lesson> lessons = new ArrayList<>();
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            if (isHoliday(date)) {
                continue;
            }
            for (Timetable slot : slots) {
                if (slot.getDayOfWeek() == date.getDayOfWeek()
                        && !replaced.contains(slot.getId() + "@" + date)) {
                    lessons.add(Lesson.regular(slot, date));
                }
            }
        }
        changes.stream()
                .filter(change -> !change.getNewDate().isBefore(from) && !change.getNewDate().isAfter(to))
                .forEach(change -> lessons.add(Lesson.changed(change)));
        lessons.sort(Comparator.comparing(Lesson::date)
                .thenComparing(Lesson::startTime)
                .thenComparing(lesson -> lesson.classRoom() != null ? lesson.classRoom().getId() : 0L));
        return lessons;
    }
}
