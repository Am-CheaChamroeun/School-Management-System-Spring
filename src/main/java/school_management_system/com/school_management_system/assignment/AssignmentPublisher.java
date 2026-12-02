package school_management_system.com.school_management_system.assignment;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;

@Component
public class AssignmentPublisher {

    private final EnrollmentRepository enrollmentRepository;
    private final NotificationService notificationService;
    private final Clock clock;

    public AssignmentPublisher(
            EnrollmentRepository enrollmentRepository, NotificationService notificationService, Clock clock) {
        this.enrollmentRepository = enrollmentRepository;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    /** Marks the assignment published and tells each enrolled student who can sign in, once. */
    public void publish(Assignment assignment) {
        assignment.setStatus(AssignmentStatus.PUBLISHED);
        assignment.setPublishedAt(LocalDateTime.now(clock));
        String message = "New assignment: " + assignment.getTitle() + ", due " + assignment.getDueDate();
        enrollmentRepository
                .findRecipientUserIds(assignment.getSubject().getId(), EnrollmentStatus.ACTIVE)
                .forEach(userId -> notificationService.notify(
                        userId, NotificationType.ASSIGNMENT_PUBLISHED, message));
    }
}
