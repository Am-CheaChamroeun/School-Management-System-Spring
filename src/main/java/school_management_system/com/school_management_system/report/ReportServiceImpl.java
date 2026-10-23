package school_management_system.com.school_management_system.report;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.grade.Grade;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.subject.Subject;

@Service
public class ReportServiceImpl implements ReportService {

    private final ClassRoomRepository classRoomRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final GradeRepository gradeRepository;
    private final AttendanceRepository attendanceRepository;

    public ReportServiceImpl(
            ClassRoomRepository classRoomRepository,
            EnrollmentRepository enrollmentRepository,
            GradeRepository gradeRepository,
            AttendanceRepository attendanceRepository) {
        this.classRoomRepository = classRoomRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.gradeRepository = gradeRepository;
        this.attendanceRepository = attendanceRepository;
    }

    @Override
    public ClassPerformanceResponse getClassPerformance(Long classRoomId) {
        ClassRoom classRoom = classRoomRepository.findById(classRoomId)
                .orElseThrow(() -> new ClassRoomNotFoundException(classRoomId));

        List<Enrollment> enrollments = enrollmentRepository.findByStudent_ClassRoom_Id(classRoomId);

        Map<Long, Subject> subjectsById = new LinkedHashMap<>();
        Map<Long, List<Long>> enrollmentIdsBySubjectId = new LinkedHashMap<>();
        for (Enrollment enrollment : enrollments) {
            Subject subject = enrollment.getSubject();
            subjectsById.putIfAbsent(subject.getId(), subject);
            enrollmentIdsBySubjectId.computeIfAbsent(subject.getId(), id -> new ArrayList<>()).add(enrollment.getId());
        }

        List<Long> allEnrollmentIds = enrollments.stream().map(Enrollment::getId).toList();
        Map<Long, List<Grade>> gradesByEnrollmentId = allEnrollmentIds.isEmpty()
                ? Map.of()
                : gradeRepository.findByEnrollment_IdIn(allEnrollmentIds).stream()
                        .collect(Collectors.groupingBy(g -> g.getEnrollment().getId()));

        List<SubjectAverageScore> subjectAverages = subjectsById.values().stream()
                .map(subject -> buildSubjectAverage(subject, enrollmentIdsBySubjectId.get(subject.getId()), gradesByEnrollmentId))
                .toList();

        ClassPerformanceResponse response = new ClassPerformanceResponse();
        response.setClassRoomId(classRoom.getId());
        response.setClassRoomName(classRoom.getName());
        response.setSubjectAverages(subjectAverages);
        return response;
    }

    @Override
    public AttendanceSummaryResponse getAttendanceSummary(LocalDate from, LocalDate to) {
        List<ClassRoomAttendanceRate> rates = classRoomRepository.findAll().stream()
                .map(classRoom -> buildAttendanceRate(classRoom, from, to))
                .toList();

        AttendanceSummaryResponse response = new AttendanceSummaryResponse();
        response.setFrom(from);
        response.setTo(to);
        response.setClassRooms(rates);
        return response;
    }

    //   ========================= Private Helper Methods ========================

    private SubjectAverageScore buildSubjectAverage(
            Subject subject, List<Long> enrollmentIds, Map<Long, List<Grade>> gradesByEnrollmentId) {
        List<Grade> subjectGrades = enrollmentIds.stream()
                .flatMap(id -> gradesByEnrollmentId.getOrDefault(id, List.of()).stream())
                .toList();

        Double averageScore = subjectGrades.isEmpty()
                ? null
                : Math.round(subjectGrades.stream().mapToInt(Grade::getScore).average().orElse(0) * 100.0) / 100.0;

        return new SubjectAverageScore(subject.getId(), subject.getName(), averageScore, subjectGrades.size());
    }

    private ClassRoomAttendanceRate buildAttendanceRate(ClassRoom classRoom, LocalDate from, LocalDate to) {
        long total = attendanceRepository.countByEnrollment_Student_ClassRoom_IdAndAttendanceDateBetween(
                classRoom.getId(), from, to);

        Double rate = null;
        if (total > 0) {
            long present = attendanceRepository.countByEnrollment_Student_ClassRoom_IdAndAttendanceDateBetweenAndStatus(
                    classRoom.getId(), from, to, AttendanceStatus.PRESENT);
            rate = Math.round((present * 10000.0 / total)) / 100.0;
        }
        return new ClassRoomAttendanceRate(classRoom.getId(), classRoom.getName(), rate);
    }
}
