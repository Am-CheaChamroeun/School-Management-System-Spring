package school_management_system.com.school_management_system.timetable;

import java.time.Clock;
import java.util.ArrayList;
import org.mockito.Spy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.SubjectNotFoundException;
import school_management_system.com.school_management_system.subject.SubjectRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;

@ExtendWith(MockitoExtension.class)
class TimetableServiceImplTest {

    @Mock
    private TimetableRepository timetableRepository;

    @Mock
    private ClassRoomRepository classRoomRepository;

    @Mock
    private SubjectRepository subjectRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Spy
    private List<TimetableChangeRule> changeRules = new ArrayList<>();

    @Spy
    private Clock clock = Clock.systemDefaultZone();

    @InjectMocks
    private TimetableServiceImpl timetableService;

    private ClassRoom classRoom(Long id, String name) {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(id);
        classRoom.setName(name);
        return classRoom;
    }

    private Subject subject(Long id, String name) {
        Subject subject = new Subject();
        subject.setId(id);
        subject.setName(name);
        return subject;
    }

    private Teacher teacher(Long id, Subject... taughtSubjects) {
        Teacher teacher = new Teacher();
        teacher.setId(id);
        teacher.setFirstName("Sarah");
        teacher.setLastName("Johnson");
        teacher.setSubjects(new HashSet<>(List.of(taughtSubjects)));
        return teacher;
    }

    private TimetableRequest request(DayOfWeek day, LocalTime start, LocalTime end) {
        TimetableRequest request = new TimetableRequest();
        request.setTitle("Mathematics");
        request.setDayOfWeek(day);
        request.setStartTime(start);
        request.setEndTime(end);
        return request;
    }

    private Timetable existingTimetable(Long id, DayOfWeek day, LocalTime start, LocalTime end) {
        Timetable timetable = new Timetable();
        timetable.setId(id);
        timetable.setDayOfWeek(day);
        timetable.setStartTime(start);
        timetable.setEndTime(end);
        return timetable;
    }

