package school_management_system.com.school_management_system.subject;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;

@Service
public class SubjectServiceImpl implements SubjectService {

    private final SubjectRepository subjectRepository;

    public SubjectServiceImpl(SubjectRepository subjectRepository) {
        this.subjectRepository = subjectRepository;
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
