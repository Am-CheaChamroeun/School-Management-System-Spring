package school_management_system.com.school_management_system.academicyear;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.enrollment.TermSummary;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermNotFoundException;
import school_management_system.com.school_management_system.term.TermRepository;

@Service
public class AcademicYearServiceImpl implements AcademicYearService {

    private final AcademicYearRepository academicYearRepository;
    private final TermRepository termRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CurrentUserProvider currentUserProvider;
    private final List<ClosureRule> closureRules;
    private final Clock clock;
    private final AcademicYearGuard academicYearGuard;
    private final List<TermMoveRule> termMoveRules;

    public AcademicYearServiceImpl(
            AcademicYearRepository academicYearRepository,
            TermRepository termRepository,
            EnrollmentRepository enrollmentRepository,
            CurrentUserProvider currentUserProvider,
            List<ClosureRule> closureRules,
            Clock clock,
            AcademicYearGuard academicYearGuard,
            List<TermMoveRule> termMoveRules) {
        this.academicYearRepository = academicYearRepository;
        this.termRepository = termRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.currentUserProvider = currentUserProvider;
        this.closureRules = closureRules;
        this.clock = clock;
        this.academicYearGuard = academicYearGuard;
        this.termMoveRules = termMoveRules;
    }

    @Override
    @Transactional
    public AcademicYearResponse create(AcademicYearRequest request) {
        validateDates(request);
        AcademicYear year = new AcademicYear();
        apply(year, request);
        return toResponse(academicYearRepository.saveAndFlush(year));
    }

    @Override
    @Transactional(readOnly = true)
    public AcademicYearResponse getById(Long id) {
        return toResponse(find(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AcademicYearResponse> getAll() {
        return academicYearRepository.findAllByOrderByStartDateAscIdAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public AcademicYearResponse update(Long id, AcademicYearRequest request) {
        validateDates(request);
        AcademicYear year = lockOpen(id);
        for (Term term : termRepository.findByAcademicYear_IdOrderByStartDateAscIdAsc(id)) {
            if (term.getStartDate().isBefore(request.startDate()) || term.getEndDate().isAfter(request.endDate())) {
                throw ApiException.conflict("Term " + term.getName() + " would fall outside the new dates");
            }
        }
        apply(year, request);
        return toResponse(academicYearRepository.saveAndFlush(year));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        AcademicYear year = lockOpen(id);
        if (year.getStatus() != AcademicYearStatus.PLANNED
                || !termRepository.findByAcademicYear_IdOrderByStartDateAscIdAsc(id).isEmpty()) {
            throw ApiException.conflict("Only a planned year without terms can be deleted");
        }
        academicYearRepository.delete(year);
    }

    @Override
    @Transactional
    public AcademicYearResponse addTerm(Long id, Long termId) {
        AcademicYear year = lockOpen(id);
        Term term = termRepository.findById(termId).orElseThrow(() -> new TermNotFoundException(termId));
        academicYearGuard.assertOpen(term);
        if (term.getStartDate().isBefore(year.getStartDate()) || term.getEndDate().isAfter(year.getEndDate())) {
            throw ApiException.badRequest("The term's dates are outside the academic year");
        }
        termMoveRules.forEach(rule -> rule.assertAllowed(term, id));
        term.setAcademicYear(year);
        termRepository.save(term);
        return toResponse(year);
    }

    @Override
    @Transactional
    public AcademicYearResponse activate(Long id) {
        AcademicYear year = lockOpen(id);
        academicYearRepository.findByStatus(AcademicYearStatus.ACTIVE)
                .filter(active -> !active.getId().equals(id))
                .ifPresent(active -> {
                    throw ApiException.conflict("Close the active year " + active.getName() + " first");
                });
        year.setStatus(AcademicYearStatus.ACTIVE);
        return toResponse(academicYearRepository.saveAndFlush(year));
    }

    @Override
    @Transactional(readOnly = true)
    public ClosureCheckResponse checkClosure(Long id) {
        return inspect(find(id));
    }

    @Override
    @Transactional
    public AcademicYearResponse close(Long id) {
        AcademicYear year = lockOpen(id);
        ClosureCheckResponse check = inspect(year);
        if (!check.canClose()) {
            throw ApiException.conflict("The year cannot be closed: " + String.join("; ", check.blockers()));
        }
        for (Enrollment enrollment : enrollmentRepository.findByTerm_AcademicYear_IdAndStatus(id, EnrollmentStatus.ACTIVE)) {
            enrollment.setStatus(EnrollmentStatus.COMPLETED);
        }
        termRepository.findByAcademicYear_IdOrderByStartDateAscIdAsc(id)
                .forEach(term -> term.setRegistrationOpen(false));
        year.setStatus(AcademicYearStatus.CLOSED);
        year.setClosedAt(LocalDateTime.now(clock));
        year.setClosedBy(currentUserProvider.getUserIdOrNull());
        return toResponse(academicYearRepository.saveAndFlush(year));
    }

    //   ========================= Private Helper Methods ========================

    private ClosureCheckResponse inspect(AcademicYear year) {
        List<String> blockers = new ArrayList<>();
        List<Term> terms = termRepository.findByAcademicYear_IdOrderByStartDateAscIdAsc(year.getId());
        if (year.getStatus() != AcademicYearStatus.ACTIVE) {
            blockers.add("only the active year can be closed");
        }
        if (terms.isEmpty()) {
            blockers.add("the year has no terms");
        }
        LocalDate today = LocalDate.now(clock);
        for (Term term : terms) {
            if (term.getEndDate().isAfter(today)) {
                blockers.add("term " + term.getName() + " has not ended");
            }
            if (term.isCurrent()) {
                blockers.add("term " + term.getName() + " is still the current term");
            }
        }
        closureRules.forEach(rule -> rule.blocker(year.getId()).ifPresent(blockers::add));
        long active = enrollmentRepository.countByTerm_AcademicYear_IdAndStatus(year.getId(), EnrollmentStatus.ACTIVE);
        return new ClosureCheckResponse(blockers.isEmpty(), blockers, active);
    }

    private void validateDates(AcademicYearRequest request) {
        if (!request.endDate().isAfter(request.startDate())) {
            throw ApiException.badRequest("endDate must be after startDate");
        }
    }

    private void apply(AcademicYear year, AcademicYearRequest request) {
        year.setName(request.name().trim());
        year.setStartDate(request.startDate());
        year.setEndDate(request.endDate());
    }

    private AcademicYear find(Long id) {
        return academicYearRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Academic year " + id + " was not found"));
    }

    private AcademicYear lockOpen(Long id) {
        AcademicYear year = academicYearRepository.findByIdForUpdate(id)
                .orElseThrow(() -> ApiException.notFound("Academic year " + id + " was not found"));
        if (year.getStatus() == AcademicYearStatus.CLOSED) {
            throw ApiException.conflict("The academic year " + year.getName() + " is closed");
        }
        return year;
    }

    private AcademicYearResponse toResponse(AcademicYear year) {
        List<TermSummary> terms = termRepository.findByAcademicYear_IdOrderByStartDateAscIdAsc(year.getId()).stream()
                .map(term -> new TermSummary(term.getId(), term.getName()))
                .toList();
        return new AcademicYearResponse(year.getId(), year.getName(), year.getStartDate(), year.getEndDate(),
                year.getStatus(), year.getClosedAt(), terms);
    }
}
