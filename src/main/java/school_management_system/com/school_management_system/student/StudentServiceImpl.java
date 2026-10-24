package school_management_system.com.school_management_system.student;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.grade.Grade;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.grade.GradeResponse;
import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceRepository;
import school_management_system.com.school_management_system.invoice.InvoiceResponse;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.SubjectSummary;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.timetable.Timetable;
import school_management_system.com.school_management_system.timetable.TimetableRepository;
import school_management_system.com.school_management_system.timetable.TimetableResponse;

@Service
public class StudentServiceImpl implements StudentService {

    private static final Set<InvoiceStatus> OUTSTANDING_STATUSES =
            Set.of(InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID, InvoiceStatus.OVERDUE);
    private static final int RECENT_GRADES_LIMIT = 5;

    private final StudentRepository studentRepository;
    private final ClassRoomRepository classRoomRepository;
    private final CurrentUserProvider currentUserProvider;
    private final TimetableRepository timetableRepository;
    private final GradeRepository gradeRepository;
    private final AttendanceRepository attendanceRepository;
    private final InvoiceRepository invoiceRepository;

    public StudentServiceImpl(
            StudentRepository studentRepository,
            ClassRoomRepository classRoomRepository,
            CurrentUserProvider currentUserProvider,
            TimetableRepository timetableRepository,
            GradeRepository gradeRepository,
            AttendanceRepository attendanceRepository,
            InvoiceRepository invoiceRepository) {
        this.studentRepository = studentRepository;
        this.classRoomRepository = classRoomRepository;
        this.currentUserProvider = currentUserProvider;
        this.timetableRepository = timetableRepository;
        this.gradeRepository = gradeRepository;
        this.attendanceRepository = attendanceRepository;
        this.invoiceRepository = invoiceRepository;
    }

    @Override
    public StudentResponse create(StudentRequest request) {
        Student student = new Student();
        student.setFirstName(request.getFirstName());
        student.setLastName(request.getLastName());
        student.setEmail(request.getEmail());
        student.setDateOfBirth(request.getDateOfBirth());
        student.setPhoneNumber(request.getPhoneNumber());
        student.setClassRoom(resolveClassRoom(request.getClassRoomId()));

        Student saved = studentRepository.save(student);
        return toResponse(saved);
    }

