package school_management_system.com.school_management_system.leave;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserPrincipal;

@ExtendWith(MockitoExtension.class)
class LeaveRequestServiceImplTest {

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private LeaveRequestServiceImpl leaveRequestService;

    private Student student(Long id) {
        Student student = new Student();
        student.setId(id);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        return student;
    }

    private Teacher teacher(Long id) {
        Teacher teacher = new Teacher();
        teacher.setId(id);
        teacher.setFirstName("Daniel");
        teacher.setLastName("Lee");
        return teacher;
    }

    private LeaveRequestRequest request(LocalDate start, LocalDate end) {
        LeaveRequestRequest request = new LeaveRequestRequest();
        request.setStartDate(start);
        request.setEndDate(end);
        request.setReason("Family event");
        return request;
    }

    private Student studentWithHomeroomTeacher(Long studentId, Long homeroomTeacherId) {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(1L);
        classRoom.setHomeroomTeacher(teacher(homeroomTeacherId));

        Student student = student(studentId);
        student.setClassRoom(classRoom);
        return student;
    }

    private LeaveRequest pendingStudentLeaveRequest(Long id, Long studentId) {
        LeaveRequest leaveRequest = new LeaveRequest();
        leaveRequest.setId(id);
        leaveRequest.setRequesterRole(Role.STUDENT);
        leaveRequest.setStudent(student(studentId));
        leaveRequest.setStartDate(LocalDate.now().plusDays(1));
        leaveRequest.setEndDate(LocalDate.now().plusDays(2));
        leaveRequest.setReason("Family event");
        leaveRequest.setStatus(LeaveRequestStatus.PENDING);
        return leaveRequest;
    }

    @Test
    void shouldCreateLeaveRequestForStudent() {
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(studentRepository.findById(5L)).thenReturn(Optional.of(student(5L)));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LeaveRequestResponse result = leaveRequestService.create(
                request(LocalDate.now().plusDays(1), LocalDate.now().plusDays(2)));

        assertThat(result.getRequesterRole()).isEqualTo(Role.STUDENT);
        assertThat(result.getStudent().getId()).isEqualTo(5L);
        assertThat(result.getStatus()).isEqualTo(LeaveRequestStatus.PENDING);
    }

    @Test
    void shouldCreateLeaveRequestForTeacher() {
        when(currentUserProvider.isStudent()).thenReturn(false);
        when(currentUserProvider.getOwnTeacherId()).thenReturn(7L);
        when(teacherRepository.findById(7L)).thenReturn(Optional.of(teacher(7L)));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LeaveRequestResponse result = leaveRequestService.create(
                request(LocalDate.now().plusDays(1), LocalDate.now().plusDays(2)));

        assertThat(result.getRequesterRole()).isEqualTo(Role.TEACHER);
        assertThat(result.getTeacher().getId()).isEqualTo(7L);
    }

