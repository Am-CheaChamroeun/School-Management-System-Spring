package school_management_system.com.school_management_system.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserRepository;

/**
 * Proves the unread-count queries against a real Postgres - the service test
 * mocks MessageRepository, so it can't catch a wrong JPQL condition.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class MessageRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private GuardianRepository guardianRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private UserRepository userRepository;

    private Student student;
    private Guardian guardian;
    private Teacher teacher;
    private User parentUser;
    private User teacherUser;
    private final LocalDateTime start = LocalDateTime.of(2026, 10, 1, 9, 0);

    @BeforeEach
    void setUp() {
        parentUser = saveUser(Role.PARENT);
        teacherUser = saveUser(Role.TEACHER);

        Student newStudent = new Student();
        newStudent.setFirstName("Olivia");
        newStudent.setLastName("Harris");
        newStudent.setEmail("olivia." + UUID.randomUUID() + "@student.school.edu");
        student = studentRepository.save(newStudent);

        Guardian newGuardian = new Guardian();
        newGuardian.setFirstName("Emma");
        newGuardian.setLastName("Harris");
        newGuardian.setEmail("emma." + UUID.randomUUID() + "@mail.com");
        guardian = guardianRepository.save(newGuardian);

        Teacher newTeacher = new Teacher();
        newTeacher.setFirstName("Daniel");
        newTeacher.setLastName("Lee");
        newTeacher.setEmail("daniel." + UUID.randomUUID() + "@school.edu");
        teacher = teacherRepository.save(newTeacher);
    }

    private User saveUser(Role role) {
        User user = new User();
        user.setEmail(role.name().toLowerCase() + "." + UUID.randomUUID() + "@school.local");
        user.setPasswordHash("hash");
        user.setRole(role);
        user.setCreatedAt(LocalDateTime.now());
        return userRepository.save(user);
    }

    private Conversation saveConversation(LocalDateTime guardianLastReadAt, LocalDateTime teacherLastReadAt) {
        Conversation conversation = new Conversation();
        conversation.setStudent(student);
        conversation.setGuardian(guardian);
        conversation.setTeacher(teacher);
        conversation.setSubject("Homework");
        conversation.setCreatedAt(start);
        conversation.setLastMessageAt(start.plusHours(3));
        conversation.setGuardianLastReadAt(guardianLastReadAt);
        conversation.setTeacherLastReadAt(teacherLastReadAt);
        return conversationRepository.save(conversation);
    }

    private void saveMessage(Conversation conversation, User sender, LocalDateTime sentAt) {
        Message message = new Message();
        message.setConversation(conversation);
        message.setSenderRole(sender.getRole());
        message.setSenderUserId(sender.getId());
        message.setBody("Hello");
        message.setSentAt(sentAt);
        messageRepository.save(message);
    }

    private Map<Long, Long> asMap(List<UnreadCount> counts) {
        return counts.stream().collect(Collectors.toMap(UnreadCount::getConversationId, UnreadCount::getUnreadCount));
    }

    @Test
    void shouldCountOnlyMessagesAfterEachSidesReadMarker() {
        // Parent sent at 09:00 (their marker moved to 09:00); teacher replied twice after that.
        Conversation conversation = saveConversation(start, start.plusHours(1));
        saveMessage(conversation, parentUser, start);
        saveMessage(conversation, teacherUser, start.plusHours(2));
        saveMessage(conversation, teacherUser, start.plusHours(3));

        Map<Long, Long> forGuardian = asMap(messageRepository.countUnreadForGuardian(List.of(conversation.getId())));
        Map<Long, Long> forTeacher = asMap(messageRepository.countUnreadForTeacher(List.of(conversation.getId())));

        assertThat(forGuardian).containsEntry(conversation.getId(), 2L);
        // Teacher's marker (10:00) is before their own 11:00/12:00 messages here only because this
        // test sets markers by hand - the service always moves the sender's marker when sending.
        assertThat(forTeacher).containsEntry(conversation.getId(), 2L);
    }

    @Test
    void shouldCountEverythingWhenNeverRead() {
        Conversation conversation = saveConversation(null, null);
        saveMessage(conversation, teacherUser, start);

        assertThat(asMap(messageRepository.countUnreadForGuardian(List.of(conversation.getId()))))
                .containsEntry(conversation.getId(), 1L);
    }

    @Test
    void shouldLeaveFullyReadConversationsOutOfResult() {
        Conversation conversation = saveConversation(start.plusHours(5), start.plusHours(5));
        saveMessage(conversation, teacherUser, start);

        assertThat(messageRepository.countUnreadForGuardian(List.of(conversation.getId()))).isEmpty();
    }
}
