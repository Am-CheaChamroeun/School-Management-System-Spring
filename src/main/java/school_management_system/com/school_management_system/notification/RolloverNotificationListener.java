package school_management_system.com.school_management_system.notification;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.rollover.RolloverCompletedEvent;

/**
 * @TransactionalEventListener instead of @EventListener: the rollover runs
 * inside a transaction, and a plain @EventListener would fire the moment the
 * event is published - before the commit. If the rollover then rolled back,
 * every family would already have been told about a promotion that never
 * happened. This waits until the commit has actually succeeded (AFTER_COMMIT
 * is the default phase), and @Async keeps hundreds of notifications off the
 * admin's request.
 */
@Component
public class RolloverNotificationListener {

    private final NotificationService notificationService;
    private final GuardianRepository guardianRepository;

    public RolloverNotificationListener(
            NotificationService notificationService,
            GuardianRepository guardianRepository) {
        this.notificationService = notificationService;
        this.guardianRepository = guardianRepository;
    }

    @Async
    @TransactionalEventListener
    public void onRolloverCompleted(RolloverCompletedEvent event) {
        for (RolloverCompletedEvent.Entry entry : event.entries()) {
            notifyStudentAndGuardians(entry);
        }
    }

    //   ========================= Private Helper Methods ========================

    private void notifyStudentAndGuardians(RolloverCompletedEvent.Entry entry) {
        boolean graduated = entry.newClassRoomName() == null;
        NotificationType type = graduated ? NotificationType.STUDENT_GRADUATED : NotificationType.STUDENT_PROMOTED;
        String message = graduated
                ? "Congratulations! " + entry.firstName() + " has graduated."
                : entry.firstName() + " has been promoted to " + entry.newClassRoomName() + " for the new school year.";

        if (entry.studentUserId() != null) {
            notificationService.notify(entry.studentUserId(), type, message);
        }
        for (Guardian guardian : guardianRepository.findByStudents_Id(entry.studentId())) {
            if (guardian.getUser() != null) {
                notificationService.notify(guardian.getUser().getId(), type, message);
            }
        }
    }
}
