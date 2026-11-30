package school_management_system.com.school_management_system.grading;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.academicyear.AcademicYear;
import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import school_management_system.com.school_management_system.academicyear.AcademicYearRepository;
import school_management_system.com.school_management_system.academicyear.AcademicYearStatus;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.subject.SubjectNotFoundException;
import school_management_system.com.school_management_system.subject.SubjectRepository;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermNotFoundException;
import school_management_system.com.school_management_system.term.TermRepository;

@Service
public class GradingServiceImpl implements GradingService {

    private final GradingScaleRepository scaleRepository;
    private final AssessmentWeightRepository weightRepository;
    private final AcademicYearRepository academicYearRepository;
    private final TermRepository termRepository;
    private final SubjectRepository subjectRepository;
    private final AcademicYearGuard academicYearGuard;
    private final LockedResults lockedResults;

    public GradingServiceImpl(
            GradingScaleRepository scaleRepository,
            AssessmentWeightRepository weightRepository,
            AcademicYearRepository academicYearRepository,
            TermRepository termRepository,
            SubjectRepository subjectRepository,
            AcademicYearGuard academicYearGuard,
            LockedResults lockedResults) {
        this.scaleRepository = scaleRepository;
        this.weightRepository = weightRepository;
        this.academicYearRepository = academicYearRepository;
        this.termRepository = termRepository;
        this.subjectRepository = subjectRepository;
        this.academicYearGuard = academicYearGuard;
        this.lockedResults = lockedResults;
    }

