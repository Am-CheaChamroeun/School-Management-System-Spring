package school_management_system.com.school_management_system.term;

import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import school_management_system.com.school_management_system.academicyear.AcademicYear;
import java.util.List;

import school_management_system.com.school_management_system.common.response.ListOrder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.scheduling.JobLocks;

@Service
public class TermServiceImpl implements TermService {

    private final TermRepository termRepository;
    private final AcademicYearGuard academicYearGuard;

    public TermServiceImpl(TermRepository termRepository,
            AcademicYearGuard academicYearGuard) {
        this.termRepository = termRepository;
        this.academicYearGuard = academicYearGuard;
    }

    @Override
    @Transactional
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
    @Transactional(readOnly = true)
    public TermResponse getById(Long id) {
        return toResponse(findTerm(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TermResponse> getAll() {
        return termRepository.findAll().stream()
                .map(this::toResponse)
                .sorted(ListOrder.by(TermResponse::getStartDate, TermResponse::getId))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TermResponse getCurrent() {
        Term term = termRepository.findByCurrentTrue()
                .orElseThrow(NoCurrentTermException::new);
        return toResponse(term);
    }

    @Override
    @Transactional
    public TermResponse update(Long id, TermRequest request) {
        validateDateRange(request);

        Term term = findTerm(id);
        academicYearGuard.assertOpen(term);
        AcademicYear year = term.getAcademicYear();
        if (year != null && (request.getStartDate().isBefore(year.getStartDate())
                || request.getEndDate().isAfter(year.getEndDate()))) {
            throw new InvalidTermDateRangeException("The term must stay inside its academic year");
        }
        term.setName(request.getName());
        term.setStartDate(request.getStartDate());
        term.setEndDate(request.getEndDate());

        Term saved = termRepository.save(term);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        termRepository.findById(id).ifPresent(academicYearGuard::assertOpen);
        termRepository.deleteById(id);
    }

    @Override
    @Transactional
    public TermResponse activate(Long id) {
        termRepository.acquireLock(JobLocks.TERM_ACTIVATION);
        Term term = findTerm(id);
        academicYearGuard.assertOpen(term);

        termRepository.findByCurrentTrue().ifPresent(current -> {
            if (!current.getId().equals(id)) {
                current.setCurrent(false);
                termRepository.save(current);
                // Written first, so two terms are never current at the same moment.
                termRepository.flush();
            }
        });

        term.setCurrent(true);
        Term saved = termRepository.save(term);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public TermResponse openRegistration(Long id) {
        Term term = findTerm(id);
        academicYearGuard.assertOpen(term);
        term.setRegistrationOpen(true);
        return toResponse(termRepository.save(term));
    }

    @Override
    @Transactional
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
        response.setAcademicYearId(term.getAcademicYear() != null ? term.getAcademicYear().getId() : null);
        return response;
    }
}
