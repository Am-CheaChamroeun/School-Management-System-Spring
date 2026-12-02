package school_management_system.com.school_management_system.teacher;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.Spy;
import java.time.Clock;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.SubjectNotFoundException;
import school_management_system.com.school_management_system.subject.SubjectRepository;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermRepository;
import school_management_system.com.school_management_system.timetable.Timetable;
import school_management_system.com.school_management_system.timetable.TimetableRepository;

@ExtendWith(MockitoExtension.class)
class TeacherServiceImplTest {

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private SubjectRepository subjectRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private TimetableRepository timetableRepository;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private GradeRepository gradeRepository;

    @Mock
    private TermRepository termRepository;

    @Spy
    private Clock clock = Clock.systemDefaultZone();

    @InjectMocks
    private TeacherServiceImpl teacherService;

    @Test
    void shouldReturnTeacherResponseWhenIdExists() {
        Teacher teacher = new Teacher();
        teacher.setId(1L);
        teacher.setFirstName("John");
        teacher.setLastName("Doe");
        teacher.setEmail("john.doe@school.com");

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));

        TeacherResponse result = teacherService.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getFirstName()).isEqualTo("John");
        assertThat(result.getEmail()).isEqualTo("john.doe@school.com");
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(teacherRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.getById(999L))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldCreateAndReturnTeacher() {
        TeacherRequest request = new TeacherRequest();
        request.setFirstName("Jane");
        request.setLastName("Smith");
        request.setEmail("jane.smith@school.com");

        Teacher saved = new Teacher();
        saved.setId(5L);
        saved.setFirstName("Jane");
        saved.setLastName("Smith");
        saved.setEmail("jane.smith@school.com");

        when(teacherRepository.save(org.mockito.ArgumentMatchers.any(Teacher.class))).thenReturn(saved);

        TeacherResponse result = teacherService.create(request);

        assertThat(result.getId()).isEqualTo(5L);
        assertThat(result.getFirstName()).isEqualTo("Jane");
    }

    @Test
    void shouldReturnPagedTeachers() {
        Teacher teacher = new Teacher();
        teacher.setId(1L);
        teacher.setFirstName("John");
        teacher.setLastName("Doe");
        teacher.setEmail("john.doe@school.com");

        Page<Teacher> page = new PageImpl<>(java.util.List.of(teacher), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(teacherRepository.findAll(PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<TeacherResponse> result = teacherService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getMetadata().getTotalElements()).isEqualTo(1);
        assertThat(result.getMetadata().getPage()).isEqualTo(1);
    }

    @Test
    void shouldDeleteTeacher() {
        teacherService.delete(1L);

        verify(teacherRepository).deleteById(1L);
    }

    @Test
    void shouldAssignSubjectsToTeacher() {
        Teacher teacher = new Teacher();
        teacher.setId(1L);
        teacher.setFirstName("John");
        teacher.setLastName("Doe");
        teacher.setEmail("john.doe@school.com");

        Subject math = new Subject();
        math.setId(10L);
        math.setName("Mathematics");

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(subjectRepository.findById(10L)).thenReturn(Optional.of(math));
        when(teacherRepository.save(org.mockito.ArgumentMatchers.any(Teacher.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TeacherResponse result = teacherService.assignSubjects(1L, List.of(10L));

        assertThat(result.getSubjects()).hasSize(1);
        assertThat(result.getSubjects().get(0).getName()).isEqualTo("Mathematics");
        assertThat(teacher.getSubjects()).isEqualTo(Set.of(math));
    }

    @Test
    void shouldBuildMeResponseForLoggedInTeacher() {
        Subject math = new Subject();
        math.setId(10L);
        math.setName("Mathematics");

        Teacher teacher = new Teacher();
        teacher.setId(1L);
        teacher.setFirstName("John");
        teacher.setLastName("Doe");
        teacher.setEmail("john.doe@school.com");
        teacher.setSubjects(Set.of(math));

        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(2L);
        classRoom.setName("Grade 5 - A");

        DayOfWeek today = LocalDate.now().getDayOfWeek();

        Timetable todayEntry = new Timetable();
        todayEntry.setId(30L);
        todayEntry.setTitle("Math Class");
        todayEntry.setDayOfWeek(today);
        todayEntry.setStartTime(LocalTime.of(9, 0));
        todayEntry.setEndTime(LocalTime.of(10, 0));
        todayEntry.setClassRoom(classRoom);
        todayEntry.setSubject(math);
        todayEntry.setTeacher(teacher);

        Student studentA = new Student();
        studentA.setId(100L);
        studentA.setFirstName("Olivia");
        studentA.setLastName("Harris");

        Student studentB = new Student();
        studentB.setId(101L);
        studentB.setFirstName("Liam");
        studentB.setLastName("Walker");

        Enrollment enrollmentA = new Enrollment();
        enrollmentA.setId(200L);
        enrollmentA.setStudent(studentA);
        enrollmentA.setSubject(math);
        enrollmentA.setStatus(EnrollmentStatus.ACTIVE);

        Enrollment enrollmentB = new Enrollment();
        enrollmentB.setId(201L);
        enrollmentB.setStudent(studentB);
        enrollmentB.setSubject(math);
        enrollmentB.setStatus(EnrollmentStatus.ACTIVE);

        Term currentTerm = new Term();
        currentTerm.setId(7L);
        currentTerm.setCurrent(true);

        when(currentUserProvider.getOwnTeacherId()).thenReturn(1L);
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(timetableRepository.findByTeacherId(1L)).thenReturn(List.of(todayEntry));
        when(timetableRepository.findByTeacherIdAndDayOfWeek(1L, today)).thenReturn(List.of(todayEntry));
        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(currentTerm));
        when(enrollmentRepository.findForTeacher(eq(1L), eq(false), any(), eq(EnrollmentStatus.ACTIVE), eq(7L)))
                .thenReturn(List.of(enrollmentA, enrollmentB));
        when(gradeRepository.findGradedEnrollmentIds(List.of(200L, 201L))).thenReturn(Set.of(200L));

        TeacherMeResponse result = teacherService.getMe();

        assertThat(result.getProfile().getId()).isEqualTo(1L);
        assertThat(result.getTodaysSchedule()).hasSize(1);
        assertThat(result.getClassRoomsTaught()).hasSize(1);
        assertThat(result.getClassRoomsTaught().get(0).getName()).isEqualTo("Grade 5 - A");
        assertThat(result.getTotalStudents()).isEqualTo(2);
        assertThat(result.getPendingGradeCount()).isEqualTo(1);
    }

    @Test
    void shouldReturnZeroStudentsWhenNoCurrentTermIsSet() {
        Subject math = new Subject();
        math.setId(10L);
        math.setName("Mathematics");

        Teacher teacher = new Teacher();
        teacher.setId(1L);
        teacher.setFirstName("John");
        teacher.setLastName("Doe");
        teacher.setEmail("john.doe@school.com");
        teacher.setSubjects(Set.of(math));

        DayOfWeek today = LocalDate.now().getDayOfWeek();

        when(currentUserProvider.getOwnTeacherId()).thenReturn(1L);
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(timetableRepository.findByTeacherId(1L)).thenReturn(List.of());
        when(timetableRepository.findByTeacherIdAndDayOfWeek(1L, today)).thenReturn(List.of());
        when(termRepository.findByCurrentTrue()).thenReturn(Optional.empty());

        TeacherMeResponse result = teacherService.getMe();

        assertThat(result.getTotalStudents()).isEqualTo(0);
        assertThat(result.getPendingGradeCount()).isEqualTo(0);
    }

    @Test
    void shouldUpdateOwnPhoneNumber() {
        Teacher teacher = new Teacher();
        teacher.setId(1L);
        teacher.setFirstName("John");
        teacher.setLastName("Doe");
        teacher.setPhoneNumber("0000000000");

        UpdateOwnPhoneNumberRequest request = new UpdateOwnPhoneNumberRequest();
        request.setPhoneNumber("0781234567");

        when(currentUserProvider.getOwnTeacherId()).thenReturn(1L);
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(teacherRepository.save(org.mockito.ArgumentMatchers.any(Teacher.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TeacherResponse result = teacherService.updateOwnPhoneNumber(request);

        assertThat(result.getPhoneNumber()).isEqualTo("0781234567");
    }

    @Test
    void shouldThrowWhenAssigningNonExistentSubject() {
        Teacher teacher = new Teacher();
        teacher.setId(1L);

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(subjectRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.assignSubjects(1L, List.of(999L)))
                .isInstanceOf(SubjectNotFoundException.class)
                .hasMessageContaining("999");
    }
}
