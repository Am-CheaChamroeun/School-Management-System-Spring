package school_management_system.com.school_management_system.grading;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

import school_management_system.com.school_management_system.grade.ExamType;

/** The arithmetic of results, kept free of the database so it can be tested on its own. */
public final class ResultCalculator {

    public record Score(ExamType examType, int score) {
    }

    /** A null score means there is nothing to report yet. */
    public record Result(BigDecimal score, boolean complete) {
    }

    public record Points(BigDecimal gradePoint, int credits) {
    }

    private ResultCalculator() {
    }

    /**
     * Without weights this is the average of all scores. With weights, each exam
     * type is averaged first; types still missing are left out and the others are
     * scaled up to fill their place. Types without a weight do not count.
     */
    public static Result subjectResult(List<Score> scores, Map<ExamType, BigDecimal> weights) {
        if (weights.isEmpty()) {
            if (scores.isEmpty()) {
                return new Result(null, false);
            }
            BigDecimal sum = BigDecimal.valueOf(scores.stream().mapToInt(Score::score).sum());
            return new Result(sum.divide(BigDecimal.valueOf(scores.size()), 2, RoundingMode.HALF_UP), true);
        }
        BigDecimal weighted = BigDecimal.ZERO;
        BigDecimal used = BigDecimal.ZERO;
        boolean complete = true;
        for (Map.Entry<ExamType, BigDecimal> weight : weights.entrySet()) {
            List<Score> ofType = scores.stream().filter(score -> score.examType() == weight.getKey()).toList();
            if (ofType.isEmpty()) {
                complete = false;
                continue;
            }
            BigDecimal average = BigDecimal.valueOf(ofType.stream().mapToInt(Score::score).sum())
                    .divide(BigDecimal.valueOf(ofType.size()), MathContext.DECIMAL64);
            weighted = weighted.add(average.multiply(weight.getValue()));
            used = used.add(weight.getValue());
        }
        if (used.signum() == 0) {
            return new Result(null, false);
        }
        return new Result(weighted.divide(used, 2, RoundingMode.HALF_UP), complete);
    }

    /** Grade points weighted by credits; null when no credits are involved. */
    public static BigDecimal gradePointAverage(List<Points> results) {
        BigDecimal total = BigDecimal.ZERO;
        int credits = 0;
        for (Points result : results) {
            total = total.add(result.gradePoint().multiply(BigDecimal.valueOf(result.credits())));
            credits += result.credits();
        }
        return credits == 0 ? null : total.divide(BigDecimal.valueOf(credits), 2, RoundingMode.HALF_UP);
    }
}