    @Override
    public StudentResponse getById(Long id) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new StudentNotFoundException(id));
        assertCanAccess(id);
        return toResponse(student);
    }

    @Override
    public PageResponse<StudentResponse> getAll(StudentStatus status, int page, int size) {
        Page<Student> studentPage = studentRepository.findByStatus(status, PageRequest.of(page - 1, size));
        Page<StudentResponse> responsePage = studentPage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public StudentMeResponse getMe() {
        Long studentId = currentUserProvider.getOwnStudentId();
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
        return buildMeResponse(student);
    }

    @Override
    public StudentResponse updateOwnPhoneNumber(UpdateOwnPhoneNumberRequest request) {
        Long studentId = currentUserProvider.getOwnStudentId();
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));

        student.setPhoneNumber(request.getPhoneNumber());

        Student saved = studentRepository.save(student);
        return toResponse(saved);
    }

    @Override
    public StudentMeResponse getSummaryForGuardian(Long studentId) {
        if (!currentUserProvider.getOwnStudentIds().contains(studentId)) {
            throw new AccessDeniedException("Parents can only view their own children's summaries");
        }

        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
        return buildMeResponse(student);
    }

    @Override
    public StudentResponse update(Long id, StudentRequest request) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new StudentNotFoundException(id));

        student.setFirstName(request.getFirstName());
        student.setLastName(request.getLastName());
        student.setEmail(request.getEmail());
        student.setDateOfBirth(request.getDateOfBirth());
        student.setPhoneNumber(request.getPhoneNumber());
        student.setClassRoom(resolveClassRoom(request.getClassRoomId()));

        Student saved = studentRepository.save(student);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        studentRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private void assertCanAccess(Long studentId) {
        if (currentUserProvider.isStudent() && !studentId.equals(currentUserProvider.getOwnStudentId())) {
            throw new AccessDeniedException("Students can only access their own profile");
        }
        if (currentUserProvider.isParent() && !currentUserProvider.getOwnStudentIds().contains(studentId)) {
            throw new AccessDeniedException("Parents can only access their own children's profiles");
        }
    }

    private ClassRoom resolveClassRoom(Long classRoomId) {
        if (classRoomId == null) {
            return null;
        }
        return classRoomRepository.findById(classRoomId)
                .orElseThrow(() -> new ClassRoomNotFoundException(classRoomId));
    }

    private StudentMeResponse buildMeResponse(Student student) {
        Long studentId = student.getId();
        StudentMeResponse response = new StudentMeResponse();
        response.setProfile(toResponse(student));
        response.setWeeklyTimetable(buildWeeklyTimetable(student));
        response.setRecentGrades(buildRecentGrades(studentId));
        response.setAttendanceRate(computeAttendanceRate(studentId));
        response.setOutstandingInvoices(buildOutstandingInvoices(studentId));
        return response;
    }

    private List<TimetableResponse> buildWeeklyTimetable(Student student) {
        ClassRoom classRoom = student.getClassRoom();
        if (classRoom == null) {
            return List.of();
        }
        return timetableRepository.findByClassRoomId(classRoom.getId()).stream()
                .sorted(Comparator
                        .comparing((Timetable t) -> t.getDayOfWeek().getValue())
                        .thenComparing(Timetable::getStartTime))
                .map(this::toTimetableResponse)
                .toList();
    }

    private List<GradeResponse> buildRecentGrades(Long studentId) {
        Pageable pageable = PageRequest.of(0, RECENT_GRADES_LIMIT, Sort.by(Sort.Direction.DESC, "examDate"));
        return gradeRepository.findByEnrollment_Student_Id(studentId, pageable).stream()
                .map(this::toGradeResponse)
                .toList();
    }

    private Double computeAttendanceRate(Long studentId) {
        long total = attendanceRepository.countByEnrollment_Student_Id(studentId);
        if (total == 0) {
            return null;
        }
        long present = attendanceRepository.countByEnrollment_Student_IdAndStatus(studentId, AttendanceStatus.PRESENT);
        return Math.round((present * 10000.0 / total)) / 100.0;
    }

    private List<InvoiceResponse> buildOutstandingInvoices(Long studentId) {
        return invoiceRepository.findByStudentIdAndStatusIn(studentId, OUTSTANDING_STATUSES).stream()
                .map(this::toInvoiceResponse)
                .toList();
    }

    private TimetableResponse toTimetableResponse(Timetable timetable) {
        TimetableResponse response = new TimetableResponse();
        response.setId(timetable.getId());
        response.setTitle(timetable.getTitle());
        response.setDayOfWeek(timetable.getDayOfWeek());
        response.setStartTime(timetable.getStartTime());
        response.setEndTime(timetable.getEndTime());
        response.setRoom(timetable.getRoom());

        ClassRoom classRoom = timetable.getClassRoom();
        if (classRoom != null) {
            response.setClassRoom(new school_management_system.com.school_management_system.timetable.ClassRoomSummary(
                    classRoom.getId(), classRoom.getName()));
        }

        Subject subject = timetable.getSubject();
        if (subject != null) {
            response.setSubject(new SubjectSummary(subject.getId(), subject.getName()));
        }

        Teacher teacher = timetable.getTeacher();
        if (teacher != null) {
            response.setTeacher(new TeacherSummary(teacher.getId(), teacher.getFirstName(), teacher.getLastName()));
        }

        return response;
    }

    private GradeResponse toGradeResponse(Grade grade) {
        GradeResponse response = new GradeResponse();
        response.setId(grade.getId());

        Enrollment enrollment = grade.getEnrollment();
        response.setEnrollmentId(enrollment.getId());

        Student student = enrollment.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        Subject subject = enrollment.getSubject();
        response.setSubject(new SubjectSummary(subject.getId(), subject.getName()));

        response.setExamType(grade.getExamType());
        response.setScore(grade.getScore());
        response.setLetterGrade(computeLetterGrade(grade.getScore()));
        response.setExamDate(grade.getExamDate());
        return response;
    }

    private InvoiceResponse toInvoiceResponse(Invoice invoice) {
        InvoiceResponse response = new InvoiceResponse();
        response.setId(invoice.getId());

        Student student = invoice.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        response.setDescription(invoice.getDescription());
        response.setAmount(invoice.getAmount());
        response.setDueDate(invoice.getDueDate());
        response.setStatus(invoice.getStatus());
        return response;
    }

    private String computeLetterGrade(int score) {
        if (score >= 90) {
            return "A";
        }
        if (score >= 80) {
            return "B";
        }
        if (score >= 70) {
            return "C";
        }
        if (score >= 60) {
            return "D";
        }
        return "F";
    }

    private StudentResponse toResponse(Student student) {
        StudentResponse response = new StudentResponse();
        response.setId(student.getId());
        response.setFirstName(student.getFirstName());
        response.setLastName(student.getLastName());
        response.setEmail(student.getEmail());
        response.setDateOfBirth(student.getDateOfBirth());
        response.setPhoneNumber(student.getPhoneNumber());

        ClassRoom classRoom = student.getClassRoom();
        if (classRoom != null) {
            response.setClassRoom(new ClassRoomSummary(classRoom.getId(), classRoom.getName()));
        }
        response.setStatus(student.getStatus());
        return response;
    }
}
