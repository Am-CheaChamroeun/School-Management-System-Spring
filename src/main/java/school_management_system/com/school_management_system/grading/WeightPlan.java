package school_management_system.com.school_management_system.grading;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import school_management_system.com.school_management_system.grade.ExamType;

/** Which weights apply to a subject in a term: the subject's own if it has any, otherwise the term's. */
public class WeightPlan {

    private final List<AssessmentWeight> weights;

    public WeightPlan(List<AssessmentWeight> weights) {
        this.weights = List.copyOf(weights);
    }

    /** Empty means a plain average. */
    public Map<ExamType, BigDecimal> weightsFor(Long termId, Long subjectId) {
        List<AssessmentWeight> inTerm = weights.stream()
                .filter(weight -> weight.getTermId().equals(termId))
                .toList();
        List<AssessmentWeight> own = inTerm.stream()
                .filter(weight -> subjectId.equals(weight.getSubjectId()))
                .toList();
        List<AssessmentWeight> chosen = !own.isEmpty() ? own
                : inTerm.stream().filter(weight -> weight.getSubjectId() == null).toList();
        return chosen.stream()
                .collect(Collectors.toMap(AssessmentWeight::getExamType, AssessmentWeight::getWeight));
    }
}
