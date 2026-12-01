package school_management_system.com.school_management_system.messaging;

import java.time.LocalDate;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianNotFoundException;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.guardian.GuardianSummary;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.timetable.Timetable;
import school_management_system.com.school_management_system.timetable.TimetableRepository;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;

@Service
public class ConversationServiceImpl implements ConversationService {

    private static final Sort INBOX_ORDER = Sort.by(Sort.Order.desc("lastMessageAt"), Sort.Order.desc("id"));
    private static final Sort NEWEST_MESSAGE_FIRST = Sort.by(Sort.Order.desc("sentAt"), Sort.Order.desc("id"));

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final GuardianRepository guardianRepository;
    private final TimetableRepository timetableRepository;
    private final CurrentUserProvider currentUserProvider;
    private final NotificationService notificationService;
    private final Clock clock;

    public ConversationServiceImpl(
            ConversationRepository conversationRepository,
            MessageRepository messageRepository,
            StudentRepository studentRepository,
            TeacherRepository teacherRepository,
            GuardianRepository guardianRepository,
            TimetableRepository timetableRepository,
            CurrentUserProvider currentUserProvider,
            NotificationService notificationService,
            Clock clock) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.guardianRepository = guardianRepository;
        this.timetableRepository = timetableRepository;
        this.currentUserProvider = currentUserProvider;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    // @Transactional: a conversation is never saved without its first message.
    @Override
    @Transactional
    public ConversationResponse start(StartConversationRequest request) {
        Student student = findStudent(request.getStudentId());

        Conversation conversation = new Conversation();
        conversation.setStudent(student);
        if (currentUserProvider.isParent()) {
            conversation.setGuardian(findGuardian(currentUserProvider.getOwnGuardianId()));
            conversation.setTeacher(resolveTeacherForParent(request, student));
        } else {
            conversation.setTeacher(findTeacher(currentUserProvider.getOwnTeacherId()));
            conversation.setGuardian(resolveGuardianForTeacher(request, student));
        }
        conversation.setSubject(request.getSubject());
        LocalDateTime now = LocalDateTime.now();
        conversation.setCreatedAt(now);
        // Required by the database, and the identity key makes save() insert at once.
        conversation.setLastMessageAt(now);

        Conversation saved = conversationRepository.save(conversation);
        addMessage(saved, request.getBody());
        return toResponse(saved, 0);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ConversationResponse> getMine(int page, int size) {
        Pageable pageable = Paging.of(page, size, INBOX_ORDER);
        Page<Conversation> conversationPage;
        if (currentUserProvider.isParent()) {
            conversationPage = conversationRepository.findByGuardian_IdAndStudent_IdIn(
                    currentUserProvider.getOwnGuardianId(), currentUserProvider.getOwnStudentIds(), pageable);
        } else if (currentUserProvider.isTeacher()) {
            Long teacherId = currentUserProvider.getOwnTeacherId();
            conversationPage = conversationRepository.findByTeacher_IdAndStudent_IdIn(
                    teacherId, studentsTaughtBy(teacherId), pageable);
        } else {
            conversationPage = conversationRepository.findAll(pageable);
        }

        Map<Long, Long> unreadByConversation = countUnread(conversationPage.getContent());
        return PageResponse.from(conversationPage.map(conversation ->
                toResponse(conversation, unreadByConversation.getOrDefault(conversation.getId(), 0L))));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TeacherSummary> getContacts(Long studentId) {
        if (!currentUserProvider.getOwnStudentIds().contains(studentId)) {
            throw new AccessDeniedException("You can only see teachers of your own children");
        }
        ClassRoom classRoom = findStudent(studentId).getClassRoom();
        if (classRoom == null) {
            return List.of();
        }

        // LinkedHashMap keyed by id: one entry per teacher, homeroom teacher first.
        Map<Long, Teacher> teachers = new LinkedHashMap<>();
        if (classRoom.getHomeroomTeacher() != null) {
            teachers.put(classRoom.getHomeroomTeacher().getId(), classRoom.getHomeroomTeacher());
        }
        for (Timetable slot : timetableRepository.findByClassRoomId(classRoom.getId())) {
            if (slot.getTeacher() != null && slot.isInForceOn(LocalDate.now(clock))) {
                teachers.putIfAbsent(slot.getTeacher().getId(), slot.getTeacher());
            }
        }
        return teachers.values().stream().map(this::summaryOf).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> getMessages(Long conversationId, int page, int size) {
        Conversation conversation = findConversation(conversationId);
        if (!isAdmin()) {
            assertIsParticipant(conversation);
        }

        Long myUserId = currentUserProvider.getPrincipal().getId();
        Page<Message> messagePage = messageRepository.findByConversation_Id(
                conversationId, Paging.of(page, size, NEWEST_MESSAGE_FIRST));
        return PageResponse.from(messagePage.map(message -> toResponse(message, myUserId)));
    }

    @Override
    @Transactional
    public MessageResponse sendMessage(Long conversationId, SendMessageRequest request) {
        Conversation conversation = findConversation(conversationId);
        assertIsParticipant(conversation);
        assertOtherSideStillConnected(conversation);

        Message saved = addMessage(conversation, request.getBody());
        return toResponse(saved, currentUserProvider.getPrincipal().getId());
    }

    @Override
    @Transactional
    public void markAsRead(Long conversationId) {
        Conversation conversation = findConversation(conversationId);
        assertIsParticipant(conversation);

        moveMyReadMarker(conversation, LocalDateTime.now());
        conversationRepository.save(conversation);
    }

    //   ========================= Private Helper Methods ========================

    // Saves the message, bumps the conversation's lastMessageAt, and moves the
    // sender's own read marker to it - which is what lets the unread queries
    // ignore your own messages without checking who sent them.
    private Message addMessage(Conversation conversation, String body) {
        LocalDateTime now = LocalDateTime.now();

        Message message = new Message();
        message.setConversation(conversation);
        message.setSenderRole(currentUserProvider.getPrincipal().getRole());
        message.setSenderUserId(currentUserProvider.getPrincipal().getId());
        message.setBody(body);
        message.setSentAt(now);
        Message saved = messageRepository.save(message);

        conversation.setLastMessageAt(now);
        moveMyReadMarker(conversation, now);
        conversationRepository.save(conversation);

        notifyOtherSide(conversation);
        return saved;
    }

    private void moveMyReadMarker(Conversation conversation, LocalDateTime readAt) {
        if (currentUserProvider.isParent()) {
            conversation.setGuardianLastReadAt(readAt);
        } else {
            conversation.setTeacherLastReadAt(readAt);
        }
    }

    private void notifyOtherSide(Conversation conversation) {
        User recipient = currentUserProvider.isParent()
                ? conversation.getTeacher().getUser()
                : conversation.getGuardian().getUser();
        if (recipient == null) {
            return;
        }
        String message = "New message about " + conversation.getStudent().getFirstName()
                + ": " + conversation.getSubject();
        notificationService.notify(recipient.getId(), NotificationType.NEW_MESSAGE, message);
    }

    private Teacher resolveTeacherForParent(StartConversationRequest request, Student student) {
        if (request.getTeacherId() == null) {
            throw new InvalidConversationRequestException("teacherId is required when a parent starts a conversation");
        }
        if (!currentUserProvider.getOwnStudentIds().contains(student.getId())) {
            throw new AccessDeniedException("You can only start conversations about your own children");
        }
        Teacher teacher = findTeacher(request.getTeacherId());
        if (!teachesStudent(teacher.getId(), student)) {
            throw new AccessDeniedException("You can only message teachers who teach your child");
        }
        return teacher;
    }

    private Guardian resolveGuardianForTeacher(StartConversationRequest request, Student student) {
        if (request.getGuardianId() == null) {
            throw new InvalidConversationRequestException("guardianId is required when a teacher starts a conversation");
        }
        if (!teachesStudent(currentUserProvider.getOwnTeacherId(), student)) {
            throw new AccessDeniedException("You can only message parents of students you teach");
        }
        if (!guardianRepository.existsByIdAndStudents_Id(request.getGuardianId(), student.getId())) {
            throw new InvalidConversationRequestException(
                    "Guardian " + request.getGuardianId() + " is not a guardian of student " + student.getId());
        }
        return findGuardian(request.getGuardianId());
    }

    // The same definition as teachesStudent, as a set for filtering lists.
    private Set<Long> studentsTaughtBy(Long teacherId) {
        return studentRepository.findIdsVisibleToTeacher(teacherId, false, LocalDate.now(clock));
    }

    // Nobody should be able to send a message that its recipient is no longer allowed to read.
    private void assertOtherSideStillConnected(Conversation conversation) {
        boolean connected = currentUserProvider.isParent()
                ? teachesStudent(conversation.getTeacher().getId(), conversation.getStudent())
                : guardianRepository.existsByIdAndStudents_Id(
                        conversation.getGuardian().getId(), conversation.getStudent().getId());
        if (!connected) {
            throw ApiException.conflict("This conversation is closed because the other person is no longer "
                    + "connected to this student");
        }
    }

    // "Teaches this child" = homeroom teacher of the child's class, or has a
    // timetable slot in it.
    private boolean teachesStudent(Long teacherId, Student student) {
        ClassRoom classRoom = student.getClassRoom();
        if (classRoom == null) {
            return false;
        }
        if (classRoom.getHomeroomTeacher() != null && classRoom.getHomeroomTeacher().getId().equals(teacherId)) {
            return true;
        }
        return timetableRepository.teachesClassOn(classRoom.getId(), teacherId, LocalDate.now(clock));
    }

    // Taking part once is not enough: the parent must still be linked to the child,
    // and the teacher must still teach them.
    private void assertIsParticipant(Conversation conversation) {
        boolean isParticipant = false;
        if (currentUserProvider.isParent()) {
            isParticipant = conversation.getGuardian().getId().equals(currentUserProvider.getOwnGuardianId())
                    && currentUserProvider.getOwnStudentIds().contains(conversation.getStudent().getId());
        } else if (currentUserProvider.isTeacher()) {
            isParticipant = conversation.getTeacher().getId().equals(currentUserProvider.getOwnTeacherId())
                    && teachesStudent(conversation.getTeacher().getId(), conversation.getStudent());
        }
        if (!isParticipant) {
            // 404 rather than 403, so nobody can probe which conversation ids exist.
            throw new ConversationNotFoundException(conversation.getId());
        }
    }

    private Map<Long, Long> countUnread(List<Conversation> conversations) {
        if (conversations.isEmpty() || isAdmin()) {
            return Map.of();
        }
        List<Long> ids = conversations.stream().map(Conversation::getId).toList();
        List<UnreadCount> counts = currentUserProvider.isParent()
                ? messageRepository.countUnreadForGuardian(ids)
                : messageRepository.countUnreadForTeacher(ids);
        return counts.stream().collect(Collectors.toMap(UnreadCount::getConversationId, UnreadCount::getUnreadCount));
    }

    private boolean isAdmin() {
        return currentUserProvider.getPrincipal().getRole() == Role.ADMIN;
    }

    private Conversation findConversation(Long id) {
        return conversationRepository.findById(id)
                .orElseThrow(() -> new ConversationNotFoundException(id));
    }

    private Student findStudent(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new StudentNotFoundException(id));
    }

    private Teacher findTeacher(Long id) {
        return teacherRepository.findById(id)
                .orElseThrow(() -> new TeacherNotFoundException(id));
    }

    private Guardian findGuardian(Long id) {
        return guardianRepository.findById(id)
                .orElseThrow(() -> new GuardianNotFoundException(id));
    }

    private TeacherSummary summaryOf(Teacher teacher) {
        return new TeacherSummary(teacher.getId(), teacher.getFirstName(), teacher.getLastName());
    }

    private ConversationResponse toResponse(Conversation conversation, long unreadCount) {
        ConversationResponse response = new ConversationResponse();
        response.setId(conversation.getId());

        Student student = conversation.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        Guardian guardian = conversation.getGuardian();
        response.setGuardian(new GuardianSummary(guardian.getId(), guardian.getFirstName(), guardian.getLastName()));

        response.setTeacher(summaryOf(conversation.getTeacher()));
        response.setSubject(conversation.getSubject());
        response.setCreatedAt(conversation.getCreatedAt());
        response.setLastMessageAt(conversation.getLastMessageAt());
        response.setUnreadCount(unreadCount);
        return response;
    }

    private MessageResponse toResponse(Message message, Long myUserId) {
        MessageResponse response = new MessageResponse();
        response.setId(message.getId());
        response.setSenderRole(message.getSenderRole());
        response.setSentByMe(message.getSenderUserId().equals(myUserId));
        response.setBody(message.getBody());
        response.setSentAt(message.getSentAt());
        return response;
    }
}
