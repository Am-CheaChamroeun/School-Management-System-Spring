package school_management_system.com.school_management_system.notification;

import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.grade.GradePostedEvent;

/**
 * @Async here is the point: the HTTP response for "create grade" has already
 * gone out by the time this runs, on a separate thread. If the mail server
 * is down, Spring's default async exception handler just logs it - there's
 * no request left to fail.
 */
@Component
public class GradeNotificationListener {

    private final EmailService emailService;
    private final NotificationService notificationService;

    public GradeNotificationListener(EmailService emailService, NotificationService notificationService) {
        this.emailService = emailService;
        this.notificationService = notificationService;
    }

    @Async
    @EventListener
    public void onGradePosted(GradePostedEvent event) {
        String subject = "New grade posted: " + event.subjectName();
        String body = "Hi " + event.studentFirstName() + ",\n\n"
                + "A new " + event.examType() + " grade has been posted for " + event.subjectName() + ".\n"
                + "Score: " + event.score() + " (" + event.letterGrade() + ")\n"
                + "Date: " + event.examDate();

        emailService.send(event.studentEmail(), subject, body);

        if (event.studentUserId() != null) {
            notificationService.notify(event.studentUserId(), NotificationType.GRADE_POSTED, body);
        }
    }
}
