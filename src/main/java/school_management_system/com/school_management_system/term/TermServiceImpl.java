package school_management_system.com.school_management_system.term;

import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class TermServiceImpl implements TermService {

    private final TermRepository termRepository;

    public TermServiceImpl(TermRepository termRepository) {
        this.termRepository = termRepository;
    }

    @Override
    public TermResponse create(TermRequest request) {
        validateDateRange(request);

        Term term = new Term();
        term.setName(request.getName());
        term.setStartDate(request.getStartDate());
        term.setEndDate(request.getEndDate());
        term.setCurrent(false);

        Term saved = termRepository.save(term);
        return toResponse(saved);
    }

    @Override
    public TermResponse getById(Long id) {
        return toResponse(findTerm(id));
    }

    @Override
    public List<TermResponse> getAll() {
        return termRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public TermResponse getCurrent() {
        Term term = termRepository.findByCurrentTrue()
                .orElseThrow(NoCurrentTermException::new);
        return toResponse(term);
    }

    @Override
    public TermResponse update(Long id, TermRequest request) {
        validateDateRange(request);

        Term term = findTerm(id);
        term.setName(request.getName());
        term.setStartDate(request.getStartDate());
        term.setEndDate(request.getEndDate());

        Term saved = termRepository.save(term);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        termRepository.deleteById(id);
    }

    @Override
    public TermResponse activate(Long id) {
        Term term = findTerm(id);

        termRepository.findByCurrentTrue().ifPresent(current -> {
            if (!current.getId().equals(id)) {
                current.setCurrent(false);
                termRepository.save(current);
            }
        });

        term.setCurrent(true);
        Term saved = termRepository.save(term);
        return toResponse(saved);
    }

    @Override
    public TermResponse openRegistration(Long id) {
        Term term = findTerm(id);
        term.setRegistrationOpen(true);
        return toResponse(termRepository.save(term));
    }

    @Override
    public TermResponse closeRegistration(Long id) {
        Term term = findTerm(id);
        term.setRegistrationOpen(false);
        return toResponse(termRepository.save(term));
    }

    //   ========================= Private Helper Methods ========================

    private void validateDateRange(TermRequest request) {
        if (!request.getEndDate().isAfter(request.getStartDate())) {
            throw new InvalidTermDateRangeException("endDate must be after startDate");
        }
    }

    private Term findTerm(Long id) {
        return termRepository.findById(id)
                .orElseThrow(() -> new TermNotFoundException(id));
    }

    private TermResponse toResponse(Term term) {
        TermResponse response = new TermResponse();
        response.setId(term.getId());
        response.setName(term.getName());
        response.setStartDate(term.getStartDate());
        response.setEndDate(term.getEndDate());
        response.setCurrent(term.isCurrent());
        response.setRegistrationOpen(term.isRegistrationOpen());
        return response;
    }
}
