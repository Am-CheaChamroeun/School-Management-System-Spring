package school_management_system.com.school_management_system.rollover;

import school_management_system.com.school_management_system.lifecycle.LifecycleRecorder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import school_management_system.com.school_management_system.academicyear.AcademicYearRepository;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.ClassRoomHeadcount;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.student.StudentStatus;

@ExtendWith(MockitoExtension.class)
class RolloverServiceImplTest {

    @Mock
    private ClassRoomRepository classRoomRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private RolloverRecordRepository rolloverRecordRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2026-06-15T08:00:00Z"), ZoneOffset.UTC);

    @Mock
    private LifecycleRecorder recorder;

    @Mock
    private AcademicYearRepository academicYearRepository;

    private RolloverServiceImpl rolloverService;

    @BeforeEach
    void setUp() {
        // No academic years are set up here, so cycles follow the calendar year.
        rolloverService = new RolloverServiceImpl(classRoomRepository, studentRepository, eventPublisher,
                rolloverRecordRepository, currentUserProvider, clock, recorder,
                new RolloverCycles(academicYearRepository, rolloverRecordRepository, clock));
    }

    private ClassRoom classRoom(Long id, String name, Integer capacity) {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(id);
        classRoom.setName(name);
        classRoom.setCapacity(capacity);
        when(classRoomRepository.findById(id)).thenReturn(Optional.of(classRoom));
        return classRoom;
    }

    private ClassRoomHeadcount headcount(Long classRoomId, long students) {
        return new ClassRoomHeadcount() {
            public Long getClassRoomId() {
                return classRoomId;
            }

            public long getStudentCount() {
                return students;
            }
        };
    }

    private Student student(Long id, ClassRoom classRoom) {
        Student student = new Student();
        student.setId(id);
        student.setFirstName("Student");
        student.setLastName(String.valueOf(id));
        student.setClassRoom(classRoom);
        return student;
    }

    private void studentsIn(ClassRoom classRoom, Student... students) {
        when(studentRepository.findByClassRoom_Id(classRoom.getId())).thenReturn(List.of(students));
    }

    private RolloverRequest plan(List<ClassRoomMapping> mappings, List<Long> graduating, Set<Long> heldBack) {
        RolloverRequest request = new RolloverRequest();
        request.setMappings(new ArrayList<>(mappings));
        request.setGraduatingClassRoomIds(new ArrayList<>(graduating));
        request.setHeldBackStudentIds(heldBack);
        return request;
    }

    private ClassRoomMapping mapping(Long from, Long to) {
        ClassRoomMapping mapping = new ClassRoomMapping();
        mapping.setFromClassRoomId(from);
        mapping.setToClassRoomId(to);
        return mapping;
    }

    @Test
    void shouldPromoteAndGraduateFromSnapshotSoIncomingStudentsDoNotGraduate() {
        ClassRoom grade9 = classRoom(9L, "Grade 9 - A", 35);
        ClassRoom grade10 = classRoom(10L, "Grade 10 - A", 35);
        Student ninthGrader = student(1L, grade9);
        Student tenthGrader = student(2L, grade10);
        studentsIn(grade9, ninthGrader);
        studentsIn(grade10, tenthGrader);
        when(classRoomRepository.findAll()).thenReturn(List.of(grade9, grade10));

        RolloverResponse result = rolloverService.execute(
                plan(List.of(mapping(9L, 10L)), List.of(10L), Set.of()));

        assertThat(result.isExecuted()).isTrue();
        assertThat(result.getPromotedCount()).isEqualTo(1);
        assertThat(result.getGraduatedCount()).isEqualTo(1);
        assertThat(ninthGrader.getClassRoom()).isEqualTo(grade10);
        assertThat(ninthGrader.getStatus()).isEqualTo(StudentStatus.ACTIVE);
        assertThat(tenthGrader.getClassRoom()).isNull();
        assertThat(tenthGrader.getStatus()).isEqualTo(StudentStatus.GRADUATED);
        verify(studentRepository).saveAll(List.of(ninthGrader, tenthGrader));

        ArgumentCaptor<RolloverCompletedEvent> eventCaptor = ArgumentCaptor.forClass(RolloverCompletedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().entries())
                .extracting(RolloverCompletedEvent.Entry::newClassRoomName)
                .containsExactly("Grade 10 - A", null);
    }

    @Test
    void shouldKeepHeldBackStudentsInTheirClassRoom() {
        ClassRoom grade9 = classRoom(9L, "Grade 9 - A", 35);
        ClassRoom grade10 = classRoom(10L, "Grade 10 - A", 35);
        Student promoted = student(1L, grade9);
        Student heldBack = student(2L, grade9);
        studentsIn(grade9, promoted, heldBack);
        when(studentRepository.countByClassRoom_Id(10L)).thenReturn(0L);
        when(classRoomRepository.findAll()).thenReturn(List.of(grade9, grade10));

        RolloverResponse result = rolloverService.execute(plan(List.of(mapping(9L, 10L)), List.of(), Set.of(2L)));

        assertThat(result.getPromotedCount()).isEqualTo(1);
        assertThat(result.getHeldBackCount()).isEqualTo(1);
        assertThat(result.getHeldBackStudents().get(0).getId()).isEqualTo(2L);
        assertThat(promoted.getClassRoom()).isEqualTo(grade10);
        assertThat(heldBack.getClassRoom()).isEqualTo(grade9);
    }

