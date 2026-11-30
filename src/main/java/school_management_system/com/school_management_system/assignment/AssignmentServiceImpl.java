package school_management_system.com.school_management_system.assignment;

import school_management_system.com.school_management_system.common.exception.ApiException;
import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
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
    private final CurrentUserProvider currentUserProvider;
    private final AssignmentAccess access;
    private final SubmissionRepository submissionRepository;
    private final AssignmentPublisher publisher;
    private final AttachmentStore attachmentStore;

    public AssignmentServiceImpl(
            AssignmentRepository assignmentRepository,
            SubjectRepository subjectRepository,
            TeacherRepository teacherRepository,
            CurrentUserProvider currentUserProvider,
            AssignmentAccess access,
            SubmissionRepository submissionRepository,
            AssignmentPublisher publisher,
            AttachmentStore attachmentStore) {
        this.assignmentRepository = assignmentRepository;
        this.subjectRepository = subjectRepository;
        this.teacherRepository = teacherRepository;
        this.currentUserProvider = currentUserProvider;
        this.access = access;
        this.submissionRepository = submissionRepository;
        this.publisher = publisher;
        this.attachmentStore = attachmentStore;
    }

    @Override
    @Transactional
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
        assignment.setMaxScore(request.getMaxScore());
        assignment.setStatus(AssignmentStatus.DRAFT);

        Assignment saved = assignmentRepository.save(assignment);
        if (!Boolean.TRUE.equals(request.getDraft())) {
            publisher.publish(saved);
        }
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AssignmentResponse getById(Long id) {
        Assignment assignment = findAssignment(id);
        access.assertCanView(assignment);
        return toResponse(assignment);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AssignmentResponse> getAll(int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by("id"));

        Page<Assignment> assignmentPage;
        if (currentUserProvider.isStudent()) {
            assignmentPage = findPublished(
                    access.enrolledSubjectIds(currentUserProvider.getOwnStudentId()), pageable);
        } else if (currentUserProvider.isTeacher()) {
            Long teacherId = currentUserProvider.getOwnTeacherId();
            Set<Long> subjectIds = teachingSubjectIds(teacherId);
            // An empty "in" list is not valid SQL; no subject has ID 0.
            assignmentPage = assignmentRepository.findForTeacher(teacherId,
                    subjectIds.isEmpty() ? Set.of(0L) : subjectIds, AssignmentStatus.PUBLISHED, pageable);
        } else if (currentUserProvider.isParent()) {
            assignmentPage = findPublished(access.childrenSubjectIds(), pageable);
        } else {
            assignmentPage = assignmentRepository.findAll(pageable);
        }

        return PageResponse.from(assignmentPage.map(this::toResponse));
    }

    @Override
    @Transactional
    public AssignmentResponse update(Long id, AssignmentRequest request) {
        // Locked so a score cannot be given while the maximum is being changed.
        Assignment assignment = assignmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AssignmentNotFoundException(id));
        // The stored owner decides who may edit, not the teacher named in the request.
        access.assertManages(assignment);

        Subject subject = findSubject(request.getSubjectId());
        Teacher teacher = findTeacher(request.getTeacherId());
        assertCanActAsTeacher(teacher.getId());
        assertTeacherTeachesSubject(teacher, subject);
        assertWorkStaysValid(assignment, request);

        assignment.setSubject(subject);
        assignment.setTeacher(teacher);
        assignment.setTitle(request.getTitle());
        assignment.setDescription(request.getDescription());
        assignment.setDueDate(request.getDueDate());
        assignment.setMaxScore(request.getMaxScore());

        Assignment saved = assignmentRepository.save(assignment);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public AssignmentResponse publish(Long id) {
        Assignment assignment = assignmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AssignmentNotFoundException(id));
        access.assertManages(assignment);
        if (!assignment.isDraft()) {
            throw ApiException.conflict("This assignment is already published");
        }
        publisher.publish(assignment);
        return toResponse(assignment);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        // Fails, and keeps the files, when work has been handed in.
        attachmentStore.removeForAssignment(id);
        assignmentRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private void assertWorkStaysValid(Assignment assignment, AssignmentRequest request) {
        if (!assignment.getSubject().getId().equals(request.getSubjectId())
                && submissionRepository.existsByAssignment_Id(assignment.getId())) {
            throw ApiException.conflict("The subject cannot change after work has been handed in");
        }
        if (assignment.getMaxScore() != null) {
            BigDecimal highest = submissionRepository.findHighestScore(assignment.getId());
            if (highest != null
                    && (request.getMaxScore() == null || request.getMaxScore().compareTo(highest) < 0)) {
                throw ApiException.conflict("maxScore cannot be removed or set below a score already given ("
                        + highest.toPlainString() + ")");
            }
        }
    }

    private Page<Assignment> findPublished(Set<Long> subjectIds, Pageable pageable) {
        return subjectIds.isEmpty() ? Page.empty(pageable) : assignmentRepository
                .findBySubject_IdInAndStatus(subjectIds, AssignmentStatus.PUBLISHED, pageable);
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
        response.setStatus(assignment.getStatus());
        response.setPublishedAt(assignment.getPublishedAt());
        response.setMaxScore(assignment.getMaxScore());
        return response;
    }
}
