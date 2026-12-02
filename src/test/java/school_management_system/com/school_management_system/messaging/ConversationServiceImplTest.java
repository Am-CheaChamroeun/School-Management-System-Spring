package school_management_system.com.school_management_system.messaging;

import org.mockito.Spy;
import java.time.Clock;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.timetable.Timetable;
import school_management_system.com.school_management_system.timetable.TimetableRepository;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserPrincipal;

@ExtendWith(MockitoExtension.class)
class ConversationServiceImplTest {

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private GuardianRepository guardianRepository;

    @Mock
    private TimetableRepository timetableRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private NotificationService notificationService;

    @Spy
    private Clock clock = Clock.systemDefaultZone();

    @InjectMocks
    private ConversationServiceImpl conversationService;

    private static final Long PARENT_USER_ID = 40L;
    private static final Long TEACHER_USER_ID = 20L;

    private User user(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        return user;
    }

    private Teacher teacher(Long id, Long userId) {
        Teacher teacher = new Teacher();
        teacher.setId(id);
        teacher.setFirstName("Daniel");
        teacher.setLastName("Lee");
        teacher.setUser(user(userId, Role.TEACHER));
        return teacher;
    }

    private Guardian guardian() {
        Guardian guardian = new Guardian();
        guardian.setId(8L);
        guardian.setFirstName("Emma");
        guardian.setLastName("Harris");
        guardian.setUser(user(PARENT_USER_ID, Role.PARENT));
        return guardian;
    }

    private Student studentWithHomeroomTeacher(Teacher homeroomTeacher) {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(3L);
        classRoom.setHomeroomTeacher(homeroomTeacher);

        Student student = new Student();
        student.setId(5L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        student.setClassRoom(classRoom);
        return student;
    }

    private Conversation conversation(Teacher teacher) {
        Conversation conversation = new Conversation();
        conversation.setId(1L);
        conversation.setStudent(studentWithHomeroomTeacher(teacher));
        conversation.setGuardian(guardian());
        conversation.setTeacher(teacher);
        conversation.setSubject("Homework");
        return conversation;
    }

    // lenient(): these describe "who is logged in" for every test that uses them,
    // even the ones that fail validation before the service ever asks.
    private void loggedInAsParent() {
        lenient().when(currentUserProvider.getPrincipal())
                .thenReturn(new UserPrincipal(user(PARENT_USER_ID, Role.PARENT)));
        lenient().when(currentUserProvider.isParent()).thenReturn(true);
        lenient().when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(5L));
    }

    private void loggedInAsTeacher(Long teacherId) {
        lenient().when(currentUserProvider.getPrincipal())
                .thenReturn(new UserPrincipal(user(TEACHER_USER_ID, Role.TEACHER)));
        lenient().when(currentUserProvider.isTeacher()).thenReturn(true);
        lenient().when(currentUserProvider.getOwnTeacherId()).thenReturn(teacherId);
        // The guardian used by these tests is still linked to the child.
        lenient().when(guardianRepository.existsByIdAndStudents_Id(8L, 5L)).thenReturn(true);
    }

    private StartConversationRequest startRequest(Long teacherId, Long guardianId) {
        StartConversationRequest request = new StartConversationRequest();
        request.setStudentId(5L);
        request.setTeacherId(teacherId);
        request.setGuardianId(guardianId);
        request.setSubject("Homework");
        request.setBody("Could you explain question 3?");
        return request;
    }

