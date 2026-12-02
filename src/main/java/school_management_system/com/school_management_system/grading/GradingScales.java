package school_management_system.com.school_management_system.grading;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.term.Term;

/** The one place that turns a score into a letter and grade points. */
@Component
public class GradingScales {

    // Matches the scale the database is seeded with; used if none is stored.
    private static final List<Band> BUILT_IN = List.of(
            new Band("A", 90, "4.00"), new Band("B", 80, "3.00"), new Band("C", 70, "2.00"),
            new Band("D", 60, "1.00"), new Band("F", 0, "0.00"));

    private final GradingScaleRepository gradingScaleRepository;

    public GradingScales(GradingScaleRepository gradingScaleRepository) {
        this.gradingScaleRepository = gradingScaleRepository;
    }

    /** Uses the scale of the term's academic year, otherwise the default scale. */
    public Mark mark(BigDecimal score, Term term) {
        Long yearId = term != null && term.getAcademicYear() != null ? term.getAcademicYear().getId() : null;
        Optional<GradingScale> scale = yearId != null
                ? gradingScaleRepository.findByAcademicYearId(yearId)
                : Optional.empty();
        Optional<GradingScale> chosen = scale.isPresent() ? scale : gradingScaleRepository.findByAcademicYearIdIsNull();
        List<Band> bands = chosen
                .map(found -> found.getBands().stream()
                        .map(band -> new Band(band.getLetter(), band.getMinScore(), band.getGradePoint()))
                        .toList())
                .orElse(BUILT_IN);
        Band band = bands.stream()
                .filter(candidate -> score.compareTo(BigDecimal.valueOf(candidate.minScore())) >= 0)
                .max(Comparator.comparingInt(Band::minScore))
                .orElseThrow(() -> new IllegalStateException("The grading scale has no band for " + score));
        return new Mark(band.letter(), band.gradePoint());
    }

    private record Band(String letter, int minScore, BigDecimal gradePoint) {

        private Band(String letter, int minScore, String gradePoint) {
            this(letter, minScore, new BigDecimal(gradePoint));
        }
    }
}
