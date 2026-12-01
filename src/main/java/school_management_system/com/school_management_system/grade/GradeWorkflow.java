package school_management_system.com.school_management_system.grade;

import school_management_system.com.school_management_system.notification.NotificationText;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.notification.NotificationService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;

/**
 * The school's publishing rule and the record of every change.
 * {@code app.grades.initial-status=DRAFT} makes review compulsory.
 */
@Component
public class GradeWorkflow {

    private final boolean reviewRequired;
    private final GradeHistoryRepository historyRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;
    private final NotificationService notificationService;

    public GradeWorkflow(
            @Value("${app.grades.initial-status:PUBLISHED}") GradeStatus initialStatus,
            GradeHistoryRepository historyRepository,
            CurrentUserProvider currentUserProvider,
            Clock clock,
            NotificationService notificationService) {
        if (initialStatus != GradeStatus.DRAFT && initialStatus != GradeStatus.PUBLISHED) {
            throw new IllegalStateException("app.grades.initial-status must be DRAFT or PUBLISHED");
        }
        this.reviewRequired = initialStatus == GradeStatus.DRAFT;
        this.historyRepository = historyRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
        this.notificationService = notificationService;
    }

    boolean reviewRequired() {
        return reviewRequired;
    }

    /** Call after the grade has been changed, passing what it was before. */
    void record(Grade grade, GradeAction action, Integer oldScore, GradeStatus oldStatus, String reason) {
        GradeHistoryEntry entry = new GradeHistoryEntry();
        entry.setGradeId(grade.getId());
        entry.setEnrollmentId(grade.getEnrollment().getId());
        entry.setAction(action);
        entry.setOldScore(oldScore);
        entry.setNewScore(action == GradeAction.DELETED ? null : grade.getScore());
        entry.setOldStatus(oldStatus);
        entry.setNewStatus(action == GradeAction.DELETED ? null : grade.getStatus());
        entry.setReason(reason);
        entry.setChangedBy(currentUserProvider.getUserIdOrNull());
        entry.setChangedAt(LocalDateTime.now(clock));
        historyRepository.save(entry);
    }

    /** Tells whoever entered the grade why it came back. */
    void notifyReturned(Grade grade, String reason) {
        Long self = currentUserProvider.getUserIdOrNull();
        historyRepository.findByGradeIdOrderByIdAsc(grade.getId()).stream()
                .filter(entry -> entry.getAction() == GradeAction.CREATED)
                .map(GradeHistoryEntry::getChangedBy)
                .filter(author -> author != null && !author.equals(self))
                .findFirst()
                .ifPresent(author -> notificationService.notify(author, NotificationType.GRADE_RETURNED,
                        "A " + grade.getExamType() + " grade for " + grade.getEnrollment().getStudent().getFirstName()
                                + " " + grade.getEnrollment().getStudent().getLastName()
                                + " was returned for correction." + NotificationText.reason(reason, 300)));
    }

    void markPublished(Grade grade) {
        grade.setStatus(GradeStatus.PUBLISHED);
        grade.setPublishedAt(LocalDateTime.now(clock));
        grade.setPublishedBy(currentUserProvider.getUserIdOrNull());
    }

    List<GradeHistoryResponse> historyOf(Long gradeId) {
        return historyRepository.findByGradeIdOrderByIdAsc(gradeId).stream()
                .map(entry -> new GradeHistoryResponse(entry.getAction(), entry.getOldScore(), entry.getNewScore(),
                        entry.getOldStatus(), entry.getNewStatus(), entry.getReason(), entry.getChangedBy(),
                        entry.getChangedAt()))
                .toList();
    }
}