    @Override
    @Transactional(readOnly = true)
    public List<GradingScaleResponse> getScales() {
        return scaleRepository.findAllByOrderByIdAsc().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public GradingScaleResponse saveScale(Long academicYearId, GradingScaleRequest request) {
        validateBands(request.bands());
        if (academicYearId != null) {
            assertYearOpen(academicYearId);
            assertNoLockedResults(academicYearId);
        } else {
            assertDefaultScaleChangeable();
            keepScaleOfClosedYears();
        }
        Optional<GradingScale> existing = academicYearId == null
                ? scaleRepository.findByAcademicYearIdIsNull()
                : scaleRepository.findByAcademicYearId(academicYearId);
        GradingScale scale = existing.orElseGet(GradingScale::new);
        scale.setAcademicYearId(academicYearId);
        scale.setName(request.name().trim());
        scale.getBands().clear();
        // The old bands must be gone before new ones with the same letters are inserted.
        scaleRepository.saveAndFlush(scale);
        request.bands().stream()
                .sorted(Comparator.comparing(GradingScaleRequest.Band::minScore).reversed())
                .forEach(requested -> {
                    GradeBand band = new GradeBand();
                    band.setScale(scale);
                    band.setLetter(requested.letter().trim());
                    band.setMinScore(requested.minScore());
                    band.setGradePoint(requested.gradePoint());
                    scale.getBands().add(band);
                });
        return toResponse(scaleRepository.saveAndFlush(scale));
    }

    @Override
    @Transactional
    public void deleteYearScale(Long academicYearId) {
        assertYearOpen(academicYearId);
        assertNoLockedResults(academicYearId);
        scaleRepository.delete(scaleRepository.findByAcademicYearId(academicYearId)
                .orElseThrow(() -> ApiException.notFound("This academic year has no scale of its own")));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssessmentWeightsResponse> getWeights(Long termId) {
        findTerm(termId);
        Map<Long, List<AssessmentWeight>> bySubject = new LinkedHashMap<>();
        weightRepository.findByTermIdOrderByIdAsc(termId).forEach(weight ->
                bySubject.computeIfAbsent(weight.getSubjectId(), key -> new ArrayList<>()).add(weight));
        return bySubject.entrySet().stream()
                .map(entry -> toResponse(termId, entry.getKey(), entry.getValue()))
                .toList();
    }

    @Override
    @Transactional
    public AssessmentWeightsResponse saveWeights(Long termId, AssessmentWeightsRequest request) {
        Term term = findTerm(termId);
        academicYearGuard.assertOpen(term);
        Long subjectId = request.subjectId();
        if (subjectId != null && !subjectRepository.existsById(subjectId)) {
            throw new SubjectNotFoundException(subjectId);
        }
        long distinct = request.weights().stream().map(AssessmentWeightsRequest.Entry::examType).distinct().count();
        if (distinct != request.weights().size()) {
            throw ApiException.badRequest("Each exam type may appear only once");
        }
        BigDecimal total = request.weights().stream()
                .map(AssessmentWeightsRequest.Entry::weight)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(BigDecimal.valueOf(100)) != 0) {
            throw ApiException.badRequest("The weights must add up to 100, not " + total);
        }
        assertWeightsChangeable(termId, subjectId);
        weightRepository.deleteAll(existingWeights(termId, subjectId));
        weightRepository.flush();
        List<AssessmentWeight> saved = weightRepository.saveAllAndFlush(request.weights().stream()
                .map(entry -> {
                    AssessmentWeight weight = new AssessmentWeight();
                    weight.setTermId(termId);
                    weight.setSubjectId(subjectId);
                    weight.setExamType(entry.examType());
                    weight.setWeight(entry.weight());
                    return weight;
                })
                .toList());
        return toResponse(termId, subjectId, saved);
    }

    @Override
    @Transactional
    public void deleteWeights(Long termId, Long subjectId) {
        academicYearGuard.assertOpen(findTerm(termId));
        assertWeightsChangeable(termId, subjectId);
        weightRepository.deleteAll(existingWeights(termId, subjectId));
    }

    //   ========================= Private Helper Methods ========================

    private List<AssessmentWeight> existingWeights(Long termId, Long subjectId) {
        return weightRepository.findByTermIdOrderByIdAsc(termId).stream()
                .filter(weight -> Objects.equals(weight.getSubjectId(), subjectId))
                .toList();
    }

    // Locked results are final, so the rules they are calculated with may not move under them.
    private void assertWeightsChangeable(Long termId, Long subjectId) {
        Set<Long> affected = new HashSet<>(lockedResults.subjectsLockedInTerm(termId));
        if (subjectId != null) {
            affected.retainAll(Set.of(subjectId));
        } else {
            // The term's general weights do not reach a subject that has its own.
            weightRepository.findByTermIdOrderByIdAsc(termId).forEach(weight -> affected.remove(weight.getSubjectId()));
        }
        if (!affected.isEmpty()) {
            throw ApiException.conflict("Grades are locked in this term for the affected subject(s); "
                    + "unlock them before changing the weights");
        }
    }

    private void assertNoLockedResults(Long academicYearId) {
        if (!lockedResults.lockedTermsOfYear(academicYearId).isEmpty()) {
            throw ApiException.conflict("Grades that use this scale are locked; unlock them before changing it");
        }
    }

    // The default scale serves terms outside any year, and open years without a scale of their own.
    private void assertDefaultScaleChangeable() {
        assertNoLockedResults(null);
        academicYearRepository.findAll().stream()
                .filter(year -> year.getStatus() != AcademicYearStatus.CLOSED)
                .filter(year -> scaleRepository.findByAcademicYearId(year.getId()).isEmpty())
                .forEach(year -> assertNoLockedResults(year.getId()));
    }

    private void validateBands(List<GradingScaleRequest.Band> bands) {
        if (bands.stream().noneMatch(band -> band.minScore() == 0)) {
            throw ApiException.badRequest("One band must start at 0, so every score has a letter");
        }
        if (bands.stream().map(GradingScaleRequest.Band::minScore).distinct().count() != bands.size()
                || bands.stream().map(band -> band.letter().trim()).distinct().count() != bands.size()) {
            throw ApiException.badRequest("Letters and starting scores must each be unique");
        }
        List<GradingScaleRequest.Band> ordered = bands.stream()
                .sorted(Comparator.comparing(GradingScaleRequest.Band::minScore))
                .toList();
        for (int i = 1; i < ordered.size(); i++) {
            if (ordered.get(i).gradePoint().compareTo(ordered.get(i - 1).gradePoint()) < 0) {
                throw ApiException.badRequest("A higher band cannot be worth fewer grade points");
            }
        }
    }

    // Closed years must go on reading scores as they did, so they take a copy before the default changes.
    private void keepScaleOfClosedYears() {
        scaleRepository.findByAcademicYearIdIsNull().ifPresent(current -> academicYearRepository.findAll().stream()
                .filter(year -> year.getStatus() == AcademicYearStatus.CLOSED)
                .filter(year -> scaleRepository.findByAcademicYearId(year.getId()).isEmpty())
                .forEach(year -> {
                    GradingScale copy = new GradingScale();
                    copy.setAcademicYearId(year.getId());
                    copy.setName(current.getName());
                    current.getBands().forEach(band -> {
                        GradeBand copied = new GradeBand();
                        copied.setScale(copy);
                        copied.setLetter(band.getLetter());
                        copied.setMinScore(band.getMinScore());
                        copied.setGradePoint(band.getGradePoint());
                        copy.getBands().add(copied);
                    });
                    scaleRepository.save(copy);
                }));
    }

    private void assertYearOpen(Long academicYearId) {
        AcademicYear year = academicYearRepository.findByIdForUpdate(academicYearId)
                .orElseThrow(() -> ApiException.notFound("Academic year " + academicYearId + " was not found"));
        if (year.getStatus() == AcademicYearStatus.CLOSED) {
            throw ApiException.conflict("The academic year " + year.getName() + " is closed");
        }
    }

    private Term findTerm(Long termId) {
        return termRepository.findById(termId).orElseThrow(() -> new TermNotFoundException(termId));
    }

    private GradingScaleResponse toResponse(GradingScale scale) {
        return new GradingScaleResponse(scale.getId(), scale.getAcademicYearId(), scale.getName(),
                scale.getBands().stream()
                        .map(band -> new GradingScaleResponse.Band(
                                band.getLetter(), band.getMinScore(), band.getGradePoint()))
                        .toList());
    }

    private AssessmentWeightsResponse toResponse(Long termId, Long subjectId, List<AssessmentWeight> weights) {
        return new AssessmentWeightsResponse(termId, subjectId, weights.stream()
                .map(weight -> new AssessmentWeightsResponse.Entry(weight.getExamType(), weight.getWeight()))
                .toList());
    }
}
