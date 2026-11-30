package school_management_system.com.school_management_system.attendancesummary;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.attendance.Attendance;
import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendancepolicy.AttendancePolicies;
import school_management_system.com.school_management_system.attendancepolicy.AttendancePolicy;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.export.Csv;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.common.security.StudentAccessPolicy;
import school_management_system.com.school_management_system.common.security.TeacherRecordPolicy;
import school_management_system.com.school_management_system.holiday.Holiday;
import school_management_system.com.school_management_system.holiday.HolidayRepository;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermNotFoundException;
import school_management_system.com.school_management_system.term.TermRepository;

@Service
public class AttendanceSummaryServiceImpl implements AttendanceSummaryService {

    private static final long LONGEST_RANGE_DAYS = 366;

    private final AttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;
    private final ClassRoomRepository classRoomRepository;
    private final TermRepository termRepository;
    private final HolidayRepository holidayRepository;
    private final AttendancePolicies policies;
    private final CurrentUserProvider currentUserProvider;

    public AttendanceSummaryServiceImpl(
            AttendanceRepository attendanceRepository,
            StudentRepository studentRepository,
            ClassRoomRepository classRoomRepository,
            TermRepository termRepository,
            HolidayRepository holidayRepository,
            AttendancePolicies policies,
            CurrentUserProvider currentUserProvider) {
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
        this.classRoomRepository = classRoomRepository;
        this.termRepository = termRepository;
        this.holidayRepository = holidayRepository;
        this.policies = policies;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    @Transactional(readOnly = true)
    public StudentAttendanceSummary getSummary(Long studentId, LocalDate from, LocalDate to) {
        assertCanView(studentId);
        if (from == null || to == null) {
            Term current = termRepository.findByCurrentTrue().orElseThrow(
                    () -> ApiException.badRequest("There is no current term; give both from and to"));
            from = from != null ? from : current.getStartDate();
            to = to != null ? to : current.getEndDate();
        }
        assertRange(from, to);
        List<Attendance> records = visibleRecords(studentId, from, to);
        Map<Subject, List<Attendance>> bySubject = records.stream()
                .collect(Collectors.groupingBy(record -> record.getEnrollment().getSubject()));
        List<StudentAttendanceSummary.SubjectCounts> subjects = bySubject.entrySet().stream()
                .sorted(Comparator.comparing(entry -> entry.getKey().getName()))
                .map(entry -> new StudentAttendanceSummary.SubjectCounts(entry.getKey().getId(),
                        entry.getKey().getName(), AttendanceCounts.of(entry.getValue())))
                .toList();
        return new StudentAttendanceSummary(studentId, from, to, AttendanceCounts.of(records), subjects);
    }

    @Override
    @Transactional(readOnly = true)
    public AttendanceCalendar getCalendar(Long studentId, YearMonth month) {
        assertCanView(studentId);
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();
        Map<LocalDate, List<AttendanceCalendar.Lesson>> lessons = visibleRecords(studentId, from, to).stream()
                .collect(Collectors.groupingBy(Attendance::getAttendanceDate, TreeMap::new,
                        Collectors.mapping(record -> new AttendanceCalendar.Lesson(record.getId(),
                                record.getEnrollment().getSubject().getId(),
                                record.getEnrollment().getSubject().getName(), record.getStatus()),
                                Collectors.toList())));
        Map<LocalDate, String> holidays = new TreeMap<>();
        for (Holiday holiday : holidayRepository
                .findByStartDateLessThanEqualAndEndDateGreaterThanEqual(to, from)) {
            holiday.getStartDate().datesUntil(holiday.getEndDate().plusDays(1))
                    .filter(date -> !date.isBefore(from) && !date.isAfter(to))
                    .forEach(date -> holidays.put(date, holiday.getName()));
        }
        List<AttendanceCalendar.Day> days = Stream.concat(lessons.keySet().stream(), holidays.keySet().stream())
                .distinct()
                .sorted()
                .map(date -> new AttendanceCalendar.Day(
                        date, holidays.get(date), lessons.getOrDefault(date, List.of())))
                .toList();
        return new AttendanceCalendar(studentId, month.toString(), days);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AtRiskStudent> getAtRisk(Long termId) {
        if (!termRepository.existsById(termId)) {
            throw new TermNotFoundException(termId);
        }
        AttendancePolicy policy = policies.current();
        if (policy.getAbsenceThreshold() == null && policy.getLateThreshold() == null) {
            return List.of();
        }
        boolean everyone = !currentUserProvider.isTeacher();
        return attendanceRepository.findAtRisk(termId, everyone,
                        everyone ? -1L : currentUserProvider.getOwnTeacherId(),
                        limit(policy.getAbsenceThreshold()), limit(policy.getLateThreshold()))
                .stream()
                .map(row -> new AtRiskStudent(row.getStudentId(), row.getStudentNumber(),
                        row.getFirstName() + " " + row.getLastName(), row.getAbsences(), row.getLates()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportClassRoom(Long classRoomId, LocalDate from, LocalDate to) {
        ClassRoom classRoom = classRoomRepository.findById(classRoomId)
                .orElseThrow(() -> new ClassRoomNotFoundException(classRoomId));
        if (currentUserProvider.isTeacher() && !currentUserProvider.isHomeroomTeacherOf(classRoom)) {
            throw new AccessDeniedException("Only the homeroom teacher can export this class's attendance");
        }
        assertRange(from, to);
        Csv csv = new Csv("Date", "Student number", "First name", "Last name", "Subject", "Status");
        attendanceRepository
                .findByClassRoom_IdAndAttendanceDateBetweenOrderByAttendanceDateAscIdAsc(classRoomId, from, to)
                .forEach(record -> {
                    Student student = record.getEnrollment().getStudent();
                    csv.row(record.getAttendanceDate(), student.getStudentNumber(), student.getFirstName(),
                            student.getLastName(), record.getEnrollment().getSubject().getName(), record.getStatus());
                });
        return csv.toBytes();
    }

    //   ========================= Private Helper Methods ========================

    private void assertCanView(Long studentId) {
        if (!studentRepository.existsById(studentId)) {
            throw new StudentNotFoundException(studentId);
        }
        StudentAccessPolicy.assertCanView(currentUserProvider, studentId);
    }

    private List<Attendance> visibleRecords(Long studentId, LocalDate from, LocalDate to) {
        List<Attendance> records = attendanceRepository
                .findByEnrollment_Student_IdAndAttendanceDateBetweenOrderByAttendanceDateAscIdAsc(
                        studentId, from, to);
        if (!currentUserProvider.isTeacher()) {
            return records;
        }
        return records.stream()
                .filter(record -> TeacherRecordPolicy.canRead(currentUserProvider, record.getEnrollment()))
                .toList();
    }

    private void assertRange(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw ApiException.badRequest("from must not be after to");
        }
        if (ChronoUnit.DAYS.between(from, to) >= LONGEST_RANGE_DAYS) {
            throw ApiException.badRequest("The range can cover at most " + LONGEST_RANGE_DAYS + " days");
        }
    }

    private static long limit(Integer threshold) {
        return threshold != null ? threshold : Long.MAX_VALUE;
    }
}
