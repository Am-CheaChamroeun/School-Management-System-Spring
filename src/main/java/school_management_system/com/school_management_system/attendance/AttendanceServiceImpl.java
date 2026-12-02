package school_management_system.com.school_management_system.attendance;

import school_management_system.com.school_management_system.attendancepolicy.AttendancePolicies;
import org.springframework.context.ApplicationEventPublisher;
import java.util.OptionalInt;
import java.util.Optional;
import school_management_system.com.school_management_system.schedule.SubstituteAccess;
import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import java.util.Collection;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.TeacherRecordPolicy;
import school_management_system.com.school_management_system.holiday.HolidayRepository;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentNotFoundException;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.teacher.SubjectSummary;

@Service
public class AttendanceServiceImpl implements AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CurrentUserProvider currentUserProvider;
    private final HolidayRepository holidayRepository;
    private final Clock clock;
    private final AcademicYearGuard academicYearGuard;
    private final SubstituteAccess substituteAccess;
    private final AttendanceJournal journal;
    private final AttendancePolicies policies;
    private final ApplicationEventPublisher eventPublisher;

    public AttendanceServiceImpl(
            AttendanceRepository attendanceRepository,
            EnrollmentRepository enrollmentRepository,
            CurrentUserProvider currentUserProvider,
            HolidayRepository holidayRepository,
            Clock clock,
            AcademicYearGuard academicYearGuard,
            SubstituteAccess substituteAccess,
            AttendanceJournal journal,
            AttendancePolicies policies,
            ApplicationEventPublisher eventPublisher) {
        this.attendanceRepository = attendanceRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.currentUserProvider = currentUserProvider;
        this.holidayRepository = holidayRepository;
        this.clock = clock;
        this.academicYearGuard = academicYearGuard;
        this.substituteAccess = substituteAccess;
        this.journal = journal;
        this.policies = policies;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public AttendanceResponse create(AttendanceRequest request) {
        Enrollment enrollment = findEnrollment(request.getEnrollmentId());
        assertTeacherCanRecord(enrollment, request.getAttendanceDate());
        assertValidDate(enrollment, request.getAttendanceDate());
        assertNotAlreadyMarked(enrollment.getId(), request.getAttendanceDate());

        Attendance attendance = new Attendance();
        attendance.setEnrollment(enrollment);
        attendance.setClassRoom(enrollment.getStudent().getClassRoom());
        attendance.setAttendanceDate(request.getAttendanceDate());
        attendance.setStatus(request.getStatus());

        Attendance saved = attendanceRepository.save(attendance);
        announce(List.of(saved));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public List<AttendanceResponse> createBulk(BulkAttendanceRequest request) {
        List<Long> enrollmentIds = request.getEntries().stream()
                .map(BulkAttendanceEntry::getEnrollmentId)
                .toList();
        Map<Long, Enrollment> enrollmentsById = findEnrollments(enrollmentIds);
        assertSingleSubject(enrollmentsById.values());
        if (enrollmentsById.size() != enrollmentIds.size()) {
            throw ApiException.badRequest("Each enrollment may appear only once");
        }
        enrollmentsById.values()
                .forEach(enrollment -> assertTeacherCanRecord(enrollment, request.getAttendanceDate()));
        enrollmentsById.values().forEach(enrollment -> {
            assertValidDate(enrollment, request.getAttendanceDate());
            assertNotAlreadyMarked(enrollment.getId(), request.getAttendanceDate());
        });

        List<Attendance> attendances = request.getEntries().stream()
                .map(entry -> {
                    Attendance attendance = new Attendance();
                    Enrollment enrollment = enrollmentsById.get(entry.getEnrollmentId());
                    attendance.setEnrollment(enrollment);
                    attendance.setClassRoom(enrollment.getStudent().getClassRoom());
                    attendance.setAttendanceDate(request.getAttendanceDate());
                    attendance.setStatus(entry.getStatus());
                    return attendance;
                })
                .toList();

        List<Attendance> saved = attendanceRepository.saveAll(attendances);
        announce(saved);
        return saved.stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AttendanceResponse getById(Long id) {
        Attendance attendance = attendanceRepository.findById(id)
                .orElseThrow(() -> new AttendanceNotFoundException(id));
        assertCanAccess(attendance.getEnrollment().getStudent().getId());
        TeacherRecordPolicy.assertCanRead(currentUserProvider, attendance.getEnrollment());
        return toResponse(attendance);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AttendanceResponse> getAll(int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by("id"));
        Page<Attendance> attendancePage;
        if (currentUserProvider.isStudent()) {
            attendancePage = attendanceRepository.findByEnrollment_Student_Id(currentUserProvider.getOwnStudentId(), pageable);
        } else if (currentUserProvider.isParent()) {
            attendancePage = attendanceRepository.findByEnrollment_Student_IdIn(currentUserProvider.getOwnStudentIds(), pageable);
        } else if (currentUserProvider.isTeacher()) {
            attendancePage = attendanceRepository.findVisibleToTeacher(
                    currentUserProvider.getOwnTeacherId(), currentUserProvider.isSubjectWideTeacherScope(),
                    LocalDate.now(clock), pageable);
        } else {
            attendancePage = attendanceRepository.findAll(pageable);
        }
        Page<AttendanceResponse> responsePage = attendancePage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    @Transactional
    public AttendanceResponse update(Long id, AttendanceRequest request) {
        Attendance attendance = attendanceRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AttendanceNotFoundException(id));

        // Authorize against the stored record, never against what the caller sent.
        assertTeacherCanRecord(attendance.getEnrollment(), attendance.getAttendanceDate());
        Enrollment enrollment = findEnrollment(request.getEnrollmentId());
        if (!enrollment.getId().equals(attendance.getEnrollment().getId())) {
            throw ApiException.badRequest("Attendance cannot be moved to another enrollment");
        }
        // An unchanged historical date is accepted even if today's rules would reject it.
        if (!request.getAttendanceDate().equals(attendance.getAttendanceDate())) {
            assertTeacherCanRecord(enrollment, request.getAttendanceDate());
            assertValidDate(enrollment, request.getAttendanceDate());
            assertNotAlreadyMarked(enrollment.getId(), request.getAttendanceDate());
        }

        LocalDate oldDate = attendance.getAttendanceDate();
        AttendanceStatus oldStatus = attendance.getStatus();
        boolean changed = !request.getAttendanceDate().equals(oldDate) || request.getStatus() != oldStatus;
        if (changed) {
            assertStillEditable(oldDate);
        }

        attendance.setAttendanceDate(request.getAttendanceDate());
        attendance.setStatus(request.getStatus());

        Attendance saved = attendanceRepository.save(attendance);
        if (changed) {
            journal.changed(saved, AttendanceAction.UPDATED, oldDate, oldStatus, null);
            announce(List.of(saved));
        }
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        attendanceRepository.findByIdForUpdate(id).ifPresent(attendance -> {
            academicYearGuard.assertOpen(attendance.getEnrollment().getTerm());
            journal.deleted(attendance);
            eventPublisher.publishEvent(new AttendanceDeletedEvent(id));
        });
        attendanceRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceHistoryResponse> getHistory(Long id) {
        Optional<Attendance> attendance = attendanceRepository.findById(id);
        if (currentUserProvider.isTeacher()) {
            // The history of a deleted record is for administrators.
            Attendance existing = attendance.orElseThrow(() -> new AttendanceNotFoundException(id));
            TeacherRecordPolicy.assertCanRead(currentUserProvider, existing.getEnrollment());
        }
        List<AttendanceHistoryResponse> history = journal.historyOf(id);
        if (attendance.isEmpty() && history.isEmpty()) {
            throw new AttendanceNotFoundException(id);
        }
        return history;
    }

    //   ========================= Private Helper Methods ========================

    private void assertCanAccess(Long studentId) {
        if (currentUserProvider.isStudent() && !studentId.equals(currentUserProvider.getOwnStudentId())) {
            throw new AccessDeniedException("Students can only access their own attendance records");
        }
        if (currentUserProvider.isParent() && !currentUserProvider.getOwnStudentIds().contains(studentId)) {
            throw new AccessDeniedException("Parents can only access their own children's attendance records");
        }
    }

    private void assertTeacherCanRecord(Enrollment enrollment, LocalDate date) {
        academicYearGuard.assertOpen(enrollment.getTerm());
        if (currentUserProvider.isTeacher()
                && substituteAccess.covers(currentUserProvider.getOwnTeacherId(), enrollment, date)) {
            return;
        }
        TeacherRecordPolicy.assertCanRecord(currentUserProvider, enrollment, "mark attendance");
    }

    private void assertStillEditable(LocalDate recordedFor) {
        if (!currentUserProvider.isTeacher()) {
            return;
        }
        OptionalInt window = policies.teacherEditWindowDays();
        if (window.isPresent() && recordedFor.isBefore(LocalDate.now(clock).minusDays(window.getAsInt()))) {
            throw ApiException.conflict("This record is too old to change directly; request a correction instead");
        }
    }

    private void announce(List<Attendance> records) {
        List<Attendance> noteworthy = records.stream()
                .filter(record -> record.getStatus() == AttendanceStatus.ABSENT
                        || record.getStatus() == AttendanceStatus.LATE)
                .toList();
        if (!noteworthy.isEmpty()) {
            eventPublisher.publishEvent(new AttendanceMarkedEvent(noteworthy));
        }
    }

    private void assertValidDate(Enrollment enrollment, LocalDate date) {
        if (date.isAfter(LocalDate.now(clock))) {
            throw ApiException.badRequest("Attendance cannot be recorded for a future date");
        }
        Term term = enrollment.getTerm();
        if (term != null && (date.isBefore(term.getStartDate()) || date.isAfter(term.getEndDate()))) {
            throw ApiException.badRequest("The date is outside the enrollment's term");
        }
        if (holidayRepository.existsByStartDateLessThanEqualAndEndDateGreaterThanEqual(date, date)) {
            throw ApiException.badRequest("Attendance cannot be recorded on a holiday");
        }
    }

    private void assertNotAlreadyMarked(Long enrollmentId, LocalDate date) {
        if (attendanceRepository.existsByEnrollment_IdAndAttendanceDate(enrollmentId, date)) {
            throw ApiException.conflict("Attendance is already recorded for this enrollment and date");
        }
    }

    private Enrollment findEnrollment(Long enrollmentId) {
        return enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new EnrollmentNotFoundException(enrollmentId));
    }

    private Map<Long, Enrollment> findEnrollments(List<Long> enrollmentIds) {
        List<Enrollment> enrollments = enrollmentRepository.findAllById(enrollmentIds);
        if (enrollments.size() != enrollmentIds.stream().distinct().count()) {
            Set<Long> foundIds = enrollments.stream().map(Enrollment::getId).collect(Collectors.toSet());
            Long missingId = enrollmentIds.stream().filter(id -> !foundIds.contains(id)).findFirst().orElseThrow();
            throw new EnrollmentNotFoundException(missingId);
        }
        return enrollments.stream().collect(Collectors.toMap(Enrollment::getId, enrollment -> enrollment));
    }

    private void assertSingleSubject(Collection<Enrollment> enrollments) {
        Set<Long> subjectIds = enrollments.stream().map(e -> e.getSubject().getId()).collect(Collectors.toSet());
        if (subjectIds.size() != 1) {
            throw new BulkAttendanceSubjectMismatchException();
        }
    }

    private AttendanceResponse toResponse(Attendance attendance) {
        AttendanceResponse response = new AttendanceResponse();
        response.setId(attendance.getId());

        Enrollment enrollment = attendance.getEnrollment();
        response.setEnrollmentId(enrollment.getId());

        Student student = enrollment.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        Subject subject = enrollment.getSubject();
        response.setSubject(new SubjectSummary(subject.getId(), subject.getName()));

        response.setAttendanceDate(attendance.getAttendanceDate());
        response.setStatus(attendance.getStatus());
        return response;
    }
}
