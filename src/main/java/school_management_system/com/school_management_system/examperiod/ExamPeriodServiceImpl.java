package school_management_system.com.school_management_system.examperiod;

import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import java.time.LocalDate;
import java.util.List;

import school_management_system.com.school_management_system.common.response.ListOrder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.enrollment.TermSummary;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermNotFoundException;
import school_management_system.com.school_management_system.term.TermRepository;

@Service
public class ExamPeriodServiceImpl implements ExamPeriodService {

    private final ExamPeriodRepository examPeriodRepository;
    private final TermRepository termRepository;
    private final AcademicYearGuard academicYearGuard;
    private final List<PeriodChangeRule> changeRules;

    public ExamPeriodServiceImpl(ExamPeriodRepository examPeriodRepository, TermRepository termRepository,
            AcademicYearGuard academicYearGuard,
            List<PeriodChangeRule> changeRules) {
        this.examPeriodRepository = examPeriodRepository;
        this.termRepository = termRepository;
        this.academicYearGuard = academicYearGuard;
        this.changeRules = changeRules;
    }

    @Override
    @Transactional
    public ExamPeriodResponse create(ExamPeriodRequest request) {
        Term term = findTerm(request.getTermId());
        validateDateRange(request.getStartDate(), request.getEndDate());
        validateWithinTerm(term, request.getStartDate(), request.getEndDate());
        academicYearGuard.assertOpen(term);

        ExamPeriod examPeriod = new ExamPeriod();
        examPeriod.setTerm(term);
        examPeriod.setExamType(request.getExamType());
        examPeriod.setName(request.getName());
        examPeriod.setStartDate(request.getStartDate());
        examPeriod.setEndDate(request.getEndDate());

        ExamPeriod saved = examPeriodRepository.save(examPeriod);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ExamPeriodResponse getById(Long id) {
        return toResponse(findExamPeriod(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExamPeriodResponse> getAll(Long termId) {
        List<ExamPeriod> examPeriods = termId != null
                ? examPeriodRepository.findByTerm_Id(termId)
                : examPeriodRepository.findAll();
        return examPeriods.stream()
                .map(this::toResponse)
                .sorted(ListOrder.by(ExamPeriodResponse::getStartDate, ExamPeriodResponse::getId))
                .toList();
    }

    @Override
    @Transactional
    public ExamPeriodResponse update(Long id, ExamPeriodRequest request) {
        ExamPeriod examPeriod = findExamPeriod(id);
        Term term = findTerm(request.getTermId());
        validateDateRange(request.getStartDate(), request.getEndDate());
        validateWithinTerm(term, request.getStartDate(), request.getEndDate());
        academicYearGuard.assertOpen(examPeriod.getTerm());
        academicYearGuard.assertOpen(term);
        for (PeriodChangeRule rule : changeRules) {
            rule.assertDatesAllowed(id, request.getStartDate(), request.getEndDate());
        }

        examPeriod.setTerm(term);
        examPeriod.setExamType(request.getExamType());
        examPeriod.setName(request.getName());
        examPeriod.setStartDate(request.getStartDate());
        examPeriod.setEndDate(request.getEndDate());

        ExamPeriod saved = examPeriodRepository.save(examPeriod);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!examPeriodRepository.existsById(id)) {
            throw new ExamPeriodNotFoundException(id);
        }
        examPeriodRepository.findById(id)
                .ifPresent(examPeriod -> academicYearGuard.assertOpen(examPeriod.getTerm()));
        examPeriodRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new InvalidExamPeriodDateRangeException("endDate cannot be before startDate");
        }
    }

    private void validateWithinTerm(Term term, LocalDate startDate, LocalDate endDate) {
        if (startDate.isBefore(term.getStartDate()) || endDate.isAfter(term.getEndDate())) {
            throw new ExamPeriodOutsideTermRangeException(
                    "Exam period must fall within its term's date range (" + term.getStartDate()
                            + " to " + term.getEndDate() + ")");
        }
    }

    private ExamPeriod findExamPeriod(Long id) {
        return examPeriodRepository.findById(id)
                .orElseThrow(() -> new ExamPeriodNotFoundException(id));
    }

    private Term findTerm(Long id) {
        return termRepository.findById(id)
                .orElseThrow(() -> new TermNotFoundException(id));
    }

    private ExamPeriodResponse toResponse(ExamPeriod examPeriod) {
        ExamPeriodResponse response = new ExamPeriodResponse();
        response.setId(examPeriod.getId());

        Term term = examPeriod.getTerm();
        response.setTerm(new TermSummary(term.getId(), term.getName()));

        response.setExamType(examPeriod.getExamType());
        response.setName(examPeriod.getName());
        response.setStartDate(examPeriod.getStartDate());
        response.setEndDate(examPeriod.getEndDate());
        return response;
    }
}