    @Test
    void shouldThrowWhenEndDateBeforeStartDate() {
        LeaveRequestRequest request = request(LocalDate.now().plusDays(3), LocalDate.now().plusDays(1));

        assertThatThrownBy(() -> leaveRequestService.create(request))
                .isInstanceOf(InvalidLeaveDateRangeException.class);

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldScopeGetMineToOwnRequestsForStudent() {
        LeaveRequest leaveRequest = pendingStudentLeaveRequest(1L, 5L);
        Page<LeaveRequest> page = new PageImpl<>(java.util.List.of(leaveRequest), PageRequest.of(0, 10, Sort.by("id")), 1);

        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(leaveRequestRepository.findByStudent_Id(5L, PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<LeaveRequestResponse> result = leaveRequestService.getMine(1, 10);

        assertThat(result.getData()).hasSize(1);
        verify(leaveRequestRepository, never()).findByTeacher_Id(any(), any());
    }

    @Test
    void shouldFilterGetAllByStatusWhenProvided() {
        Page<LeaveRequest> page = new PageImpl<>(java.util.List.of(), PageRequest.of(0, 10, Sort.by("id")), 0);
        when(leaveRequestRepository.findByStatus(LeaveRequestStatus.PENDING, PageRequest.of(0, 10, Sort.by("id"))))
                .thenReturn(page);

        leaveRequestService.getAll(LeaveRequestStatus.PENDING, 1, 10);

        verify(leaveRequestRepository).findByStatus(LeaveRequestStatus.PENDING, PageRequest.of(0, 10, Sort.by("id")));
        verify(leaveRequestRepository, never()).findAll(any(PageRequest.class));
    }

    @Test
    void shouldCancelOwnPendingRequest() {
        LeaveRequest leaveRequest = pendingStudentLeaveRequest(1L, 5L);

        when(leaveRequestRepository.findById(1L)).thenReturn(Optional.of(leaveRequest));
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        leaveRequestService.cancel(1L);

        assertThat(leaveRequest.getStatus()).isEqualTo(LeaveRequestStatus.CANCELLED);
    }

    @Test
    void shouldDenyCancellingAnotherStudentsRequest() {
        LeaveRequest leaveRequest = pendingStudentLeaveRequest(1L, 5L);

        when(leaveRequestRepository.findById(1L)).thenReturn(Optional.of(leaveRequest));
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(99L);

        assertThatThrownBy(() -> leaveRequestService.cancel(1L))
                .isInstanceOf(AccessDeniedException.class);

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldThrowWhenCancellingAlreadyDecidedRequest() {
        LeaveRequest leaveRequest = pendingStudentLeaveRequest(1L, 5L);
        leaveRequest.setStatus(LeaveRequestStatus.APPROVED);

        when(leaveRequestRepository.findById(1L)).thenReturn(Optional.of(leaveRequest));
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);

        assertThatThrownBy(() -> leaveRequestService.cancel(1L))
                .isInstanceOf(LeaveRequestAlreadyDecidedException.class);
    }

    @Test
    void shouldApprovePendingRequestAndNotifyRequester() {
        LeaveRequest leaveRequest = pendingStudentLeaveRequest(1L, 5L);
        leaveRequest.getStudent().setUser(userWithId(50L));

        User admin = new User();
        admin.setId(1L);
        admin.setRole(Role.ADMIN);

        when(leaveRequestRepository.findById(1L)).thenReturn(Optional.of(leaveRequest));
        when(currentUserProvider.getPrincipal()).thenReturn(new UserPrincipal(admin));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LeaveRequestResponse result = leaveRequestService.approve(1L, new LeaveRequestDecisionRequest());

        assertThat(result.getStatus()).isEqualTo(LeaveRequestStatus.APPROVED);
        verify(notificationService).notify(eq(50L), eq(NotificationType.LEAVE_REQUEST_APPROVED), any());
    }

    @Test
    void shouldThrowWhenApprovingAlreadyDecidedRequest() {
        LeaveRequest leaveRequest = pendingStudentLeaveRequest(1L, 5L);
        leaveRequest.setStatus(LeaveRequestStatus.REJECTED);

        when(leaveRequestRepository.findById(1L)).thenReturn(Optional.of(leaveRequest));

        assertThatThrownBy(() -> leaveRequestService.approve(1L, new LeaveRequestDecisionRequest()))
                .isInstanceOf(LeaveRequestAlreadyDecidedException.class);

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldRejectPendingRequestAndNotifyRequester() {
        LeaveRequest leaveRequest = pendingStudentLeaveRequest(1L, 5L);
        leaveRequest.getStudent().setUser(userWithId(50L));

        User admin = new User();
        admin.setId(1L);
        admin.setRole(Role.ADMIN);

        when(leaveRequestRepository.findById(1L)).thenReturn(Optional.of(leaveRequest));
        when(currentUserProvider.getPrincipal()).thenReturn(new UserPrincipal(admin));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LeaveRequestDecisionRequest decision = new LeaveRequestDecisionRequest();
        decision.setNote("Exam week");
        LeaveRequestResponse result = leaveRequestService.reject(1L, decision);

        assertThat(result.getStatus()).isEqualTo(LeaveRequestStatus.REJECTED);
        verify(notificationService).notify(eq(50L), eq(NotificationType.LEAVE_REQUEST_REJECTED), any());
    }

    @Test
    void shouldAllowHomeroomTeacherToApproveOwnStudentsRequest() {
        LeaveRequest leaveRequest = pendingStudentLeaveRequest(1L, 5L);
        leaveRequest.setStudent(studentWithHomeroomTeacher(5L, 20L));

        User teacherUser = new User();
        teacherUser.setId(2L);
        teacherUser.setRole(Role.TEACHER);

        when(leaveRequestRepository.findById(1L)).thenReturn(Optional.of(leaveRequest));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.getOwnTeacherId()).thenReturn(20L);
        when(currentUserProvider.getPrincipal()).thenReturn(new UserPrincipal(teacherUser));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LeaveRequestResponse result = leaveRequestService.approve(1L, new LeaveRequestDecisionRequest());

        assertThat(result.getStatus()).isEqualTo(LeaveRequestStatus.APPROVED);
    }

    @Test
    void shouldDenyTeacherApprovingStudentOutsideTheirHomeroomClass() {
        LeaveRequest leaveRequest = pendingStudentLeaveRequest(1L, 5L);
        leaveRequest.setStudent(studentWithHomeroomTeacher(5L, 20L));

        when(leaveRequestRepository.findById(1L)).thenReturn(Optional.of(leaveRequest));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.getOwnTeacherId()).thenReturn(99L);

        assertThatThrownBy(() -> leaveRequestService.approve(1L, new LeaveRequestDecisionRequest()))
                .isInstanceOf(AccessDeniedException.class);

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldDenyTeacherApprovingAnotherTeachersLeaveRequest() {
        LeaveRequest leaveRequest = new LeaveRequest();
        leaveRequest.setId(2L);
        leaveRequest.setRequesterRole(Role.TEACHER);
        leaveRequest.setTeacher(teacher(8L));
        leaveRequest.setStatus(LeaveRequestStatus.PENDING);

        when(leaveRequestRepository.findById(2L)).thenReturn(Optional.of(leaveRequest));
        when(currentUserProvider.isTeacher()).thenReturn(true);

        assertThatThrownBy(() -> leaveRequestService.approve(2L, new LeaveRequestDecisionRequest()))
                .isInstanceOf(AccessDeniedException.class);

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldScopeGetAllToHomeroomClassForTeacher() {
        LeaveRequest leaveRequest = pendingStudentLeaveRequest(1L, 5L);
        Page<LeaveRequest> page = new PageImpl<>(java.util.List.of(leaveRequest), PageRequest.of(0, 10, Sort.by("id")), 1);

        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.getOwnTeacherId()).thenReturn(20L);
        when(leaveRequestRepository.findByStudent_ClassRoom_HomeroomTeacher_Id(20L, PageRequest.of(0, 10, Sort.by("id"))))
                .thenReturn(page);

        PageResponse<LeaveRequestResponse> result = leaveRequestService.getAll(null, 1, 10);

        assertThat(result.getData()).hasSize(1);
        verify(leaveRequestRepository, never()).findAll(any(PageRequest.class));
    }

    private User userWithId(Long id) {
        User user = new User();
        user.setId(id);
        return user;
    }
}
