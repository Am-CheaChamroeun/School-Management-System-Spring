package school_management_system.com.school_management_system.assignment;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.SubjectNotFoundException;
import school_management_system.com.school_management_system.subject.SubjectRepository;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.SubjectSummary;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;

@Service
public class AssignmentServiceImpl implements AssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final SubjectRepository subjectRepository;
    private final TeacherRepository teacherRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CurrentUserProvider currentUserProvider;

    public AssignmentServiceImpl(
            AssignmentRepository assignmentRepository,
            SubjectRepository subjectRepository,
            TeacherRepository teacherRepository,
            EnrollmentRepository enrollmentRepository,
            CurrentUserProvider currentUserProvider) {
        this.assignmentRepository = assignmentRepository;
        this.subjectRepository = subjectRepository;
        this.teacherRepository = teacherRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public AssignmentResponse create(AssignmentRequest request) {
        Subject subject = findSubject(request.getSubjectId());
        Teacher teacher = findTeacher(request.getTeacherId());
        assertCanActAsTeacher(teacher.getId());
        assertTeacherTeachesSubject(teacher, subject);

        Assignment assignment = new Assignment();
        assignment.setSubject(subject);
        assignment.setTeacher(teacher);
        assignment.setTitle(request.getTitle());
        assignment.setDescription(request.getDescription());
        assignment.setDueDate(request.getDueDate());

        Assignment saved = assignmentRepository.save(assignment);
        return toResponse(saved);
    }

    @Override
    public AssignmentResponse getById(Long id) {
        return toResponse(findAssignment(id));
    }

    @Override
    public PageResponse<AssignmentResponse> getAll(int page, int size) {
        PageRequest pageable = PageRequest.of(page - 1, size);

        Page<Assignment> assignmentPage;
        if (currentUserProvider.isStudent()) {
            assignmentPage = findForSubjects(enrolledSubjectIds(currentUserProvider.getOwnStudentId()), pageable);
        } else if (currentUserProvider.isTeacher()) {
            assignmentPage = findForSubjects(teachingSubjectIds(currentUserProvider.getOwnTeacherId()), pageable);
        } else {
            assignmentPage = assignmentRepository.findAll(pageable);
        }

        return PageResponse.from(assignmentPage.map(this::toResponse));
    }

    @Override
    public AssignmentResponse update(Long id, AssignmentRequest request) {
        Assignment assignment = findAssignment(id);

        Subject subject = findSubject(request.getSubjectId());
        Teacher teacher = findTeacher(request.getTeacherId());
        assertCanActAsTeacher(teacher.getId());
        assertTeacherTeachesSubject(teacher, subject);

        assignment.setSubject(subject);
        assignment.setTeacher(teacher);
        assignment.setTitle(request.getTitle());
        assignment.setDescription(request.getDescription());
        assignment.setDueDate(request.getDueDate());

        Assignment saved = assignmentRepository.save(assignment);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        assignmentRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private Page<Assignment> findForSubjects(Set<Long> subjectIds, PageRequest pageable) {
        return subjectIds.isEmpty() ? Page.empty(pageable) : assignmentRepository.findBySubject_IdIn(subjectIds, pageable);
    }

    private Set<Long> enrolledSubjectIds(Long studentId) {
        return enrollmentRepository.findByStudent_IdAndStatus(studentId, EnrollmentStatus.ACTIVE).stream()
                .map(enrollment -> enrollment.getSubject().getId())
                .collect(Collectors.toSet());
    }

    private Set<Long> teachingSubjectIds(Long teacherId) {
        return findTeacher(teacherId).getSubjects().stream()
                .map(Subject::getId)
                .collect(Collectors.toSet());
    }

    private void assertCanActAsTeacher(Long teacherId) {
        if (currentUserProvider.isTeacher() && !teacherId.equals(currentUserProvider.getOwnTeacherId())) {
            throw new AccessDeniedException("Teachers can only create or update assignments as themselves");
        }
    }

    private void assertTeacherTeachesSubject(Teacher teacher, Subject subject) {
        if (!teacherRepository.existsByIdAndSubjects_Id(teacher.getId(), subject.getId())) {
            throw new AssignmentTeacherNotQualifiedException(teacher.getId(), subject.getId());
        }
    }

    private Subject findSubject(Long subjectId) {
        return subjectRepository.findById(subjectId)
                .orElseThrow(() -> new SubjectNotFoundException(subjectId));
    }

    private Teacher findTeacher(Long teacherId) {
        return teacherRepository.findById(teacherId)
                .orElseThrow(() -> new TeacherNotFoundException(teacherId));
    }

    private Assignment findAssignment(Long id) {
        return assignmentRepository.findById(id)
                .orElseThrow(() -> new AssignmentNotFoundException(id));
    }

    private AssignmentResponse toResponse(Assignment assignment) {
        AssignmentResponse response = new AssignmentResponse();
        response.setId(assignment.getId());

        Subject subject = assignment.getSubject();
        response.setSubject(new SubjectSummary(subject.getId(), subject.getName()));

        Teacher teacher = assignment.getTeacher();
        response.setTeacher(new TeacherSummary(teacher.getId(), teacher.getFirstName(), teacher.getLastName()));

        response.setTitle(assignment.getTitle());
        response.setDescription(assignment.getDescription());
        response.setDueDate(assignment.getDueDate());
        return response;
    }
}
