package school_management_system.com.school_management_system.notification;

import java.util.HashSet;
import java.util.Set;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.announcement.AnnouncementPublishedEvent;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserRepository;

/**
 * Async for the same reason as GradeNotificationListener, but it matters more
 * here: an EVERYONE announcement fans out to every account in the school,
 * which the admin shouldn't have to wait on before getting a response.
 */
@Component
public class AnnouncementNotificationListener {

    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final GuardianRepository guardianRepository;
    private final ClassRoomRepository classRoomRepository;

    public AnnouncementNotificationListener(
            NotificationService notificationService,
            UserRepository userRepository,
            StudentRepository studentRepository,
            GuardianRepository guardianRepository,
            ClassRoomRepository classRoomRepository) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.guardianRepository = guardianRepository;
        this.classRoomRepository = classRoomRepository;
    }

    // After the commit, so nobody hears about an announcement that was rolled back.
    @Async
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onAnnouncementPublished(AnnouncementPublishedEvent event) {
        Set<Long> recipientIds = resolveRecipientIds(event);
        recipientIds.remove(event.authorUserId());

        String message = "New announcement: " + event.title();
        for (Long recipientId : recipientIds) {
            notificationService.notify(recipientId, NotificationType.ANNOUNCEMENT_POSTED, message);
        }
    }

    //   ========================= Private Helper Methods ========================

    private Set<Long> resolveRecipientIds(AnnouncementPublishedEvent event) {
        return switch (event.audience()) {
            case EVERYONE -> userIdsOf(userRepository.findAll());
            case TEACHERS -> userIdsOf(userRepository.findByRole(Role.TEACHER));
            case STUDENTS -> userIdsOf(userRepository.findByRole(Role.STUDENT));
            case PARENTS -> userIdsOf(userRepository.findByRole(Role.PARENT));
            case CLASSROOM -> classRoomRecipientIds(event.classRoomId());
        };
    }

    // Everyone with a stake in one class: its students, their parents, and its homeroom teacher.
    private Set<Long> classRoomRecipientIds(Long classRoomId) {
        Set<Long> recipientIds = new HashSet<>();

        for (Student student : studentRepository.findByClassRoom_Id(classRoomId)) {
            addIfLinked(recipientIds, student.getUser());
        }
        for (Guardian guardian : guardianRepository.findByStudents_ClassRoom_Id(classRoomId)) {
            addIfLinked(recipientIds, guardian.getUser());
        }
        classRoomRepository.findById(classRoomId)
                .map(classRoom -> classRoom.getHomeroomTeacher())
                .ifPresent(teacher -> addIfLinked(recipientIds, teacher.getUser()));

        return recipientIds;
    }

    private Set<Long> userIdsOf(Iterable<User> users) {
        Set<Long> ids = new HashSet<>();
        users.forEach(user -> ids.add(user.getId()));
        return ids;
    }

    private void addIfLinked(Set<Long> recipientIds, User user) {
        if (user != null) {
            recipientIds.add(user.getId());
        }
    }
}
