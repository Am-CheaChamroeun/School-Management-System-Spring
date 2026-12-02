package school_management_system.com.school_management_system.student;

import school_management_system.com.school_management_system.grade.GradeStatus;
import school_management_system.com.school_management_system.grade.GradeMarker;
import school_management_system.com.school_management_system.lifecycle.ClassRoomMembershipRepository;
import school_management_system.com.school_management_system.lifecycle.StudentStatusChangeRepository;
import school_management_system.com.school_management_system.lifecycle.LifecycleRecorder;
import school_management_system.com.school_management_system.classroom.ClassRoomSeats;
import java.time.LocalDate;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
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
    private final ClassRoomSeats seats;
    private final LifecycleRecorder recorder;
    private final StudentStatusChangeRepository statusRepository;
    private final ClassRoomMembershipRepository membershipRepository;
    private final Clock clock;
    private final CurrentUserProvider currentUserProvider;
    private final TimetableRepository timetableRepository;
    private final GradeRepository gradeRepository;
    private final AttendanceRepository attendanceRepository;
    private final InvoiceRepository invoiceRepository;
    private final GradeMarker gradeMarker;

    public StudentServiceImpl(
            StudentRepository studentRepository,
            ClassRoomSeats seats,
            LifecycleRecorder recorder,
            StudentStatusChangeRepository statusRepository,
            ClassRoomMembershipRepository membershipRepository,
            Clock clock,
            CurrentUserProvider currentUserProvider,
            TimetableRepository timetableRepository,
            GradeRepository gradeRepository,
            AttendanceRepository attendanceRepository,
            InvoiceRepository invoiceRepository,
            GradeMarker gradeMarker) {
        this.studentRepository = studentRepository;
        this.seats = seats;
        this.recorder = recorder;
        this.statusRepository = statusRepository;
        this.membershipRepository = membershipRepository;
        this.clock = clock;
        this.currentUserProvider = currentUserProvider;
        this.timetableRepository = timetableRepository;
        this.gradeRepository = gradeRepository;
        this.attendanceRepository = attendanceRepository;
        this.invoiceRepository = invoiceRepository;
        this.gradeMarker = gradeMarker;
    }

    @Override
    @Transactional
    public StudentResponse create(StudentRequest request) {
        Student student = new Student();
        student.setFirstName(request.getFirstName());
        student.setLastName(request.getLastName());
        student.setEmail(request.getEmail());
        student.setDateOfBirth(request.getDateOfBirth());
        student.setPhoneNumber(request.getPhoneNumber());
        student.setClassRoom(assignClassRoom(student, request.getClassRoomId()));
        student.setAdmissionDate(request.getAdmissionDate() != null
                ? request.getAdmissionDate() : LocalDate.now(clock));

        Student saved = studentRepository.save(student);
        recorder.statusChanged(saved, null, saved.getAdmissionDate(), "Student record created");
        recorder.movedTo(saved, saved.getClassRoom(), saved.getAdmissionDate(), "Student record created");
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public StudentResponse getById(Long id) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new StudentNotFoundException(id));
        assertCanAccess(id);
        return toResponse(student);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<StudentResponse> getAll(StudentStatus status, int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by("id"));
        Page<Student> studentPage = currentUserProvider.isTeacher()
                ? studentRepository.findByIdInAndStatus(currentUserProvider.getTeacherStudentIds(), status, pageable)
                : studentRepository.findByStatus(status, pageable);
        Page<StudentResponse> responsePage = studentPage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    @Transactional(readOnly = true)
    public StudentMeResponse getMe() {
        Long studentId = currentUserProvider.getOwnStudentId();
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
        return buildMeResponse(student);
    }

    @Override
    @Transactional
    public StudentResponse updateOwnPhoneNumber(UpdateOwnPhoneNumberRequest request) {
        Long studentId = currentUserProvider.getOwnStudentId();
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));

        student.setPhoneNumber(request.getPhoneNumber());

        Student saved = studentRepository.save(student);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public StudentMeResponse getSummaryForGuardian(Long studentId) {
        if (!currentUserProvider.getOwnStudentIds().contains(studentId)) {
            throw new AccessDeniedException("Parents can only view their own children's summaries");
        }

        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
        return buildMeResponse(student);
    }

    @Override
    @Transactional
    public StudentResponse update(Long id, StudentRequest request) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new StudentNotFoundException(id));

        if (request.getClassRoomId() != null && student.getStatus() != StudentStatus.ACTIVE) {
            throw ApiException.conflict("Only an active student can be placed in a classroom");
        }
        // Before the other changes, so the seat count is not affected by a half-made update.
        ClassRoom classRoom = assignClassRoom(student, request.getClassRoomId());
        recorder.movedTo(student, classRoom, null, "Changed on the student record");

        student.setFirstName(request.getFirstName());
        student.setLastName(request.getLastName());
        student.setEmail(request.getEmail());
        student.setDateOfBirth(request.getDateOfBirth());
        student.setPhoneNumber(request.getPhoneNumber());
        student.setClassRoom(classRoom);
        if (request.getAdmissionDate() != null) {
            student.setAdmissionDate(request.getAdmissionDate());
        }

        Student saved = studentRepository.save(student);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        // Deleting is for records created by mistake. Anyone with a past is withdrawn instead.
        if (statusRepository.existsByStudent_IdAndFromStatusIsNotNull(id)
                || membershipRepository.countByStudent_Id(id) > 1) {
            throw ApiException.conflict("This student has history; withdraw the student instead of deleting");
        }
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
        if (currentUserProvider.isTeacher() && !currentUserProvider.getTeacherStudentIds().contains(studentId)) {
            throw new AccessDeniedException("Teachers can only access students in their own classes");
        }
    }

    // Capacity is checked only when a student moves in; staying put is always allowed.
    private ClassRoom assignClassRoom(Student student, Long classRoomId) {
        if (classRoomId == null) {
            return null;
        }
        ClassRoom current = student.getClassRoom();
        if (current != null && current.getId().equals(classRoomId)) {
            return current;
        }
        return seats.claim(classRoomId);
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
        LocalDate today = LocalDate.now(clock);
        return timetableRepository.findByClassRoomId(classRoom.getId()).stream()
                .filter(slot -> slot.isInForceOn(today))
                .sorted(Comparator
                        .comparing((Timetable t) -> t.getDayOfWeek().getValue())
                        .thenComparing(Timetable::getStartTime))
                .map(this::toTimetableResponse)
                .toList();
    }

    private List<GradeResponse> buildRecentGrades(Long studentId) {
        Pageable pageable = PageRequest.of(0, RECENT_GRADES_LIMIT, Sort.by(Sort.Direction.DESC, "examDate"));
        return gradeRepository.findByEnrollment_Student_IdAndStatusIn(studentId, GradeStatus.VISIBLE, pageable)
                .stream()
                .map(gradeMarker::toResponse)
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
                .map(InvoiceResponse::from)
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
        response.setValidFrom(timetable.getValidFrom());
        response.setValidTo(timetable.getValidTo());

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
        response.setStudentNumber(student.getStudentNumber());
        response.setAdmissionDate(student.getAdmissionDate());
        return response;
    }
}
