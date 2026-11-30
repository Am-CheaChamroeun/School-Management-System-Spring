package school_management_system.com.school_management_system.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.grade.ExamType;

class ResultCalculatorTest {

    private static final Map<ExamType, BigDecimal> WEIGHTS = Map.of(
            ExamType.MIDTERM, new BigDecimal("40"), ExamType.FINAL, new BigDecimal("60"));

    @Test
    void averagesAllScoresWhenNoWeightsAreSet() {
        ResultCalculator.Result result = ResultCalculator.subjectResult(
                List.of(score(ExamType.QUIZ, 70), score(ExamType.FINAL, 81), score(ExamType.FINAL, 81)), Map.of());

        assertThat(result.score()).isEqualByComparingTo("77.33");
        assertThat(result.complete()).isTrue();
    }

    @Test
    void weightsTheAverageOfEachExamType() {
        ResultCalculator.Result result = ResultCalculator.subjectResult(List.of(
                score(ExamType.MIDTERM, 70), score(ExamType.MIDTERM, 80), score(ExamType.FINAL, 90),
                // Carries no weight, so it does not count.
                score(ExamType.QUIZ, 0)), WEIGHTS);

        assertThat(result.score()).isEqualByComparingTo("84.00");
        assertThat(result.complete()).isTrue();
    }

    @Test
    void scalesUpWhatIsAvailableAndSaysTheResultIsIncomplete() {
        ResultCalculator.Result result =
                ResultCalculator.subjectResult(List.of(score(ExamType.MIDTERM, 75)), WEIGHTS);

        assertThat(result.score()).isEqualByComparingTo("75.00");
        assertThat(result.complete()).isFalse();
    }

    @Test
    void reportsNothingWithoutACountingScore() {
        assertThat(ResultCalculator.subjectResult(List.of(), Map.of()).score()).isNull();
        assertThat(ResultCalculator.subjectResult(List.of(score(ExamType.QUIZ, 90)), WEIGHTS).score()).isNull();
    }

    @Test
    void weightsGradePointsByCredits() {
        BigDecimal gpa = ResultCalculator.gradePointAverage(List.of(
                new ResultCalculator.Points(new BigDecimal("4.00"), 3),
                new ResultCalculator.Points(new BigDecimal("2.00"), 1),
                new ResultCalculator.Points(new BigDecimal("0.00"), 0)));

        assertThat(gpa).isEqualByComparingTo("3.50");
        assertThat(ResultCalculator.gradePointAverage(List.of())).isNull();
    }

    private static ResultCalculator.Score score(ExamType examType, int value) {
        return new ResultCalculator.Score(examType, value);
    }
}
