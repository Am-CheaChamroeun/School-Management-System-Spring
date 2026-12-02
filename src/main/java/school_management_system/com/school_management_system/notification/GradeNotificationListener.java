package school_management_system.com.school_management_system.notification;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.grade.GradePostedEvent;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.user.User;

/**
 * Runs after the grade is committed, on another thread. The in-app messages and
 * the queued email are saved together; the email itself is sent later by
 * {@link EmailOutbox}, so a mail server outage loses nothing.
 */
@Component
public class GradeNotificationListener {

    private final EmailOutbox emailOutbox;
    private final NotificationService notificationService;
    private final GuardianRepository guardianRepository;
    private final NotificationMutes mutes;

    public GradeNotificationListener(
            EmailOutbox emailOutbox,
            NotificationService notificationService,
            GuardianRepository guardianRepository,
            NotificationMutes mutes) {
        this.emailOutbox = emailOutbox;
        this.notificationService = notificationService;
        this.guardianRepository = guardianRepository;
        this.mutes = mutes;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onGradePosted(GradePostedEvent event) {
        String subject = (event.updated() ? "Grade updated: " : "New grade posted: ") + event.subjectName();
        String body = "Hi " + event.studentFirstName() + ",\n\n"
                + (event.updated() ? "The " : "A new ") + event.examType() + " grade "
                + (event.updated() ? "for " + event.subjectName() + " has been changed.\n"
                        : "has been posted for " + event.subjectName() + ".\n")
                + "Score: " + event.score() + " (" + event.letterGrade() + ")\n"
                + "Date: " + event.examDate();

        if (event.studentUserId() != null) {
            notificationService.notify(event.studentUserId(), NotificationType.GRADE_POSTED, body);
        }

        for (Guardian guardian : guardianRepository.findByStudents_Id(event.studentId())) {
            User user = guardian.getUser();
            if (user != null) {
                notificationService.notify(user.getId(), NotificationType.GRADE_POSTED, body);
            }
        }

        if (!mutes.isEmailMuted(event.studentUserId(), NotificationCategory.ACADEMIC)) {
            emailOutbox.enqueue(event.studentEmail(), subject, body);
        }
    }
}
