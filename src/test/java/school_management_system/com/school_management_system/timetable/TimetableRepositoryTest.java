package school_management_system.com.school_management_system.timetable;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherRepository;

/**
 * Runs the Timetable derived-query methods against a real Postgres container
 * instead of a mock - the unit tests in TimetableServiceImplTest mock
 * TimetableRepository entirely, so they never prove these queries actually
 * run or return the right rows. Flyway migrations execute against this
 * container exactly as they would against the real dev database.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class TimetableRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private TimetableRepository timetableRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private ClassRoomRepository classRoomRepository;

    private Teacher saveTeacher(String email) {
        Teacher teacher = new Teacher();
        teacher.setFirstName("Sarah");
        teacher.setLastName("Johnson");
        teacher.setEmail(email);
        return teacherRepository.save(teacher);
    }

    private ClassRoom saveClassRoom(String name) {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setName(name);
        classRoom.setGradeLevel(2);
        classRoom.setCapacity(25);
        return classRoomRepository.save(classRoom);
    }

    private Timetable saveTimetable(Teacher teacher, ClassRoom classRoom, DayOfWeek day, LocalTime start, LocalTime end) {
        Timetable timetable = new Timetable();
        timetable.setTitle("Mathematics");
        timetable.setDayOfWeek(day);
        timetable.setStartTime(start);
        timetable.setEndTime(end);
        timetable.setTeacher(teacher);
        timetable.setClassRoom(classRoom);
        return timetableRepository.save(timetable);
    }

    @Test
    void shouldFindOnlyEntriesForGivenTeacherAndDay() {
        Teacher sarah = saveTeacher("sarah@school.edu");
        Teacher michael = saveTeacher("michael@school.edu");

        Timetable sarahMonday = saveTimetable(sarah, null, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        saveTimetable(sarah, null, DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        saveTimetable(michael, null, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        List<Timetable> result = timetableRepository.findByTeacherIdAndDayOfWeek(sarah.getId(), DayOfWeek.MONDAY);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(sarahMonday.getId());
    }

    @Test
    void shouldFindOnlyEntriesForGivenClassRoomAndDay() {
        ClassRoom gradeTwoA = saveClassRoom("Grade 2 - A");
        ClassRoom gradeThreeA = saveClassRoom("Grade 3 - A");

        Timetable gradeTwoMonday = saveTimetable(null, gradeTwoA, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        saveTimetable(null, gradeTwoA, DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        saveTimetable(null, gradeThreeA, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        List<Timetable> result = timetableRepository.findByClassRoomIdAndDayOfWeek(gradeTwoA.getId(), DayOfWeek.MONDAY);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(gradeTwoMonday.getId());
    }

    @Test
    void shouldFindAllEntriesForTeacherAcrossTheWholeWeek() {
        Teacher sarah = saveTeacher("sarah2@school.edu");
        Teacher michael = saveTeacher("michael2@school.edu");

        saveTimetable(sarah, null, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        saveTimetable(sarah, null, DayOfWeek.WEDNESDAY, LocalTime.of(10, 0), LocalTime.of(11, 0));
        saveTimetable(michael, null, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        List<Timetable> result = timetableRepository.findByTeacherId(sarah.getId());

        assertThat(result).hasSize(2);
    }

    @Test
    void shouldFindAllEntriesForClassRoomAcrossTheWholeWeek() {
        ClassRoom gradeTwoA = saveClassRoom("Grade 2 - A");
        ClassRoom gradeThreeA = saveClassRoom("Grade 3 - A");

        saveTimetable(null, gradeTwoA, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        saveTimetable(null, gradeTwoA, DayOfWeek.WEDNESDAY, LocalTime.of(10, 0), LocalTime.of(11, 0));
        saveTimetable(null, gradeThreeA, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        List<Timetable> result = timetableRepository.findByClassRoomId(gradeTwoA.getId());

        assertThat(result).hasSize(2);
    }

    @Test
    void shouldReturnEmptyWhenNoEntriesMatch() {
        Teacher sarah = saveTeacher("sarah3@school.edu");

        List<Timetable> result = timetableRepository.findByTeacherIdAndDayOfWeek(sarah.getId(), DayOfWeek.FRIDAY);

        assertThat(result).isEmpty();
    }
}