    private void stubSaveEcho() {
        when(timetableRepository.save(any(Timetable.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    // --- basic CRUD ---

    @Test
    void shouldReturnTimetableResponseWhenIdExists() {
        Timetable timetable = existingTimetable(1L, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        timetable.setTitle("Mathematics");

        when(timetableRepository.findById(1L)).thenReturn(Optional.of(timetable));

        TimetableResponse result = timetableService.getById(1L);

        assertThat(result.getTitle()).isEqualTo("Mathematics");
        assertThat(result.getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
    }

    @Test
    void shouldThrowTimetableNotFoundWhenIdDoesNotExist() {
        when(timetableRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> timetableService.getById(999L))
                .isInstanceOf(TimetableNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldCreateTimetableWithoutAnyRelations() {
        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        stubSaveEcho();

        TimetableResponse result = timetableService.create(request);

        assertThat(result.getTitle()).isEqualTo("Mathematics");
        assertThat(result.getClassRoom()).isNull();
        assertThat(result.getSubject()).isNull();
        assertThat(result.getTeacher()).isNull();
    }

    @Test
    void shouldCreateTimetableWithClassRoomSubjectAndTeacher() {
        Subject math = subject(1L, "Mathematics");
        Teacher sarah = teacher(1L, math);
        ClassRoom gradeTwoA = classRoom(2L, "Grade 2 - A");

        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        request.setClassRoomId(2L);
        request.setSubjectId(1L);
        request.setTeacherId(1L);

        when(subjectRepository.findById(1L)).thenReturn(Optional.of(math));
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(sarah));
        when(classRoomRepository.findById(2L)).thenReturn(Optional.of(gradeTwoA));
        when(timetableRepository.findByTeacherIdAndDayOfWeek(1L, DayOfWeek.MONDAY)).thenReturn(List.of());
        when(timetableRepository.findByClassRoomIdAndDayOfWeek(2L, DayOfWeek.MONDAY)).thenReturn(List.of());
        stubSaveEcho();

        TimetableResponse result = timetableService.create(request);

        assertThat(result.getClassRoom().getId()).isEqualTo(2L);
        assertThat(result.getSubject().getId()).isEqualTo(1L);
        assertThat(result.getTeacher().getId()).isEqualTo(1L);
    }

    @Test
    void shouldThrowClassRoomNotFoundWhenClassRoomIdInvalid() {
        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        request.setClassRoomId(999L);

        when(classRoomRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> timetableService.create(request))
                .isInstanceOf(ClassRoomNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldThrowSubjectNotFoundWhenSubjectIdInvalid() {
        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        request.setSubjectId(999L);

        when(subjectRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> timetableService.create(request))
                .isInstanceOf(SubjectNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldThrowTeacherNotFoundWhenTeacherIdInvalid() {
        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        request.setTeacherId(999L);

        when(teacherRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> timetableService.create(request))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldReturnPagedTimetables() {
        Timetable timetable = existingTimetable(1L, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        Page<Timetable> page = new PageImpl<>(List.of(timetable), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(timetableRepository.findAll(PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<TimetableResponse> result = timetableService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getMetadata().getTotalElements()).isEqualTo(1);
    }

    @Test
    void shouldUpdateTimetable() {
        Timetable existing = existingTimetable(1L, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        existing.setTitle("Old Title");

        TimetableRequest request = request(DayOfWeek.TUESDAY, LocalTime.of(10, 0), LocalTime.of(11, 0));
        request.setTitle("New Title");

        when(timetableRepository.findById(1L)).thenReturn(Optional.of(existing));
        stubSaveEcho();

        TimetableResponse result = timetableService.update(1L, request);

        assertThat(result.getTitle()).isEqualTo("New Title");
        assertThat(result.getDayOfWeek()).isEqualTo(DayOfWeek.TUESDAY);
    }

    @Test
    void shouldDeleteTimetable() {
        timetableService.delete(1L);

        verify(timetableRepository).deleteById(1L);
    }

    // --- rule 1: endTime must be after startTime ---

    @Test
    void shouldThrowInvalidTimeRangeWhenEndTimeBeforeStartTime() {
        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(8, 0));

        assertThatThrownBy(() -> timetableService.create(request))
                .isInstanceOf(InvalidTimeRangeException.class);
    }

    @Test
    void shouldThrowInvalidTimeRangeWhenEndTimeEqualsStartTime() {
        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(9, 0));

        assertThatThrownBy(() -> timetableService.create(request))
                .isInstanceOf(InvalidTimeRangeException.class);
    }

    // --- rule 2: teacher must teach the assigned subject ---

    @Test
    void shouldThrowTeacherNotQualifiedWhenTeacherDoesNotTeachSubject() {
        Subject math = subject(1L, "Mathematics");
        Subject science = subject(2L, "Science");
        Teacher sarah = teacher(1L, science); // does NOT teach math

        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        request.setSubjectId(1L);
        request.setTeacherId(1L);

        when(subjectRepository.findById(1L)).thenReturn(Optional.of(math));
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(sarah));

        assertThatThrownBy(() -> timetableService.create(request))
                .isInstanceOf(TeacherNotQualifiedException.class)
                .hasMessageContaining("1")
                .hasMessageContaining("does not teach");
    }

    @Test
    void shouldNotCheckQualificationWhenTeacherIdMissing() {
        Subject math = subject(1L, "Mathematics");
        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        request.setSubjectId(1L);

        when(subjectRepository.findById(1L)).thenReturn(Optional.of(math));
        stubSaveEcho();

        TimetableResponse result = timetableService.create(request);

        assertThat(result.getSubject().getId()).isEqualTo(1L);
        assertThat(result.getTeacher()).isNull();
    }

    @Test
    void shouldNotCheckQualificationWhenSubjectIdMissing() {
        Teacher sarah = teacher(1L);
        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        request.setTeacherId(1L);

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(sarah));
        when(timetableRepository.findByTeacherIdAndDayOfWeek(1L, DayOfWeek.MONDAY)).thenReturn(List.of());
        stubSaveEcho();

        TimetableResponse result = timetableService.create(request);

        assertThat(result.getTeacher().getId()).isEqualTo(1L);
        assertThat(result.getSubject()).isNull();
    }

    // --- rule 3: teacher double-booking ---

    @Test
    void shouldThrowTeacherScheduleConflictWhenOverlapping() {
        Teacher sarah = teacher(1L);
        Timetable other = existingTimetable(5L, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(8, 30), LocalTime.of(9, 30));
        request.setTeacherId(1L);

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(sarah));
        when(timetableRepository.findByTeacherIdAndDayOfWeek(1L, DayOfWeek.MONDAY)).thenReturn(List.of(other));

        assertThatThrownBy(() -> timetableService.create(request))
                .isInstanceOf(TeacherScheduleConflictException.class);
    }

    @Test
    void shouldAllowBackToBackSlotsForSameTeacher() {
        Teacher sarah = teacher(1L);
        Timetable other = existingTimetable(5L, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0));
        request.setTeacherId(1L);

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(sarah));
        when(timetableRepository.findByTeacherIdAndDayOfWeek(1L, DayOfWeek.MONDAY)).thenReturn(List.of(other));
        stubSaveEcho();

        TimetableResponse result = timetableService.create(request);

        assertThat(result.getTeacher().getId()).isEqualTo(1L);
    }

    @Test
    void shouldAllowSameTimeOnDifferentDayForSameTeacher() {
        Teacher sarah = teacher(1L);

        TimetableRequest request = request(DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        request.setTeacherId(1L);

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(sarah));
        when(timetableRepository.findByTeacherIdAndDayOfWeek(1L, DayOfWeek.TUESDAY)).thenReturn(List.of());
        stubSaveEcho();

        TimetableResponse result = timetableService.create(request);

        assertThat(result.getTeacher().getId()).isEqualTo(1L);
    }

    @Test
    void shouldExcludeItselfFromTeacherConflictCheckWhenUpdating() {
        Teacher sarah = teacher(1L);
        Timetable existing = existingTimetable(1L, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));
        request.setTeacherId(1L);

        when(timetableRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(sarah));
        when(timetableRepository.findByTeacherIdAndDayOfWeek(1L, DayOfWeek.MONDAY)).thenReturn(List.of(existing));
        stubSaveEcho();

        TimetableResponse result = timetableService.update(1L, request);

        assertThat(result.getTeacher().getId()).isEqualTo(1L);
    }

    // --- rule 4: classroom double-booking ---

    @Test
    void shouldThrowClassRoomScheduleConflictWhenOverlapping() {
        ClassRoom gradeTwoA = classRoom(2L, "Grade 2 - A");
        Timetable other = existingTimetable(5L, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(8, 30), LocalTime.of(9, 30));
        request.setClassRoomId(2L);

        when(classRoomRepository.findById(2L)).thenReturn(Optional.of(gradeTwoA));
        when(timetableRepository.findByClassRoomIdAndDayOfWeek(2L, DayOfWeek.MONDAY)).thenReturn(List.of(other));

        assertThatThrownBy(() -> timetableService.create(request))
                .isInstanceOf(ClassRoomScheduleConflictException.class);
    }

    @Test
    void shouldAllowBackToBackSlotsForSameClassRoom() {
        ClassRoom gradeTwoA = classRoom(2L, "Grade 2 - A");
        Timetable other = existingTimetable(5L, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        TimetableRequest request = request(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0));
        request.setClassRoomId(2L);

        when(classRoomRepository.findById(2L)).thenReturn(Optional.of(gradeTwoA));
        when(timetableRepository.findByClassRoomIdAndDayOfWeek(2L, DayOfWeek.MONDAY)).thenReturn(List.of(other));
        stubSaveEcho();

        TimetableResponse result = timetableService.create(request);

        assertThat(result.getClassRoom().getId()).isEqualTo(2L);
    }

    // --- schedule-view read endpoints ---

    @Test
    void shouldReturnTimetablesForTeacher() {
        Timetable timetable = existingTimetable(1L, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        when(teacherRepository.existsById(1L)).thenReturn(true);
        when(timetableRepository.findByTeacherId(1L)).thenReturn(List.of(timetable));

        List<TimetableResponse> result = timetableService.getByTeacherId(1L, false);

        assertThat(result).hasSize(1);
    }

    @Test
    void shouldThrowTeacherNotFoundWhenGettingByTeacherIdForMissingTeacher() {
        when(teacherRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> timetableService.getByTeacherId(999L, false))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldReturnTimetablesForClassRoom() {
        Timetable timetable = existingTimetable(1L, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 0));

        when(classRoomRepository.existsById(2L)).thenReturn(true);
        when(timetableRepository.findByClassRoomId(2L)).thenReturn(List.of(timetable));

        List<TimetableResponse> result = timetableService.getByClassRoomId(2L, false);

        assertThat(result).hasSize(1);
    }

    @Test
    void shouldThrowClassRoomNotFoundWhenGettingByClassRoomIdForMissingClassRoom() {
        when(classRoomRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> timetableService.getByClassRoomId(999L, false))
                .isInstanceOf(ClassRoomNotFoundException.class)
                .hasMessageContaining("999");
    }
}
