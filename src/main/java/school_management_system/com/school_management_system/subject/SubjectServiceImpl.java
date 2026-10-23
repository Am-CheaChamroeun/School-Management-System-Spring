package school_management_system.com.school_management_system.subject;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.term.NoCurrentTermException;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermRepository;

@Service
public class SubjectServiceImpl implements SubjectService {

    private final SubjectRepository subjectRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final TermRepository termRepository;
    private final CurrentUserProvider currentUserProvider;

    public SubjectServiceImpl(
            SubjectRepository subjectRepository,
            EnrollmentRepository enrollmentRepository,
            TermRepository termRepository,
            CurrentUserProvider currentUserProvider) {
        this.subjectRepository = subjectRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.termRepository = termRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public SubjectResponse create(SubjectRequest request) {
        Subject subject = new Subject();
        subject.setName(request.getName());
        subject.setCode(request.getCode());
        subject.setCredits(request.getCredits());

        Subject saved = subjectRepository.save(subject);
        return toResponse(saved);
    }

    @Override
    public SubjectResponse getById(Long id) {
        Subject subject = subjectRepository.findById(id)
                .orElseThrow(() -> new SubjectNotFoundException(id));
        return toResponse(subject);
    }

    @Override
    public PageResponse<SubjectResponse> getAll(int page, int size) {
        Page<Subject> subjectPage = subjectRepository.findAll(PageRequest.of(page - 1, size));
        Page<SubjectResponse> responsePage = subjectPage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public SubjectResponse update(Long id, SubjectRequest request) {
        Subject subject = subjectRepository.findById(id)
                .orElseThrow(() -> new SubjectNotFoundException(id));

        subject.setName(request.getName());
        subject.setCode(request.getCode());
        subject.setCredits(request.getCredits());

        Subject saved = subjectRepository.save(subject);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        subjectRepository.deleteById(id);
    }

    @Override
    public List<SubjectResponse> getAvailableForCurrentStudent() {
        Term currentTerm = termRepository.findByCurrentTrue()
                .orElseThrow(NoCurrentTermException::new);

        Long studentId = currentUserProvider.getOwnStudentId();
        Set<Long> enrolledSubjectIds = enrollmentRepository.findByStudent_IdAndTerm_Id(studentId, currentTerm.getId())
                .stream()
                .map(enrollment -> enrollment.getSubject().getId())
                .collect(Collectors.toSet());

        return subjectRepository.findAll().stream()
                .filter(subject -> !enrolledSubjectIds.contains(subject.getId()))
                .map(this::toResponse)
                .toList();
    }

    //   ========================= Private Helper Methods ========================

    private SubjectResponse toResponse(Subject subject) {
        SubjectResponse response = new SubjectResponse();
        response.setId(subject.getId());
        response.setName(subject.getName());
        response.setCode(subject.getCode());
        response.setCredits(subject.getCredits());
        response.setTeachers(
                subject.getTeachers().stream()
                        .map(t -> new TeacherSummary(t.getId(), t.getFirstName(), t.getLastName()))
                        .toList());
        return response;
    }
}
