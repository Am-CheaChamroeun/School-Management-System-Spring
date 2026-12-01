package school_management_system.com.school_management_system.leave;

import school_management_system.com.school_management_system.notification.NotificationText;
import school_management_system.com.school_management_system.common.exception.ApiException;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;

@Service
public class LeaveRequestServiceImpl implements LeaveRequestService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final CurrentUserProvider currentUserProvider;
    private final NotificationService notificationService;

    private final List<TeacherDutyRule> dutyRules;

    public LeaveRequestServiceImpl(
            LeaveRequestRepository leaveRequestRepository,
            StudentRepository studentRepository,
            TeacherRepository teacherRepository,
            CurrentUserProvider currentUserProvider,
            NotificationService notificationService,
            List<TeacherDutyRule> dutyRules) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.currentUserProvider = currentUserProvider;
        this.notificationService = notificationService;
        this.dutyRules = dutyRules;
    }

    @Override
    @Transactional
    public LeaveRequestResponse create(LeaveRequestRequest request) {
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new InvalidLeaveDateRangeException("endDate cannot be before startDate");
        }

        LeaveRequest leaveRequest = new LeaveRequest();
        if (currentUserProvider.isStudent()) {
            leaveRequest.setRequesterRole(Role.STUDENT);
            leaveRequest.setStudent(findStudent(currentUserProvider.getOwnStudentId()));
        } else {
            leaveRequest.setRequesterRole(Role.TEACHER);
            leaveRequest.setTeacher(findTeacher(currentUserProvider.getOwnTeacherId()));
        }

        leaveRequest.setStartDate(request.getStartDate());
        leaveRequest.setEndDate(request.getEndDate());
        leaveRequest.setReason(request.getReason());
        leaveRequest.setStatus(LeaveRequestStatus.PENDING);
        leaveRequest.setCreatedAt(LocalDateTime.now());

        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<LeaveRequestResponse> getMine(int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by("id"));
        Page<LeaveRequest> leaveRequestPage = currentUserProvider.isStudent()
                ? leaveRequestRepository.findByStudent_Id(currentUserProvider.getOwnStudentId(), pageable)
                : leaveRequestRepository.findByTeacher_Id(currentUserProvider.getOwnTeacherId(), pageable);
        return PageResponse.from(leaveRequestPage.map(this::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<LeaveRequestResponse> getAll(LeaveRequestStatus status, int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by("id"));
        Page<LeaveRequest> leaveRequestPage;
        if (currentUserProvider.isTeacher()) {
            Long teacherId = currentUserProvider.getOwnTeacherId();
            leaveRequestPage = status != null
                    ? leaveRequestRepository.findByStudent_ClassRoom_HomeroomTeacher_IdAndStatus(teacherId, status, pageable)
                    : leaveRequestRepository.findByStudent_ClassRoom_HomeroomTeacher_Id(teacherId, pageable);
        } else {
            leaveRequestPage = status != null
                    ? leaveRequestRepository.findByStatus(status, pageable)
                    : leaveRequestRepository.findAll(pageable);
        }
        return PageResponse.from(leaveRequestPage.map(this::toResponse));
    }

    @Override
    @Transactional
    public void cancel(Long id) {
        LeaveRequest leaveRequest = findLeaveRequest(id);
        assertIsOwnRequest(leaveRequest);
        assertPending(leaveRequest);

        leaveRequest.setStatus(LeaveRequestStatus.CANCELLED);
        leaveRequestRepository.save(leaveRequest);
    }

    @Override
    @Transactional
    public LeaveRequestResponse approve(Long id, LeaveRequestDecisionRequest request) {
        return decide(id, LeaveRequestStatus.APPROVED, request, NotificationType.LEAVE_REQUEST_APPROVED);
    }

    @Override
    @Transactional
    public LeaveRequestResponse reject(Long id, LeaveRequestDecisionRequest request) {
        return decide(id, LeaveRequestStatus.REJECTED, request, NotificationType.LEAVE_REQUEST_REJECTED);
    }

    //   ========================= Private Helper Methods ========================

    private LeaveRequestResponse decide(
            Long id, LeaveRequestStatus decision, LeaveRequestDecisionRequest request, NotificationType notificationType) {
        LeaveRequest leaveRequest = findLeaveRequest(id);
        assertCanDecide(leaveRequest);
        assertPending(leaveRequest);
        if (decision == LeaveRequestStatus.REJECTED && (request.getNote() == null || request.getNote().isBlank())) {
            throw ApiException.badRequest("A note explaining the rejection is required");
        }
        if (decision == LeaveRequestStatus.APPROVED && leaveRequest.getRequesterRole() == Role.TEACHER) {
            dutyRules.forEach(rule -> rule.assertNoDuties(leaveRequest.getTeacher().getId(),
                    leaveRequest.getStartDate(), leaveRequest.getEndDate()));
        }

        leaveRequest.setStatus(decision);
        leaveRequest.setReviewNote(request.getNote());
        leaveRequest.setReviewerUserId(currentUserProvider.getPrincipal().getId());
        leaveRequest.setDecidedAt(LocalDateTime.now());

        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);
        notifyRequester(saved, notificationType);
        return toResponse(saved);
    }

    private void notifyRequester(LeaveRequest leaveRequest, NotificationType notificationType) {
        User user = leaveRequest.getRequesterRole() == Role.STUDENT
                ? leaveRequest.getStudent().getUser()
                : leaveRequest.getTeacher().getUser();
        if (user == null) {
            return;
        }

        String decision = notificationType == NotificationType.LEAVE_REQUEST_APPROVED ? "approved" : "rejected";
        String message = "Your leave request from " + leaveRequest.getStartDate()
                + " to " + leaveRequest.getEndDate() + " has been " + decision + "."
                + NotificationText.reason(notificationType == NotificationType.LEAVE_REQUEST_REJECTED
                        ? leaveRequest.getReviewNote() : null, 300);
        notificationService.notify(user.getId(), notificationType, message);
    }

    private void assertIsOwnRequest(LeaveRequest leaveRequest) {
        boolean isOwn = leaveRequest.getRequesterRole() == Role.STUDENT
                ? currentUserProvider.isStudent()
                        && leaveRequest.getStudent().getId().equals(currentUserProvider.getOwnStudentId())
                : currentUserProvider.isTeacher()
                        && leaveRequest.getTeacher().getId().equals(currentUserProvider.getOwnTeacherId());
        if (!isOwn) {
            throw new AccessDeniedException("You can only cancel your own leave requests");
        }
    }

    private void assertCanDecide(LeaveRequest leaveRequest) {
        if (!currentUserProvider.isTeacher()) {
            return;
        }
        if (leaveRequest.getRequesterRole() != Role.STUDENT || !isHomeroomTeacherOf(leaveRequest.getStudent())) {
            throw new AccessDeniedException(
                    "Teachers can only approve or reject leave requests for students in their own class");
        }
    }

    private boolean isHomeroomTeacherOf(Student student) {
        return student.getClassRoom() != null
                && student.getClassRoom().getHomeroomTeacher() != null
                && student.getClassRoom().getHomeroomTeacher().getId().equals(currentUserProvider.getOwnTeacherId());
    }

    private void assertPending(LeaveRequest leaveRequest) {
        if (leaveRequest.getStatus() != LeaveRequestStatus.PENDING) {
            throw new LeaveRequestAlreadyDecidedException(leaveRequest.getId(), leaveRequest.getStatus());
        }
    }

    private LeaveRequest findLeaveRequest(Long id) {
        return leaveRequestRepository.findById(id)
                .orElseThrow(() -> new LeaveRequestNotFoundException(id));
    }

    private Student findStudent(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new StudentNotFoundException(id));
    }

    private Teacher findTeacher(Long id) {
        return teacherRepository.findById(id)
                .orElseThrow(() -> new TeacherNotFoundException(id));
    }

    private LeaveRequestResponse toResponse(LeaveRequest leaveRequest) {
        LeaveRequestResponse response = new LeaveRequestResponse();
        response.setId(leaveRequest.getId());
        response.setRequesterRole(leaveRequest.getRequesterRole());

        Student student = leaveRequest.getStudent();
        if (student != null) {
            response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));
        }

        Teacher teacher = leaveRequest.getTeacher();
        if (teacher != null) {
            response.setTeacher(new TeacherSummary(teacher.getId(), teacher.getFirstName(), teacher.getLastName()));
        }

        response.setStartDate(leaveRequest.getStartDate());
        response.setEndDate(leaveRequest.getEndDate());
        response.setReason(leaveRequest.getReason());
        response.setStatus(leaveRequest.getStatus());
        response.setReviewNote(leaveRequest.getReviewNote());
        response.setCreatedAt(leaveRequest.getCreatedAt());
        response.setDecidedAt(leaveRequest.getDecidedAt());
        return response;
    }
}
