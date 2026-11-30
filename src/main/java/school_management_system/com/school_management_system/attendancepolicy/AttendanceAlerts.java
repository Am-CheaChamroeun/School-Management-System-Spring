package school_management_system.com.school_management_system.attendancepolicy;

import school_management_system.com.school_management_system.notification.NotificationCategory;
import school_management_system.com.school_management_system.notification.NotificationMutes;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.attendance.Attendance;
import school_management_system.com.school_management_system.attendance.AttendanceMarkedEvent;
import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.notification.EmailOutbox;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.term.Term;

/**
 * Tells parents about absences, and parents and the homeroom teacher when a
 * threshold is reached. Runs in the transaction that records the attendance.
 */
@Component
public class AttendanceAlerts {

    // Entering old registers should not flood families with messages.
    private static final int NOTIFY_WITHIN_DAYS = 7;

    private final AttendancePolicies policies;
    private final AttendanceAlertRepository alertRepository;
    private final AttendanceRepository attendanceRepository;
    private final GuardianRepository guardianRepository;
    private final NotificationService notificationService;
    private final EmailOutbox emailOutbox;
    private final Clock clock;
    private final NotificationMutes mutes;

    public AttendanceAlerts(
            AttendancePolicies policies,
            AttendanceAlertRepository alertRepository,
            AttendanceRepository attendanceRepository,
            GuardianRepository guardianRepository,
            NotificationService notificationService,
            EmailOutbox emailOutbox,
            Clock clock,
            NotificationMutes mutes) {
        this.policies = policies;
        this.alertRepository = alertRepository;
        this.attendanceRepository = attendanceRepository;
        this.guardianRepository = guardianRepository;
        this.notificationService = notificationService;
        this.emailOutbox = emailOutbox;
        this.clock = clock;
        this.mutes = mutes;
    }

    @EventListener
    @Transactional
    public void onMarked(AttendanceMarkedEvent event) {
        AttendancePolicy policy = policies.current();
        // Students are locked in id order, so two class registers cannot deadlock.
        Map<Long, List<Attendance>> byStudent = event.records().stream().collect(Collectors.groupingBy(
                record -> record.getEnrollment().getStudent().getId(), TreeMap::new, Collectors.toList()));
        byStudent.forEach((studentId, records) -> {
            alertRepository.lockStudent(studentId);
            Student student = records.get(0).getEnrollment().getStudent();
            if (policy.isNotifyOnAbsence()) {
                records.forEach(record -> reportAbsence(student, record));
            }
            records.stream()
                    .map(record -> record.getEnrollment().getTerm())
                    .filter(Objects::nonNull)
                    .collect(Collectors.toMap(Term::getId, term -> term, (first, second) -> first))
                    .values()
                    .forEach(term -> {
                        checkThreshold(student, term, AttendanceStatus.ABSENT, policy.getAbsenceThreshold(),
                                "absences");
                        checkThreshold(student, term, AttendanceStatus.LATE, policy.getLateThreshold(),
                                "late arrivals");
                    });
        });
    }

    private void reportAbsence(Student student, Attendance record) {
        LocalDate date = record.getAttendanceDate();
        if (record.getStatus() != AttendanceStatus.ABSENT
                || date.isBefore(LocalDate.now(clock).minusDays(NOTIFY_WITHIN_DAYS))
                || alertRepository.claim(student.getId(), "ABSENCE", date.toString(), LocalDateTime.now(clock)) == 0) {
            return;
        }
        // One message a day, however many lessons were missed.
        tellGuardians(student, NotificationType.ABSENCE_RECORDED, "Absence recorded",
                student.getFirstName() + " " + student.getLastName() + " was marked absent on " + date + ".");
    }

    private void checkThreshold(
            Student student, Term term, AttendanceStatus status, Integer threshold, String what) {
        if (threshold == null) {
            return;
        }
        long total = attendanceRepository.countByEnrollment_Student_IdAndEnrollment_Term_IdAndStatus(
                student.getId(), term.getId(), status);
        if (total < threshold || alertRepository.claim(student.getId(), status.name() + "_THRESHOLD",
                "term-" + term.getId(), LocalDateTime.now(clock)) == 0) {
            return;
        }
        String message = student.getFirstName() + " " + student.getLastName() + " has reached " + total + " "
                + what + " in " + term.getName() + ".";
        tellGuardians(student, NotificationType.ATTENDANCE_THRESHOLD, "Attendance warning", message);
        ClassRoom classRoom = student.getClassRoom();
        if (classRoom != null && classRoom.getHomeroomTeacher() != null
                && classRoom.getHomeroomTeacher().getUser() != null) {
            notificationService.notify(classRoom.getHomeroomTeacher().getUser().getId(),
                    NotificationType.ATTENDANCE_THRESHOLD, message);
        }
    }

    private void tellGuardians(Student student, NotificationType type, String subject, String message) {
        for (Guardian guardian : guardianRepository.findByStudents_Id(student.getId())) {
            if (guardian.getUser() != null) {
                notificationService.notify(guardian.getUser().getId(), type, message);
            }
            if (!mutes.isEmailMuted(guardian.getUser(), NotificationCategory.ATTENDANCE)) {
                emailOutbox.enqueue(guardian.getEmail(), subject, message);
            }
        }
    }
}