    @Test
    void shouldPreviewWithoutChangingAnyone() {
        ClassRoom grade9 = classRoom(9L, "Grade 9 - A", 35);
        ClassRoom grade10 = classRoom(10L, "Grade 10 - A", 35);
        Student ninthGrader = student(1L, grade9);
        studentsIn(grade9, ninthGrader);
        when(studentRepository.countByClassRoom_Id(10L)).thenReturn(0L);
        when(classRoomRepository.findAll()).thenReturn(List.of(grade9, grade10));

        RolloverResponse result = rolloverService.preview(plan(List.of(mapping(9L, 10L)), List.of(), Set.of()));

        assertThat(result.isExecuted()).isFalse();
        assertThat(result.getMoves().get(0).getStudentCount()).isEqualTo(1);
        assertThat(ninthGrader.getClassRoom()).isEqualTo(grade9);
        verify(studentRepository, never()).saveAll(any());
    }

    @Test
    void shouldReportCapacityIssueInPreviewAndBlockExecute() {
        ClassRoom grade9 = classRoom(9L, "Grade 9 - A", 35);
        ClassRoom grade10 = classRoom(10L, "Grade 10 - A", 2);
        studentsIn(grade9, student(1L, grade9), student(2L, grade9));
        // Grade 10 isn't graduating in this plan, so its current student stays put.
        when(studentRepository.countByClassRoom_Id(10L)).thenReturn(1L);
        when(classRoomRepository.findAll()).thenReturn(List.of(grade9, grade10));
        RolloverRequest request = plan(List.of(mapping(9L, 10L)), List.of(), Set.of());

        RolloverResponse preview = rolloverService.preview(request);
        verify(eventPublisher, never()).publishEvent(any());
        assertThat(preview.getCapacityIssues()).hasSize(1);
        assertThat(preview.getCapacityIssues().get(0).getStudentCountAfterRollover()).isEqualTo(3);

        assertThatThrownBy(() -> rolloverService.execute(request))
                .isInstanceOf(RolloverCapacityExceededException.class);
        verify(studentRepository, never()).saveAll(any());
    }

    @Test
    void shouldWarnAboutClassRoomsWithStudentsLeftOutOfPlan() {
        ClassRoom grade9 = classRoom(9L, "Grade 9 - A", 35);
        ClassRoom grade10 = classRoom(10L, "Grade 10 - A", 35);
        ClassRoom grade1 = new ClassRoom();
        grade1.setId(1L);
        grade1.setName("Grade 1 - A");
        studentsIn(grade9);
        when(studentRepository.countPerClassRoom()).thenReturn(List.of(headcount(1L, 25L)));
        when(classRoomRepository.findAll()).thenReturn(List.of(grade1, grade9, grade10));

        RolloverResponse result = rolloverService.preview(plan(List.of(mapping(9L, 10L)), List.of(), Set.of()));

        assertThat(result.getWarnings()).hasSize(1);
        assertThat(result.getWarnings().get(0)).contains("Grade 1 - A").contains("25");
    }

    @Test
    void shouldRejectClassRoomAppearingTwiceInPlan() {
        assertThatThrownBy(() -> rolloverService.preview(plan(List.of(mapping(9L, 10L)), List.of(9L), Set.of())))
                .isInstanceOf(InvalidRolloverRequestException.class);
    }

    @Test
    void shouldRejectClassRoomMappedToItself() {
        assertThatThrownBy(() -> rolloverService.preview(plan(List.of(mapping(9L, 9L)), List.of(), Set.of())))
                .isInstanceOf(InvalidRolloverRequestException.class);
    }

    @Test
    void shouldRejectEmptyPlan() {
        assertThatThrownBy(() -> rolloverService.preview(plan(List.of(), List.of(), Set.of())))
                .isInstanceOf(InvalidRolloverRequestException.class);
    }

    @Test
    void shouldRejectHeldBackStudentWhoIsNotInPlan() {
        ClassRoom grade9 = classRoom(9L, "Grade 9 - A", 35);
        classRoom(10L, "Grade 10 - A", 35);
        studentsIn(grade9, student(1L, grade9));

        assertThatThrownBy(() -> rolloverService.preview(plan(List.of(mapping(9L, 10L)), List.of(), Set.of(99L))))
                .isInstanceOf(InvalidRolloverRequestException.class);
    }

    @Test
    void shouldReturnNotFoundForUnknownClassRoom() {
        when(classRoomRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> rolloverService.preview(plan(List.of(), List.of(77L), Set.of())))
                .isInstanceOf(ClassRoomNotFoundException.class);
    }

    @Test
    void shouldLeaveStudentsAloneWhenTheyWereAlreadyProcessedThisCycle() {
        ClassRoom grade9 = classRoom(9L, "Grade 9 - A", 35);
        ClassRoom grade10 = classRoom(10L, "Grade 10 - A", 35);
        Student promotedEarlier = student(1L, grade10);
        studentsIn(grade9);
        studentsIn(grade10, promotedEarlier);
        when(classRoomRepository.findAll()).thenReturn(List.of(grade9, grade10));
        when(rolloverRecordRepository.findProcessedStudentIds("2026", List.of(1L))).thenReturn(Set.of(1L));

        assertThatThrownBy(() -> rolloverService.execute(plan(List.of(mapping(9L, 10L)), List.of(10L), Set.of())))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already been applied");

        assertThat(promotedEarlier.getStatus()).isEqualTo(StudentStatus.ACTIVE);
        assertThat(promotedEarlier.getClassRoom()).isEqualTo(grade10);
        verify(studentRepository, never()).saveAll(any());
    }
}