    @Test
    void shouldLetParentStartConversationWithHomeroomTeacherAndNotifyThem() {
        Teacher homeroomTeacher = teacher(7L, TEACHER_USER_ID);
        loggedInAsParent();
        when(currentUserProvider.getOwnGuardianId()).thenReturn(8L);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(5L));
        when(studentRepository.findById(5L)).thenReturn(Optional.of(studentWithHomeroomTeacher(homeroomTeacher)));
        when(guardianRepository.findById(8L)).thenReturn(Optional.of(guardian()));
        when(teacherRepository.findById(7L)).thenReturn(Optional.of(homeroomTeacher));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(messageRepository.save(any(Message.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ConversationResponse result = conversationService.start(startRequest(7L, null));

        assertThat(result.getTeacher().getId()).isEqualTo(7L);
        assertThat(result.getGuardian().getId()).isEqualTo(8L);
        assertThat(result.getLastMessageAt()).isNotNull();
        verify(messageRepository).save(any(Message.class));
        verify(notificationService).notify(eq(TEACHER_USER_ID), eq(NotificationType.NEW_MESSAGE), anyString());
    }

    @Test
    void shouldLetParentMessageSubjectTeacherFromTimetable() {
        Teacher subjectTeacher = teacher(9L, 21L);
        loggedInAsParent();
        when(currentUserProvider.getOwnGuardianId()).thenReturn(8L);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(5L));
        when(studentRepository.findById(5L)).thenReturn(Optional.of(studentWithHomeroomTeacher(teacher(7L, 20L))));
        when(guardianRepository.findById(8L)).thenReturn(Optional.of(guardian()));
        when(teacherRepository.findById(9L)).thenReturn(Optional.of(subjectTeacher));
        when(timetableRepository.teachesClassOn(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.eq(9L), any())).thenReturn(true);
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(messageRepository.save(any(Message.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ConversationResponse result = conversationService.start(startRequest(9L, null));

        assertThat(result.getTeacher().getId()).isEqualTo(9L);
    }

    @Test
    void shouldStopParentMessagingTeacherWhoDoesNotTeachTheirChild() {
        loggedInAsParent();
        when(currentUserProvider.getOwnGuardianId()).thenReturn(8L);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(5L));
        when(studentRepository.findById(5L)).thenReturn(Optional.of(studentWithHomeroomTeacher(teacher(7L, 20L))));
        when(guardianRepository.findById(8L)).thenReturn(Optional.of(guardian()));
        when(teacherRepository.findById(99L)).thenReturn(Optional.of(teacher(99L, 22L)));
        when(timetableRepository.teachesClassOn(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.eq(99L), any())).thenReturn(false);

        assertThatThrownBy(() -> conversationService.start(startRequest(99L, null)))
                .isInstanceOf(AccessDeniedException.class);
        verify(conversationRepository, never()).save(any());
    }

    @Test
    void shouldStopParentStartingConversationAboutSomeoneElsesChild() {
        loggedInAsParent();
        when(currentUserProvider.getOwnGuardianId()).thenReturn(8L);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(6L));
        when(studentRepository.findById(5L)).thenReturn(Optional.of(studentWithHomeroomTeacher(teacher(7L, 20L))));
        when(guardianRepository.findById(8L)).thenReturn(Optional.of(guardian()));

        assertThatThrownBy(() -> conversationService.start(startRequest(7L, null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldRequireTeacherIdWhenParentStarts() {
        loggedInAsParent();
        when(currentUserProvider.getOwnGuardianId()).thenReturn(8L);
        when(studentRepository.findById(5L)).thenReturn(Optional.of(studentWithHomeroomTeacher(teacher(7L, 20L))));
        when(guardianRepository.findById(8L)).thenReturn(Optional.of(guardian()));

        assertThatThrownBy(() -> conversationService.start(startRequest(null, null)))
                .isInstanceOf(InvalidConversationRequestException.class);
    }

    @Test
    void shouldStopTeacherMessagingSomeoneWhoIsNotTheStudentsGuardian() {
        Teacher homeroomTeacher = teacher(7L, TEACHER_USER_ID);
        loggedInAsTeacher(7L);
        when(studentRepository.findById(5L)).thenReturn(Optional.of(studentWithHomeroomTeacher(homeroomTeacher)));
        when(teacherRepository.findById(7L)).thenReturn(Optional.of(homeroomTeacher));
        when(guardianRepository.existsByIdAndStudents_Id(50L, 5L)).thenReturn(false);

        assertThatThrownBy(() -> conversationService.start(startRequest(null, 50L)))
                .isInstanceOf(InvalidConversationRequestException.class);
        verify(conversationRepository, never()).save(any());
    }

    @Test
    void shouldHideConversationFromTeacherWhoIsNotInItAsNotFound() {
        loggedInAsTeacher(99L);
        when(conversationRepository.findById(1L)).thenReturn(Optional.of(conversation(teacher(7L, 20L))));

        assertThatThrownBy(() -> conversationService.getMessages(1L, 1, 20))
                .isInstanceOf(ConversationNotFoundException.class);
    }

    @Test
    void shouldLetAdminReadAnyConversation() {
        when(currentUserProvider.getPrincipal()).thenReturn(new UserPrincipal(user(1L, Role.ADMIN)));
        when(conversationRepository.findById(1L)).thenReturn(Optional.of(conversation(teacher(7L, 20L))));
        when(messageRepository.findByConversation_Id(eq(1L), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        PageResponse<MessageResponse> result = conversationService.getMessages(1L, 1, 20);

        assertThat(result.getData()).isEmpty();
    }

    @Test
    void shouldMoveSendersReadMarkerWhenReplying() {
        Conversation conversation = conversation(teacher(7L, TEACHER_USER_ID));
        loggedInAsTeacher(7L);
        when(conversationRepository.findById(1L)).thenReturn(Optional.of(conversation));
        when(messageRepository.save(any(Message.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SendMessageRequest request = new SendMessageRequest();
        request.setBody("Sure - see the worked example on page 12.");
        MessageResponse result = conversationService.sendMessage(1L, request);

        assertThat(result.isSentByMe()).isTrue();
        assertThat(result.getSenderRole()).isEqualTo(Role.TEACHER);
        assertThat(conversation.getTeacherLastReadAt()).isEqualTo(conversation.getLastMessageAt());
        assertThat(conversation.getGuardianLastReadAt()).isNull();
        verify(notificationService).notify(eq(PARENT_USER_ID), eq(NotificationType.NEW_MESSAGE), anyString());
    }

    @Test
    void shouldAttachUnreadCountsToInboxWithOneQuery() {
        Conversation conversation = conversation(teacher(7L, 20L));
        loggedInAsParent();
        when(currentUserProvider.getOwnGuardianId()).thenReturn(8L);
        when(conversationRepository.findByGuardian_IdAndStudent_IdIn(eq(8L), eq(Set.of(5L)), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(conversation)));
        UnreadCount unread = new UnreadCount() {
            public Long getConversationId() {
                return 1L;
            }

            public Long getUnreadCount() {
                return 3L;
            }
        };
        when(messageRepository.countUnreadForGuardian(anyCollection())).thenReturn(List.of(unread));

        PageResponse<ConversationResponse> result = conversationService.getMine(1, 10);

        assertThat(result.getData().get(0).getUnreadCount()).isEqualTo(3L);
        verify(messageRepository).countUnreadForGuardian(List.of(1L));
    }

    @Test
    void shouldListHomeroomAndTimetableTeachersAsContactsWithoutDuplicates() {
        Teacher homeroomTeacher = teacher(7L, 20L);
        Teacher mathTeacher = teacher(9L, 21L);
        Timetable homeroomSlot = new Timetable();
        homeroomSlot.setTeacher(homeroomTeacher);
        Timetable mathSlot = new Timetable();
        mathSlot.setTeacher(mathTeacher);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(5L));
        when(studentRepository.findById(5L)).thenReturn(Optional.of(studentWithHomeroomTeacher(homeroomTeacher)));
        when(timetableRepository.findByClassRoomId(3L)).thenReturn(List.of(homeroomSlot, mathSlot, mathSlot));

        List<TeacherSummary> result = conversationService.getContacts(5L);

        assertThat(result).extracting(TeacherSummary::getId).containsExactly(7L, 9L);
    }

    @Test
    void shouldHideConversationFromGuardianWhoIsNoLongerLinkedToTheChild() {
        Conversation conversation = conversation(teacher(7L, TEACHER_USER_ID));
        loggedInAsParent();
        when(currentUserProvider.getOwnGuardianId()).thenReturn(8L);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of());
        when(conversationRepository.findById(1L)).thenReturn(Optional.of(conversation));

        assertThatThrownBy(() -> conversationService.getMessages(1L, 1, 10))
                .isInstanceOf(ConversationNotFoundException.class);
    }

    @Test
    void shouldHideConversationFromTeacherWhoNoLongerTeachesTheChild() {
        Teacher former = teacher(7L, TEACHER_USER_ID);
        Conversation conversation = conversation(former);
        conversation.getStudent().getClassRoom().setHomeroomTeacher(teacher(9L, 21L));
        loggedInAsTeacher(7L);
        when(conversationRepository.findById(1L)).thenReturn(Optional.of(conversation));
        when(timetableRepository.teachesClassOn(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.eq(7L), any())).thenReturn(false);

        assertThatThrownBy(() -> conversationService.getMessages(1L, 1, 10))
                .isInstanceOf(ConversationNotFoundException.class);
    }

    @Test
    void shouldRejectMessageToTeacherWhoNoLongerTeachesTheChild() {
        Teacher former = teacher(7L, TEACHER_USER_ID);
        Conversation conversation = conversation(former);
        conversation.getStudent().getClassRoom().setHomeroomTeacher(teacher(9L, 21L));
        loggedInAsParent();
        when(currentUserProvider.getOwnGuardianId()).thenReturn(8L);
        when(conversationRepository.findById(1L)).thenReturn(Optional.of(conversation));
        SendMessageRequest request = new SendMessageRequest();
        request.setBody("Hello");

        assertThatThrownBy(() -> conversationService.sendMessage(1L, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("closed");
        verify(messageRepository, never()).save(any(Message.class));
    }
}
